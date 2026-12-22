'use strict';
/*
 * Öffentliche Ausgabe in allen 11 Sprachen: Sprachauswahl beim ersten Start, Kopplung, Senden, Ordner des PCs, Aufträge, Ergebnisse,
 * Einstellungen. Macht dabei die Bilder für die README, mit erfundenen Videos (tests/scenes) und erfundenen Netzwerkangaben.
 *   node languages_test.js <adb> <gerät> <apk> <Videokonverter.exe> <Arbeitsordner> [Sprachen, z. B. en,de]
 */
const { execFileSync } = require('child_process');
const fs = require('fs');
const path = require('path');
const { Pc, sleep } = require('./pc');
const android = require('./android');

const [ADB, SERIAL, APK, EXE, OUT, WANTED] = process.argv.slice(2);
const PKG = 'app.videokonverterremote';
const PORT = 48868, INSPECT = 9379;
const { R, t, speak, adb, sh, shot, ok, nodes, find, wait, center, tap, until, scrollTo, front, push, share } = android({ ADB, SERIAL, PKG, CLS: PKG, OUT });

const NATIVE = { en: 'English', de: 'Deutsch', zh: '中文（普通话）', hi: 'हिन्दी', es: 'Español', fr: 'Français', ar: 'العربية', bn: 'বাংলা', pt: 'Português', ru: 'Русский', ur: 'اردو' };
/** Ordner „Videos“, Unterordner, Ausgabeordner, Zusatz am Dateinamen, Videos: Strand, Bergwanderung, Hafen, Geburtstag, Konzert */
const NAMES = {
  en: ['Videos', 'Holiday 2026', 'Output', '_converted', 'Beach', 'Mountain hike', 'Harbour', 'Birthday party', 'Concert'],
  de: ['Videos', 'Urlaub 2026', 'Ausgabe', '_konvertiert', 'Strand', 'Bergwanderung', 'Hafen', 'Geburtstagsfeier', 'Konzert'],
  fr: ['Vidéos', 'Vacances 2026', 'Sortie', '_converti', 'Plage', 'Randonnée', 'Port', 'Anniversaire', 'Concert'],
  ru: ['Видео', 'Отпуск 2026', 'Результат', '_готово', 'Пляж', 'Поход в горы', 'Гавань', 'День рождения', 'Концерт'],
  zh: ['视频', '2026年假期', '输出', '_已转换', '海滩', '登山', '港口', '生日聚会', '音乐会'],
  hi: ['वीडियो', 'छुट्टियाँ 2026', 'आउटपुट', '_परिवर्तित', 'समुद्र तट', 'पहाड़ की सैर', 'बंदरगाह', 'जन्मदिन', 'संगीत कार्यक्रम'],
  ar: ['فيديو', 'عطلة 2026', 'الإخراج', '_محول', 'الشاطئ', 'نزهة في الجبل', 'الميناء', 'عيد ميلاد', 'حفل موسيقي'],
};
const SCENES = ['beach', 'mountains', 'harbour', 'birthday', 'concert'];
const EXT = ['.mp4', '.mp4', '.mov', '.mkv', '.mp4'];

(async () => {
  const win = process.platform === 'win32';
  const ffmpeg = win ? path.join(path.dirname(EXE), 'resources', 'bin', 'ffmpeg.exe') : 'ffmpeg';
  const demo = path.join(OUT, 'demo');
  fs.mkdirSync(demo, { recursive: true });
  SCENES.forEach((s, i) => execFileSync(ffmpeg, ['-v', 'error', '-y', '-loop', '1', '-framerate', '30', '-i', path.join(__dirname, 'scenes', `${s}.png`), '-f', 'lavfi', '-i', 'sine=f=330:r=48000',
    '-vf', "crop=1920:1080:x='190+185*sin(t/7)':y=0,noise=alls=5:allf=t,format=yuv420p", '-t', i ? '40' : '24', '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '20', '-c:a', 'aac', '-ac', '2', path.join(demo, s + EXT[i])]));

  const pc = new Pc({ exe: EXE, port: PORT, data: path.join(OUT, 'pc', 'AppData', path.basename(EXE, '.exe')) });
  pc.settings({ language: 'en', languageChosen: true, theme: 'dark', remoteEnabled: false, remotePort: PORT, parallelJobs: 1, notify: false });
  const items = () => pc.state().then((s) => s.items);
  const clean = () => pc.js('window.vk.queueList().then(async (l) => { for (const j of l) { await window.vk.queueAction("cancel", j.id).catch(() => {}); } for (const j of l) { await window.vk.queueAction("remove", j.id).catch(() => {}); } return true; })');
  try {
    await pc.start([`--inspect=${INSPECT}`]);
    await pc.main(INSPECT, `(() => { const os = process.getBuiltinModule('os'); os.hostname = () => 'STUDIO-PC';
      os.networkInterfaces = () => ({ Ethernet: [{ address: '192.168.1.20', netmask: '255.255.255.0', family: 'IPv4', internal: false }], Tailscale: [{ address: '100.101.102.103', netmask: '255.255.255.255', family: 'IPv4', internal: false }] });
      const net = process.getBuiltinModule('net').Socket.prototype, peer = net._getpeername; // der Emulator kommt über 127.0.0.1, soll aber als WLAN gelten
      net._getpeername = function () { const r = peer.call(this); return r && String(r.address).endsWith('127.0.0.1') ? { ...r, address: '192.168.1.55' } : r; };
      return true; })()`);
    await pc.set({ remoteEnabled: true });
    await sleep(2000);
    await pc.pair('Prüfprogramm');
    for (let i = 0; i < 60 && !(await pc.js('!!(window.VKApp.caps && window.VKApp.caps.hwTested)')); i++) await sleep(1000);
    adb('uninstall', PKG);
    ok('Installation', adb('install', '-r', APK).includes('Success'));
    sh('settings put global sysui_demo_allowed 1; settings put system accelerometer_rotation 0; cmd overlay enable com.android.internal.systemui.navbar.gestural');
    await sleep(3000);
    const demoBar = () => { for (const x of ['enter', 'clock -e hhmm 1000', 'network -e wifi show -e level 4 -e fully true', 'network -e mobile hide', 'battery -e level 100 -e plugged false', 'notifications -e visible false']) sh(`am broadcast -a com.android.systemui.demo -e command ${x}`); };
    demoBar();
    sh('logcat -c');

    for (const lang of (WANTED || 'en,de,fr,ru,zh,hi,ar,es,pt,bn,ur').split(',')) {
      console.log(`--- ${NATIVE[lang]}`);
      const full = NAMES[lang] || NAMES.en;
      const [root, sub, output, suffix, ...titles] = full;
      const file = (i) => titles[i] + EXT[i];
      const vids = path.join(OUT, 'pc', lang, root), res = path.join(OUT, 'pc', lang, output);
      fs.mkdirSync(path.join(vids, sub), { recursive: true });
      SCENES.forEach((s, i) => { if (i) fs.copyFileSync(path.join(demo, s + EXT[i]), i < 3 ? path.join(vids, sub, file(i)) : path.join(vids, file(i))); });
      const profile = Object.assign(await pc.js('window.VKApp.settings.profile'), { container: 'mp4', vcodec: 'hevc', acodec: 'aac', hwMode: 'auto', quality: 'high', speed: 'balanced', resolution: 'original', keepOriginalRes: true });
      await pc.set({ language: lang, fileSuffix: suffix, remoteFolders: [vids], remoteOutputDir: res, outputDir: '', profile });

      speak(lang);
      sh(`pm clear ${PKG}`);
      sh(`pm grant ${PKG} android.permission.CAMERA; pm grant ${PKG} android.permission.POST_NOTIFICATIONS`);
      for (let i = 0; i < 20; i++) { if (!sh(`am start -W -n ${PKG}/${PKG}.MainActivity`).includes('Error')) break; await sleep(3000); }
      await wait(NATIVE.en, 25000, true);
      if (lang === 'en') {
        shot('sprachauswahl');
        const seen = nodes().map((n) => n.text);
        ok('Sprachauswahl mit 11 Sprachen', Object.values(NATIVE).every((n) => seen.includes(n)), seen.filter(Boolean));
      }
      await tap(NATIVE[lang]);
      await wait(t('pair_title'));
      await sleep(700);
      shot(`${lang}-01-pair`);
      const { text } = await pc.link('10.0.2.2');
      await tap(t('paste'));
      await tap(t('paste_label'), { exact: false });
      sh(`input text '${text}'`); await sleep(900);
      await tap(t('connect'));
      if (!(await until('gekoppelt', () => find(t('empty_title')), 25000))) continue;
      ok('Weg ist WLAN', !!find(t('route_lan')));
      if (['ar', 'ur'].includes(lang)) { const x = (k) => center(find(t(k)))[0]; ok('von rechts nach links', x('tab_queue') > x('tab_settings')); }

      if (NAMES[lang]) {
        /* Teilen mit eigenem Zielformat */
        const id = await push(path.join(demo, 'beach.mp4'), file(0));
        await share(id, 'video/mp4');
        await tap(t('own_format'));
        await wait(t('container'));
        await tap(t('container')); await tap('MKV');
        await tap('H.265 / HEVC'); await tap('H.264 / AVC');
        await sleep(700);
        shot(`${lang}-03-format`);
        await tap(t('apply'));
        await sleep(700);
        shot(`${lang}-02-send`);
        await tap(t('send'), { pause: 1500 });
        await front();
        await pc.set({ profile: { ...profile, hwMode: 'cpu' } }); // langsamer, damit das Bild einen laufenden Auftrag zeigt
        await until('Video vom Handy ist konvertiert', async () => (await items()).find((i) => i.name === file(0) && i.state === 'done'), 120000);

        /* Ordner auf dem PC */
        await tap(t('from_pc'));
        await wait(file(3));
        await sleep(2500);
        await tap(file(3)); await tap(file(4));
        shot(`${lang}-05-pc-folders`);
        await tap(sub);
        await wait(file(1));
        await sleep(1500);
        await tap(t('select_all'));
        const button = nodes().find((n) => /4.*…/.test(n.text || ''));
        ok('Auswahl über Ordner hinweg (4)', !!button, nodes().map((n) => n.text).filter(Boolean));
        await tap(button.text);
        await wait(t('convert_on_pc'));
        await tap(t('as_on_pc'));
        await tap(t('convert'));
        await until('zweiter Auftrag läuft', async () => { const l = await items(); return l.filter((i) => i.state === 'done').length >= 2 && l.some((i) => i.state === 'running' && i.progress > 35); }, 200000);
        shot(`${lang}-04-jobs`);
        await until('alles konvertiert', async () => { const l = await items(); return l.length === 5 && l.every((i) => i.state === 'done'); }, 400000);

        await tap(t('tab_library'));
        await wait(titles[1] + suffix);
        await sleep(3000);
        shot(`${lang}-06-results`);
        await tap(`${titles[2]}${suffix}.mp4`, { pause: 6000 });
        ok('Abspielen vom PC', !find(t('cannot_play')) && !find(t('e_unreachable')));
        const pic = path.join(OUT, `${lang}-07-player.png`);
        let tries = 0;
        do { await sleep(2000); shot(`${lang}-07-player`); } while (fs.statSync(pic).size < 200000 && ++tries < 12); // schwarzes Bild: weniger als 100 KB
        ok(`Bild sichtbar${tries ? ` (nach ${tries} weiteren Versuchen)` : ''}`, fs.statSync(pic).size >= 200000);
        sh('input keyevent BACK'); await sleep(1200);
      } else {
        await tap(t('from_pc')); await wait(titles[4]); await sleep(1500);
        shot(`${lang}-05-pc-folders`);
        sh('input keyevent BACK'); await sleep(1200);
        await tap(t('tab_library')); await sleep(2000);
        shot(`${lang}-06-results`);
      }
      await tap(t('tab_settings'));
      await wait(t('parallel'));
      await sleep(700);
      shot(`${lang}-08-settings`);
      if (!NAMES[lang]) { await tap(t('target_format')); await wait(t('save_on_pc')); await sleep(600); shot(`${lang}-03-format`); sh('input keyevent BACK'); await sleep(900); }
      if (lang === 'en') { ok('Link zum Quellcode', await scrollTo(t('source_code'))); shot('einstellungen-unten'); }
      await clean();
      fs.rmSync(path.join(OUT, 'pc', lang), { recursive: true, force: true }); // Ergebnisse dieser Sprache verschwinden damit aus der Liste
      demoBar();
    }
    /* Sprache in der App wechseln */
    speak((WANTED || 'ur').split(',').pop());
    await tap(t('tab_settings'));
    if (await scrollTo(t('app_language'))) { await tap(t('app_language')); await tap(NATIVE.en, { last: true, pause: 2000 }); speak('en'); ok('Sprache gewechselt', !!(await wait(t('tab_settings')))); }
  } catch (e) { ok('Ablauf vollständig', false, e.stack); }
  const log = adb('logcat', '-d', '-v', 'brief');
  fs.writeFileSync(path.join(OUT, 'logcat.txt'), log);
  const crash = log.split('\n').filter((l) => l.includes('FATAL EXCEPTION') || l.includes(`ANR in ${PKG}`));
  ok('keine Abstürze', !crash.length, crash.slice(0, 3));
  await pc.stop();
  process.exit(R.end() ? 1 : 0);
})();
