'use strict';
/*
 * Prüft das installierte Programm unter Windows: Übernahme der Einstellungen von V7, Seite „Fernzugriff“, Konvertierung mit GPU über
 * die Schnittstelle, Neustart mit --tray.   node pc_test.js <Videokonverter.exe> <Arbeitsordner>
 */
const { execFileSync } = require('child_process');
const fs = require('fs');
const path = require('path');
const { Pc, Report, sleep } = require('./pc');

(async () => {
  const [exe, work] = process.argv.slice(2);
  const R = new Report();
  const win = process.platform === 'win32';
  const tool = (n) => (win ? path.join(path.dirname(exe), 'resources', 'bin', `${n}.exe`) : n);
  const extra = win ? {} : { fpsMode: 'cfr' }; // unter Linux nur zum Ausprobieren, mit älterem FFmpeg
  const media = path.join(work, 'Videos', 'Urlaub');
  fs.mkdirSync(media, { recursive: true });
  const ff = (...a) => execFileSync(tool('ffmpeg'), ['-v', 'error', '-y', ...a]);
  const pr = (f) => JSON.parse(execFileSync(tool('ffprobe'), ['-v', 'error', '-print_format', 'json', '-show_streams', '-show_format', f]).toString());
  ff('-f', 'lavfi', '-i', 'testsrc2=s=1920x1080:r=30:d=20', '-f', 'lavfi', '-i', 'sine=f=440:r=48000:d=20', '-c:v', 'libx264', '-preset', 'veryfast', '-c:a', 'aac', path.join(media, 'Grüße vom See.mp4'));
  ff('-f', 'lavfi', '-i', 'testsrc2=s=1280x720:r=25:d=12', '-f', 'lavfi', '-i', 'sine=f=300:r=48000:d=12', '-c:v', 'libx264', '-preset', 'veryfast', '-c:a', 'aac', path.join(media, 'Clip 2.mov'));
  const base = path.join(work, 'AppData');
  fs.mkdirSync(path.join(base, 'Videokonverter (5 V7)'), { recursive: true });
  fs.writeFileSync(path.join(base, 'Videokonverter (5 V7)', 'settings.json'), JSON.stringify({ language: 'de', theme: 'dark', parallelJobs: 3, fileSuffix: '_neu', userPresets: [{ name: 'Mein TV', p: { container: 'mkv', vcodec: 'hevc' } }] }));
  const pc = new Pc({ exe, args: win ? [] : ['--no-sandbox', process.argv[4]], data: path.join(base, path.basename(exe, '.exe')) });
  try {
    if (path.basename(exe, '.exe') === 'Videokonverter') { // öffentliche Ausgabe: fragt ohne ältere Einstellungen nach der Sprache
      const fresh = new Pc({ exe, args: pc.args, data: path.join(work, 'Neu', 'Videokonverter') });
      await fresh.start();
      R.ok('Sprachauswahl beim ersten Start', await fresh.js('document.querySelectorAll("#firstStart [data-lang]").length') === 11);
      await sleep(25000); // die Hardware-Erkennung wird fertig, während die Frage noch offen ist
      await fresh.js('document.querySelector("#firstStart [data-lang=ru]").click()');
      await sleep(1500);
      R.ok('Hardware-Erkennung ist bekannt', await fresh.js('!!(window.VKApp.caps && window.VKApp.caps.hwTested)'));
      R.ok('… danach in der gewählten Sprache', await fresh.js('!document.querySelector("#firstStart") && window.VKApp.settings.language === "ru" && document.querySelector("[data-page=remote]").innerText.trim() === "Удалённый доступ"'));
      await fresh.stop();
      await sleep(1000);
    }
    await pc.start();
    R.ok('keine Sprachauswahl nach Übernahme der Einstellungen', !(await pc.js('!!document.querySelector("#firstStart")')));
    const s = await pc.js('window.VKApp.settings');
    R.ok('Einstellungen und Vorlagen von V7 übernommen', s.parallelJobs === 3 && s.fileSuffix === '_neu' && s.userPresets[0].name === 'Mein TV' && s.remoteEnabled === false, s);
    R.ok('Fernzugriff ist zuerst aus', !(await pc.js('window.vk.remote.status()')).running);
    await pc.js('window.VKApp.navigate("remote")');
    await pc.set({ remotePort: pc.port, remoteFolders: [path.join(work, 'Videos')], remoteOutputDir: path.join(work, 'Ausgabe') });
    await pc.js(`Object.assign(window.VKApp.settings, {remotePort:${pc.port}, remoteFolders:[${JSON.stringify(path.join(work, 'Videos'))}], remoteOutputDir:${JSON.stringify(path.join(work, 'Ausgabe'))}})`);
    await pc.js('document.querySelector(".remote-switch input").click()');
    await sleep(1500);
    const st = await pc.js('window.vk.remote.status()');
    R.ok('Fernzugriff eingeschaltet', st.running && st.port === pc.port, st);
    R.ok('Heimnetz-Adresse gefunden', st.lan.length > 0, st.lan);
    console.log('       Heimnetz:', st.lan.length, 'Tailscale:', st.tailscale.length, 'Firewall-Regel:', await pc.js('window.vk.remote.firewallReady()'));
    await pc.js('document.querySelector("#remoteGrid .btn.primary").click()');
    await sleep(700);
    R.ok('QR-Code sichtbar', await pc.js('!!document.querySelector(".remote-qr svg path")'));
    await pc.js('document.querySelector(".remote-qr").style.filter = "blur(9px)"'); // Bild ohne lesbaren Code
    await pc.shot(path.join(work, 'fernzugriff.png'));
    await pc.pair('Testhandy');
    await sleep(500);
    R.ok('gekoppeltes Gerät in der Liste', (await pc.js('document.querySelector("#remoteGrid").innerText')).includes('Testhandy'));

    // auf die Hardware-Erkennung warten, dann Zielformate vergleichen
    for (let i = 0; i < 60 && !(await pc.js('!!(window.VKApp.caps && window.VKApp.caps.hwTested)')); i++) await sleep(1000);
    const caps = await pc.js('window.VKApp.caps');
    const o = (await pc.api('GET', '/options')).json;
    const gpu = !!caps.hwTested.hevc_nvenc;
    console.log('       GPU:', (caps.gpus || []).map((g) => g.name).join(', '), 'HEVC NVENC:', gpu);
    R.ok('Auswahl entspricht der Hardware', o.video.find((v) => v.id === 'hevc').gpu === gpu && o.presets.some((p) => p.own && p.name === 'Mein TV'), o.video);
    const t = await pc.api('GET', `/thumb?root=0&path=${encodeURIComponent('Urlaub/Grüße vom See.mp4')}`);
    R.ok('Vorschaubild aus dem freigegebenen Ordner', t.status === 200 && t.raw[0] === 0xff, t.status);
    R.ok('kein Weg aus dem Ordner', (await pc.api('GET', `/browse?root=0&path=${encodeURIComponent('..\\AppData')}`)).status === 403 && (await pc.api('GET', '/browse?root=0&path=C%3A%5CWindows')).status === 403
      && (await pc.api('GET', `/browse?root=0&path=${encodeURIComponent('//127.0.0.1/c$')}`)).status === 403);
    await pc.api('POST', '/convert', { root: 0, paths: ['Urlaub'], profile: { container: 'mp4', vcodec: 'hevc', acodec: 'aac', resolution: '720p', speed: 'balanced', ...extra } });
    const done = await pc.until((x) => x.items.length === 2 && x.status === 'idle' && x, 180000);
    const it = done && done.items.find((i) => i.name.startsWith('Grüße'));
    R.ok('Ordner vom PC konvertiert', done && done.items.every((i) => i.state === 'done') && it.output === 'Grüße vom See_neu.mp4', done || await pc.state());
    if (it) {
      R.ok('Encoder: GPU', !gpu || /GPU/.test(it.encoder), it.encoder);
      const p = pr(path.join(media, 'Grüße vom See_neu.mp4'));
      const v = p.streams.find((x) => x.codec_type === 'video');
      R.ok('Ergebnis: H.265, 720p, 20 s', v.codec_name === 'hevc' && v.height === 720 && Math.abs(p.format.duration - 20) < 0.2, [v.codec_name, v.height, p.format.duration]);
      const f = await pc.api('GET', `/files/${it.result}`);
      R.ok('fertige Datei abrufbar', f.raw.equals(fs.readFileSync(path.join(media, 'Grüße vom See_neu.mp4'))) && f.headers['content-type'] === 'video/mp4', f.headers);
    }
    // Senden vom Handy, mit Unterbrechung
    const src = fs.readFileSync(path.join(media, 'Clip 2.mov'));
    const cut = Math.floor(src.length / 2);
    const prof = encodeURIComponent(JSON.stringify({ container: 'mkv', vcodec: 'h264', acodec: 'opus', ...extra }));
    const url = (off) => `/upload?id=pctest-0001&name=${encodeURIComponent('Vom Handy ü.mov')}&offset=${off}&size=${src.length}&profile=${prof}`;
    await new Promise((resolve) => {
      const q = require('https').request({ host: '127.0.0.1', port: pc.port, method: 'POST', rejectUnauthorized: false, path: `/api/v1${url(0)}`, headers: { Authorization: `Bearer ${pc.token}`, 'Content-Length': src.length } });
      q.on('error', resolve); q.on('close', resolve);
      q.write(src.subarray(0, cut), () => setTimeout(() => q.destroy(), 400));
    });
    await sleep(500);
    const have = (await pc.api('GET', `/upload?id=pctest-0001&name=a.mov&size=${src.length}`)).json.received;
    const up = await pc.api('POST', url(have), src.subarray(have));
    R.ok('Senden nach Unterbrechung fortgesetzt', have > 0 && have < src.length && up.status === 200, [have, up.status, up.json]);
    const sent = await pc.until((x) => { const j = x.items.find((i) => i.id === up.json.id); return j && ['done', 'error'].includes(j.state) && j; });
    R.ok('gesendetes Video liegt im Zielordner', sent && sent.state === 'done' && fs.existsSync(path.join(work, 'Ausgabe', 'Vom Handy ü_neu.mkv')), sent);
    // Pause und Fortsetzen eines laufenden Auftrags auf Windows
    await pc.api('POST', '/convert', { root: 0, paths: ['Urlaub/Grüße vom See.mp4'], profile: { container: 'webm', vcodec: 'vp9', acodec: 'opus', speed: 'quality', hwMode: 'cpu', ...extra } });
    const run = await pc.until((x) => x.items.find((i) => i.state === 'running' && i.progress > 1), 60000);
    if (run) {
      await pc.api('POST', `/items/${run.id}/pause`);
      await sleep(1500);
      const a = (await pc.state()).items.find((i) => i.id === run.id);
      await sleep(2500);
      const b = (await pc.state()).items.find((i) => i.id === run.id);
      await pc.api('POST', `/items/${run.id}/resume`);
      const c = await pc.until((x) => { const j = x.items.find((i) => i.id === run.id); return j.state === 'running' && j.progress > b.progress && j; }, 30000);
      R.ok('Pause hält an, Fortsetzen läuft weiter', a.state === 'paused' && a.progress === b.progress && c, [a.progress, b.progress]);
      await pc.api('POST', `/items/${run.id}/cancel`);
      R.ok('Abbrechen', await pc.until((x) => x.items.find((i) => i.id === run.id).state === 'canceled', 15000));
      const left = fs.readdirSync(media).filter((f) => f.includes('.vkpart'));
      R.ok('keine Teildateien übrig', !left.length, left);
    } else R.ok('laufender Auftrag für Pause', false, (await pc.state()).items);
    await pc.js('window.VKApp.navigate("queue")');
    await sleep(500);
    await pc.shot(path.join(work, 'warteschlange.png'));
    const before = fs.readdirSync(path.join(pc.data, 'remote'));
    R.ok('Dateien des Fernzugriffs', ['cert.pem', 'key.pem', 'devices.json', 'results.json', 'inbox'].every((f) => before.includes(f)), before);
    await pc.stop();

    // Autostart-Aufruf: kein Fenster, aber erreichbar; Kopplung und Ergebnisse bleiben
    await sleep(1500);
    await pc.start(['--tray']);
    if (win) {
      const h = execFileSync('powershell.exe', ['-NoProfile', '-Command', `(Get-Process -Id ${pc.p.pid}).MainWindowHandle`]).toString().trim();
      R.ok('--tray: ohne Fenster gestartet', h === '0', h);
    }
    const lib = await pc.api('GET', '/library');
    R.ok('nach dem Neustart gekoppelt, Ergebnisse vorhanden', lib.status === 200 && lib.json.files.length === 3, lib.json);
    const on = win && await pc.js('window.vk.remote.autostart(true)');
    const reg = () => { try { return execFileSync('reg.exe', ['query', 'HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run'], { encoding: 'latin1' }); } catch (_) { return ''; } };
    if (win) R.ok('Autostart eintragen', on === true && reg().split('\n').some((l) => l.includes(exe) && l.includes('--tray')), reg());
    if (win && !process.argv.includes('--keep-autostart')) R.ok('Autostart austragen', (await pc.js('window.vk.remote.autostart(false)')) === false && !reg().includes(exe));
    const logs = fs.readdirSync(path.join(pc.data, 'logs')).map((f) => fs.readFileSync(path.join(pc.data, 'logs', f), 'utf8')).join('\n');
    const errs = logs.split('\n').filter((l) => /\[ERROR\]/.test(l));
    R.ok('keine Fehler im Protokoll', !errs.length, errs.slice(0, 5));
  } catch (e) { R.ok('Ablauf vollständig', false, e.stack); }
  await pc.stop();
  process.exit(R.end() ? 1 : 0);
})();
