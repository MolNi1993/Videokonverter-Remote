package app.videokonverterremote.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** Dauerhafte Angaben: gekoppelter PC, Auswahllisten, Ergebnisse, zuletzt benutzte Sendeoptionen. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("remote", Context.MODE_PRIVATE)
    private inline fun <reified T> read(key: String): T? = sp.getString(key, null)?.let { runCatching { json.decodeFromString<T>(it) }.getOrNull() }
    private inline fun <reified T> write(key: String, value: T?) = sp.edit { if (value == null) remove(key) else putString(key, json.encodeToString(value)) }

    private val _pc = MutableStateFlow(read<Pc>("pc"))
    val pc: StateFlow<Pc?> = _pc
    private val _options = MutableStateFlow(read<Options>("options"))
    val options: StateFlow<Options?> = _options
    /** Fertige Dateien; bleiben ohne Verbindung sichtbar. */
    private val _files = MutableStateFlow(read<List<PcFile>>("files"))
    val files: StateFlow<List<PcFile>?> = _files
    /** Schlüssel → Adresse der Kopie auf dem Handy */
    private val _saved = MutableStateFlow(read<Map<String, String>>("saved").orEmpty())
    val saved: StateFlow<Map<String, String>> = _saved

    var startImmediately: Boolean
        get() = sp.getBoolean("start", true)
        set(v) = sp.edit { putBoolean("start", v) }

    /** Zielformat der letzten Sendung; null = Einstellung des PCs. */
    var sendProfile: Profile?
        get() = read("send_profile")
        set(v) = write("send_profile", v)

    @Synchronized
    fun setPc(pc: Pc?) {
        write("pc", pc)
        if (pc == null) { sp.edit { remove("options"); remove("files"); remove("saved"); remove("send_profile") }; _options.value = null; _files.value = null; _saved.value = emptyMap() }
        _pc.value = pc
    }

    @Synchronized
    fun updatePc(change: (Pc) -> Pc) {
        val old = _pc.value ?: return
        val new = change(old)
        if (new != old) setPc(new)
    }

    fun setOptions(o: Options) { write("options", o); _options.value = o }

    fun setFiles(list: List<PcFile>) { write("files", list); _files.value = list }

    fun setSaved(key: String, uri: String?) {
        _saved.update { if (uri == null) it - key else it + (key to uri) }
        write("saved", _saved.value)
    }
}
