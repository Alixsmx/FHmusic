const b = document.body, q = s => b.querySelector(s);
b.onclick = e => { const x = e.target.closest('button'); if (x) fh.wolaj('mini-steruj', x.dataset.c); };
fh.na('mini', s => { q('b').textContent = s.tytul || 'Nic nie gra'; q('small').textContent = s.autor || ''; q('img').src = s.img || 'ikona.png'; b.style.setProperty('--i', s.img ? `url("${s.img}")` : 'none'); q('i').style.setProperty('--p', (s.d ? s.t / s.d * 100 : 0) + '%'); b.style.setProperty('--a', s.akcent); q('.g path').setAttribute('d', s.gra ? 'M6.500 4.500h4v15h-4zM13.500 4.500h4v15h-4z' : 'M7 4.500v15L20 12z'); });
