// Czapka Mikołaja na logo od 1 grudnia do 6 stycznia: kliknięta sypie śniegiem i włącza świąteczną playlistę.
const sezon = (d = new Date()) => d.getMonth() === 11 || d.getMonth() === 0 && d.getDate() <= 6;
const SWIATECZNE = [['VLPLyORnIW1xT6zGkZuHOleCkyUdTIlSQkS9', false], ['VLRDCLAK5uy_kOeihDkxwRjMxrIyvzrY3K-iUiWeaxZhY', true]]; // druga, gdy pierwszej nie ma; tasowana
function snieg(czas = 9000) {
  document.getElementById('snieg')?.remove(); const c = Object.assign(document.createElement('canvas'), { id: 'snieg', width: innerWidth, height: innerHeight }), k = c.getContext('2d'); document.body.append(c);
  const p = Array.from({ length: Math.min(170, innerWidth / 8) }, () => ({ x: Math.random() * c.width, y: -Math.random() * c.height, r: 1 + Math.random() * 2.8, v: 60 + Math.random() * 90, f: Math.random() * 7 })); let start, byl;
  requestAnimationFrame(function klatka(t) {
    start ??= t; const d = Math.min(50, t - (byl ?? t)) / 1000, w = t - start; byl = t; if (!c.isConnected || w > czas) return c.remove();
    k.clearRect(0, 0, c.width, c.height); k.fillStyle = '#fff'; k.globalAlpha = .85 * Math.min(1, (czas - w) / 1800);
    for (const s of p) { s.y += s.v * d; if (s.y > c.height + 5) s.y = -5; k.beginPath(); k.arc(s.x + Math.sin(w / 900 + s.f) * 14, s.y, s.r, 0, 7); k.fill(); }
    requestAnimationFrame(klatka);
  });
}
async function swieta() {
  if (U('ruch') !== 'brak') snieg(); powiedz('Włączam świąteczne hity…');
  for (const [id, tasuj] of SWIATECZNE) try { const l = utworyZ(await siec('otworz', id)); if (l.length) return zagraj(tasuj ? [...l].sort(() => Math.random() - .5) : l); } catch {}
  powiedz('Nie udało się wczytać świątecznej playlisty');
}
