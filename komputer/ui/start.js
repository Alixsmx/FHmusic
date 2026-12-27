// Animacja startu: F i H spotykają się, a potem rozsuwają ekran wzdłuż swojego pochylenia – F w dół, H w górę.
// Kształty liter są z logo, tak samo jak w FhIntro.kt na telefonie i telewizorze.
const LITERY = {
  F: '295,153.2 291.1,153.8 287.6,154.8 284.3,156.3 281.4,158.3 278.7,160.9 274.1,167.3 183.5,373.3 241.9,349.4 271.1,283.4 321.2,281.1 347.6,240.8 289.1,240.8 309.6,197 417,195.2 444.9,153.2',
  H: '494.5,154.4 457.2,238.5 413.4,239.1 426.3,208.7 372,234.9 320,342.9 365.6,340.6 394.2,279.2 440.9,278.7 414.6,338.3 460.1,335.3 546.5,136.9',
};
const SKOS = .44;
function animacjaStartu(kolory = {}) {
  const w = innerWidth, h = innerHeight, skala = Math.min(w * .46, h * .62) / 363, daleko = h * 1.12, zapas = h * 1.3, podnies = w * .05, x = y => w / 2 + (h / 2 - y) * SKOS;
  const o = document.createElement('div'); o.id = 'startFH'; o.style.cssText = 'position:fixed;inset:0;z-index:9999;overflow:hidden;-webkit-app-region:no-drag';
  const warstwa = t => { const d = document.createElement('div'); d.style.cssText = 'position:absolute;inset:0;will-change:transform'; d.innerHTML = `<svg style="position:absolute;inset:0;width:${w}px;height:${h}px;overflow:visible">${t}</svg>`; o.append(d); return d; };
  const r = (n, k) => `translate(${-SKOS * n * k}px,${n * k}px)`, jedz = (d, k) => d.animate([{ transform: 'none' }, { transform: r(daleko, k) }], { delay: 730, duration: 920, easing: 'cubic-bezier(.72,0,.12,1)', fill: 'forwards' }).finished;
  const ekran = (l, k) => { // lewy zachodzi na prawy o włos, żeby na styku nic nie prześwitywało
    const p = k > 0 ? [[x(-podnies) + 1, -podnies], [x(zapas) + 1, zapas], [-zapas, zapas], [-zapas, podnies]] : [[x(h + podnies), h + podnies], [x(h - zapas), h - zapas], [w + zapas, h - zapas], [w + zapas, h - podnies]];
    const d = warstwa(`<defs><linearGradient id="kr${l}" gradientUnits="userSpaceOnUse" x1="${p[0][0]}" y1="${p[0][1]}" x2="${p[1][0]}" y2="${p[1][1]}"><stop stop-color="#fff"/><stop offset=".6" stop-color="#fff" stop-opacity="0"/></linearGradient></defs><polygon points="${p.join(' ')}" fill="#000"/><g class="krawedz" opacity="0" stroke="url(#kr${l})" stroke-width="1.5"><path d="M${p[0]} ${p[1]}M${p[0]} ${p[3]}"/></g>`);
    d.querySelector('.krawedz').animate([{ opacity: 0 }, { opacity: .9, offset: .25 }, { opacity: 0 }], { delay: 730, duration: 920 }); return jedz(d, k);
  };
  const litera = (l, k) => {
    const d = warstwa(`<g transform="translate(${w / 2 - 365 * skala} ${h / 2 - 255 * skala}) scale(${skala})"><polygon class="litera" points="${LITERY[l]}" fill="${kolory[l] ?? '#fff'}"/></g>`), e = d.querySelector('.litera');
    e.animate([{ transform: r(70, k), opacity: 0 }, { transform: r(0, k), opacity: 1 }], { duration: 500, easing: 'cubic-bezier(.16,1,.3,1)', fill: 'both' });
    e.animate([{ transform: r(0, k) }, { transform: r(-7, k) }], { delay: 500, duration: 230, easing: 'ease-in-out', fill: 'forwards' }); return jedz(d, k);
  };
  document.body.append(o); const gotowe = Promise.all([ekran('H', -1), ekran('F', 1), litera('F', 1), litera('H', -1)]);
  for (const e of document.body.children) if (e !== o && getComputedStyle(e).display !== 'none' && !e.matches('footer,dialog')) e.animate([{ scale: 1.08 }, { scale: 1 }], { delay: 730, duration: 920, easing: 'cubic-bezier(.72,0,.12,1)', fill: 'backwards' });
  return gotowe.catch(() => {}).then(() => o.remove());
}
