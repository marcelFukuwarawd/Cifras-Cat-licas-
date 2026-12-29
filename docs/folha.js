// A música em uma folha A4, com a diagramação das folhas da pasta (igual à FolhaA4.kt do Android):
// título azul entre duas linhas, letra preta e cifras em vermelho escuro, diminuindo a letra até caber.
import { larguraArial, palavrasDoTexto, tomNoTitulo, tomTransposto, transpor } from './nucleo/CifrasCatolicas-web.mjs';

const LARGURA = 595, ALTURA = 842, MARGEM = 56, TOPO = 58, FIM = ALTURA - 42, UTIL = LARGURA - MARGEM * 2, VAO = 22;
const MAIOR = 12, MAIOR_SO_LETRA = 16, CONFORTAVEL = 9, MENOR = 4;
const PRETO = '#000000', VERMELHO = '#990000', AZUL = '#3d85c6', LINHA_AZUL = '#3c78d8';

const medir = (t, e) => e.mono ? t.length * 0.6 * e.corpo : larguraArial(t, e.corpo);
const soma = l => l.reduce((s, b) => s + b.altura, 0);

const novoTom = (c, semitons) => c.tom && semitons !== 0 && c.temAcordes ? tomTransposto(c.tom.indice, c.tom.menor, semitons).nome : null;
/** "Noite Feliz (C)" tocada em Ré vira "Noite Feliz (D)". */
function tituloNoTom(titulo, c, semitons) {
  const novo = novoTom(c, semitons);
  return novo && tomNoTitulo(titulo) ? titulo.replace(/\(\s*[A-G][#b♯♭]?m?\s*\)/, () => `(${novo})`) : titulo;
}
export const nomeSeguro = nome => nome.replace(/[\\/:*?"<>|]/g, '-') + '.pdf';
export function nomeDoArquivo(titulo, c, semitons) {
  const tom = tomNoTitulo(titulo) ? null : novoTom(c, semitons);
  return nomeSeguro(tituloNoTom(titulo, c, semitons) + (tom ? ` - tom ${tom}` : ''));
}

/** Tudo o que vai na folha: textos { t, x, y, corpo, cor, negrito, italico, mono } e traços { x1, x2, y }. */
function compor(tituloOriginal, c, semitons, soLetra) {
  const bemol = c.tom ? tomTransposto(c.tom.indice, c.tom.menor, semitons).bemol : semitons < 0;
  const mudar = a => transpor(a, semitons, bemol);
  let linhas = (soLetra ? c.linhasSoLetra() : c.linhas).filter(l => l && !l.repetida && l.tipo !== 'AUTOR'); // o refrão que o app repete na tela continua como "(Refrão)" no papel
  const momento = linhas[0]?.tipo === 'NOTA' ? linhas.shift() : null;
  while (linhas[0]?.tipo === 'VAZIA') linhas.shift();

  // O autor fica pequeno, à direita, logo abaixo do título, como nas folhas da pasta
  const autor = c.linhas.find(l => l.tipo === 'AUTOR')?.texto, INICIO = TOPO + 54 + (autor ? 12 : 0);

  /** Cada acorde começa exatamente sobre a sua sílaba; a letra só se afasta se dois acordes fossem se encostar. */
  function verso(palavras, temAcordes, letra, acorde, linha, max) {
    const folga = letra.corpo * 0.35, textos = [], alturaAcorde = temAcordes ? linha : 0;
    let x = 0, y = 0, fimAcorde = -folga, largura = 0;
    for (const palavra of palavras) {
      const posicionar = (inicio, fim) => {
        let px = inicio, direita = inicio;
        const xs = palavra.map(p => {
          if (p.acorde) { px = Math.max(px, fim + folga); fim = px + medir(mudar(p.acorde), acorde); direita = Math.max(direita, fim); }
          direita = Math.max(direita, px + medir(p.texto.trimEnd(), letra));
          const aqui = px;
          px += medir(p.texto, letra);
          return aqui;
        });
        return { xs, fim, direita };
      };
      let r = posicionar(x, fimAcorde);
      if (r.direita > max && x > 0) { y += alturaAcorde + linha; r = posicionar(0, -folga); }
      palavra.forEach((p, i) => {
        if (p.acorde) textos.push({ ...acorde, t: mudar(p.acorde), x: r.xs[i], y: y + acorde.corpo });
        if (p.texto.trim()) textos.push({ ...letra, t: p.texto.trimEnd(), x: r.xs[i], y: y + alturaAcorde + letra.corpo });
      });
      x = r.xs.at(-1) + medir(palavra.at(-1).texto, letra);
      fimAcorde = r.fim;
      largura = Math.max(largura, r.direita);
    }
    return { altura: y + alturaAcorde + linha, largura, textos };
  }

  function soAcordes(l, letra, acorde, linha, max) {
    const textos = [];
    let x = 0, y = 0, largura = 0;
    for (const { t, acorde: eh } of fichas(l)) {
      const e = eh ? acorde : letra, s = eh ? mudar(t) : t, w = medir(s, e);
      if (x > 0 && x + w > max) { x = 0; y += linha; }
      textos.push({ ...e, t: s, x, y: y + letra.corpo });
      x += w; largura = Math.max(largura, x); x += letra.corpo;
    }
    return { altura: y + linha, largura, textos };
  }

  function blocos(corpo, largura) {
    const letra = { corpo, cor: PRETO }, acorde = { corpo, cor: VERMELHO }, linha = corpo * 1.15;
    const solto = (t, e) => ({ altura: linha, largura: medir(t, e), textos: [{ ...e, t, x: 0, y: corpo }] });
    return linhas.map(l => {
      switch (l.tipo) {
        case 'VAZIA': return { altura: linha, largura: 0, textos: [], vazio: true };
        case 'SECAO': return solto(`(${l.texto})`, { ...acorde, negrito: true });
        case 'LETRA': return verso(l.palavras, l.acordes.length > 0, letra, acorde, linha, largura);
        case 'ACORDES': return soAcordes(l, letra, acorde, linha, largura);
        case 'NOTA': return verso(palavrasDoTexto(l.texto), false, letra, acorde, linha, largura);
        default: return solto(l.texto, { corpo: corpo * 0.8, cor: PRETO, mono: true });
      }
    });
  }

  function tentar(corpo, colunas, quebra) {
    const largura = (UTIL - VAO * (colunas - 1)) / colunas, altura = FIM - INICIO;
    const bs = blocos(corpo, quebra ? largura : Infinity);
    if (bs.some(b => b.largura > largura)) return null;
    const saida = [[]];
    // Estrofes inteiras; só divide a que não couber sozinha em uma coluna
    for (let i = 0; i < bs.length;) {
      let n = i;
      while (n < bs.length && !bs[n].vazio) n++;
      const estrofe = bs.slice(i, Math.max(n, i + 1));
      for (const p of soma(estrofe) > altura ? estrofe.map(b => [b]) : [estrofe]) {
        const vazia = p.every(b => b.vazio);
        if (soma(saida.at(-1)) + soma(p) > altura) {
          if (vazia) continue;
          if (saida.length === colunas) return null;
          saida.push([]);
        }
        if (saida.at(-1).length || !vazia) saida.at(-1).push(...p);
      }
      i += estrofe.length;
    }
    return { corpo, colunas: saida };
  }

  // Prefere uma coluna sem quebrar versos; se a letra ficar miúda, tenta quebrar versos ou usar duas colunas.
  let melhor = null;
  for (const [colunas, quebra] of [[1, false], [2, false], [1, true], [2, true]]) {
    for (let t = soLetra ? MAIOR_SO_LETRA : MAIOR; t >= MENOR && t > (melhor?.corpo ?? 0); t -= 0.25) {
      const a = tentar(t, colunas, quebra);
      if (a) { melhor = a; break; }
    }
    if ((melhor?.corpo ?? 0) >= CONFORTAVEL) break;
  }
  melhor ??= { corpo: MENOR, colunas: [blocos(MENOR, UTIL)] };

  const titulo = tituloNoTom(tituloOriginal, c, semitons), nome = { corpo: 15, cor: AZUL, negrito: true, italico: true };
  while (medir(titulo, nome) > UTIL) nome.corpo -= 0.5;
  const textos = [{ ...nome, t: titulo, x: (LARGURA - medir(titulo, nome)) / 2, y: TOPO + 24 }];
  if (momento) textos.push({ t: momento.texto, x: MARGEM, y: TOPO - 8, corpo: 10, cor: PRETO });
  if (autor) {
    const por = { corpo: 10, cor: PRETO };
    while (medir(autor, por) > UTIL) por.corpo -= 0.5;
    textos.push({ ...por, t: autor, x: LARGURA - MARGEM - medir(autor, por), y: TOPO + 50 });
  }
  const largura = (UTIL - VAO * (melhor.colunas.length - 1)) / melhor.colunas.length;
  melhor.colunas.forEach((coluna, i) => {
    let y = INICIO;
    for (const b of coluna) { for (const t of b.textos) textos.push({ ...t, x: t.x + MARGEM + i * (largura + VAO), y: t.y + y }); y += b.altura; }
  });
  return { textos, tracos: [TOPO, TOPO + 37].map(y => ({ x1: LARGURA / 2 - 165, x2: LARGURA / 2 + 165, y })), corpo: melhor.corpo, colunas: melhor.colunas.length };
}

/** Linha só de acordes separada em acordes e avisos ("2x"). Também usada na tela. */
export function fichas(l) {
  const saida = [];
  const texto = t => { if (t.trim()) saida.push({ t: t.trim(), acorde: false }); };
  let pos = 0;
  for (const a of l.acordes) { texto(l.texto.slice(pos, Math.max(a.coluna, pos))); saida.push({ t: a.texto, acorde: true }); pos = a.coluna + a.texto.length; }
  texto(l.texto.slice(pos));
  return saida;
}

export const folhaDe = (titulo, conteudo, semitons, soLetra = false) => conteudo.paginas.length ? { paginas: conteudo.paginas } : compor(titulo, conteudo.cifra, semitons, soLetra);

// ---- Impressão: a folha desenhada em SVG ----
const xml = t => t.replace(/[&<>"]/g, c => `&#${c.charCodeAt(0)};`);
export function paraImprimir(f) {
  if (f.paginas) return f.paginas.map(p => `<div class="a4"><img src="${p.url}" alt=""></div>`).join('');
  const textos = f.textos.map(t => `<text xml:space="preserve" transform="translate(${t.x.toFixed(2)} ${t.y.toFixed(2)})${t.italico ? ' skewX(-12)' : ''}" font-size="${t.corpo}" fill="${t.cor}"${t.negrito ? ` stroke="${t.cor}" stroke-width="${t.corpo / 28}"` : ''} font-family="${t.mono ? 'Courier New, monospace' : 'Arial, Helvetica, Liberation Sans, sans-serif'}">${xml(t.t)}</text>`);
  return `<div class="a4"><svg viewBox="0 0 ${LARGURA} ${ALTURA}">${f.tracos.map(l => `<path d="M${l.x1} ${l.y}H${l.x2}" stroke="${LINHA_AZUL}" stroke-width=".9"/>`).join('')}${textos.join('')}</svg></div>`;
}

// ---- PDF: fontes padrão (Helvetica tem as medidas da Arial), sem precisar embutir nada ----
const WIN = Object.fromEntries([...'€‚ƒ„…†‡ˆ‰Š‹ŒŽ‘’“”•–—˜™š›œžŸ'].map((c, i) => [c, [128, 130, 131, 132, 133, 134, 135, 136, 137, 138, 139, 140, 142, 145, 146, 147, 148, 149, 150, 151, 152, 153, 154, 155, 156, 158, 159][i]]));
const TROCAS = { '♯': '#', '♭': 'b', '‑': '-', '−': '-', '‐': '-', 'Δ': '7M', 'ø': 'ø' };
function hexa(t) {
  let s = '';
  for (const c of t.normalize('NFC')) for (const d of TROCAS[c] ?? c) { const n = WIN[d] ?? d.charCodeAt(0); s += (n < 256 ? n : 63).toString(16).padStart(2, '0'); }
  return `<${s}>`;
}
const cor = c => [1, 3, 5].map(i => (parseInt(c.slice(i, i + 2), 16) / 255).toFixed(3)).join(' ');

/** Um PDF só, com as folhas na ordem. */
export function gravarPdf(folhas, titulo) {
  const objetos = [], imagens = [];
  const novo = (dic, dados) => { objetos.push([dic, dados]); return objetos.length; };
  const info = hexa(titulo);
  novo('<< /Type /Catalog /Pages 2 0 R >>'); novo(''); // o objeto 2 é preenchido no fim
  const recursos = novo('');
  novo('<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>');
  novo('<< /Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding >>');
  const paginas = [];
  const pagina = desenho => {
    const c = novo(`<< /Length ${desenho.length} >>`, desenho);
    paginas.push(novo(`<< /Type /Page /Parent 2 0 R /MediaBox [0 0 ${LARGURA} ${ALTURA}] /Resources ${recursos} 0 R /Contents ${c} 0 R >>`));
  };
  for (const f of folhas) if (f.paginas) f.paginas.forEach(p => {
    const i = imagens.length;
    const bytes = atob(p.url.split(',')[1]);
    imagens.push(`/I${i} ${novo(`<< /Type /XObject /Subtype /Image /Width ${p.largura} /Height ${p.altura} /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length ${bytes.length} >>`, bytes)} 0 R`);
    const e = Math.min(LARGURA / p.largura, ALTURA / p.altura), w = p.largura * e, h = p.altura * e;
    pagina(`q ${w} 0 0 ${h} ${(LARGURA - w) / 2} ${ALTURA - h} cm /I${i} Do Q`);
  });
  else pagina([
    ...f.tracos.map(l => `${cor(LINHA_AZUL)} RG .9 w ${l.x1} ${ALTURA - l.y} m ${l.x2} ${ALTURA - l.y} l S`),
    ...f.textos.map(t => `BT /${t.mono ? 'F2' : 'F1'} ${t.corpo} Tf ${cor(t.cor)} rg ${t.negrito ? `${cor(t.cor)} RG ${(t.corpo / 28).toFixed(3)} w 2 Tr` : '0 Tr'} 1 0 ${t.italico ? 0.21 : 0} 1 ${t.x.toFixed(2)} ${(ALTURA - t.y).toFixed(2)} Tm ${hexa(t.t)} Tj ET`),
  ].join('\n'));
  objetos[1][0] = `<< /Type /Pages /Count ${paginas.length} /Kids [${paginas.map(p => `${p} 0 R`).join(' ')}] >>`;
  objetos[recursos - 1][0] = `<< /Font << /F1 4 0 R /F2 5 0 R >> /XObject << ${imagens.join(' ')} >> >>`;
  const ficha = novo(`<< /Title ${info} >>`);
  let s = '%PDF-1.4\n%\xE2\xE3\xCF\xD3\n';
  const onde = objetos.map(([dic, dados], i) => { const o = s.length; s += `${i + 1} 0 obj\n${dic}\n${dados === undefined ? '' : `stream\n${dados}\nendstream\n`}endobj\n`; return o; });
  const tabela = s.length;
  s += `xref\n0 ${objetos.length + 1}\n0000000000 65535 f \n${onde.map(o => `${String(o).padStart(10, '0')} 00000 n \n`).join('')}trailer\n<< /Size ${objetos.length + 1} /Root 1 0 R /Info ${ficha} 0 R >>\nstartxref\n${tabela}\n%%EOF\n`;
  return Uint8Array.from(s, c => c.charCodeAt(0));
}
