'use strict';
/*
 * Lädt eine große Datei vom PC aufs Handy, schaltet den Fernzugriff mittendrin aus und wieder ein und prüft, dass nur der Rest folgt.
 *   node resume_test.js <adb> <gerät> <apk> <Videokonverter.exe> <Arbeitsordner> [paket]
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
const { R, t, adb, sh, shot, ok, find, wait, tap, until } = android({ ADB, SERIAL, PKG, CLS, OUT });

(async () => {
  const vid = path.join(OUT, 'pc', 'Videos');
  fs.mkdirSync(vid, { recursive: true });
  const ffmpeg = path.join(path.dirname(EXE), 'resources', 'bin', 'ffmpeg.exe');
  execFileSync(ffmpeg, ['-v', 'error', '-y', '-f', 'lavfi', '-i', 'testsrc2=s=1920x1080:r=30:d=16', '-c:v', 'rawvideo', '-pix_fmt', 'yuv420p', path.join(vid, 'Riese.avi')]); // rund 1,5 GB
  const pc = new Pc({ exe: EXE, port: PORT, data: path.join(OUT, 'pc', 'AppData', path.basename(EXE, '.exe')) });
  pc.settings({ language: 'de', remoteEnabled: true, remotePort: PORT, remoteFolders: [vid], notify: false });
  try {
    await pc.start();
    await pc.pair('Prüfprogramm');
    await pc.api('POST', '/convert', { root: 0, paths: ['Riese.avi'], profile: { container: 'mkv', vcodec: 'copy', acodec: 'copy' } });
    ok('großes Ergebnis auf dem PC', await pc.until((s) => s.items.length === 1 && s.items[0].state === 'done', 120000));
    const file = path.join(vid, 'Riese_konvertiert.mkv');
    const size = fs.statSync(file).size;
    adb('uninstall', PKG);
    ok('Installation', adb('install', '-r', APK).includes('Success'));
    adb('reverse', `tcp:${PORT}`, `tcp:${PORT}`);
    for (let i = 0; i < 20; i++) { if (!sh(`am start -W -n ${PKG}/${CLS}.MainActivity`).includes('Error')) break; await sleep(3000); }
    await tap(t('paste'));
    await tap(t('paste_label'), { exact: false });
    sh(`input text '${(await pc.link('127.0.0.1')).text}'`); await sleep(1000);
    await tap(t('connect'));
    sh(`pm grant ${PKG} android.permission.POST_NOTIFICATIONS`);
    await tap(t('tab_library'));
    await wait('Riese_konvertiert.mkv');
    await tap(t('save_to_phone'), { pause: 0 });
    const dir = '/data/media/0/Movies/Videokonverter/';
    const got = () => { const m = /\s(\d+)\s\d{4}-\d\d-\d\d.*pending.*Riese/.exec(sh(`su 0 ls -lan ${dir}`)); return m ? Number(m[1]) : 0; };
    for (let i = 0; i < 200 && got() < 60e6; i++) await sleep(20);
    await pc.set({ remoteEnabled: false });
    await sleep(1500);
    const half = got();
    ok(`Laden unterbrochen bei ${Math.round(half / 1e6)} von ${Math.round(size / 1e6)} MB`, half > 0 && half < size, sh(`su 0 ls -lan ${dir}`));
    await until('Ausfall wird gemeldet', () => find(t('off_unreachable')), 30000);
    await tap(t('tab_queue'));
    shot('laden-unterbrochen');
    const kept = got();
    sh(`am force-stop ${PKG}`); // zusätzlich: App beendet
    sh(`am start -W -n ${PKG}/${CLS}.MainActivity`);
    await sleep(2000);
    ok('angefangene Datei bleibt erhalten', kept === half && got() === half, [half, kept, got()]);
    let first = 0;
    await pc.set({ remoteEnabled: true });
    for (let i = 0; i < 300 && (first = got()) === half; i++) await sleep(20);
    ok('es geht an derselben Stelle weiter', first === 0 || first > half, [half, first]);
    await until('Laden fertig', () => sh(`stat -c %s '/sdcard/Movies/Videokonverter/Riese_konvertiert.mkv'`).trim() === String(size), 180000);
    const h = crypto.createHash('sha256'); const fd = fs.openSync(file, 'r'); const b = Buffer.alloc(4 << 20);
    for (let n; (n = fs.readSync(fd, b, 0, b.length)) > 0;) h.update(b.subarray(0, n));
    fs.closeSync(fd);
    ok('geladene Datei unversehrt', sh(`sha256sum '/sdcard/Movies/Videokonverter/Riese_konvertiert.mkv'`).startsWith(h.digest('hex')));
  } catch (e) { ok('Ablauf vollständig', false, e.stack); }
  const log = adb('logcat', '-d', '-v', 'brief');
  ok('keine Abstürze', !log.includes('FATAL EXCEPTION'), log.split('\n').filter((l) => l.includes('FATAL')).slice(0, 3));
  await pc.stop();
  process.exit(R.end() ? 1 : 0);
})();
