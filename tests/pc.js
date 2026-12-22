'use strict';
/*
 * Steuert das echte Videokonverter-Programm für Tests: startet es mit eigenem Datenordner, liest und ändert die Oberfläche über das
 * DevTools-Protokoll und spricht die Fernzugriff-Schnittstelle an. Läuft mit Node.js oder mit Videokonverter.exe selbst
 * (ELECTRON_RUN_AS_NODE=1).
 */
const { spawn } = require('child_process');
const crypto = require('crypto');
const fs = require('fs');
const https = require('https');
const path = require('path');

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

class Pc {
  /** opts: { exe, args, data, port, debug } */
  constructor(opts) { Object.assign(this, { port: 48868, debug: 9368, args: [] }, opts); this.id = 0; this.open = new Map(); }

  settings(patch) {
    const f = path.join(this.data, 'settings.json');
    let s = {};
    try { s = JSON.parse(fs.readFileSync(f, 'utf8')); } catch (_) { /* neu */ }
    fs.mkdirSync(this.data, { recursive: true });
    fs.writeFileSync(f, JSON.stringify(Object.assign(s, patch)));
  }
  async start(extra = []) {
    const env = Object.assign({}, process.env);
    delete env.ELECTRON_RUN_AS_NODE;
    this.p = spawn(this.exe, [...this.args, `--user-data-dir=${this.data}`, `--remote-debugging-port=${this.debug}`, ...extra], { env, stdio: 'ignore' });
    for (let i = 0; i < 60; i++) {
      await sleep(500);
      try {
        const page = (await (await fetch(`http://127.0.0.1:${this.debug}/json`)).json()).find((t) => t.type === 'page');
        if (!page) continue;
        this.ws = new WebSocket(page.webSocketDebuggerUrl);
        await new Promise((res, rej) => { this.ws.onopen = res; this.ws.onerror = rej; });
        this.ws.onmessage = (m) => { const d = JSON.parse(m.data); const w = this.open.get(d.id); if (w) { this.open.delete(d.id); w(d); } };
        for (let k = 0; k < 40; k++) { if (await this.js('!!(window.VKApp && window.VKApp.settings)')) return; await sleep(250); }
      } catch (_) { /* startet noch */ }
    }
    throw new Error('Videokonverter startet nicht');
  }
  cdp(method, params) { return new Promise((res) => { const id = ++this.id; this.open.set(id, res); this.ws.send(JSON.stringify({ id, method, params })); }); }
  /** Ausdruck im Programmfenster auswerten (darf ein Promise sein). */
  async js(expression) {
    const r = await this.cdp('Runtime.evaluate', { expression, awaitPromise: true, returnByValue: true });
    if (r.result && r.result.exceptionDetails) throw new Error(JSON.stringify(r.result.exceptionDetails).slice(0, 500));
    return r.result && r.result.result.value;
  }
  /** Ausdruck im Hauptprozess auswerten (nur mit --inspect=<port> gestartet). */
  async main(port, expression) {
    const [target] = await (await fetch(`http://127.0.0.1:${port}/json`)).json();
    const ws = new WebSocket(target.webSocketDebuggerUrl);
    await new Promise((res, rej) => { ws.onopen = res; ws.onerror = rej; });
    const r = await new Promise((res) => { ws.onmessage = (m) => { const d = JSON.parse(m.data); if (d.id === 1) res(d); }; ws.send(JSON.stringify({ id: 1, method: 'Runtime.evaluate', params: { expression, returnByValue: true } })); });
    ws.close();
    if (r.result.exceptionDetails) throw new Error(JSON.stringify(r.result.exceptionDetails).slice(0, 500));
    return r.result.result.value;
  }
  async shot(file) { const r = await this.cdp('Page.captureScreenshot', { format: 'png' }); fs.writeFileSync(file, Buffer.from(r.result.data, 'base64')); }
  set(patch) { return this.js(`window.vk.setSettings(${JSON.stringify(patch)}).then(() => true)`); }
  jobs() { return this.js('window.vk.queueList()'); }

  /** Kopplungslink; mit [host] statt der eigenen Adressen. */
  async link(host) {
    const p = await this.js('window.vk.remote.pair()');
    const d = JSON.parse(Buffer.from(p.link.split('d=')[1], 'base64url').toString());
    if (host) { d.l = [host]; d.t = []; }
    return { text: `videokonverter://pair?d=${Buffer.from(JSON.stringify(d)).toString('base64url')}`, data: d };
  }
  async pair(name = 'Test') {
    const { data } = await this.link();
    this.fingerprint = data.f;
    this.token = (await this.api('POST', '/pair', { code: data.c, device: name })).json.token;
  }
  api(method, p, body, headers = {}) {
    return new Promise((resolve, reject) => {
      const data = Buffer.isBuffer(body) ? body : Buffer.from(method === 'GET' ? '' : JSON.stringify(body || {}));
      const r = https.request({ host: '127.0.0.1', port: this.port, method, path: `/api/v1${p}`, rejectUnauthorized: false,
        headers: Object.assign(this.token ? { Authorization: `Bearer ${this.token}` } : {}, method === 'GET' ? {} : { 'Content-Length': data.length }, headers) }, (res) => {
        const fp = crypto.createHash('sha256').update(res.socket.getPeerCertificate().raw || '').digest('base64url');
        const parts = [];
        res.on('data', (c) => parts.push(c));
        res.on('end', () => { const raw = Buffer.concat(parts); let json = null; try { json = JSON.parse(raw.toString()); } catch (_) { /* Datei */ } resolve({ status: res.statusCode, json, raw, headers: res.headers, fp }); });
        res.on('error', reject);
      });
      r.on('error', reject);
      r.end(method === 'GET' ? undefined : data);
    });
  }
  state() { return this.api('GET', '/state').then((r) => r.json); }
  async until(fn, ms = 120000) {
    const end = Date.now() + ms;
    for (;;) { const s = await this.state(); const v = fn(s); if (v) return v === true ? s : v; if (Date.now() > end) return null; await sleep(300); }
  }
  async stop() {
    try { this.ws.close(); } catch (_) { /* schon zu */ }
    if (this.p && this.p.exitCode === null) { const gone = new Promise((r) => this.p.once('exit', r)); this.p.kill(); await Promise.race([gone, sleep(8000)]); }
  }
}

class Report {
  constructor() { this.list = []; }
  ok(name, cond, info) {
    this.list.push([name, !!cond]);
    console.log(`${cond ? 'ok     ' : 'FEHLER '}${name}${cond || info === undefined ? '' : `  ${JSON.stringify(info).slice(0, 700)}`}`);
    return !!cond;
  }
  end() {
    const bad = this.list.filter((x) => !x[1]).map((x) => x[0]);
    console.log(`${this.list.length - bad.length}/${this.list.length} bestanden${bad.length ? `: ${bad.join(' | ')}` : ''}`);
    return bad.length;
  }
}

module.exports = { Pc, Report, sleep };
