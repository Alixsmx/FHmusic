// Animacja startu: logo FH Music spada z góry, a potem ciągnie za sobą w dół falującą kurtynę. Ten sam ruch jest w FhIntro.kt.
const ZNAK = 'M35.54,37.33L37.67,36.42L39.80,35.62L41.91,34.93L44.02,34.35L46.13,33.89L48.23,33.53L50.33,33.29L52.95,33.13L54.52,33.12L56.10,33.17L58.72,33.40L61.34,33.79L63.98,34.35L66.62,35.09L69.26,36.00L72.46,37.33L75.41,38.76L76.26,38.96L76.84,38.95L77.41,38.83L77.94,38.60L78.42,38.26L79.00,37.61L79.26,37.09L79.42,36.53L79.47,35.95L79.33,35.09L79.10,34.56L78.76,34.08L78.11,33.50L76.09,32.47L73.72,31.40L71.34,30.44L69.00,29.62L67.17,29.06L64.82,28.45L62.99,28.05L60.63,27.66L58.79,27.43L56.42,27.24L54.58,27.18L52.78,27.20L51.01,27.28L49.21,27.43L47.41,27.65L45.61,27.94L42.58,28.59L40.79,29.07L39.00,29.62L36.66,30.44L34.84,31.16L32.51,32.19L30.14,33.36L29.65,33.67L29.24,34.08L28.90,34.56L28.67,35.09L28.55,35.66L28.54,36.24L28.64,36.82L28.86,37.36L29.17,37.85L29.58,38.26L30.06,38.60L30.59,38.83L31.45,38.97L32.32,38.86L32.86,38.64zM30.59,62.00L32.66,61.21L34.67,60.52L37.69,53.64L34.43,54.55L30.71,55.79L27.69,56.96L23.99,58.59L23.28,59.05L22.90,59.47L22.50,60.21L22.35,60.75L22.32,61.32L22.40,61.88L22.59,62.41L22.87,62.90L23.25,63.32L23.70,63.66L24.21,63.90L24.75,64.05L25.60,64.05L26.15,63.92L28.51,62.87zM72.57,60.27L74.64,60.96L76.72,61.73L79.49,62.87L81.59,63.81L82.40,64.05L82.97,64.08L83.52,63.99L84.05,63.79L84.53,63.50L84.95,63.12L85.28,62.66L85.52,62.15L85.65,61.60L85.65,60.75L85.39,59.95L84.92,59.25L84.26,58.72L81.05,57.27L78.04,56.07L75.04,55.02L71.62,53.99L69.29,59.33zM38.74,80.41L42.54,78.97L44.40,78.40L46.25,77.92L48.10,77.55L49.58,77.33L51.42,77.14L53.26,77.05L55.11,77.06L56.95,77.17L58.42,77.33L60.27,77.62L61.75,77.92L63.60,78.40L65.46,78.97L66.95,79.51L69.04,80.35L69.49,80.45L69.95,80.45L70.40,80.37L70.83,80.20L71.21,79.95L71.54,79.63L71.80,79.25L71.98,78.83L72.08,78.38L72.08,77.92L72.00,77.47L71.71,76.84L71.26,76.33L70.88,76.07L69.45,75.46L67.77,74.82L66.11,74.26L64.47,73.78L61.52,73.09L59.85,72.80L58.20,72.59L55.24,72.38L53.59,72.36L51.92,72.42L49.80,72.59L47.31,72.94L45.20,73.36L42.70,74.02L40.21,74.83L37.33,75.97L36.93,76.19L36.57,76.49L36.17,77.04L36.00,77.47L35.92,77.92L35.92,78.38L36.02,78.83L36.20,79.25L36.46,79.63L36.79,79.95L37.17,80.20L37.82,80.42L38.28,80.46zM68.26,44.18L64.15,53.43L59.33,53.50L60.75,50.15L54.77,53.04L49.05,64.93L54.07,64.67L57.21,57.92L62.35,57.86L59.46,64.42L64.47,64.09L73.98,42.25zM46.29,44.05L45.87,44.11L45.48,44.22L45.12,44.39L44.80,44.61L44.50,44.89L43.99,45.60L34.02,68.27L40.45,65.64L43.66,58.38L49.18,58.12L52.08,53.69L45.65,53.69L47.90,48.87L59.72,48.67L62.80,44.05z';
const lagodnie = t => { t = Math.min(1, Math.max(0, t)); const a = t ** 2.4, b = (1 - t) ** 2.4; return a / (a + b); }, OPOZNIENIE = .2;
// Górny brzeg kurtyny w chwili p (0–1): środek idzie za logo, a boki zostają trochę w tyle.
function kurtyna(w, h, p) {
  const zapas = h * .08, brzeg = [];
  for (let i = 0; i <= 64; i++) {
    const x = w * i / 64, a = x / w - .5, y = -zapas + (h + 2 * zapas) * lagodnie((p - OPOZNIENIE * Math.sin(Math.PI * a) ** 2) / (1 - OPOZNIENIE)) + h * .035 * Math.sin(Math.PI * p) * Math.sin(a * 11 - p * 7);
    brzeg.push(x.toFixed(1) + ' ' + y.toFixed(1));
  }
  return 'M' + brzeg.join('L');
}
function animacjaStartu(kolor = '#fff', czas = .9) {
  document.getElementById('startFH')?.remove();
  const w = innerWidth, h = innerHeight, u = Math.min(w * .3, h * .5) / 730, o = document.createElement('div'); o.id = 'startFH';
  o.style.cssText = 'position:fixed;inset:0;z-index:9999;overflow:hidden;-webkit-app-region:no-drag';
  o.innerHTML = `<svg width="${w}" height="${h}"><path class="kurtyna"/><path class="brzeg" fill="none" stroke="#fff" stroke-width="1.2"/><g class="znak"><path transform="translate(-125.5428 -246.9071) scale(9.08413)" fill="${kolor}" fill-rule="evenodd" d="${ZNAK}"/></g></svg>`;
  const $ = k => o.querySelector('.' + k), tlo = [...document.body.children].filter(e => getComputedStyle(e).display !== 'none' && !e.matches('footer,dialog')); document.body.append(o);
  return new Promise(koniec => {
    let t = 0, byl = 0;
    const klatka = teraz => {
      if (!o.isConnected) return koniec();
      if (byl) t += Math.min(50, teraz - byl) / 1000; byl = teraz; // długa klatka przy wczytywaniu nie przeskakuje animacji
      const p = Math.min(1, Math.max(0, (t - .73) / czas)), q = lagodnie(p / (1 - OPOZNIENIE)), wpada = (1 - Math.min(1, t / .55)) ** 4, brzeg = kurtyna(w, h, p);
      $('kurtyna').setAttribute('d', brzeg + `V${h + 9}H0Z`); $('brzeg').setAttribute('d', brzeg); $('brzeg').setAttribute('opacity', .3 * Math.sin(Math.PI * p));
      $('znak').setAttribute('transform', `translate(${w / 2 - 365 * u} ${h / 2 - 242 * u - wpada * h * .75 + q * h * 1.16}) scale(${u})`);
      for (const e of tlo) e.style.scale = 1.06 - .06 * q;
      if (p < 1) return requestAnimationFrame(klatka);
      for (const e of tlo) e.style.scale = ''; o.remove(); koniec();
    };
    requestAnimationFrame(klatka);
  });
}
