'use strict';
/*
 * Bedient die installierte App auf einem Gerät oder Emulator gegen das echte Programm auf dem PC.
 *   node device_test.js <adb> <gerät> <apk> <Videokonverter.exe> <Arbeitsordner> [paket]
 */
const { execFileSync } = require('child_process');
const crypto = require('crypto');
const fs = require('fs');
const path = require('path');
const { Pc, sleep } = require('./pc');
const android = require('./android');

const [ADB, SERIAL, APK, EXE, OUT, PKG = 'app.videokonverterremote'] = process.argv.slice(2);
const CLS = 'app.videokonverterremote';
const PORT = 48868;
const { R, t, adb, sh, shot, ok, nodes, find, wait, center, tap, until, scrollTo, front, resumed, push, share } = android({ ADB, SERIAL, PKG, CLS, OUT });

(async () => {
  const win = process.platform === 'win32';
  const ffmpeg = win ? path.join(path.dirname(EXE), 'resources', 'bin', 'ffmpeg.exe') : 'ffmpeg';
  const ffprobe = ffmpeg.replace(/ffmpeg(\.exe)?$/, 'ffprobe$1');
  const ff = (...a) => execFileSync(ffmpeg, ['-v', 'error', '-y', ...a]);
  const pr = (f) => JSON.parse(execFileSync(ffprobe, ['-v', 'error', '-print_format', 'json', '-show_streams', '-show_format', f]).toString());
  const vid = path.join(OUT, 'pc', 'Videos'), res = path.join(OUT, 'pc', 'Ausgabe');
  fs.mkdirSync(path.join(vid, 'Urlaub 2026'), { recursive: true });
  const make = (f, s, d, ...o) => ff('-f', 'lavfi', '-i', `testsrc2=s=${s}:r=30:d=${d}`, '-f', 'lavfi', '-i', `sine=f=440:r=48000:d=${d}`, ...o, f);
  const h264 = ['-c:v', 'libx264', '-preset', 'veryfast', '-pix_fmt', 'yuv420p', '-c:a', 'aac'];
  const clip = path.join(OUT, 'clip.mp4');
  make(clip, '1280x720', 12, ...h264);
  make(path.join(vid, 'Urlaub 2026', 'Strand.mp4'), '1920x1080', 20, ...h264);
  make(path.join(vid, 'Urlaub 2026', 'Hafen.mov'), '1280x720', 15, ...h264);
  make(path.join(vid, 'Geburtstag.mkv'), '1280x720', 10, ...h264);
  const big = path.join(OUT, 'gross.avi');
  ff('-f', 'lavfi', '-i', 'testsrc2=s=1280x720:r=30:d=8', '-c:v', 'rawvideo', '-pix_fmt', 'yuv420p', big); // rund 330 MB
  const bigSize = fs.statSync(big).size;

  const pc = new Pc({ exe: EXE, port: PORT, data: path.join(OUT, 'pc', 'AppData', path.basename(EXE, '.exe')) });
  pc.settings({ language: 'de', theme: 'dark', remoteEnabled: true, remotePort: PORT, remoteFolders: [vid], remoteOutputDir: res, parallelJobs: 1, notify: false });
  const items = () => pc.state().then((s) => s.items);
  const server = async (on) => { await pc.set({ remoteEnabled: on }); await sleep(on ? 1500 : 500); };
  try {
    await pc.start();
    await pc.pair('Prüfprogramm');
    for (let i = 0; i < 60 && !(await pc.js('!!(window.VKApp.caps && window.VKApp.caps.hwTested)')); i++) await sleep(1000);
    console.log(`Android ${sh('getprop ro.build.version.release').trim()} (API ${sh('getprop ro.build.version.sdk').trim()})`);
    adb('uninstall', PKG);
    ok('Installation', adb('install', '-r', APK).includes('Success'));
    adb('reverse', `tcp:${PORT}`, `tcp:${PORT}`);
    sh('logcat -c');
    for (let i = 0; i < 20; i++) { if (!sh(`am start -W -n ${PKG}/${CLS}.MainActivity`).includes('Error')) break; await sleep(3000); }
    await wait(t('pair_title'));
    shot('01-koppeln');
    sh(`pm grant ${PKG} android.permission.CAMERA`);
    await tap(t('scan'), { pause: 3000 });
    ok('Scanner öffnet', resumed().includes('CaptureActivity'), resumed());
    sh('input keyevent BACK'); await sleep(1000);
    const { text } = await pc.link('127.0.0.1');
    await tap(t('paste'));
    await tap(t('paste_label'), { exact: false });
    sh(`input text '${text}'`); await sleep(1000);
    await tap(t('connect'));
    await until('Kopplung per Code', () => find(t('empty_title')), 20000);
    sh(`pm grant ${PKG} android.permission.POST_NOTIFICATIONS`);
    await sleep(1500);
    shot('02-leer');

    /* ---------------- Teilen mit eigenem Zielformat */
    const id = await push(clip, 'Ferien.mp4');
    await share(id, 'video/mp4');
    shot('03-senden');
    await tap(t('own_format'));
    await wait(t('container'));
    shot('04-zielformat');
    await tap(t('container'));
    await tap('MKV');
    await tap('H.264 / AVC'); // Codec des Bildes
    await sleep(500);
    shot('05-codecs');
    await tap('H.265 / HEVC');
    await tap(t('q_medium'));
    await scrollTo(t('resolution'));
    await tap(t('resolution'));
    await tap('480p');
    shot('06-zielformat-gewaehlt');
    await tap(t('apply'));
    ok('Zielformat zusammengefasst', !!find('MKV · H.265 · 480p · Mittel · AAC-LC'), nodes().map((n) => n.text).filter(Boolean));
    await tap(t('send'), { pause: 1500 });
    await front();
    const j1 = await until('geteiltes Video ist auf dem PC', async () => (await items()).find((i) => i.name === 'Ferien.mp4'), 40000);
    ok('Zielformat kommt an', j1 && j1.profile.container === 'mkv' && j1.profile.vcodec === 'hevc' && j1.profile.resolution === '480p' && j1.profile.quality === 'medium', j1 && j1.target);
    await until('fertig konvertiert', async () => (await items()).find((i) => i.name === 'Ferien.mp4' && i.state === 'done'), 90000);
    const v1 = pr(path.join(res, 'Ferien_konvertiert.mkv')).streams.find((s) => s.codec_type === 'video');
    ok('Ergebnis: H.265, 480 Zeilen', v1.codec_name === 'hevc' && v1.height === 480, [v1.codec_name, v1.height]);
    await until('App zeigt „Fertig“', () => find(t('st_done'), false), 15000);
    await sleep(1500);
    shot('07-fertig');

    /* ---------------- Ordner auf dem PC */
    await tap(t('from_pc'));
    await wait('Geburtstag.mkv');
    await sleep(2500);
    shot('08-pc-ordner');
    await tap('Urlaub 2026');
    await wait('Strand.mp4');
    await sleep(2500);
    await tap(t('select_all'));
    shot('09-auswahl');
    await tap('2 ausgewählt', { exact: false });
    await wait(t('convert_on_pc'));
    await tap(t('as_on_pc'));
    await tap(t('convert'));
    await until('Aufträge aus dem PC-Ordner laufen', async () => (await items()).filter((i) => ['Strand.mp4', 'Hafen.mov'].includes(i.name)).length === 2, 20000);
    await sleep(1200);
    shot('10-laeuft');
    await until('Videos vom PC konvertiert', async () => (await items()).filter((i) => ['Strand.mp4', 'Hafen.mov'].includes(i.name) && i.state === 'done').length === 2, 120000);
    ok('Ergebnis liegt neben dem Original', fs.existsSync(path.join(vid, 'Urlaub 2026', 'Strand_konvertiert.mp4')));

    /* ---------------- warten, starten, abbrechen */
    await share(id, 'video/mp4');
    await tap(t('as_on_pc'));
    await tap(t('start_now'));
    await tap(t('send'), { pause: 1500 });
    await front();
    await until('Auftrag wartet auf „Starten“', () => find(t('start_n', 1)), 25000);
    shot('11-bereit');
    await tap(t('start_n', 1));
    await until('Starten vom Handy', async () => (await items()).filter((i) => i.name === 'Ferien.mp4' && i.state === 'done').length === 2, 90000);

    /* ---------------- Dateiauswahl: direkt lesen, Unterbrechung mitten im Senden */
    await push(big, 'Gross.avi');
    await tap(t('from_files'), { pause: 3000 });
    shot('12-dateiauswahl');
    if (!find('Gross.avi', false)) { // Seitenleiste → Downloads
      const m = nodes().find((n) => /Stammverzeichnisse|Show roots|roots/i.test(n['content-desc'] || ''));
      if (m) { const [x, y] = center(m); sh(`input tap ${x} ${y}`); await sleep(1500); await tap('Downloads', { last: true, pause: 2500 }); }
    }
    await tap('Gross.avi', { exact: false, pause: 2000 });
    await wait(t('send_title'));
    await sleep(1500);
    await tap(t('own_format'));
    if (find(t('container'))) {
      await tap(t('preset')); await tap('MKV · Remux', { exact: false }); shot('13-remux'); await tap(t('apply'));
    }
    await tap(t('start_now')); // war zuletzt aus und bleibt so gemerkt
    await tap(t('send'), { pause: 300 });
    const inbox = path.join(pc.data, 'remote', 'inbox');
    const part = () => { const f = fs.readdirSync(inbox).find((n) => n.endsWith('.part')); return f ? fs.statSync(path.join(inbox, f)).size : 0; };
    for (let i = 0; i < 400 && part() < 40e6; i++) await sleep(50);
    await server(false);
    const before = part();
    ok('Senden mitten in der Datei unterbrochen', before >= 40e6 && before < bigSize, [before, bigSize]);
    await until('Ausfall wird gemeldet', () => find(t('off_unreachable')), 30000);
    shot('14-unterbrochen');
    const kept = part();
    await server(true);
    await until('große Datei kommt an', async () => (await items()).some((i) => i.name === 'Gross.avi'), 180000);
    const job = (await items()).find((i) => i.name === 'Gross.avi');
    ok('Remux erkannt', job.target === 'MKV · Remux', job.target);
    const raw = (await pc.jobs()).find((x) => x.id === job.id).input.path;
    ok(`… fortgesetzt bei ${Math.round(kept / 1e6)} von ${Math.round(bigSize / 1e6)} MB, unversehrt`, kept === before && fs.existsSync(raw) && sha(raw) === sha(big), [before, kept]);

    /* ---------------- im Hintergrund fertig werden */
    await pc.until((s) => s.status === 'idle', 60000);
    await share(id, 'video/mp4');
    await tap(t('own_format'));
    await sleep(500);
    await tap(find(t('change_format')) ? t('change_format') : t('container'));
    await tap(t('preset')); await tap('MKV · AV1', { exact: false });
    await scrollTo(t('sp_quality')); await tap(t('sp_quality'));
    await tap(t('apply'));
    await tap(t('send'), { pause: 1200 });
    await front();
    await until('AV1-Auftrag läuft', async () => (await items()).some((i) => i.target.includes('AV1') && ['running', 'done'].includes(i.state)), 40000);
    ok('Vordergrunddienst hält die Verbindung', /isForeground=true/.test(sh(`dumpsys activity services ${PKG}/${CLS}.service.LinkService`)) || (await items()).every((i) => i.state === 'done'));
    await sleep(800);
    shot('15-auftraege');
    sh('input keyevent HOME');
    await until('Meldung „fertig“ im Hintergrund', () => sh('dumpsys notification --noredact | grep android.title').includes(t('done_title')), 240000);
    sh('cmd statusbar expand-notifications'); await sleep(1500);
    shot('16-benachrichtigung');
    sh('cmd statusbar collapse');
    await until('Dienst beendet sich danach', () => !/isForeground=true/.test(sh(`dumpsys activity services ${PKG}/${CLS}.service.LinkService`)), 40000);

    /* ---------------- Ergebnisse: abspielen, laden, teilen */
    await front();
    await tap(t('tab_library'));
    await wait('Strand_konvertiert.mp4');
    await sleep(2500);
    shot('17-ergebnisse');
    sh('logcat -c');
    await tap('Strand_konvertiert.mp4', { pause: 5000 });
    ok('Abspielen vom PC', !find(t('cannot_play')) && !find(t('e_unreachable')) && /state=PlaybackState|AudioTrack|MediaCodec|CCodec/.test(sh('logcat -d -s MediaCodec CCodec ExoPlayerImpl AudioTrack | tail -40')), nodes().map((n) => n.text).filter(Boolean));
    shot('18-abspielen');
    sh('settings put system accelerometer_rotation 0; settings put system user_rotation 1'); await sleep(3500);
    shot('19-vollbild');
    sh('settings put system user_rotation 0'); await sleep(2500);
    await tap(t('save_to_phone'));
    const local = path.join(vid, 'Urlaub 2026', 'Strand_konvertiert.mp4');
    await until('Aufs Handy geladen (Movies/Videokonverter)', () => sh("stat -c %s '/sdcard/Movies/Videokonverter/Strand_konvertiert.mp4'").trim() === String(fs.statSync(local).size), 60000);
    await until('Kennzeichnung „auf dem Handy“', () => find(t('open_with')), 10000);
    shot('20-geladen');
    await tap(t('share'), { pause: 2500 });
    ok('Teilen öffnet die App-Auswahl', /Chooser|Resolver/.test(resumed()), resumed());
    sh('input keyevent BACK'); await sleep(1200);
    sh('input keyevent BACK'); await sleep(1200);

    /* ---------------- ohne PC */
    adb('reverse', '--remove-all');
    await server(false);
    await until('Verbindung weg', () => find(t('off_unreachable')), 30000);
    await share(id, 'video/mp4');
    shot('21-senden-offline');
    await tap(t('as_on_pc'));
    await tap(t('send'), { pause: 1500 });
    await front();
    await tap(t('tab_queue'));
    ok('Sendung wartet auf den PC', !!(await wait(t('transfer_waiting'))));
    sh(`am force-stop ${PKG}`); sh(`am start -W -n ${PKG}/${CLS}.MainActivity`);
    ok('… und übersteht einen App-Neustart', !!(await wait(t('transfer_waiting'))));
    await tap(t('tab_library'));
    await tap('Strand_konvertiert.mp4', { pause: 4000 });
    ok('geladenes Video ohne PC abspielbar', !find(t('cannot_play')) && !find(t('e_unreachable')) && !!find(t('open_with')));
    sh('input keyevent BACK'); await sleep(1000);
    const n = (await pc.jobs()).length;
    await server(true);
    adb('reverse', `tcp:${PORT}`, `tcp:${PORT}`);
    await until('wartende Sendung wird nachgeholt', async () => (await pc.jobs()).length === n + 1, 60000);

    /* ---------------- Einstellungen, Design */
    await tap(t('tab_settings'));
    await wait(t('parallel'));
    shot('22-einstellungen');
    await tap(t('parallel')); await tap('3');
    await until('gleichzeitige Aufträge am PC geändert', async () => (await pc.js('window.VKApp.settings.parallelJobs')) === 3, 10000);
    await tap(t('target_format'));
    await wait(t('save_on_pc'));
    await tap(t('container')); await tap('WebM');
    shot('23-format-am-pc');
    await tap(t('save_on_pc'));
    await until('Zielformat am PC geändert', async () => (await pc.js('window.VKApp.settings.profile.container')) === 'webm', 10000);
    await pc.js('window.VKApp.navigate("convert")'); await sleep(500);
    await pc.shot(path.join(OUT, 'pc-konvertieren.png'));
    await pc.js('window.VKApp.navigate("queue")'); await sleep(500);
    await pc.shot(path.join(OUT, 'pc-warteschlange.png'));
    sh('cmd uimode night yes'); await sleep(2500);
    shot('24-dunkel-einstellungen');
    await tap(t('tab_queue')); await sleep(1500);
    shot('25-dunkel-auftraege');
    await tap(t('tab_library')); await sleep(1500);
    shot('26-dunkel-ergebnisse');
    sh('settings put system user_rotation 1'); await sleep(3000);
    shot('27-quer');
    ok('Drehen ohne Absturz', !!find(t('tab_queue')));
    sh('settings put system user_rotation 0; cmd uimode night no; settings put system font_scale 1.5'); await sleep(3500);
    await tap(t('tab_queue')); await sleep(1000);
    shot('28-grosse-schrift');
    sh('settings put system font_scale 1.0'); await sleep(2500);

    /* ---------------- Kopplung aufheben */
    await tap(t('tab_settings'));
    await scrollTo(t('unpair'));
    await tap(t('unpair')); await tap(t('unpair'), { last: true });
    await until('Kopplung aufgehoben', () => find(t('pair_title')), 15000);
    const dev = (await pc.js('window.vk.remote.status()')).devices;
    ok('PC kennt das Handy nicht mehr', dev.length === 1 && dev[0].name === 'Prüfprogramm', dev);
  } catch (e) { ok('Ablauf vollständig', false, e.stack); }
  const log = adb('logcat', '-d', '-v', 'brief');
  fs.writeFileSync(path.join(OUT, 'logcat.txt'), log);
  const crash = log.split('\n').filter((l) => l.includes('FATAL EXCEPTION') || l.includes(`ANR in ${PKG}`));
  ok('keine Abstürze', !crash.length, crash.slice(0, 3));
  await pc.stop();
  process.exit(R.end() ? 1 : 0);
})();

function sha(f) { const h = crypto.createHash('sha256'); const fd = fs.openSync(f, 'r'); const b = Buffer.alloc(4 << 20); for (let n; (n = fs.readSync(fd, b, 0, b.length)) > 0;) h.update(b.subarray(0, n)); fs.closeSync(fd); return h.digest('hex'); }
