// Status „Słucha” w Discordzie przez program Discord na tym samym komputerze. Bez hasła i bez konta.
const net = require('net'), path = require('path');
let g, id = '', ostatni = null, gotowy = false, ponow, zmiana = () => {};
const rury = () => process.env.FH_DISCORD ? [process.env.FH_DISCORD] : [...Array(10)].map((_, i) => process.platform === 'win32' ? `\\\\?\\pipe\\discord-ipc-${i}` : path.join(process.env.XDG_RUNTIME_DIR || '/tmp', 'discord-ipc-' + i));
function ramka(op, o) { const b = Buffer.from(JSON.stringify(o)), h = Buffer.alloc(8); h.writeUInt32LE(op, 0); h.writeUInt32LE(b.length, 4); return Buffer.concat([h, b]); }
function polacz(i = 0) {
  clearTimeout(ponow); if (!id) return; const r = rury(); if (i >= r.length) { zmiana('Uruchom program Discord'); ponow = setTimeout(polacz, 20000); return; }
  const s = net.connect(r[i]); let buf = Buffer.alloc(0), zyl = false;
  s.on('connect', () => { zyl = true; g = s; s.write(ramka(0, { v: 1, client_id: id })); });
  s.on('data', d => { buf = Buffer.concat([buf, d]); while (buf.length >= 8 && buf.length >= 8 + buf.readUInt32LE(4)) { const n = buf.readUInt32LE(4), op = buf.readUInt32LE(0); let o = {}; try { o = JSON.parse(buf.subarray(8, 8 + n)); } catch {} buf = buf.subarray(8 + n); if (op === 3) s.write(ramka(4, o)); if (op === 2) { zmiana(o.message || 'Discord odrzucił numer aplikacji'); id = ''; s.end(); } if (o.evt === 'READY') { gotowy = true; zmiana('Połączono'); wyslij(); } } });
  s.on('error', () => {}); s.on('close', () => { if (g === s) { g = null; gotowy = false; } if (!zyl) polacz(i + 1); else if (id) ponow = setTimeout(polacz, 8000); });
}
function wyslij() { if (gotowy) g.write(ramka(1, { cmd: 'SET_ACTIVITY', nonce: String(Date.now()), args: { pid: process.pid, activity: ostatni } })); }
const c = (t, n = 128) => { t = String(t || '').slice(0, n); return t.length < 2 ? t + '  ' : t; };
module.exports = {
  ustaw(nowe, f) { if (f) zmiana = f; if (nowe === id) return; id = nowe; gotowy = false; g?.destroy(); g = null; id ? polacz() : zmiana(''); },
  graj(u) { // { tytul, autor, img, id, t, d } albo null
    ostatni = u && { type: 2, status_display_type: 2, details: c(u.tytul), state: c(u.autor || 'FH Music'), timestamps: { start: Date.now() - u.t * 1000, ...(u.d && { end: Date.now() + (u.d - u.t) * 1000 }) }, assets: { ...(/^https:/.test(u.img) && { large_image: u.img.slice(0, 256) }), large_text: 'FH Music' }, buttons: [...(u.id ? [{ label: 'Posłuchaj', url: 'https://music.youtube.com/watch?v=' + u.id }] : []), { label: 'Pobierz FH Music', url: 'https://github.com/Alixsmx/FHmusic' }] }; wyslij();
  },
};
