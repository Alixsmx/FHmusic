const { app, BrowserWindow, Tray, Menu, ipcMain, shell, dialog, globalShortcut, nativeImage, session, Notification, powerSaveBlocker } = require('electron');
const { autoUpdater } = require('electron-updater');
const http = require('http'), fs = require('fs'), path = require('path'), crypto = require('crypto');
const ytm = require('./ytm');

const IKONA = path.join(__dirname, 'ui', 'ikona.png'), PLIK = () => path.join(app.getPath('userData'), 'biblioteka.json');
const TYPY = { '.html': 'text/html;charset=utf-8', '.js': 'text/javascript', '.css': 'text/css', '.ttf': 'font/ttf', '.png': 'image/png' };
const DZWIEK = { mp3: 'audio/mpeg', m4a: 'audio/mp4', aac: 'audio/aac', flac: 'audio/flac', ogg: 'audio/ogg', opus: 'audio/ogg', wav: 'audio/wav', webm: 'audio/webm' };
let okno, zasobnik, zapas, adres, dane = {}, wychodze = false, blokada = null, stan = { gra: false, tytul: '' };

app.setName('FH Music');
app.setAppUserModelId('app.fhmusic.komputer');
app.commandLine.appendSwitch('autoplay-policy', 'no-user-gesture-required');
app.commandLine.appendSwitch('disable-renderer-backgrounding');
app.commandLine.appendSwitch('disable-background-timer-throttling');
app.commandLine.appendSwitch('disable-features', 'HardwareMediaKeyHandling,CalculateNativeWinOcclusion'); // klawisze łapiemy sami

if (!app.requestSingleInstanceLock()) app.quit();
else {
  app.on('second-instance', pokaz);
  app.whenReady().then(start);
}
app.on('before-quit', () => { wychodze = true; });
app.on('window-all-closed', () => app.quit());
app.on('activate', pokaz);

function pokaz() { if (!okno) return; if (okno.isMinimized()) okno.restore(); okno.show(); okno.focus(); }
const doOkna = (co, ...a) => { if (okno && !okno.isDestroyed()) okno.webContents.send(co, ...a); };

// ── Dane: jeden plik, zapisywany najpierw obok, żeby przerwany zapis niczego nie zepsuł ──
function wczytaj() {
  for (const p of [PLIK(), PLIK() + '.kopia']) try { dane = JSON.parse(fs.readFileSync(p, 'utf8')); return; } catch {}
}
function zapisz(nowe) {
  dane = nowe; const p = PLIK();
  try { fs.writeFileSync(p + '.nowy', JSON.stringify(nowe)); if (fs.existsSync(p)) fs.copyFileSync(p, p + '.kopia'); fs.renameSync(p + '.nowy', p); } catch (e) { console.error('zapis', e); }
}

// ── Interfejs idzie z tego komputera: odtwarzacz YouTube działa tylko na stronie z adresem http ──
function serwer() {
  const klucz = crypto.randomBytes(12).toString('hex');
  return new Promise(ok => {
    const s = http.createServer((q, r) => {
      const u = new URL(q.url, 'http://127.0.0.1');
      if (q.headers.host !== `localhost:${s.address().port}`) { r.writeHead(403); return r.end(); }
      if (u.pathname.startsWith(`/plik-${klucz}/`)) return dzwiek(q, r, decodeURIComponent(u.pathname.split('/')[2]));
      const p = path.join(__dirname, 'ui', path.basename(u.pathname) || 'index.html');
      fs.readFile(p, (e, b) => { r.writeHead(e ? 404 : 200, { 'Content-Type': TYPY[path.extname(p)] ?? 'text/plain', 'Cache-Control': 'no-store', 'Referrer-Policy': 'strict-origin-when-cross-origin' }); r.end(b); });
    });
    s.listen(0, '127.0.0.1', () => ok({ strona: `http://localhost:${s.address().port}/`, pliki: `/plik-${klucz}/` }));
  });
}
function dzwiek(q, r, id) { // tylko pliki, które użytkownik sam dodał
  const p = (dane.pliki ?? []).find(x => x.id === id)?.sciezka;
  let n; try { n = fs.statSync(p).size; } catch { r.writeHead(404); return r.end(); }
  const z = /bytes=(\d*)-(\d*)/.exec(q.headers.range ?? ''), od = z?.[1] ? +z[1] : 0, do_ = z?.[2] ? Math.min(+z[2], n - 1) : n - 1;
  if (od >= n) { r.writeHead(416, { 'Content-Range': `bytes */${n}` }); return r.end(); }
  r.writeHead(z ? 206 : 200, { 'Content-Type': DZWIEK[path.extname(p).slice(1).toLowerCase()] ?? 'application/octet-stream', 'Accept-Ranges': 'bytes', 'Content-Length': do_ - od + 1, ...(z && { 'Content-Range': `bytes ${od}-${do_}/${n}` }) });
  fs.createReadStream(p, { start: od, end: do_ }).on('error', () => r.destroy()).pipe(r);
}

async function start() {
  // Strony widzą zwykłą przeglądarkę, na której ta aplikacja faktycznie stoi.
  app.userAgentFallback = app.userAgentFallback.replace(/ (fhmusic|FH ?Music|Electron)\/\S+/gi, '');
  ytm.ustawNaglowki(naglowkiKonta);
  wczytaj(); adres = await serwer();
  Menu.setApplicationMenu(null);
  const w = dane.okno ?? {};
  okno = new BrowserWindow({
    width: w.width ?? 1280, height: w.height ?? 820, minWidth: 820, minHeight: 560, show: false, backgroundColor: '#000000', title: 'FH Music', icon: IKONA,
    titleBarStyle: 'hidden', titleBarOverlay: { color: '#000000', symbolColor: '#ffffff', height: 55 },
    webPreferences: { preload: path.join(__dirname, 'preload.js'), contextIsolation: true, sandbox: true, backgroundThrottling: false },
  });
  if (w.max) okno.maximize();
  const cicho = process.argv.includes('--ukryte');
  okno.once('ready-to-show', () => { if (!cicho) okno.show(); });
  okno.on('close', e => {
    zapisz({ ...dane, okno: { ...okno.getNormalBounds(), max: okno.isMaximized() } });
    if (wychodze || dane.ust?.zasobnik === false) return;
    e.preventDefault(); okno.hide();
    if (!dane.bylZasobnik) { dane.bylZasobnik = true; new Notification({ title: 'FH Music gra dalej', body: 'Aplikacja jest przy zegarze. Kliknij ikonę, żeby wrócić.', icon: IKONA }).show(); }
  });
  const naZewnatrz = url => { if (/^https:\/\//.test(url)) shell.openExternal(url); };
  okno.webContents.setWindowOpenHandler(({ url }) => { naZewnatrz(url); return { action: 'deny' }; });
  okno.webContents.on('will-navigate', (e, url) => { if (!url.startsWith(adres.strona)) { e.preventDefault(); naZewnatrz(url); } });
  // Serwery okładek odrzucają prośby ze strony na localhost.
  session.defaultSession.webRequest.onBeforeSendHeaders({ urls: ['https://*.googleusercontent.com/*', 'https://*.ggpht.com/*'] }, (q, ok) => { delete q.requestHeaders.Referer; ok({ requestHeaders: q.requestHeaders }); });
  session.defaultSession.setPermissionRequestHandler((_, co, ok) => ok(co === 'fullscreen'));
  // Bez tego YouTube w Unii zamiast utworu pokazuje pytanie o ciasteczka. CAI = tylko niezbędne.
  await session.defaultSession.cookies.set({ url: 'https://www.youtube.com', domain: '.youtube.com', name: 'SOCS', value: 'CAI', secure: true, expirationDate: Date.now() / 1000 + 3e7 }).catch(() => {});
  okno.loadURL(adres.strona);

  zasobnik = new Tray(nativeImage.createFromPath(IKONA).resize({ width: 32, height: 32 }));
  zasobnik.on('click', pokaz); menu();
  for (const [k, co] of [['MediaPlayPause', 'graj'], ['MediaNextTrack', 'dalej'], ['MediaPreviousTrack', 'wstecz'], ['MediaStop', 'stop']]) globalShortcut.register(k, () => doOkna('steruj', co));
  if (app.isPackaged) aktualizacje();
}
function menu() {
  zasobnik.setToolTip((stan.tytul ? stan.tytul + '\n' : '') + 'FH Music');
  zasobnik.setContextMenu(Menu.buildFromTemplate([
    { label: stan.tytul || 'Nic nie gra', enabled: false }, { type: 'separator' },
    { label: stan.gra ? 'Pauza' : 'Odtwórz', click: () => doOkna('steruj', 'graj') }, { label: 'Następny', click: () => doOkna('steruj', 'dalej') }, { label: 'Poprzedni', click: () => doOkna('steruj', 'wstecz') },
    { type: 'separator' }, { label: 'Pokaż FH Music', click: pokaz }, { label: 'Zamknij', click: () => app.quit() },
  ]));
  if (process.platform === 'win32') okno.setThumbarButtons([['wstecz', 'Poprzedni'], [stan.gra ? 'pauza' : 'graj', stan.gra ? 'Pauza' : 'Odtwórz'], ['dalej', 'Następny']].map(([i, tooltip]) => ({ tooltip, icon: nativeImage.createFromPath(path.join(__dirname, 'ui', `p-${i}.png`)), click: () => doOkna('steruj', i === 'pauza' ? 'graj' : i) })));
}
function aktualizacje() {
  autoUpdater.on('update-downloaded', i => doOkna('aktualizacja', i.version));
  autoUpdater.on('error', e => console.error('aktualizacja', e.message));
  const sprawdz = () => autoUpdater.checkForUpdates().catch(() => {});
  sprawdz(); setInterval(sprawdz, 4 * 3600e3);
}

// ── Konto Google: logowanie na stronie Google, hasła aplikacja nie widzi ──
const ciastka = () => session.defaultSession.cookies.get({ url: 'https://music.youtube.com' });
const klucz = c => (c.find(x => x.name === 'SAPISID') ?? c.find(x => x.name === '__Secure-3PAPISID'))?.value;
async function naglowkiKonta() {
  const c = await ciastka(), k = klucz(c); if (!k) return {};
  const t = Math.floor(Date.now() / 1000), h = crypto.createHash('sha1').update(`${t} ${k} https://music.youtube.com`).digest('hex');
  return { Cookie: c.map(x => `${x.name}=${x.value}`).join('; '), Authorization: `SAPISIDHASH ${t}_${h}`, 'X-Goog-AuthUser': '0' };
}
let logowanie = null;
ipcMain.handle('zaloguj', () => new Promise(ok => {
  if (logowanie) { logowanie.focus(); return ok(false); }
  const w = logowanie = new BrowserWindow({ parent: okno, modal: false, width: 480, height: 700, title: 'Logowanie do FH Music', icon: IKONA, backgroundColor: '#ffffff', autoHideMenuBar: true, minimizable: false, webPreferences: { sandbox: true, contextIsolation: true } });
  let gotowe = false;
  const sprawdz = async () => { // koniec, gdy Google odda ciasteczka YouTube
    if (gotowe || w.isDestroyed() || !/^https:\/\/(music|www)\.youtube\.com\//.test(w.webContents.getURL()) || !klucz(await ciastka())) return;
    gotowe = true; await session.defaultSession.cookies.flushStore(); if (!w.isDestroyed()) w.close(); pokaz();
  };
  w.on('page-title-updated', e => e.preventDefault());
  w.webContents.on('did-navigate', sprawdz); w.webContents.on('did-finish-load', sprawdz);
  w.webContents.setWindowOpenHandler(({ url }) => { if (/^https:/.test(url)) shell.openExternal(url); return { action: 'deny' }; });
  w.on('closed', () => { logowanie = null; ok(gotowe); });
  w.loadURL('https://accounts.google.com/ServiceLogin?service=youtube&hl=pl&continue=' + encodeURIComponent('https://www.youtube.com/signin?action_handle_signin=true&app=desktop&next=https%3A%2F%2Fmusic.youtube.com%2F')).catch(() => {});
}));
ipcMain.handle('wyloguj', async () => {
  zapas?.destroy(); zapas = null;
  for (const c of await session.defaultSession.cookies.get({})) if (/(youtube|google)\./.test(c.domain) && c.name !== 'SOCS') await session.defaultSession.cookies.remove('https://' + c.domain.replace(/^\./, '') + c.path, c.name);
});
ipcMain.handle('zalogowany', async () => !!klucz(await ciastka()));

// ── Drugi silnik: utwory, których wydawca nie pozwala osadzać, gra ukryta strona YouTube Music ──
const naZapasie = kod => zapas && !zapas.isDestroyed() ? zapas.webContents.executeJavaScript(kod).catch(() => null) : null;
function oknoZapasu() {
  if (!zapas || zapas.isDestroyed()) {
    zapas = new BrowserWindow({ show: false, width: 900, height: 600, skipTaskbar: true, webPreferences: { backgroundThrottling: false, sandbox: true, contextIsolation: true } });
    zapas.webContents.setWindowOpenHandler(() => ({ action: 'deny' }));
  }
  return zapas;
}
ipcMain.handle('zapas', async (_, co, x) => {
  if (co === 'graj') {
    return oknoZapasu().loadURL('https://music.youtube.com/watch?v=' + encodeURIComponent(x)).then(() => true, e => e.code === 'ERR_ABORTED');
  }
  if (co === 'robot') return !!await naZapasie(`/not a bot|nie jesteś (ro)?botem|unusual traffic|nietypowy ruch/i.test(document.body.innerText)`);
  if (co === 'stan') return naZapasie(`(()=>{const v=document.querySelector('video');return v&&v.duration?{t:v.currentTime,d:v.duration,gra:!v.paused,koniec:v.ended,id:new URL(location).searchParams.get('v')}:null})()`);
  const n = Number(x) || 0;
  const kod = { wznow: 'v.play()', pauza: 'v.pause()', przewin: `v.currentTime=${n}`, glos: `v.volume=${n / 100}` }[co];
  if (kod) return naZapasie(`(()=>{const v=document.querySelector('video');if(v){${kod}}})()`);
});

for (const co of ['szukaj', 'podpowiedzi', 'glowna', 'otworz', 'radio', 'slowa', 'konto', 'zapisane', 'polub']) ipcMain.handle(co, async (_, ...a) => { try { return { ok: await ytm[co](...a) }; } catch (e) { console.error(co, e.message); return { blad: e.message }; } });
ipcMain.handle('dane', () => ({ ...dane, _pliki: adres.pliki, _wersja: app.getVersion(), _autostart: app.getLoginItemSettings().openAtLogin }));
ipcMain.handle('zapisz', (_, d) => zapisz({ ...dane, ...d }));
ipcMain.handle('autostart', (_, tak) => app.setLoginItemSettings({ openAtLogin: tak, args: ['--ukryte'] }));
ipcMain.handle('zainstaluj', () => { wychodze = true; autoUpdater.quitAndInstall(true, true); });
ipcMain.handle('stan', (_, s) => {
  stan = s; menu();
  if (s.gra && blokada === null) blokada = powerSaveBlocker.start('prevent-app-suspension');
  if (!s.gra && blokada !== null) { powerSaveBlocker.stop(blokada); blokada = null; }
});
ipcMain.handle('pliki', async () => {
  const w = await dialog.showOpenDialog(okno, { title: 'Dodaj muzykę', properties: ['openFile', 'multiSelections'], filters: [{ name: 'Muzyka', extensions: Object.keys(DZWIEK) }] });
  return w.filePaths.map(sciezka => {
    const [a, ...r] = path.parse(sciezka).name.split(' - ');
    return { typ: 'plik', id: crypto.createHash('sha1').update(sciezka).digest('hex'), sciezka, tytul: r.length ? r.join(' - ') : a, autor: r.length ? a : 'Plik z komputera', img: '', czas: 0 };
  });
});
