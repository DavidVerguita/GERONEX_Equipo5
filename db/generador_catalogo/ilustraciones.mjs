// Ilustraciones de destinos (400x240) como lista de figuras; se escriben como SVG (web) y VectorDrawable (Android).
// Figura: { d, fill, op } o { d, stroke, sw, op }

export function azar(semilla) {
  let h = 2166136261;
  for (const c of semilla) h = Math.imul(h ^ c.charCodeAt(0), 16777619);
  return () => { h = Math.imul(h ^ (h >>> 15), 2246822507); h = Math.imul(h ^ (h >>> 13), 3266489909); h ^= h >>> 16; return (h >>> 0) / 4294967296; };
}
const n = v => Math.round(v * 10) / 10;
const R = (x, y, w, h) => `M${n(x)},${n(y)}h${n(w)}v${n(h)}h${n(-w)}z`;
const C = (cx, cy, r) => `M${n(cx - r)},${n(cy)}a${n(r)},${n(r)} 0 1,0 ${n(2 * r)},0a${n(r)},${n(r)} 0 1,0 ${n(-2 * r)},0z`;
const P = pts => 'M' + pts.map(([x, y]) => `${n(x)},${n(y)}`).join('L') + 'z';
const f = (d, fill, op = 1) => ({ d, fill, op });
const s = (d, stroke, sw, op = 1) => ({ d, stroke, sw, op });

// --------------------------------------------------------------- cielos y paisajes
const CIELOS = {
  dia: ['#7cc8e8', '#b9e3f2', '#F9F5EB'], tarde: ['#f6b27a', '#fbd9b0', '#fff3d6'],
  noche: ['#2D4059', '#4a6385', '#F9F5EB'], azul: ['#5aa9d6', '#a6d5ec', '#ffffff']
};

function fondo(paisaje, rnd) {
  const tipos = paisaje === 'desierto' ? ['tarde', 'dia'] : paisaje === 'nieve' ? ['azul', 'dia'] : ['dia', 'tarde', 'azul', 'noche'];
  const cielo = CIELOS[tipos[Math.floor(rnd() * tipos.length)]];
  const out = [f(R(0, 0, 400, 240), cielo[0]), f(R(0, 90, 400, 150), cielo[1], 0.8)];
  const sx = 40 + rnd() * 320, sy = 40 + rnd() * 30;
  out.push(f(C(sx, sy, 20 + rnd() * 10), cielo === CIELOS.noche ? '#F9F5EB' : (cielo === CIELOS.tarde ? '#F07B3F' : '#fff6dc'), 0.9));
  for (let i = 0; i < 2; i++) {
    const cx = 30 + rnd() * 340, cy = 30 + rnd() * 40;
    out.push(s(`M${n(cx)},${n(cy)}q12,-8 24,0q10,-6 20,2`, '#ffffff', 3, 0.6));
  }
  const g = {
    playa: () => [f(R(0, 122, 400, 60), '#1fb5c2'), s('M0,142q25,-6 50,0t50,0t50,0t50,0t50,0t50,0t50,0t50,0', '#bff0f2', 2, 0.6),
      f('M0,178q100,-20 200,-6t200,-4V240H0z', '#f3dfb4'), f('M0,204q120,-16 240,-4t160,-6V240H0z', '#ead09a')],
    ciudad: () => [f('M0,170l60,-24 70,14 80,-26 90,20 100,-12V240H0z', '#9fb4c8', 0.7), f(R(0, 196, 400, 44), '#5b6f86'), f(R(0, 214, 400, 26), '#46586d')],
    montana: () => [f('M0,160l70,-60 60,40 80,-80 90,70 50,-30 50,40V240H0z', '#6f8aa6'), f('M0,190l90,-40 70,24 80,-36 70,26 90,-20V240H0z', '#3f7a5c'), f(R(0, 206, 400, 34), '#2f5d46')],
    nieve: () => [f('M0,170l80,-90 60,50 80,-100 90,90 90,-40V240H0z', '#8aa3bd'), f('M150,102l70,-72 32,32 -22,6 -18,-14 -24,26 -18,-8z', '#ffffff', 0.95),
      f('M0,196q100,-24 200,-6t200,-6V240H0z', '#e8f1f7'), f(R(0, 214, 400, 26), '#d4e3ee')],
    desierto: () => [f('M0,186q80,-40 170,-10t230,-16V240H0z', '#e9b872'), f('M0,206q110,-30 230,-4t170,-10V240H0z', '#d89b52'), f(R(0, 224, 400, 16), '#c7843d')],
    selva: () => [f('M0,170q60,-50 120,-20t110,-30 170,20V240H0z', '#4f9a6a'), f('M0,196q90,-30 200,-8t200,-10V240H0z', '#2f7a4d'), f(R(0, 216, 400, 24), '#1f5e3a')]
  };
  return out.concat(g[paisaje]());
}

// --------------------------------------------------------------- monumentos (cx = centro, b = base)
function palmera(x, b, alto, color = '#1f7a4d') {
  const t = b - alto;
  return [f(`M${x - 3},${b}Q${x + 2},${b - alto / 2} ${x + 14},${t}L${x + 18},${t + 2}Q${x + 7},${b - alto / 2} ${x + 4},${b}z`, '#8a5a2b'),
    f(`M${x + 16},${t}q-34,-6 -52,14q26,-4 52,-14z`, color), f(`M${x + 16},${t}q-20,-24 -44,-24q24,8 44,24z`, color),
    f(`M${x + 16},${t}q10,-28 38,-30q-20,12 -38,30z`, color), f(`M${x + 16},${t}q30,-6 50,14q-26,-6 -50,-14z`, color)];
}
function rotado(cx, cy, largo, ancho, ang) {
  const c = Math.cos(ang), sn = Math.sin(ang);
  const pts = [[0, -ancho / 2], [largo, -ancho / 2], [largo, ancho / 2], [0, ancho / 2]];
  return P(pts.map(([x, y]) => [cx + x * c - y * sn, cy + x * sn + y * c]));
}

const M = {
  eiffel: (cx, b, k) => [f(`M${cx - 44},${b}L${cx - 7},${b - 160}L${cx + 7},${b - 160}L${cx + 44},${b}L${cx + 28},${b}Q${cx},${b - 46} ${cx - 28},${b}z`, k),
    f(R(cx - 26, b - 62, 52, 7), k), f(R(cx - 16, b - 112, 32, 6), k), f(R(cx - 2, b - 182, 4, 24), k)],
  rascacielos: (cx, b, k, rnd) => {
    const out = [];
    for (let x = 30; x < 370;) {
      const w = 18 + rnd() * 22, h = 40 + rnd() * (Math.abs(x - 200) < 80 ? 130 : 80);
      out.push(f(R(x, b - h, w, h), k, 0.85 + rnd() * 0.15));
      if (rnd() < 0.25) out.push(f(R(x + w / 2 - 1.5, b - h - 22, 3, 22), k));
      for (let y = b - h + 8; y < b - 10; y += 12) out.push(f(R(x + 4, y, w - 8, 3), '#F9F5EB', 0.25));
      x += w + 2 + rnd() * 6;
    }
    return out;
  },
  catedral: (cx, b, k) => [f(R(cx - 50, b - 70, 100, 70), k), f(P([[cx - 50, b - 70], [cx, b - 100], [cx + 50, b - 70]]), k),
    f(R(cx - 78, b - 120, 30, 120), k), f(P([[cx - 80, b - 120], [cx - 63, b - 158], [cx - 46, b - 120]]), k),
    f(R(cx + 48, b - 120, 30, 120), k), f(P([[cx + 46, b - 120], [cx + 63, b - 158], [cx + 80, b - 120]]), k),
    f(`M${cx - 12},${b}v-26q12,-16 24,0v26z`, '#F9F5EB', 0.5), f(C(cx, b - 62, 9), '#F9F5EB', 0.45)],
  palmeras: (cx, b) => [...palmera(cx - 120, b, 92), ...palmera(cx + 80, b + 4, 78), ...palmera(cx + 130, b + 6, 60, '#2a8f5c')],
  piramide_maya: (cx, b, k) => {
    const out = [];
    for (let i = 0; i < 5; i++) out.push(f(R(cx - 90 + i * 16, b - 18 * (i + 1), 180 - i * 32, 18), k, 1 - i * 0.04));
    return out.concat([f(R(cx - 18, b - 112, 36, 22), k), f(R(cx - 8, b - 90, 16, 90), '#F9F5EB', 0.35)]);
  },
  faro: (cx, b, k) => [f(`M${cx - 60},${b}q30,-26 60,-22t60,22z`, '#5b6f86'), f(P([[cx - 16, b - 18], [cx - 10, b - 130], [cx + 10, b - 130], [cx + 16, b - 18]]), '#F9F5EB'),
    f(P([[cx - 15, b - 50], [cx - 13, b - 70], [cx + 13, b - 70], [cx + 15, b - 50]]), '#EA5455'), f(P([[cx - 12, b - 92], [cx - 11, b - 110], [cx + 11, b - 110], [cx + 12, b - 92]]), '#EA5455'),
    f(R(cx - 12, b - 146, 24, 16), k), f(P([[cx - 14, b - 146], [cx, b - 160], [cx + 14, b - 146]]), '#EA5455'), f(R(cx - 6, b - 142, 12, 9), '#fff2a8')],
  acueducto: (cx, b, k) => {
    const out = [f(R(20, b - 110, 360, 16), k)];
    for (let x = 20; x < 380; x += 40) out.push(f(`M${x},${b - 94}h40v34q-20,-30 -40,0z`, k), f(R(x, b - 64, 8, 64), k));
    return out;
  },
  puente: (cx, b, k) => [f(R(0, b - 40, 400, 8), '#c0392b'), f(R(80, b - 150, 12, 150), '#c0392b'), f(R(300, b - 150, 12, 150), '#c0392b'),
    s(`M0,${b - 80}Q43,${b - 60} 86,${b - 146}Q196,${b - 30} 306,${b - 146}Q353,${b - 60} 400,${b - 80}`, '#c0392b', 3),
    f(R(76, b - 120, 20, 5), '#c0392b'), f(R(296, b - 120, 20, 5), '#c0392b')],
  castillo: (cx, b, k) => {
    const out = [f(R(cx - 90, b - 60, 180, 60), k)];
    for (let x = cx - 90; x < cx + 90; x += 16) out.push(f(R(x, b - 70, 9, 10), k));
    for (const [x, h] of [[cx - 100, 110], [cx + 70, 110], [cx - 18, 140]]) {
      out.push(f(R(x, b - h, 32, h), k), f(P([[x - 4, b - h], [x + 16, b - h - 40], [x + 36, b - h]]), '#EA5455'));
    }
    return out.concat([f(`M${cx - 14},${b}v-28q14,-18 28,0v28z`, '#F9F5EB', 0.45)]);
  },
  torre: (cx, b, k) => [f(P([[cx - 12, b], [cx - 4, b - 170], [cx + 4, b - 170], [cx + 12, b]]), k), f(`M${cx - 20},${b - 120}q20,-14 40,0q-20,12 -40,0z`, k),
    f(C(cx, b - 128, 14), k), f(R(cx - 1.5, b - 210, 3, 42), k), ...M.rascacielos(cx, b, k, azar('t' + cx)).filter((_, i) => i % 3 === 0)],
  montanas: () => [f('M40,200l90,-130 30,30 30,-50 100,150z', '#5f7a95'), f('M130,70l-18,26 14,-4 12,10 10,-14 12,8 -10,-24z', '#ffffff'),
    f('M210,200l80,-110 70,110z', '#4c6680'), f('M290,90l-16,22 12,-4 8,8 10,-10 4,4z', '#ffffff')],
  volcan: (cx, b, k) => [f(`M${cx - 150},${b}L${cx - 22},${b - 120}h44L${cx + 150},${b}z`, '#6b5b52'), f(`M${cx - 22},${b - 120}h44l10,14q-30,8 -64,0z`, '#4a3d36'),
    f(C(cx - 6, b - 140, 14), '#d9d9d9', 0.8), f(C(cx + 12, b - 160, 18), '#e6e6e6', 0.7), f(C(cx - 10, b - 182, 12), '#eeeeee', 0.6)],
  obelisco: (cx, b, k) => [f(P([[cx - 12, b], [cx - 8, b - 150], [cx, b - 166], [cx + 8, b - 150], [cx + 12, b]]), '#F9F5EB'), f(R(cx - 140, b - 4, 280, 4), k),
    ...M.rascacielos(cx, b, k, azar('ob')).filter((_, i) => i % 4 === 0)],
  cristo: (cx, b) => [f(`M${cx - 130},${b}Q${cx - 40},${b - 120} ${cx + 20},${b - 130}Q${cx + 80},${b - 110} ${cx + 160},${b}z`, '#3f7a5c'),
    f(R(cx + 16, b - 168, 8, 40), '#F9F5EB'), f(R(cx - 8, b - 160, 56, 7), '#F9F5EB'), f(C(cx + 20, b - 172, 5), '#F9F5EB'),
    f(`M${cx + 120},${b - 10}q14,-70 34,-80q12,20 6,80z`, '#2f5d46')],
  machu: (cx, b) => [f(`M${cx + 20},${b}Q${cx + 60},${b - 160} ${cx + 90},${b - 170}Q${cx + 120},${b - 150} ${cx + 170},${b}z`, '#3f7a5c'),
    f(`M${cx - 160},${b}Q${cx - 80},${b - 80} ${cx},${b - 78}Q${cx + 40},${b - 70} ${cx + 60},${b}z`, '#58956a'),
    ...[0, 1, 2, 3].map(i => s(`M${cx - 120 + i * 18},${b - 14 - i * 14}h${150 - i * 30}`, '#c9b48a', 3)),
    f(R(cx - 50, b - 76, 14, 10), '#c9b48a'), f(R(cx - 30, b - 80, 18, 14), '#c9b48a'), f(R(cx - 6, b - 78, 12, 10), '#c9b48a')],
  glaciar: () => [f('M0,190V120l30,-20 20,14 30,-30 26,18 34,-26 30,20 40,-24 30,22 40,-16 30,20 40,-14 50,26V190z', '#d6eef8'),
    f('M0,190V150l40,-10 40,14 60,-18 50,16 70,-14 60,12 80,-8V190z', '#a9d8ef'), f(R(0, 190, 400, 50), '#2b7fa8'), f('M120,200l20,-10 24,10z', '#ffffff')],
  coliseo: (cx, b, k) => {
    const out = [f(`M${cx - 120},${b}V${b - 90}Q${cx},${b - 120} ${cx + 120},${b - 70}V${b}z`, '#c49a6c')];
    for (let r = 0; r < 3; r++) for (let x = cx - 110; x < cx + 110; x += 20) out.push(f(`M${x},${b - 8 - r * 28}v-12q6,-8 12,0v12z`, '#6b4a2b', 0.75));
    return out;
  },
  cupulas: (cx, b, k) => [f(R(cx - 80, b - 60, 160, 60), k), f(`M${cx - 54},${b - 60}Q${cx - 50},${b - 130} ${cx},${b - 132}Q${cx + 50},${b - 130} ${cx + 54},${b - 60}z`, k),
    f(R(cx - 1.5, b - 150, 3, 20), k), f(`M${cx - 80},${b - 60}q16,-36 32,0z`, k), f(`M${cx + 48},${b - 60}q16,-36 32,0z`, k),
    f(R(cx - 112, b - 150, 10, 150), k), f(P([[cx - 114, b - 150], [cx - 107, b - 172], [cx - 100, b - 150]]), k),
    f(R(cx + 102, b - 150, 10, 150), k), f(P([[cx + 100, b - 150], [cx + 107, b - 172], [cx + 114, b - 150]]), k)],
  duomo: (cx, b, k) => M.cupulas(cx, b, k).slice(0, 5).concat([f(R(cx + 90, b - 130, 22, 130), k), f(R(cx - 140, b - 40, 280, 40), k)]),
  bigben: (cx, b, k) => [f(R(cx - 150, b - 60, 300, 60), k), f(R(cx + 40, b - 160, 36, 160), k), f(P([[cx + 38, b - 160], [cx + 58, b - 205], [cx + 78, b - 160]]), k),
    f(C(cx + 58, b - 138, 12), '#F9F5EB'), s(`M${cx + 58},${b - 138}v-8M${cx + 58},${b - 138}h6`, k, 2),
    ...[0, 1, 2, 3, 4, 5, 6, 7].map(i => f(R(cx - 140 + i * 22, b - 72, 6, 12), k))],
  molinos: (cx, b, k) => {
    const out = [];
    for (const [x, h, a] of [[cx - 90, 100, 0.4], [cx + 70, 80, 1.1]]) {
      out.push(f(P([[x - 16, b], [x - 10, b - h], [x + 10, b - h], [x + 16, b]]), k), f(P([[x - 13, b - h], [x, b - h - 16], [x + 13, b - h]]), k));
      for (let i = 0; i < 4; i++) out.push(f(rotado(x, b - h, 58, 10, a + i * Math.PI / 2), '#F9F5EB', 0.9));
    }
    return out.concat([f(R(0, b - 4, 400, 6), '#2b7fa8', 0.8)]);
  },
  noria: (cx, b, k) => {
    const out = [s(C(cx + 60, b - 90, 70), k, 4)];
    for (let i = 0; i < 12; i++) { const a = i * Math.PI / 6; out.push(s(`M${cx + 60},${b - 90}L${n(cx + 60 + 70 * Math.cos(a))},${n(b - 90 + 70 * Math.sin(a))}`, k, 1.5), f(C(cx + 60 + 70 * Math.cos(a), b - 90 + 70 * Math.sin(a), 6), '#EA5455')); }
    return out.concat([f(P([[cx + 20, b], [cx + 60, b - 90], [cx + 100, b], [cx + 92, b], [cx + 60, b - 76], [cx + 28, b]]), k),
      f(R(cx - 160, b - 50, 110, 50), k), f(`M${cx - 130},${b - 50}q25,-40 50,0z`, k)]);
  },
  partenon: (cx, b, k) => {
    const out = [f(`M${cx - 180},${b}Q${cx},${b - 60} ${cx + 180},${b}z`, '#b9a37e'), f(R(cx - 100, b - 44, 200, 8), '#efe6d2'), f(R(cx - 92, b - 118, 184, 10), '#efe6d2'),
      f(P([[cx - 96, b - 118], [cx, b - 146], [cx + 96, b - 118]]), '#efe6d2')];
    for (let x = cx - 88; x <= cx + 80; x += 21) out.push(f(R(x, b - 108, 9, 64), '#efe6d2'));
    return out;
  },
  iglesia_blanca: (cx, b) => {
    const out = [];
    for (const [x, y, w, h] of [[cx - 160, b - 40, 60, 40], [cx - 96, b - 62, 70, 62], [cx - 20, b - 48, 54, 48], [cx + 40, b - 70, 64, 70], [cx + 110, b - 44, 60, 44]]) out.push(f(R(x, y, w, h), '#ffffff'), f(R(x + 10, y + 12, 10, 12), '#2b7fa8', 0.7));
    return out.concat([f(`M${cx + 46},${b - 70}Q${cx + 72},${b - 110} ${cx + 98},${b - 70}z`, '#1f5fa8'), f(R(cx + 70, b - 118, 3, 14), '#ffffff'),
      f(`M${cx - 90},${b - 62}Q${cx - 61},${b - 96} ${cx - 32},${b - 62}z`, '#1f5fa8')]);
  },
  torii: (cx, b) => [f('M60,200l140,-120 140,120z', '#7d93ad'), f('M176,101l24,-21 24,21 -12,-3 -12,8 -12,-8z', '#ffffff'),
    f(R(cx - 64, b - 120, 12, 120), '#c0392b'), f(R(cx + 52, b - 120, 12, 120), '#c0392b'), f(R(cx - 76, b - 104, 152, 9), '#c0392b'),
    f(`M${cx - 96},${b - 132}Q${cx},${b - 120} ${cx + 96},${b - 132}l-4,12Q${cx},${b - 110} ${cx - 92},${b - 120}z`, '#2D4059')],
  pagoda: (cx, b, k) => {
    const out = [];
    for (let i = 0; i < 4; i++) {
      const w = 110 - i * 20, y = b - 34 - i * 34;
      out.push(f(R(cx - w / 2 + 10, y, w - 20, 34), '#8e3b2f'), f(`M${cx - w / 2 - 14},${y + 2}Q${cx},${y - 16} ${cx + w / 2 + 14},${y + 2}l-8,6H${cx - w / 2 - 6}z`, k));
    }
    return out.concat([f(R(cx - 1.5, b - 190, 3, 26), k)]);
  },
  stupa: (cx, b, k) => [f(R(cx - 90, b - 30, 180, 30), '#d4a017'), f(`M${cx - 60},${b - 30}Q${cx - 60},${b - 100} ${cx},${b - 104}Q${cx + 60},${b - 100} ${cx + 60},${b - 30}z`, '#e6b422'),
    f(P([[cx - 14, b - 100], [cx, b - 190], [cx + 14, b - 100]]), '#d4a017'), f(P([[cx - 130, b], [cx - 120, b - 70], [cx - 110, b]]), '#d4a017'), f(P([[cx + 110, b], [cx + 120, b - 70], [cx + 130, b]]), '#d4a017')],
  taj: (cx, b) => [f(R(cx - 150, b - 14, 300, 14), '#f4efe6'), f(R(cx - 60, b - 80, 120, 66), '#ffffff'), f(`M${cx - 44},${b - 80}Q${cx - 50},${b - 150} ${cx},${b - 156}Q${cx + 50},${b - 150} ${cx + 44},${b - 80}z`, '#ffffff'),
    f(R(cx - 1.5, b - 176, 3, 22), '#d8cfbf'), f(`M${cx - 14},${b - 14}v-40q14,-20 28,0v40z`, '#d8cfbf'),
    ...[-130, -100, 92, 122].map(x => f(R(cx + x, b - 120, 8, 106), '#ffffff')), ...[-130, -100, 92, 122].map(x => f(C(cx + x + 4, b - 122, 7), '#ffffff'))],
  palafitos: (cx, b) => {
    const out = [];
    for (const x of [40, 130, 220, 310]) {
      out.push(f(R(x + 8, b - 50, 4, 50), '#6b4a2b'), f(R(x + 48, b - 50, 4, 50), '#6b4a2b'), f(R(x, b - 74, 60, 26), '#c49a6c'), f(P([[x - 8, b - 72], [x + 30, b - 100], [x + 68, b - 72]]), '#8a5a2b'));
    }
    return out.concat([f(R(0, b - 54, 400, 4), '#8a5a2b')]);
  },
  piramides: (cx, b) => [f(P([[cx - 170, b], [cx - 80, b - 120], [cx + 10, b]]), '#d9a35b'), f(P([[cx - 80, b - 120], [cx + 10, b], [cx - 40, b]]), '#b77f3d'),
    f(P([[cx - 10, b], [cx + 70, b - 104], [cx + 150, b]]), '#d9a35b'), f(P([[cx + 70, b - 104], [cx + 150, b], [cx + 106, b]]), '#b77f3d'),
    f(P([[cx + 120, b], [cx + 160, b - 50], [cx + 200, b]]), '#cf9650')],
  opera: (cx, b) => [f(R(cx - 140, b - 20, 280, 20), '#e8e1d2'),
    ...[[-120, 70], [-80, 100], [-36, 120], [10, 96], [50, 70]].map(([x, h]) => f(`M${cx + x},${b - 20}Q${cx + x + 10},${b - 20 - h} ${cx + x + 60},${b - 20 - h * 0.9}Q${cx + x + 40},${b - 50} ${cx + x + 44},${b - 20}z`, '#ffffff')),
    f(R(0, b, 400, 40), '#1f7fa8')]
};

const BASE = { playa: 184, ciudad: 198, montana: 206, nieve: 200, desierto: 210, selva: 200 };
const SILUETA = { playa: '#2D4059', ciudad: '#2D4059', montana: '#243447', nieve: '#33475e', desierto: '#5a3b1f', selva: '#1f3b2a' };

export function figuras(slug, paisaje, monumento) {
  const rnd = azar(slug);
  return fondo(paisaje, rnd).concat(M[monumento](200, BASE[paisaje], SILUETA[paisaje], rnd));
}

const esc = t => String(t).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/"/g, '&quot;');

export function svg(figs, etiqueta) {
  const lineas = figs.map(g => g.fill
    ? `  <path d="${g.d}" fill="${g.fill}"${g.op < 1 ? ` opacity="${n(g.op * 100) / 100}"` : ''}/>`
    : `  <path d="${g.d}" fill="none" stroke="${g.stroke}" stroke-width="${g.sw}" stroke-linecap="round"${g.op < 1 ? ` opacity="${n(g.op * 100) / 100}"` : ''}/>`);
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 400 240" preserveAspectRatio="xMidYMid slice" role="img" aria-label="${esc(etiqueta)}">\n${lineas.join('\n')}\n</svg>\n`;
}

export function vector(figs, etiqueta) {
  const hex = c => c.length === 4 ? '#' + [...c.slice(1)].map(x => x + x).join('') : c;
  const lineas = figs.map(g => g.fill
    ? `    <path android:fillColor="${hex(g.fill).toUpperCase()}"${g.op < 1 ? ` android:fillAlpha="${n(g.op * 100) / 100}"` : ''} android:pathData="${g.d}"/>`
    : `    <path android:strokeColor="${hex(g.stroke).toUpperCase()}" android:strokeWidth="${g.sw}" android:strokeLineCap="round"${g.op < 1 ? ` android:strokeAlpha="${n(g.op * 100) / 100}"` : ''} android:pathData="${g.d}"/>`);
  return `<?xml version="1.0" encoding="utf-8"?>\n<!-- ${esc(etiqueta)}. Generada junto con img/destinos de la web (misma ilustracion) -->\n<vector xmlns:android="http://schemas.android.com/apk/res/android"\n    android:width="400dp" android:height="240dp"\n    android:viewportWidth="400" android:viewportHeight="240">\n${lineas.join('\n')}\n</vector>\n`;
}
