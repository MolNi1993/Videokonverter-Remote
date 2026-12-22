'use strict';
/* Bedient ein Android-Gerät über adb: Texte finden und antippen, Dateien ablegen und teilen, Bildschirmfotos. */
const { spawnSync } = require('child_process');
const fs = require('fs');
const path = require('path');
const { Report, sleep } = require('./pc');

module.exports = ({ ADB, SERIAL, PKG, CLS, OUT }) => {
  fs.mkdirSync(OUT, { recursive: true });
  const R = new Report();
  const un = (s) => s.replace(/\\'/g, "'").replace(/\\"/g, '"').replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&quot;/g, '"').replace(/&#10;/g, '\n').replace(/&amp;/g, '&');
  const load = (dir) => {
    const xml = fs.readFileSync(path.join(__dirname, '..', 'app', 'src', 'main', 'res', dir, 'strings.xml'), 'utf8');
    return Object.fromEntries([...xml.matchAll(/<string name="(\w+)"[^>]*>([^<]*)<\/string>/g)].map((m) => [m[1], un(m[2])]));
  };
  let TEXTS;
  /** Sprache, in der die App gerade läuft. */
  const speak = (lang) => { TEXTS = Object.assign(load('values'), lang === 'en' ? {} : load(`values-${lang}`)); };
  speak('de');
  const t = (k, ...a) => { if (!(k in TEXTS)) throw new Error(`Text ${k} fehlt`); return a.reduce((s, v, i) => s.replace(`%${i + 1}$s`, v).replace(`%${i + 1}$d`, v), TEXTS[k]); };

  const run = (args, timeout = 60000) => spawnSync(ADB, ['-s', SERIAL, ...args], { timeout, maxBuffer: 256 * 1024 * 1024 });
  const adb = (...a) => { const r = run(a, 180000); return `${r.stdout || ''}${r.stderr || ''}`; };
  const sh = (cmd) => adb('shell', cmd);
  const shot = (name) => fs.writeFileSync(path.join(OUT, `${name}.png`), run(['exec-out', 'screencap', '-p']).stdout);
  let shots = 0;
  const ok = (name, cond, info) => { if (!R.ok(name, cond, info)) shot(`fehler-${++shots}`); return cond; };

  function nodes() {
    for (let i = 0; i < 4; i++) {
      sh('rm -f /sdcard/ui.xml; uiautomator dump /sdcard/ui.xml');
      const d = run(['exec-out', 'cat', '/sdcard/ui.xml']).stdout.toString('utf8');
      if (d.includes('</hierarchy>')) return [...d.matchAll(/<node ([^>]*?)\/?>/g)].map((m) => Object.fromEntries([...m[1].matchAll(/([\w-]+)="([^"]*)"/g)].map((x) => [x[1], un(x[2])])));
    }
    return [];
  }
  const has = (n, text, exact) => [n.text, n['content-desc']].some((v) => v && (exact ? v === text : v.includes(text)));
  const find = (text, exact = true, last = false) => { const h = nodes().filter((n) => has(n, text, exact)); return last ? h[h.length - 1] : h[0]; };
  async function wait(text, ms = 25000, exact = false) {
    const end = Date.now() + ms;
    while (Date.now() < end) { const n = find(text, exact); if (n) return n; await sleep(400); }
    throw new Error(`„${text}“ erscheint nicht; sichtbar: ${JSON.stringify(nodes().map((n) => n.text).filter(Boolean)).slice(0, 900)}`);
  }
  const center = (n) => { const [a, b, c, d] = n.bounds.match(/\d+/g).map(Number); return [(a + c) >> 1, (b + d) >> 1]; };
  async function tap(text, o = {}) {
    await wait(text, o.ms || 25000, o.exact !== false);
    const [x, y] = center(find(text, o.exact !== false, o.last));
    sh(`input tap ${x} ${y}`);
    await sleep(o.pause || 900);
  }
  async function until(name, fn, ms = 30000) {
    const end = Date.now() + ms;
    let v;
    while (Date.now() < end) { v = await fn(); if (v) { ok(name, true); return v; } await sleep(500); }
    ok(name, false, v);
    return null;
  }
  async function scrollTo(text, n = 8) { for (let i = 0; i < n; i++) { if (find(text)) return true; sh('input swipe 540 1700 540 900 350'); await sleep(700); } return !!find(text); }
  const front = async () => { sh(`am start -n ${PKG}/${CLS}.MainActivity`); await sleep(1200); };
  const resumed = () => sh('dumpsys activity activities | grep -i ResumedActivity');
  async function push(file, name) {
    adb('push', file, `/sdcard/Download/${name}`);
    sh('content call --uri content://media --method scan_volume --arg external_primary');
    for (let i = 0; i < 30; i++) {
      const m = /_id=(\d+)/.exec(sh(`content query --uri content://media/external/file --projection _id:_display_name --where "_display_name='${name}'"`));
      if (m) return m[1];
      await sleep(500);
    }
    throw new Error(`${name} fehlt in der Mediathek`);
  }
  async function share(id, mime) {
    sh(`am start -n ${PKG}/${CLS}.ShareActivity -a android.intent.action.SEND -d content://media/external/file/${id} -t ${mime} --eu android.intent.extra.STREAM content://media/external/file/${id} --grant-read-uri-permission`);
    await wait(t('send_title'));
    await sleep(1200);
  }

  return { R, t, speak, adb, sh, shot, ok, nodes, find, wait, center, tap, until, scrollTo, front, resumed, push, share };
};
