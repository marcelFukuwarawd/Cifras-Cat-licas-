// A pasta do Drive, a lista de músicas e o que é do usuário. Nenhuma letra é gravada no aparelho.
import { inflateSync } from './terceiros/fflate.js';
globalThis.descompactar = t => { const r = inflateSync(new Uint8Array(t.buffer, t.byteOffset, t.length)); return new Int8Array(r.buffer, r.byteOffset, r.length); };
const { chaveDe, ehDaBiblioteca, extrair, lerCifra, paraBusca, sugeridasPara, tituloDe } = await import('./nucleo/CifrasCatolicas-web.mjs');

export const ROTULO = { GOOGLE: 'Google Docs', PDF: 'PDF', WORD: 'Word', TEXTO: 'Texto' };
const API = 'https://www.googleapis.com/drive/v3/files';
const DOCX = 'application/vnd.openxmlformats-officedocument.wordprocessingml.document';
const DOCS = 'application/vnd.google-apps.document', PASTA = 'application/vnd.google-apps.folder';

const FECHADA = 'Não consegui abrir a pasta. No Google Drive, toque em Compartilhar e mude o acesso geral para “Qualquer pessoa com o link”.';
const ARQUIVO_FECHADO = 'O Google não liberou este arquivo. Confira se ele está compartilhado com “Qualquer pessoa com o link” e se o download é permitido.';
const ESPERAR = 'O Google pediu para esperar um pouco. Tente de novo em alguns minutos.';

/** Mensagem pronta para mostrar ao usuário. */
export class ErroDrive extends Error { constructor(m, chave = false) { super(m); this.chave = chave; } }

/** Código da pasta a partir do link copiado do Drive. */
export function idDoLink(texto) {
  const t = texto.trim();
  return /\/folders\/([\w-]{10,})/.exec(t)?.[1] ?? (/drive\.google\.com|#pasta=/.test(t) ? /[?&#](?:id|pasta)=([\w-]{10,})/.exec(t)?.[1] : null) ?? null;
}

async function pedir(endereco, fechado) {
  const r = await fetch(endereco, { cache: 'no-store', credentials: 'omit' });
  if (r.ok) return r;
  const motivo = JSON.stringify(await r.json().catch(() => ''));
  if (/API_KEY_INVALID|API key not valid|API_KEY_SERVICE_BLOCKED|unregistered callers|without established identity/i.test(motivo)) throw new ErroDrive('O Google não reconheceu a chave. Copie-a de novo no Google Cloud e cole aqui.', true);
  if (/REFERRER_BLOCKED|referer/i.test(motivo)) throw new ErroDrive(`A chave do Google não está liberada para este site. Nas restrições da chave, acrescente ${location.origin}/*`, true);
  if (/SERVICE_DISABLED|accessNotConfigured/i.test(motivo)) throw new ErroDrive('Falta ativar a “Google Drive API” no projeto da chave, no Google Cloud. Depois de ativar, espere alguns minutos.', true);
  if (r.status === 429 || /rateLimit|quota/i.test(motivo)) throw new ErroDrive(ESPERAR);
  if ([400, 401, 403, 404].includes(r.status)) throw new ErroDrive(fechado);
  throw new ErroDrive(`O Google Drive respondeu com erro ${r.status}. Tente de novo daqui a pouco.`);
}

const EH_WORD = /\.(docx?|odt|rtf)$/i, EH_TEXTO = /\.(txt|cho|chordpro|pro|crd)$/i;
function formato(nome, mime) {
  if (mime === DOCS) return EH_WORD.test(nome) ? 'WORD' : 'GOOGLE';
  if (mime.startsWith('application/vnd.google-apps')) return null;
  if (/\.pdf$/i.test(nome) || mime === 'application/pdf') return 'PDF';
  if (EH_WORD.test(nome) || /word|opendocument\.text|rtf/.test(mime)) return 'WORD';
  return EH_TEXTO.test(nome) || mime === 'text/plain' ? 'TEXTO' : null;
}

/** Músicas da pasta e das subpastas. Só os nomes: nenhum arquivo é baixado. */
async function listar(pasta, chave) {
  if (!chave) throw new ErroDrive('Falta a chave do Google. Toque em ⋮ e em “Pasta das músicas” para colocá-la.', true);
  const achadas = new Map(), vistas = new Set([pasta]);
  let fila = [pasta];
  while (fila.length) {
    const paginas = await Promise.all(fila.map(async id => {
      const itens = [];
      let token = '';
      do {
        const p = new URLSearchParams({ q: `'${id}' in parents and trashed = false`, fields: 'nextPageToken,files(id,name,mimeType,modifiedTime)', pageSize: '1000', supportsAllDrives: 'true', includeItemsFromAllDrives: 'true', key: chave });
        if (token) p.set('pageToken', token);
        const r = await (await pedir(`${API}?${p}`, FECHADA)).json();
        itens.push(...(r.files ?? []));
        token = r.nextPageToken;
      } while (token);
      return itens;
    }));
    fila = [];
    for (const i of paginas.flat()) {
      if (i.mimeType === PASTA) { if (!vistas.has(i.id)) { vistas.add(i.id); fila.push(i.id); } continue; }
      const f = formato(i.name, i.mimeType);
      if (f && ehDaBiblioteca(i.name)) achadas.set(i.id, { id: i.id, nome: i.name, formato: f, google: i.mimeType === DOCS, modificado: Date.parse(i.modifiedTime) || 0 });
    }
  }
  return [...achadas.values()];
}

async function baixar(m, chave) {
  const k = `key=${encodeURIComponent(chave)}`;
  const ler = async r => new Int8Array(await r.arrayBuffer());
  if (!m.google) return ler(await pedir(`${API}/${m.id}?alt=media&supportsAllDrives=true&${k}`, ARQUIVO_FECHADO));
  try { return await ler(await pedir(`${API}/${m.id}/export?mimeType=${encodeURIComponent(DOCX)}&${k}`, ARQUIVO_FECHADO)); } catch (e) {
    // Segundo caminho: o mesmo endereço público que o aplicativo do Android usa.
    try { return await ler(await pedir(`https://docs.google.com/document/d/${m.id}/export?format=docx`, ARQUIVO_FECHADO)); } catch { throw e; }
  }
}

function completar(m) {
  const titulo = tituloDe(m.nome), chave = chaveDe(titulo), l = chave[0] ?? '';
  return { ...m, titulo, chave, busca: paraBusca(titulo), sugeridas: sugeridasPara(m.nome), letra: l >= 'a' && l <= 'z' ? l.toUpperCase() : '#' };
}

/** As músicas mudaram de pasta. O código da nova vai cifrado, e a chave é o código da antiga: só quem já usa aquela pasta consegue ler. */
const MUDANCA = 'Vukb6cZ+wxLmTfF6e+B9CsIoRX0LwOVqCsmbMEBS/xjRgV5e8FQFJr8b1SQtSVq1Umn5b/F8qvU71G3TOw==';
async function pastaNova(antiga) {
  try {
    const d = Uint8Array.from(atob(MUDANCA), c => c.charCodeAt(0));
    const k = await crypto.subtle.importKey('raw', await crypto.subtle.digest('SHA-256', new TextEncoder().encode(antiga)), 'AES-GCM', false, ['decrypt']);
    return new TextDecoder().decode(await crypto.subtle.decrypt({ name: 'AES-GCM', iv: d.slice(0, 12) }, k, d.slice(12)));
  } catch { return null; } // outra pasta: nada a trocar
}

/** Quantas letras é preciso trocar, tirar ou pôr para ir de um texto ao outro. */
function distancia(a, b) {
  let linha = Array.from({ length: b.length + 1 }, (_, j) => j);
  for (let i = 1; i <= a.length; i++) {
    const nova = [i];
    for (let j = 1; j <= b.length; j++) nova[j] = Math.min(linha[j] + 1, nova[j - 1] + 1, linha[j - 1] + (a[i - 1] !== b[j - 1]));
    linha = nova;
  }
  return linha[b.length];
}

const guardado = (nome, padrao) => { try { return JSON.parse(localStorage.getItem(nome)) ?? padrao; } catch { return padrao; } };
const guardar = (nome, valor) => { try { localStorage.setItem(nome, JSON.stringify(valor)); } catch { /* sem espaço ou navegação privada */ } };

/** O endereço do aplicativo traz a pasta e a chave (#pasta=…&chave=…): é assim que ele já vem com elas. */
const doEndereco = new URLSearchParams(location.hash.slice(1));

class Biblioteca {
  musicas = guardado('lista', []).map(completar);
  pessoal = { pasta: null, chave: null, playlists: [], tons: {}, classes: {}, tamanhoLetra: 18, timbre: 'VIOLAO', ritmos: {}, soLetra: false, rolagens: {}, ...guardado('pessoal', {}) };
  andamento = { tipo: 'parado' };
  #ouvintes = new Set();
  #abertas = new Map();

  constructor() {
    const chave = doEndereco.get('chave'), pasta = doEndereco.get('pasta');
    const p = this.pessoal;
    // A pasta escolhida aqui vale mais que a do endereço; uma chave nova no endereço substitui a antiga.
    if (!p.pasta && pasta) p.pasta = pasta;
    if (chave && chave !== p.chaveDoEndereco) { p.chave = chave; p.chaveDoEndereco = chave; }
    if (chave || pasta) guardar('pessoal', p);
    this.mostrarNoEndereco();
  }

  /** Mantém o endereço pronto para "Adicionar à Tela de Início" ou para mandar a alguém. */
  mostrarNoEndereco() {
    const { pasta, chave } = this.pessoal;
    if (pasta || chave || /[#&]lista=/.test(location.hash)) history.replaceState(history.state, '', '#' + new URLSearchParams({ ...(pasta && { pasta }), ...(chave && { chave }) }));
  }

  ouvir(f) { this.#ouvintes.add(f); return () => this.#ouvintes.delete(f); }
  #avisar() { for (const f of [...this.#ouvintes]) f(); }
  #andar(a) { this.andamento = a; this.#avisar(); }

  mudar(alteracao) { this.pessoal = { ...this.pessoal, ...alteracao(this.pessoal) }; guardar('pessoal', this.pessoal); this.#avisar(); }
  criarPlaylist(nome, comMusica) {
    const p = { id: Date.now().toString(36) + Math.random().toString(36).slice(2, 8), nome: nome.trim(), musicas: comMusica ? [comMusica] : [] };
    this.mudar(x => ({ playlists: [...x.playlists, p] }));
    return p.id;
  }
  /** Guarda como playlist nova a que outra pessoa mandou, com os tons dela. Músicas que não estão na pasta ficam de fora. */
  receber(c) {
    const tem = new Set(this.musicas.map(m => m.id)), dela = c.musicas.filter(m => tem.has(m.id)), nomes = this.pessoal.playlists.map(p => p.nome);
    let nome = c.nome;
    for (let n = 2; nomes.includes(nome); n++) nome = `${c.nome} (${n})`;
    const id = this.criarPlaylist(nome);
    this.mudar(p => { const tons = { ...p.tons }; for (const m of dela) if (m.tom) tons[m.id] = m.tom; else delete tons[m.id]; return { tons }; });
    this.mudarPlaylist(id, () => ({ musicas: dela.map(m => m.id) }));
    return id;
  }
  mudarPlaylist(id, alteracao) { this.mudar(x => ({ playlists: x.playlists.map(p => p.id === id ? { ...p, ...alteracao(p) } : p) })); }
  apagarPlaylist(id) { this.mudar(x => ({ playlists: x.playlists.filter(p => p.id !== id) })); }

  /** As classificações de uma música: as do usuário ou, se ele não mexeu, as que já vêm prontas. */
  classesDe(m) { return this.pessoal.classes[m.id] ?? m.sugeridas; }
  /** Põe ou tira uma classificação da música. */
  classificar(m, classe) {
    const atuais = this.classesDe(m), novas = atuais.includes(classe) ? atuais.filter(c => c !== classe) : [...atuais, classe];
    const iguais = novas.length === m.sugeridas.length && novas.every(c => m.sugeridas.includes(c));
    this.mudar(p => { const classes = { ...p.classes }; if (iguais) delete classes[m.id]; else classes[m.id] = novas; return { classes }; });
  }

  /** Confere a pasta antes de guardá-la; lança ErroDrive se não servir. */
  async conectar(pasta, chave) {
    const antigas = this.musicas, lista = await listar(pasta, chave);
    const novo = pasta === this.pessoal.pasta ? {} : await this.#correspondentes(antigas, lista.map(completar), chave);
    this.#receber(lista);
    this.andamento = { tipo: 'parado' };
    const id = i => novo[i] ?? i, chaves = o => Object.fromEntries(Object.entries(o).map(([k, v]) => [id(k), v]));
    // Depois de uma troca, vale o que a pessoa escolher, até a pasta antiga.
    this.mudar(p => ({ pasta, chave, trocou: true, playlists: p.playlists.map(l => ({ ...l, musicas: [...new Set(l.musicas.map(id))] })), tons: chaves(p.tons), classes: chaves(p.classes), ritmos: chaves(p.ritmos), rolagens: chaves(p.rolagens) }));
    this.mostrarNoEndereco();
  }

  /**
   * Quando as músicas foram copiadas para outra pasta, diz qual é a cópia de cada uma que está em playlist ou tem tom, ritmo ou classificação:
   * a de mesmo nome. Se há mais de uma, ou o nome foi corrigido na cópia, compara as folhas.
   */
  async #correspondentes(antigas, novas, chave) {
    const { playlists, tons, classes, ritmos } = this.pessoal, porId = new Map(antigas.map(m => [m.id, m])), tem = new Set(novas.map(m => m.id)), novo = {};
    const folha = m => baixar(m, chave).then(d => montar(d, m.nome, m.titulo)).then(c => JSON.stringify(c.cifra.linhas.filter(l => l.texto.trim() || l.acordes.length))).catch(() => null);
    for (const id of new Set([...playlists.flatMap(p => p.musicas), ...Object.keys(tons), ...Object.keys(classes), ...Object.keys(ritmos)])) {
      const m = porId.get(id);
      if (!m || tem.has(id)) continue;
      const mesmas = novas.filter(n => n.busca === m.busca), perto = mesmas.length ? mesmas : novas.filter(n => distancia(n.busca, m.busca) <= 4);
      if (mesmas.length === 1) { novo[id] = mesmas[0].id; continue; }
      if (!perto.length) continue;
      const [original, ...copias] = await Promise.all([m, ...perto].map(folha));
      const i = original ? copias.indexOf(original) : -1;
      if (i >= 0) novo[id] = perto[i].id; else if (mesmas.length) novo[id] = mesmas[0].id;
    }
    return novo;
  }

  /** Relê a lista da pasta: músicas novas aparecem, as apagadas somem. */
  async atualizar() {
    const { pasta, chave } = this.pessoal;
    if (!pasta || (!chave && !this.musicas.length) || this.andamento.tipo === 'atualizando') return;
    this.#andar({ tipo: 'atualizando' });
    try {
      const nova = this.pessoal.trocou || !chave ? null : await pastaNova(pasta);
      if (nova && await this.conectar(nova, chave).then(() => true, () => false)) return;
      const lista = await listar(pasta, chave);
      if (pasta === this.pessoal.pasta) this.#receber(lista);
      this.#andar({ tipo: 'parado' });
    } catch (e) {
      this.#andar({ tipo: 'falhou', mensagem: e instanceof ErroDrive ? e.message : 'Sem conexão com o Google Drive. É preciso internet para abrir as músicas.' });
    }
  }

  #receber(lista) {
    // Uma lista vazia é quase sempre engano; não limpa a tela por causa dela.
    if (!lista.length) throw new ErroDrive('Não encontrei músicas em formato de texto nessa pasta.');
    this.musicas = lista.map(completar);
    this.#abertas.clear();
    guardar('lista', lista);
  }

  dispensarAviso() { if (this.andamento.tipo === 'falhou') this.#andar({ tipo: 'parado' }); }

  /** Busca o arquivo no Drive e monta a cifra. As últimas seis ficam só na memória. */
  async abrir(m) {
    const pronta = this.#abertas.get(m.id);
    if (pronta) { this.#abertas.delete(m.id); this.#abertas.set(m.id, pronta); return pronta; }
    const conteudo = await montar(await baixar(m, this.pessoal.chave), m.nome, m.titulo);
    this.#abertas.set(m.id, conteudo);
    if (this.#abertas.size > 6) this.#abertas.delete(this.#abertas.keys().next().value);
    return conteudo;
  }
}

/** { cifra, paginas }: paginas são imagens, usadas quando o PDF é escaneado. */
export async function montar(dados, nome, titulo) {
  if (String.fromCharCode(...dados.slice(0, 4)) !== '%PDF') return { cifra: lerCifra(extrair(nome, dados), titulo), paginas: [] };
  const { textoDoPdf, desenharPaginas } = await import('./leitor-pdf.js');
  const texto = await textoDoPdf(dados);
  const escaneado = (texto.match(/\p{L}/gu) ?? []).length < 20;
  return { cifra: lerCifra(texto, titulo), paginas: escaneado ? await desenharPaginas(dados) : [] };
}

export const PERIODOS = [['7 dias', 7], ['30 dias', 30], ['1 ano', 365]];
export const FILTRO = { ordem: 'NOME', decrescente: false, formatos: [], periodo: null };
export const ajustesAtivos = f => [f.ordem !== 'NOME' || f.decrescente, f.formatos.length > 0, f.periodo != null].filter(Boolean).length;

export function filtrar(musicas, f, busca = '', letra = null, comClasse = null) {
  const termos = paraBusca(busca).split(' ').filter(t => t.trim());
  const porNome = (a, b) => (a.letra === '#') - (b.letra === '#') || (a.chave < b.chave ? -1 : a.chave > b.chave ? 1 : 0);
  const base = f.ordem === 'NOME' ? porNome : (a, b) => a.modificado - b.modificado;
  const agora = Date.now();
  return musicas.filter(m => (!letra || m.letra === letra) && (!comClasse || comClasse(m)) && (!f.formatos.length || f.formatos.includes(m.formato)) &&
    (f.periodo == null || agora - m.modificado <= f.periodo * 86400000) && termos.every(t => m.busca.includes(t)))
    .sort((a, b) => (f.decrescente ? base(b, a) : base(a, b)) || porNome(a, b));
}

export const criarBiblioteca = () => new Biblioteca();
