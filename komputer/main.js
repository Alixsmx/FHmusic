const { app, BrowserWindow, Tray, Menu, ipcMain, shell, dialog, globalShortcut, nativeImage, session, Notification, powerSaveBlocker, safeStorage, powerMonitor, clipboard } = require('electron');
const { autoUpdater } = require('electron-updater');
const http = require('http'), fs = require('fs'), path = require('path'), crypto = require('crypto');
const ytm = require('./ytm'), konto = require('./konto'), discord = require('./discord');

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
  konto.start(schowek); wczytaj(); adres = await serwer();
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
  aktualizacje(); okno.on('minimize', () => { if (dane.ust?.miniSam) mini(true); }); okno.on('restore', () => { if (dane.ust?.miniSam) mini(false); });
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
// Co minutę jedno lekkie pytanie o numer najnowszego wydania (bez limitu API GitHuba); resztę robi autoUpdater.
let akt = { stan: 'nic' }, pytaneO = 0;
const nowsza = (a, b) => { const x = a.split('.').map(Number), y = b.split('.').map(Number); for (let i = 0; i < 3; i++) if ((x[i] || 0) !== (y[i] || 0)) return (x[i] || 0) > (y[i] || 0); return false; };
const powiedzAkt = a => { akt = a; doOkna('aktualizacja', a); };
async function sprawdzAkt(recznie) {
  if (['pobieram', 'gotowe'].includes(akt.stan)) return akt; if (!recznie && Date.now() - pytaneO < 20000) return akt; pytaneO = Date.now();
  if (recznie) powiedzAkt({ stan: 'sprawdzam' });
  try {
    const r = await fetch(process.env.FH_WYDANIA || 'https://github.com/Alixsmx/FHmusic/releases/latest', { method: 'HEAD', redirect: 'manual', signal: AbortSignal.timeout(12000) }), w = /\/tag\/v?(\d+(?:\.\d+)*)$/.exec(r.headers.get('location') ?? '')?.[1];
    if (!w) throw new Error('brak odpowiedzi');
    if (!nowsza(w, app.getVersion())) powiedzAkt({ stan: 'najnowsza', kiedy: Date.now() });
    else if (!app.isPackaged) powiedzAkt({ stan: 'jest', wersja: w });
    else await autoUpdater.checkForUpdates(); // gdy instalator jeszcze się wgrywa, spróbujemy za minutę
  } catch (e) { if (recznie || akt.stan === 'sprawdzam') powiedzAkt({ stan: 'blad' }); }
  return akt;
}
function aktualizacje() {
  autoUpdater.logger = null;
  autoUpdater.on('update-available', i => powiedzAkt({ stan: 'pobieram', wersja: i.version, ile: 0 }));
  autoUpdater.on('download-progress', p => powiedzAkt({ stan: 'pobieram', wersja: akt.wersja, ile: Math.round(p.percent) }));
  autoUpdater.on('update-downloaded', i => { powiedzAkt({ stan: 'gotowe', wersja: i.version }); if (!okno.isFocused()) { const n = new Notification({ title: `FH Music ${i.version} jest gotowe`, body: 'Kliknij, żeby uruchomić ponownie z nową wersją.', icon: IKONA }); n.on('click', pokaz); n.show(); } });
  autoUpdater.on('error', () => { if (akt.stan !== 'gotowe') powiedzAkt({ stan: 'nic' }); });
  sprawdzAkt(); setInterval(sprawdzAkt, 60000); okno.on('focus', () => sprawdzAkt()); powerMonitor.on('resume', () => sprawdzAkt());
}
ipcMain.handle('sprawdz', () => sprawdzAkt(true)); ipcMain.handle('akt', () => akt);

// ── Konto: klucz leży na dysku zaszyfrowany kontem Windows ──
const KLUCZ = () => path.join(app.getPath('userData'), 'konto.bin');
const schowek = {
  czytaj: () => safeStorage.decryptString(fs.readFileSync(KLUCZ())),
  zapisz: t => { try { t === null ? fs.rmSync(KLUCZ(), { force: true }) : safeStorage.isEncryptionAvailable() && fs.writeFileSync(KLUCZ(), safeStorage.encryptString(t)); } catch (e) { console.error('konto', e.message); } },
};
ipcMain.handle('zaloguj', async () => { try { return { ok: await konto.zaloguj(nazwa => { doOkna('zalogowano', nazwa); if (nazwa) pokaz(); }) }; } catch (e) { return { blad: e.message }; } });
ipcMain.handle('przerwij', konto.przerwij); ipcMain.handle('wyloguj', konto.wyloguj); ipcMain.handle('konto', () => konto.konto());
for (const [co, f] of [['zapisane', konto.zapisane], ['polub', konto.polub], ['moja', konto.otworz], ['licznik', konto.licznik], ['teraz', konto.teraz], ['nowaLista', konto.nowaLista], ['zmienListe', konto.zmienListe], ['skasujListe', konto.skasujListe], ['zapiszListe', konto.zapiszListe]]) ipcMain.handle(co, async (_, ...a) => { try { return { ok: await f(...a) }; } catch (e) { console.error(co, e.message); return { blad: e.message }; } });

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

for (const co of ['szukaj', 'podpowiedzi', 'glowna', 'otworz', 'radio', 'slowa']) ipcMain.handle(co, async (_, ...a) => { try { return { ok: await ytm[co](...a) }; } catch (e) { console.error(co, e.message); return { blad: e.message }; } });
ipcMain.handle('dane', () => ({ ...dane, _pliki: adres.pliki, _wersja: app.getVersion(), _autostart: app.getLoginItemSettings().openAtLogin }));
ipcMain.handle('zapisz', (_, d) => zapisz({ ...dane, ...d }));
ipcMain.handle('autostart', (_, tak) => app.setLoginItemSettings({ openAtLogin: tak, args: ['--ukryte'] }));
ipcMain.handle('zainstaluj', () => { wychodze = true; autoUpdater.quitAndInstall(true, true); });
ipcMain.handle('stan', (_, s) => {
  stan = s; menu();
  if (s.gra && blokada === null) blokada = powerSaveBlocker.start('prevent-app-suspension');
  if (!s.gra && blokada !== null) { powerSaveBlocker.stop(blokada); blokada = null; }
});
// ── Efekty dźwięku: ten sam kod wchodzi do ramki YouTube i na zapasową stronę ──
const DZWIEK_JS = fs.readFileSync(path.join(__dirname, 'ui', 'dzwiek.js'), 'utf8');
ipcMain.handle('dzwiek', async (_, c) => {
  const kod = `${DZWIEK_JS};__fh.ustaw(${JSON.stringify(c)});__fh.stan()`, gdzie = process.env.FH_YTM || 'https://www.youtube.com/embed/';
  const f = [...okno.webContents.mainFrame.framesInSubtree.filter(f => f.url.startsWith(gdzie)), ...(zapas && !zapas.isDestroyed() ? [zapas.webContents.mainFrame] : [])];
  return Promise.all(f.map(x => x.executeJavaScript(kod).catch(() => null)));
});

// ── Mini odtwarzacz zawsze na wierzchu ──
let miniOkno = null;
function mini(tak) {
  if (!tak) { miniOkno?.close(); return; } if (miniOkno) return miniOkno.focus(); const p = dane.mini ?? {};
  miniOkno = new BrowserWindow({ ...p, width: 390, height: 84, frame: false, resizable: false, maximizable: false, fullscreenable: false, alwaysOnTop: true, skipTaskbar: true, show: false, backgroundColor: '#0a0a0b', roundedCorners: true, icon: IKONA, webPreferences: { preload: path.join(__dirname, 'preload.js'), contextIsolation: true, sandbox: true } });
  miniOkno.setAlwaysOnTop(true, 'screen-saver'); miniOkno.once('ready-to-show', () => miniOkno?.showInactive()); miniOkno.loadURL(adres.strona + 'mini.html');
  miniOkno.on('moved', () => { const { x, y } = miniOkno.getBounds(); zapisz({ ...dane, mini: { x, y } }); }); miniOkno.on('closed', () => { miniOkno = null; doOkna('mini-zamkniety'); });
}
ipcMain.handle('mini', (_, tak) => mini(tak)); ipcMain.handle('mini-stan', (_, s) => { if (miniOkno && !miniOkno.isDestroyed()) miniOkno.webContents.send('mini', s); });
ipcMain.handle('mini-steruj', (_, co) => { if (co !== 'okno') return doOkna('steruj', co); mini(false); pokaz(); });

// ── Słuchanie: Discord i ListenBrainz ──
ipcMain.handle('discord', (_, id) => discord.ustaw(/^\d{15,22}$/.test(id) ? id : '', s => doOkna('discord', s)));
ipcMain.handle('slucham', (_, u) => discord.graj(u));
ipcMain.handle('listenbrainz', async (_, klucz, typ, u) => {
  try { const r = await fetch('https://api.listenbrainz.org/1/submit-listens', { method: 'POST', signal: AbortSignal.timeout(12000), headers: { Authorization: 'Token ' + klucz, 'Content-Type': 'application/json' }, body: JSON.stringify({ listen_type: typ, payload: [{ ...(typ === 'single' && { listened_at: Math.floor(Date.now() / 1000) }), track_metadata: { artist_name: u.autor, track_name: u.tytul, additional_info: { media_player: 'FH Music' } } }] }) }); return r.status; } catch { return 0; }
});
// Wstawki bez muzyki w teledyskach, zgłoszone przez społeczność SponsorBlock.
ipcMain.handle('wstawki', async (_, id) => { try { const r = await fetch('https://sponsor.ajay.app/api/skipSegments?category=music_offtopic&videoID=' + encodeURIComponent(id), { signal: AbortSignal.timeout(8000) }); return r.ok ? (await r.json()).map(x => x.segment) : []; } catch { return []; } });

// ── Kopia zapasowa, skala, powiadomienia ──
ipcMain.handle('eksport', async () => { const w = await dialog.showSaveDialog(okno, { title: 'Zapisz kopię', defaultPath: `FH Music ${new Date().toLocaleDateString('sv')}.json`, filters: [{ name: 'Kopia FH Music', extensions: ['json'] }] }); if (!w.filePath) return false; const { okno: _o, mini: _m, ...d } = dane; fs.writeFileSync(w.filePath, JSON.stringify({ fhmusic: 1, ...d, ust: { ...d.ust, lbKlucz: undefined } })); return true; });
ipcMain.handle('import', async () => { const w = await dialog.showOpenDialog(okno, { title: 'Wczytaj kopię', properties: ['openFile'], filters: [{ name: 'Kopia FH Music', extensions: ['json'] }] }); if (!w.filePaths[0]) return null; try { const d = JSON.parse(fs.readFileSync(w.filePaths[0], 'utf8')); return d.fhmusic === 1 && Array.isArray(d.polubione) && Array.isArray(d.playlisty) ? d : { blad: true }; } catch { return { blad: true }; } });
ipcMain.handle('skala', (_, s) => okno.webContents.setZoomFactor(Math.max(.7, Math.min(1.5, s))));
ipcMain.handle('kopiuj', (_, t) => clipboard.writeText(String(t).slice(0, 2000)));
ipcMain.handle('powiadom', (_, u) => { if (!okno.isFocused()) new Notification({ title: u.tytul, body: u.autor, icon: IKONA, silent: true }).show(); });

ipcMain.handle('pliki', async () => {
  const w = await dialog.showOpenDialog(okno, { title: 'Dodaj muzykę', properties: ['openFile', 'multiSelections'], filters: [{ name: 'Muzyka', extensions: Object.keys(DZWIEK) }] });
  return w.filePaths.map(sciezka => {
    const [a, ...r] = path.parse(sciezka).name.split(' - ');
    return { typ: 'plik', id: crypto.createHash('sha1').update(sciezka).digest('hex'), sciezka, tytul: r.length ? r.join(' - ') : a, autor: r.length ? a : 'Plik z komputera', img: '', czas: 0 };
  });
});
