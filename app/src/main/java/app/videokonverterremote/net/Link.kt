package app.videokonverterremote.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import app.videokonverterremote.data.Mode
import app.videokonverterremote.data.PairLink
import app.videokonverterremote.data.Pc
import app.videokonverterremote.data.Prefs
import app.videokonverterremote.data.Snapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import java.io.IOException

sealed interface LinkState {
    data object Unpaired : LinkState
    data object Connecting : LinkState
    /** [route]: "lan", "tailscale" oder "local" (nur Tests), vom PC gemeldet. */
    data class Online(val route: String) : LinkState
    /** [reason]: "unreachable", "no_network", "wrong_pc", "not_paired" */
    data class Offline(val reason: String) : LinkState
}

/**
 * Hält die Verbindung zum PC: sucht den besten Weg (WLAN vor Tailscale), fragt laufend den Zustand ab und wechselt
 * bei Netzänderungen selbst den Weg. Aktiv, solange Oberfläche oder Dienst sie mit [acquire] benötigen.
 */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class Link(private val context: Context, private val prefs: Prefs, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow<LinkState>(if (prefs.pc.value == null) LinkState.Unpaired else LinkState.Connecting)
    val state: StateFlow<LinkState> = _state
    private val _snapshot = MutableStateFlow<Snapshot?>(null)
    val snapshot: StateFlow<Snapshot?> = _snapshot

    private val users = MutableStateFlow(0)
    private val kick = MutableStateFlow(0)
    @Volatile private var endpoint: Endpoint? = null
    private var clientFor: Pair<String, OkHttpClient>? = null

    init {
        scope.launch {
            // Adressen ändern sich beim Aktualisieren aus dem Zustand; das darf die Verbindung nicht neu starten
            val target = prefs.pc.map { it?.let { pc -> Triple(pc.serverId, pc.token, pc.mode) } }.distinctUntilChanged()
            val wanted = users.map { it > 0 }.distinctUntilChanged().debounce { if (it) 0L else 4000L }.distinctUntilChanged()
            combine(target, wanted, kick) { t, w, k -> Triple(t, w, k) }.collectLatest { (t, w, _) ->
                endpoint = null
                when {
                    t == null -> { _state.value = LinkState.Unpaired; _snapshot.value = null }
                    w -> run()
                    else -> _state.value = LinkState.Connecting
                }
            }
        }
        watchNetwork()
    }

    fun acquire() = users.update { it + 1 }
    fun release() = users.update { (it - 1).coerceAtLeast(0) }

    /** Verbindung sofort neu suchen. */
    fun retry() = kick.update { it + 1 }

    @Synchronized
    fun client(fingerprint: String): OkHttpClient {
        clientFor?.let { if (it.first == fingerprint) return it.second }
        return pinnedClient(fingerprint).also { clientFor = fingerprint to it }
    }

    fun api(pc: Pc = requireNotNull(prefs.pc.value)) = Api(pc, client(pc.fingerprint))

    private suspend fun run() {
        var fails = 0
        while (true) {
            val pc = prefs.pc.value ?: return
            if (_state.value !is LinkState.Online) _state.value = if (fails == 0) LinkState.Connecting else _state.value
            val api = api(pc)
            try {
                val ep = resolve(api)
                endpoint = ep
                var rev = -1L
                while (true) {
                    val s = api.state(ep, rev, if (rev < 0) 0 else 25)
                    rev = s.rev
                    fails = 0
                    _snapshot.value = s
                    _state.value = LinkState.Online(s.route)
                    prefs.updatePc { p ->
                        // die gerade benutzte Adresse behalten, auch wenn der PC sie nicht als seine eigene kennt
                        val keep = p.lan.filter { it == ep.host && it !in s.lan }
                        p.copy(name = s.server.ifEmpty { p.name }, lan = if (s.lan.isEmpty()) p.lan else s.lan + keep, tailscale = s.tailscale.ifEmpty { p.tailscale })
                    }
                }
            } catch (e: ApiException) {
                endpoint = null
                _state.value = LinkState.Offline(if (e.status == 401) "not_paired" else "unreachable")
                if (e.status == 401) return
            } catch (e: Unreachable) {
                _state.value = LinkState.Offline(e.reason)
            } catch (e: IllegalArgumentException) {
                endpoint = null // unverständliche Antwort (z. B. andere Programmversion)
                _state.value = LinkState.Offline("unreachable")
            } catch (e: IOException) {
                // laufende Verbindung abgerissen: erst einmal still neu suchen
                endpoint = null
                if (fails > 0) _state.value = LinkState.Offline("unreachable")
            }
            fails++
            delay(if (fails == 1) 300L else (1500L * fails).coerceAtMost(10_000L))
        }
    }

    private class Unreachable(val reason: String) : IOException(reason)

    /** Prüft alle Adressen gleichzeitig. Heimnetz hat Vorrang: Antwortet zuerst Tailscale, wird kurz darauf gewartet. */
    private suspend fun resolve(api: Api): Endpoint = coroutineScope {
        val pc = api.pc
        val lan = if (pc.mode == Mode.TAILSCALE) emptyList() else pc.lan + listOfNotNull(localName(pc.name))
        val ts = if (pc.mode == Mode.LAN) emptyList() else pc.tailscale
        val total = lan.size + ts.size
        if (total == 0) throw Unreachable(if (pc.mode == Mode.TAILSCALE) "no_tailscale" else "unreachable")
        val results = Channel<Triple<Boolean, Endpoint, Throwable?>>(total)
        val jobs = (lan.map { it to true } + ts.map { it to false }).map { (host, isLan) ->
            val ep = Endpoint(host, pc.port)
            launch {
                val err = try { api.probe(ep); null } catch (e: IOException) { e } catch (e: ApiException) { e } catch (e: IllegalArgumentException) { e }
                results.send(Triple(isLan, ep, err))
            }
        }
        var fallback: Endpoint? = null
        var wrongPc = false
        var lanLeft = lan.size
        var found: Endpoint? = null
        var left = total
        while (left > 0 && found == null) {
            val r = if (fallback == null) results.receive() else withTimeoutOrNull(700) { results.receive() }
            if (r == null) break
            left--
            if (r.first) lanLeft--
            when {
                r.third == null && r.first -> found = r.second
                r.third == null -> fallback = fallback ?: r.second
                generateSequence(r.third) { it.cause }.any { it is WrongCertificateException } -> wrongPc = true
            }
            if (fallback != null && lanLeft == 0) break
        }
        jobs.forEach { it.cancel() }
        found ?: fallback ?: throw Unreachable(if (!hasNetwork()) "no_network" else if (wrongPc) "wrong_pc" else "unreachable")
    }

    /** Adresse der laufenden Verbindung oder eine neu gesuchte. */
    suspend fun endpoint(api: Api): Endpoint = endpoint ?: resolve(api).also { endpoint = it }

    /** Führt einen Befehl aus; nach einem Verbindungsabbruch einmal mit neu gesuchter Adresse. */
    suspend fun <T> call(block: suspend (Api, Endpoint) -> T): T {
        val api = api(prefs.pc.value ?: throw ApiException("not_paired", 401))
        return try {
            block(api, endpoint(api))
        } catch (e: IOException) {
            if (e is Unreachable) throw e
            endpoint = null
            block(api, endpoint(api))
        }
    }

    suspend fun pair(link: PairLink, device: String) {
        val api = api(link.pc)
        val token = api.pair(resolve(api), link.code, device)
        _snapshot.value = null
        prefs.setPc(link.pc.copy(token = token))
    }

    suspend fun unpair() {
        // Am PC abmelden, falls erreichbar; auf dem Handy wird die Kopplung in jedem Fall gelöscht
        withTimeoutOrNull(6000) { runCatching { call { api, ep -> api.unpair(ep) } } }
        prefs.setPc(null)
    }

    /** Windows antwortet im Heimnetz auch auf „<Rechnername>.local“ – hilft, wenn der Router eine neue Adresse vergeben hat. */
    private fun localName(name: String): String? = name.takeIf { Regex("[A-Za-z0-9-]{1,63}").matches(it) }?.let { "${it.lowercase()}.local" }

    private fun hasNetwork(): Boolean = context.getSystemService(ConnectivityManager::class.java)?.activeNetwork != null

    private fun watchNetwork() {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return
        var last: Set<String>? = null
        cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onLinkPropertiesChanged(network: Network, lp: LinkProperties) {
                // WLAN ↔ Mobilfunk ↔ Tailscale: eigener Adressensatz ändert sich
                val now = lp.linkAddresses.mapNotNull { it.address.hostAddress }.toSet() + "$network"
                val changed = last != null && last != now
                last = now
                if (changed && users.value > 0) retry()
            }
        })
    }
}
