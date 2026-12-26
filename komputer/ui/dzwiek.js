// Efekty dźwięku. Ten sam kod działa w oknie aplikacji (pliki z dysku) i w ramce odtwarzacza YouTube.
// Dopóki żaden efekt nie jest włączony, dźwięk idzie zwykłą drogą i niczego nie dotykamy.
window.__fh ??= (() => {
  const PASMA = [32, 64, 125, 250, 500, 1000, 2000, 4000, 8000, 16000], tory = new WeakMap(); let ctx, c = {}, cicho = 0, pomija = false;
  const media = () => window.__fhMedia ?? document.querySelector('video,audio');
  function tor(m) {
    if (tory.has(m)) return tory.get(m);
    ctx ??= new AudioContext({ latencyHint: 'playback' });
    const w = { wej: ctx.createMediaElementSource(m), pre: ctx.createGain(), eq: PASMA.map((f, i) => Object.assign(ctx.createBiquadFilter(), { type: i ? i === 9 ? 'highshelf' : 'peaking' : 'lowshelf' })), bas: ctx.createBiquadFilter(), komp: ctx.createDynamicsCompressor(), po: ctx.createGain(), mono: ctx.createGain(), bal: ctx.createStereoPanner(), an: ctx.createAnalyser() };
    w.eq.forEach((f, i) => { f.frequency.value = PASMA[i]; f.Q.value = 1.1; }); w.bas.type = 'lowshelf'; w.bas.frequency.value = 95; w.an.fftSize = 1024; w.komp.attack.value = .004; w.komp.release.value = .22; w.komp.knee.value = 18;
    [w.wej, w.pre, ...w.eq, w.bas, w.komp, w.po, w.mono, w.bal, ctx.destination].reduce((a, b) => (a.connect(b), b)); w.wej.connect(w.an); tory.set(m, w); return w;
  }
  const potrzebny = () => c.eqWl && c.eq?.some(Boolean) || c.bas || c.wyrownaj || c.mono || c.balans || c.cisza;
  function zastosuj() {
    const m = media(); if (!m) return;
    const tempo = pomija ? 4 : c.tempo || 1; if (Math.abs(m.playbackRate - tempo) > .001) m.playbackRate = tempo; const ton = !c.tonacja || pomija; if (m.preservesPitch !== ton) m.preservesPitch = ton;
    if (!potrzebny() && !tory.has(m)) return;
    const w = tor(m), t = ctx.currentTime, ust = (p, v) => p.setTargetAtTime(v, t, .03), eq = c.eqWl ? c.eq ?? [] : []; if (ctx.state === 'suspended') ctx.resume();
    ust(w.pre.gain, 10 ** (-Math.max(0, ...eq, c.bas || 0) / 26)); // zapas, żeby podbicie nie trzeszczało
    w.eq.forEach((f, i) => ust(f.gain, eq[i] || 0)); ust(w.bas.gain, c.bas || 0);
    ust(w.komp.threshold, c.wyrownaj ? -28 : 0); ust(w.komp.ratio, c.wyrownaj ? 5 : 1); ust(w.po.gain, c.wyrownaj ? 1.7 : 1); ust(w.bal.pan, (c.balans || 0) / 100);
    w.mono.channelCount = c.mono ? 1 : 2; w.mono.channelCountMode = 'explicit';
  }
  setInterval(() => {
    const m = media(); if (!m) return;
    if (c.cisza && !m.paused && tory.has(m)) { const b = new Float32Array(1024); tory.get(m).an.getFloatTimeDomainData(b); cicho = b.reduce((a, x) => a + x * x, 0) / 1024 < 1e-6 ? cicho + 1 : 0; pomija = cicho > 5; } else { cicho = 0; pomija = false; }
    zastosuj();
  }, 200);
  return { ustaw(n) { c = n; zastosuj(); }, stan: () => { const m = media(); return m && { tempo: m.playbackRate, ton: m.preservesPitch, efekty: tory.has(m) }; } };
})();
