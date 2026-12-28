// O desenho do acorde no violão, igual ao do Android. As posições e o som são calculados na hora.
import { formasDoAcorde, nomeDoAcorde } from './nucleo/CifrasCatolicas-web.mjs';

const CASAS = 4, NS = 'http://www.w3.org/2000/svg';
const lugar = f => f.temSolta ? 'Com cordas soltas' : `${f.pestana ? 'Pestana na' : 'Na'} ${f.casa}ª casa`;

/** Seis cordas e quatro casas, de pé, como nos livros: a corda grave fica à esquerda. */
function braco(f) {
  const x = i => 30 + 18 * i, casa = 34, topo = 26, y = c => topo + casa * (c - f.inicio + 0.5), raio = 9;
  const svg = document.createElementNS(NS, 'svg');
  svg.setAttribute('viewBox', '0 0 150 168'); svg.setAttribute('class', 'braco'); svg.setAttribute('role', 'img');
  svg.setAttribute('aria-label', f.casas.map((c, i) => `${6 - i}ª corda ${c < 0 ? 'não toca' : c === 0 ? 'solta' : `casa ${c}`}`).join(', '));
  const linha = (x1, y1, x2, y2, cor, w) => `<path d="M${x1} ${y1}L${x2} ${y2}" stroke="var(${cor})" stroke-width="${w}" stroke-linecap="round"/>`;
  const texto = (t, px, py, tam, cor, onde) => `<text x="${px}" y="${py + tam * 0.36}" font-size="${tam}" font-weight="700" text-anchor="${onde}" fill="var(${cor})">${t}</text>`;
  let s = '';
  for (let c = 0; c <= CASAS; c++) s += linha(x(0), topo + casa * c, x(5), topo + casa * c, '--contorno', 1);
  for (let i = 0; i < 6; i++) s += linha(x(i), topo, x(i), topo + casa * CASAS, '--suave', 2.2 - i * 0.25);
  s += f.inicio === 1 ? linha(x(0), topo, x(5), topo, '--texto', 5) : texto(`${f.inicio}ª`, x(0) - raio - 2, y(f.inicio), 14, '--texto', 'end');
  f.casas.forEach((c, i) => {
    if (c === 0) s += `<circle cx="${x(i)}" cy="11" r="5" fill="none" stroke="var(--texto)" stroke-width="1.8"/>`;
    if (c < 0) s += linha(x(i) - 5, 6, x(i) + 5, 16, '--suave', 1.8) + linha(x(i) + 5, 6, x(i) - 5, 16, '--suave', 1.8);
  });
  if (f.pestana) s += `<rect x="${x(f.pestana[0]) - raio}" y="${y(f.casa) - raio}" width="${x(f.pestana[1]) - x(f.pestana[0]) + raio * 2}" height="${raio * 2}" rx="${raio}" fill="var(--primaria)"/>`;
  f.casas.forEach((c, i) => {
    if (c <= 0) return;
    const naPestana = f.pestana && c === f.casa;
    if (!naPestana) s += `<circle cx="${x(i)}" cy="${y(c)}" r="${raio}" fill="var(--primaria)"/>`;
    if (!naPestana || i === f.pestana[0]) s += texto(f.dedos[i], x(i), y(c), 12, '--sobre-primaria', 'middle');
  });
  svg.innerHTML = s;
  return svg;
}

let audio, soando;
function parar() { try { soando?.stop(); } catch { /* já tinha acabado */ } soando = null; }
/** Toca o acorde. Sem isto, a chave lateral do iPhone no silencioso calaria o som; com o microfone em uso, não mexe. */
function tocar(f, ouvindo) {
  try {
    if (navigator.audioSession && !ouvindo) navigator.audioSession.type = 'playback';
    audio ??= new (window.AudioContext || window.webkitAudioContext)();
    if (audio.state !== 'running') audio.resume();
    parar();
    const som = f.som(audio.sampleRate), b = audio.createBuffer(1, som.length, audio.sampleRate);
    b.copyToChannel(Float32Array.from(som, v => v / 32768), 0);
    soando = audio.createBufferSource(); soando.buffer = b; soando.connect(audio.destination); soando.start();
  } catch { /* sem som, o desenho continua servindo */ }
}

/** Abre o desenho perto de onde a pessoa tocou ([onde]). As setas percorrem o braço. */
export function abrirAcorde({ h, botaoIcone, sobrepor }, acorde, onde, ouvindo) {
  const formas = formasDoAcorde(acorde);
  if (!formas.length) return;
  let atual = 0;
  const desenho = h('span'), nome = h('strong'), conta = h('small'), varias = formas.length > 1;
  const mostrar = passo => {
    atual = (atual + passo + formas.length) % formas.length;
    desenho.replaceChildren(braco(formas[atual])); nome.textContent = lugar(formas[atual]); conta.textContent = varias ? `${atual + 1} de ${formas.length}` : '';
  };
  mostrar(0);
  const { caixa } = sobrepor('acorde', () => [
    h('header', {}, h('h2', {}, nomeDoAcorde(acorde)), botaoIcone('tocar', 'Tocar o acorde', () => tocar(formas[atual], ouvindo))),
    h('div', {}, varias ? botaoIcone('esquerda', 'Posição anterior', () => mostrar(-1)) : h('span.icone'), desenho, varias ? botaoIcone('direita', 'Próxima posição', () => mostrar(1)) : h('span.icone')),
    nome, conta], () => { parar(); if (navigator.audioSession && !ouvindo) navigator.audioSession.type = 'auto'; });
  const r = caixa.getBoundingClientRect(), abaixo = onde.bottom + 8;
  caixa.style.left = `${Math.min(Math.max(8, (onde.left + onde.right - r.width) / 2), innerWidth - r.width - 8)}px`;
  caixa.style.top = `${abaixo + r.height <= innerHeight - 8 ? abaixo : Math.max(8, onde.top - r.height - 8)}px`;
}
