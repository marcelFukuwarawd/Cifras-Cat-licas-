// Lê a posição de cada caractere do PDF, como o aplicativo do Android faz com o PDFBox.
import * as pdfjs from './terceiros/pdf.min.mjs';
import { montarPdf } from './nucleo/CifrasCatolicas-web.mjs';
pdfjs.GlobalWorkerOptions.workerSrc = new URL('./terceiros/pdf.worker.min.mjs', import.meta.url).href;

const abrir = dados => pdfjs.getDocument({ data: new Uint8Array(dados), isEvalSupported: false }).promise;
const vezes = (a, b) => [a[0] * b[0] + a[2] * b[1], a[1] * b[0] + a[3] * b[1], a[0] * b[2] + a[2] * b[3], a[1] * b[2] + a[3] * b[3], a[0] * b[4] + a[2] * b[5] + a[4], a[1] * b[4] + a[3] * b[5] + a[5]];

async function glifos(pagina) {
  const { OPS } = pdfjs, saida = [];
  const ops = await pagina.getOperatorList();
  const inicial = pagina.getViewport({ scale: 1 }).transform; // já com o y para baixo
  let e = { ctm: inicial, corpo: 0, letra: 0, palavra: 0, escala: 1, entrelinha: 0, subida: 0 };
  const pilha = [];
  let linha = [1, 0, 0, 1, 0, 0], tm = linha;
  const mover = (x, y) => { linha = vezes(linha, [1, 0, 0, 1, x, y]); tm = linha; };
  ops.fnArray.forEach((fn, k) => {
    const a = ops.argsArray[k];
    switch (fn) {
      case OPS.save: pilha.push(e); e = { ...e }; break;
      case OPS.restore: if (pilha.length) e = pilha.pop(); break;
      case OPS.paintFormXObjectBegin: pilha.push(e); e = { ...e, ctm: a[0] ? vezes(e.ctm, a[0]) : e.ctm }; break;
      case OPS.paintFormXObjectEnd: if (pilha.length) e = pilha.pop(); break;
      case OPS.transform: e.ctm = vezes(e.ctm, a); break;
      case OPS.beginText: linha = tm = [1, 0, 0, 1, 0, 0]; break;
      case OPS.setTextMatrix: linha = tm = Array.from(a.length === 1 ? a[0] : a); break;
      case OPS.moveText: mover(a[0], a[1]); break;
      case OPS.setLeadingMoveText: e.entrelinha = -a[1]; mover(a[0], a[1]); break;
      case OPS.nextLine: mover(0, -e.entrelinha); break;
      case OPS.setLeading: e.entrelinha = -a[0]; break;
      case OPS.setCharSpacing: e.letra = a[0]; break;
      case OPS.setWordSpacing: e.palavra = a[0]; break;
      case OPS.setHScale: e.escala = a[0] / 100; break;
      case OPS.setTextRise: e.subida = a[0]; break;
      case OPS.setFont: e.corpo = a[1]; break;
      case OPS.showText:
        for (const g of a[0]) {
          if (typeof g === 'number') { tm = vezes(tm, [1, 0, 0, 1, -g / 1000 * e.corpo * e.escala, 0]); continue; }
          if (!g) continue;
          const m = vezes(e.ctm, vezes(tm, [1, 0, 0, 1, 0, e.subida]));
          const avanco = g.width / 1000 * e.corpo * e.escala;
          if (g.unicode) saida.push({ texto: g.unicode, x: m[4], y: m[5], largura: avanco * Math.hypot(m[0], m[1]), corpo: Math.abs(e.corpo) * Math.hypot(tm[0], tm[1]) });
          tm = vezes(tm, [1, 0, 0, 1, avanco + (e.letra + (g.isSpace ? e.palavra : 0)) * e.escala, 0]);
        }
    }
  });
  return saida;
}

export async function textoDoPdf(dados) {
  const doc = await abrir(dados), paginas = [];
  try { for (let i = 1; i <= doc.numPages; i++) paginas.push(await glifos(await doc.getPage(i))); } finally { doc.destroy(); }
  return montarPdf(paginas);
}

/** PDF escaneado: cada página vira uma imagem JPEG { url, largura, altura }. */
export async function desenharPaginas(dados) {
  const doc = await abrir(dados), saida = [];
  try {
    for (let i = 1; i <= Math.min(doc.numPages, 8); i++) {
      const p = await doc.getPage(i), v = p.getViewport({ scale: 1200 / p.getViewport({ scale: 1 }).width });
      const tela = document.createElement('canvas');
      tela.width = Math.round(v.width); tela.height = Math.round(v.height);
      await p.render({ canvasContext: tela.getContext('2d'), viewport: v, background: 'white' }).promise;
      saida.push({ url: tela.toDataURL('image/jpeg', 0.9), largura: tela.width, altura: tela.height });
    }
  } finally { doc.destroy(); }
  return saida;
}
