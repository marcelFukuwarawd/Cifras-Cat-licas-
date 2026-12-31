// As telas do aplicativo, iguais às do Android.
import { criarBiblioteca, ajustesAtivos, ErroDrive, FILTRO, filtrar, idDoLink, PERIODOS, ROTULO } from './dados.js';
import { escrita, FIM, hoje, INICIO, lerAno, lerLeituras, noCalendario, somarDias, somarMeses } from './liturgia.js';
import { compassoDaCifra, compassosDoKaraoke, enderecoYouTube, enderecoYouTubeMusic, lerPlaylist, linkDaPlaylist, mensagemDaPlaylist, SeguidorDaLetra, temKaraoke, timbresDoKaraoke, todasAsClasses, tomTransposto, transpor } from './nucleo/CifrasCatolicas-web.mjs';
import { fichas, folhaDe, gravarPdf, nomeDoArquivo, nomeSeguro, paraImprimir } from './folha.js';
import { ErroVoz, ouvirCanto } from './voz.js';
import { abrirAcorde } from './acorde.js';
import { tocarKaraoke } from './karaoke.js';

// Playlist mandada por outra pessoa, no link; lida antes que o endereço volte a mostrar a pasta
const chegou = lerPlaylist(location.hash);
const bib = criarBiblioteca();
const CLASSES = todasAsClasses();
const app = document.getElementById('app');

// ---- Montagem de elementos ----
function h(marca, props = {}, ...filhos) {
  const [nome, ...classes] = marca.split('.');
  const el = document.createElement(nome || 'div');
  if (classes.length) el.className = classes.join(' ');
  for (const [k, v] of Object.entries(props)) {
    if (v == null || v === false) continue;
    if (k.startsWith('on') && k.endsWith('capture')) el.addEventListener(k.slice(2, -7), v, true);
    else if (k.startsWith('on')) el.addEventListener(k.slice(2), v);
    else if (k === 'style') Object.assign(el.style, v);
    else if (k in el && typeof v !== 'string') el[k] = v;
    else el.setAttribute(k, v);
  }
  el.append(...filhos.flat(3).filter(f => f != null && f !== false));
  return el;
}

const ICONES = {
  mais: 'M19 13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z', menos: 'M19 13H5v-2h14v2z', voltar: 'M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z',
  direita: 'M8.59 16.59L13.17 12 8.59 7.41 10 6l6 6-6 6-1.41-1.41z', esquerda: 'M15.41 16.59L10.83 12l4.58-4.59L14 6l-6 6 6 6 1.41-1.41z',
  opcoes: 'M12 8c1.1 0 2-.9 2-2s-.9-2-2-2-2 .9-2 2 .9 2 2 2zm0 2c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm0 6c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2z',
  alca: 'M4 6.5h16v2H4zM4 11h16v2H4zM4 15.5h16v2H4z',
  lupa: 'M15.5 14h-.79l-.28-.27C15.41 12.59 16 11.11 16 9.5 16 5.91 13.09 3 9.5 3S3 5.91 3 9.5 5.91 16 9.5 16c1.61 0 3.09-.59 4.23-1.57l.27.28v.79l5 4.99L20.49 19l-4.99-5zm-6 0C7.01 14 5 11.99 5 9.5S7.01 5 9.5 5 14 7.01 14 9.5 11.99 14 9.5 14z',
  tocar: 'M8 5v14l11-7z', fechar: 'M19 6.41L17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z', visto: 'M9 16.17L4.83 12l-1.42 1.41L9 19 21 7l-1.41-1.41z',
  desfazer: 'M17.65 6.35C16.2 4.9 14.21 4 12 4c-4.42 0-7.99 3.58-7.99 8s3.57 8 7.99 8c3.73 0 6.84-2.55 7.73-6h-2.08c-.82 2.33-3.04 4-5.65 4-3.31 0-6-2.69-6-6s2.69-6 6-6c1.66 0 3.14.69 4.22 1.78L13 11h7V4l-2.35 2.35z',
  nota: 'M12 3v10.55c-.59-.34-1.27-.55-2-.55-2.21 0-4 1.79-4 4s1.79 4 4 4 4-1.79 4-4V7h4V3h-6z',
  playlist: 'M15 6H3v2h12V6zM15 10H3v2h12v-2zM3 16h8v-2H3v2zM17 6v8.18c-.31-.11-.65-.18-1-.18-1.66 0-3 1.34-3 3s1.34 3 3 3 3-1.34 3-3V8h3V6h-5z',
  playlistMais: 'M14 10H2v2h12v-2zM14 6H2v2h12V6zM18 14v-4h-2v4h-4v2h4v4h2v-4h4v-2h-4zM2 16h8v-2H2v2z', filtro: 'M10 18h4v-2h-4v2zM3 6v2h18V6H3zM6 13h12v-2H6v2z',
  microfone: 'M12 14c1.66 0 2.99-1.34 2.99-3L15 5c0-1.66-1.34-3-3-3S9 3.34 9 5v6c0 1.66 1.34 3 3 3zM17.3 11c0 3-2.54 5.1-5.3 5.1S6.7 14 6.7 11H5c0 3.41 2.72 6.23 6 6.72V21h2v-3.28c3.28-.48 6-3.3 6-6.72h-1.7z', parar: 'M6 6h12v12H6z',
  youtube: 'M5.5,5h13C20.4,5 22,6.6 22,8.5v7c0,1.9 -1.6,3.5 -3.5,3.5h-13C3.6,19 2,17.4 2,15.5v-7C2,6.6 3.6,5 5.5,5zM10,8.7v6.6l5.6,-3.3z',
  youtubeMusic: 'M12,2.5a9.5,9.5 0,1 0,0 19a9.5,9.5 0,1 0,0 -19zM12,6.3a5.7,5.7 0,1 1,0 11.4a5.7,5.7 0,1 1,0 -11.4zM12,7.6a4.4,4.4 0,1 0,0 8.8a4.4,4.4 0,1 0,0 -8.8zM10.5,9.5v5l4,-2.5z',
  rolagem: 'M3 5h10v2H3zM3 11h10v2H3zM3 17h10v2H3zM17 4h2v12.2l2.1-2.1 1.4 1.4L18 20l-4.5-4.5 1.4-1.4 2.1 2.1z',
  baixo: 'M7.41 8.59L12 13.17l4.59-4.58L18 10l-6 6-6-6z', cima: 'M7.41 15.41L12 10.83l4.59 4.58L18 14l-6-6-6 6z',
  liturgia: '<path fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" d="M6,5.5h12c1.1,0 2,0.9 2,2V18.5c0,1.1 -0.9,2 -2,2H6c-1.1,0 -2,-0.9 -2,-2V7.5C4,6.4 4.9,5.5 6,5.5zM8.2,3.3v3.7M15.8,3.3v3.7M12,10v7.5M9.3,12.5h5.4"/>',
};
const svg = (caixa, w, alt, dentro) => { const t = document.createElement('template'); t.innerHTML = `<svg viewBox="0 0 ${caixa}" width="${w}" height="${alt}" fill="currentColor" aria-hidden="true">${dentro}</svg>`; return t.content.firstChild; };
const PDF = '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round"><path stroke-width="1.8" d="M14.2 3H6.4C5.6 3 5 3.6 5 4.4v15.2C5 20.4 5.6 21 6.4 21h11.2c.8 0 1.4-.6 1.4-1.4V7.8z"/><path d="M11.7 10.2c.9 0 .6 2.3 0 3.8c-.7 1.8-2 3.5-2.9 3.4c-.9-.3 1-2.2 3.1-2.700c1.700-.4 3.800-.3 3.700 .5c-.2 .7-2.400-.2-3.500-1.500c-.9-1.100-1.200-3.500-.4-3.500z"/></g><path d="M13.8 2.6v5.6h5.6z"/>';
const ic = (nome, tam = 24) => svg('24 24', tam, tam, nome === 'pdf' ? PDF : ICONES[nome][0] === '<' ? ICONES[nome] : `<path fill-rule="evenodd" d="${ICONES[nome]}"/>`);
const cruz = () => svg('40 44', 25, 28, '<path fill="#D9A566" d="M18.3 17V9.300L16.300 6.800L20 3L23.700 6.800L21.700 9.300V17H28.500L31 15L35 18.700L31 22.400L28.500 20.400H21.700V34.700L23.700 37.200L20 41L16.300 37.200L18.300 34.700V20.400H11.500L9 22.400L5 18.700L9 15L11.500 17z"/><path fill="none" stroke="#CDB592" stroke-width=".8" stroke-linecap="round" d="M11 7.5L15.8 12.3M8.8 10.5L12.8 14.2M29 7.5L24.2 12.3M31.2 10.5L27.2 14.2M11 30L15.8 25.2M8.8 27L12.8 23.3M29 30L24.2 25.2M31.2 27L27.2 23.3"/>');

/** "Entrada, Comunhão", sempre na mesma ordem. */
const rotulos = classes => CLASSES.filter(c => classes.includes(c.id)).map(c => c.rotulo).join(', ');
const contar = (n, um, varios) => n === 1 ? `1 ${um}` : `${n} ${varios}`;
const normalizar = s => ((s + 5) % 12 + 12) % 12 - 5; // deslocamento mais curto: -5 a +6 semitons
const botaoIcone = (nome, rotulo, onclick, props = {}) => h('button.icone', { 'aria-label': rotulo, title: rotulo, onclick, ...props }, ic(nome));
const girando = (tam = 40) => h('span.girando', { style: { width: `${tam}px`, height: `${tam}px` } });
const barra = (titulo, voltar, acoes = [], sub) => h('header.barra', {}, voltar && botaoIcone('voltar', 'Voltar', voltar), h('div.titulo', {}, h('h1', {}, titulo), sub && h('small', {}, sub)), acoes);

function opcao(texto, escolhida, onclick) { return h('button.opcao' + (escolhida ? '.sim' : ''), { onclick, 'aria-pressed': String(!!escolhida) }, escolhida && ic('visto', 18), h('span', {}, texto)); }

function vazio(icone, titulo, texto, acao) { return h('div.vazio', {}, ic(icone, 48), h('h2', {}, titulo), h('p', {}, texto), acao); }

function itemMusica(m, detalhe, aoTocar, fim, classes, aoSegurar) {
  return h('div.item', {}, h('button.corpo', { onclick: aoTocar, ...(aoSegurar && segurar(aoSegurar)) },
    h('span.selo', {}, ic('nota')),
    h('span.nomes', {}, h('strong', {}, m.titulo), detalhe && h('small', {}, detalhe), classes && h('small.classes', {}, classes))), fim && h('span.fim', {}, fim));
}

/** Segurar o dedo (ou o botão direito do mouse). O toque que vem depois não conta. */
function segurar(acao) {
  let espera = null, x = 0, y = 0, feito = false;
  const largar = () => { clearTimeout(espera); espera = null; };
  const agora = () => { largar(); feito = true; acao(); };
  return {
    onpointerdown: e => { feito = false; x = e.clientX; y = e.clientY; largar(); if (e.pointerType !== 'mouse') espera = setTimeout(agora, 500); },
    onpointermove: e => { if (espera && Math.hypot(e.clientX - x, e.clientY - y) > 10) largar(); },
    onpointerup: largar, onpointercancel: largar,
    oncontextmenu: e => { e.preventDefault(); if (!feito) agora(); },
    onclickcapture: e => { if (feito) { feito = false; e.stopImmediatePropagation(); e.preventDefault(); } },
  };
}

function campoBusca(valor, aoMudar) {
  const limpar = botaoIcone('fechar', 'Limpar busca', () => { campo.value = ''; mudou(); campo.focus(); });
  const campo = h('input', { type: 'search', placeholder: 'Buscar música', 'aria-label': 'Buscar música', enterkeyhint: 'search', autocomplete: 'off', autocorrect: 'off', oninput: () => mudou(), onkeydown: e => { if (e.key === 'Enter') campo.blur(); } });
  const mudou = () => { limpar.hidden = !campo.value; aoMudar(campo.value); };
  campo.value = valor; limpar.hidden = !valor;
  return h('label.busca', {}, ic('lupa'), campo, limpar);
}

// ---- Janelas por cima da tela: folhas, diálogos e menus ----
const abertas = [];
function sobrepor(classe, conteudo, aoFechar) {
  const caixa = h('div.' + classe, { role: classe === 'menu' ? 'menu' : 'dialog' });
  const fundo = h('div.fundo.' + classe + '-fundo', { onclick: e => { if (e.target === fundo) fechar(); } }, caixa);
  let feita = false;
  const fechar = () => {
    if (feita) return;
    feita = true;
    abertas.splice(abertas.indexOf(fechar), 1);
    document.activeElement?.blur?.();
    fundo.classList.add('saindo');
    setTimeout(() => fundo.remove(), classe === 'menu' ? 0 : 180);
    aoFechar?.();
  };
  caixa.append(...[conteudo(fechar, caixa)].flat(4).filter(Boolean));
  abertas.push(fechar);
  document.body.append(fundo);
  return { fechar, caixa };
}

/** Folha que sobe de baixo; fecha tocando fora ou arrastando para baixo. [conteudo] é refeito a cada mudança. */
function folha(conteudo, aoFechar) {
  const miolo = h('div.miolo');
  const desenhar = () => { const y = miolo.scrollTop; miolo.replaceChildren(...[conteudo(() => s.fechar())].flat(4).filter(Boolean)); miolo.scrollTop = y; };
  let parar;
  const s = sobrepor('folha', () => [h('div.puxador'), miolo], () => { parar(); aoFechar?.(); });
  desenhar();
  parar = bib.ouvir(desenhar);
  let y0 = null, dy = 0;
  s.caixa.addEventListener('touchstart', e => { y0 = miolo.scrollTop <= 0 && !e.target.closest('input') ? e.touches[0].clientY : null; dy = 0; }, { passive: true });
  s.caixa.addEventListener('touchmove', e => {
    if (y0 == null) return;
    dy = Math.max(0, e.touches[0].clientY - y0);
    if (dy > 0 && miolo.scrollTop <= 0) { if (e.cancelable) e.preventDefault(); s.caixa.style.transition = 'none'; s.caixa.style.transform = `translateY(${dy}px)`; }
  }, { passive: false });
  s.caixa.addEventListener('touchend', () => { if (y0 == null) return; s.caixa.style.transition = s.caixa.style.transform = ''; if (dy > 90) s.fechar(); });
  return { ...s, desenhar };
}

function menu(botao, itens) {
  const r = botao.getBoundingClientRect();
  sobrepor('menu', (fechar, caixa) => {
    Object.assign(caixa.style, { right: `${Math.max(8, innerWidth - r.right)}px`, ...(r.bottom + itens.length * 48 + 24 > innerHeight ? { bottom: `${innerHeight - r.top}px` } : { top: `${r.bottom}px` }) });
    return itens.map(([texto, acao]) => h('button', { role: 'menuitem', onclick: () => { fechar(); acao(); } }, texto));
  });
}
const botaoMenu = (rotulo, itens) => h('button.icone', { 'aria-label': rotulo, title: rotulo, onclick: e => { e.stopPropagation(); menu(e.currentTarget, itens().filter(Boolean)); } }, ic('opcoes'));

const aviso = (titulo, texto) => sobrepor('dialogo', f => [h('h2', {}, titulo), h('p', {}, texto), h('div.botoes', {}, h('button.texto', { onclick: f }, 'Entendi'))]);
const chave = (texto, ligada, mudar, detalhe) => h('button.chave', { role: 'switch', 'aria-checked': String(!!ligada), onclick: () => mudar(!ligada) }, h('span', {}, texto, detalhe && h('small', {}, detalhe)), h('i'));
const confirmar = (titulo, texto, acao, feito) => sobrepor('dialogo', f => [h('h2', {}, titulo), h('p', {}, texto), h('div.botoes', {}, h('button.texto', { onclick: f }, 'Cancelar'), h('button.texto', { onclick: () => { f(); feito(); } }, acao))]);

function pedirNome(titulo, inicial, acao, feito) {
  const ok = h('button.texto', { type: 'submit', disabled: !inicial.trim() }, acao);
  const campo = h('input', { value: inicial, 'aria-label': 'Nome', autocapitalize: 'sentences', autocomplete: 'off', enterkeyhint: 'done', oninput: () => { ok.disabled = !campo.value.trim(); } });
  sobrepor('dialogo', f => h('form', { onsubmit: e => { e.preventDefault(); if (campo.value.trim()) { f(); feito(campo.value); } } },
    h('h2', {}, titulo), h('label.campo', {}, h('span', {}, 'Nome'), campo), h('div.botoes', {}, h('button.texto', { type: 'button', onclick: f }, 'Cancelar'), ok)));
  campo.focus(); campo.select();
}

let bilhete;
function dizer(texto) { bilhete?.remove(); bilhete = h('div.bilhete', { role: 'status' }, texto); document.body.append(bilhete); const b = bilhete; setTimeout(() => b.remove(), 3500); }

/** Folha para pôr ou tirar uma música das playlists, com a opção de criar uma nova. */
function folhaPlaylists(musica) {
  folha(() => [h('h2', {}, 'Adicionar à playlist'),
    h('button.linha.cor', { onclick: () => pedirNome('Nova playlist', '', 'Criar', n => bib.criarPlaylist(n, musica)) }, ic('mais'), h('span', {}, 'Nova playlist')),
    bib.pessoal.playlists.map(p => {
      const tem = p.musicas.includes(musica);
      return h('button.linha', { 'aria-pressed': String(tem), onclick: () => bib.mudarPlaylist(p.id, x => ({ musicas: tem ? x.musicas.filter(i => i !== musica) : [...x.musicas, musica] })) }, ic('playlist'), h('span', {}, p.nome), tem && h('span.marca', {}, ic('visto')));
    })]);
}

/** Folha para marcar em que momentos a música é usada; dá para marcar vários. */
function folhaClasses(m) {
  folha(() => { const suas = bib.classesDe(m); return [h('h2', {}, 'Classificar'), h('p.suave', {}, m.titulo), h('div.grupo', {}, CLASSES.map(c => opcao(c.rotulo, suas.includes(c.id), () => bib.classificar(m, c.id))))]; });
}

// ---- Navegação: pilha de telas. As de baixo continuam montadas, com a rolagem onde estava. ----
const pilha = [];
function empilhar(criar, trocando) {
  const tela = criar();
  if (trocando) { const t = pilha.pop(); t.aoSair?.(); t.el.remove(); } else if (pilha.length) { pilha.at(-1).el.inert = true; history.pushState({}, '', location.href); }
  pilha.push(tela);
  app.append(tela.el);
  tela.aoEntrar?.();
}
const voltar = () => { if (pilha.length > 1) history.back(); };
addEventListener('popstate', () => {
  const veio = lerPlaylist(location.hash);
  if (veio) { bib.mostrarNoEndereco(); receberPlaylist(veio); return; } // tocaram num link com o aplicativo aberto
  bib.mostrarNoEndereco(); // a tela de baixo pode ter guardado um endereço antigo
  // Voltar primeiro fecha o que estiver aberto por cima, como no Android.
  if (abertas.length) { abertas.at(-1)(); if (pilha.length > 1) history.pushState({}, '', location.href); return; }
  if (pilha.length < 2) return;
  if (pilha.at(-1).aoVoltar?.()) { history.pushState({}, '', location.href); return; }
  const t = pilha.pop();
  t.aoSair?.(); t.el.remove();
  pilha.at(-1).el.inert = false;
});
bib.ouvir(() => { for (const t of [...pilha]) t.atualizar?.(); });

// ---- Tela inicial ----
let filtroGuardado = { ...FILTRO }; // ordem e filtros valem enquanto o app está aberto

function telaInicio() {
  let aba = 0, busca = '', letra = null, classe = null;
  const titulo = h('h1.marca'), avisos = h('div'), corpo = h('div.corpo-tela'), flutuante = h('button.flutuante', { onclick: () => pedirNome('Nova playlist', '', 'Criar', n => empilhar(() => telaPlaylist(bib.criarPlaylist(n)))) }, ic('mais'), 'Nova playlist');
  const abas = ['Músicas', 'Playlists', 'Liturgia'].map((t, i) => h('button', { onclick: () => { if (aba !== i) { aba = i; tudo(); } } }, h('i', {}, ic(['nota', 'playlist', 'liturgia'][i])), t));
  const el = h('section.tela', {},
    h('header.barra', {}, h('div.titulo', {}, titulo), botaoMenu('Mais opções', () => [bib.pessoal.pasta && ['Atualizar agora', () => bib.atualizar()], ['Pasta das músicas', () => empilhar(telaConectar)]])),
    avisos, corpo, flutuante, h('nav.abas', {}, abas));

  // Partes da lista de músicas
  const letras = h('div.letras'), momentos = h('div.letras.momentos'), calendario = telaCalendario(), lista = h('div.itens'), contador = h('div.contador'), bolinha = h('span.bolinha');
  const roda = h('div.puxar', {}, girando(24)), rolagem = h('div.rolagem', {}, contador, lista);
  const busca_ = campoBusca('', t => { busca = t; mostrar(true); });
  const painel = h('div.painel', {}, h('div.topo', {}, busca_, h('span.com-bolinha', {}, botaoIcone('filtro', 'Ordenar e filtrar', () => folhaFiltros(() => mostrar(true))), bolinha)), letras, momentos, h('div.area', {}, roda, rolagem));
  puxarParaAtualizar(rolagem, roda, () => bib.atualizar());

  function mostrar(doComeco) {
    const n = ajustesAtivos(filtroGuardado);
    bolinha.textContent = n; bolinha.hidden = !n;
    const x = letras.scrollLeft;
    letras.replaceChildren(opcao('Todas', !letra, () => { letra = null; mostrar(true); }),
      ...[...new Set(bib.musicas.map(m => m.letra))].sort((a, b) => (a === '#') - (b === '#') || (a < b ? -1 : 1)).map(l => opcao(l, letra === l, () => { letra = letra === l ? null : l; mostrar(true); })));
    letras.scrollLeft = x;
    const xm = momentos.scrollLeft;
    momentos.replaceChildren(...CLASSES.map(c => opcao(c.rotulo, classe === c.id, () => { classe = classe === c.id ? null : c.id; mostrar(true); })));
    momentos.scrollLeft = xm;
    const daClasse = m => bib.classesDe(m).includes(classe), achadas = filtrar(bib.musicas, filtroGuardado, busca, letra, classe && daClasse);
    contador.replaceChildren(contar(achadas.length, 'música', 'músicas'), chaveSoLetra());
    lista.replaceChildren(...(!achadas.length && bib.musicas.length
      ? [vazio('filtro', 'Nada encontrado', classe && !bib.musicas.some(daClasse) ? `Nenhuma música classificada como ${CLASSES.find(c => c.id === classe).rotulo} ainda. Segure o dedo em uma música da lista para classificar.` : 'Tente outra palavra ou limpe os filtros.', h('button.texto', { onclick: () => { const c = busca_.querySelector('input'); c.value = ''; busca_.querySelector('button').hidden = true; busca = ''; letra = classe = null; filtroGuardado = { ...FILTRO }; mostrar(true); } }, 'Limpar tudo'))]
      : achadas.map(m => itemMusica(m, '', () => empilhar(() => telaMusica(m.id, null)), ic('direita'), rotulos(bib.classesDe(m)), () => folhaClasses(m)))));
    if (doComeco) rolagem.scrollTop = 0;
  }

  let vistas = null, classificadas = null, soLetra = null, andando = null;
  function atualizar() {
    const a = bib.andamento;
    if (a !== andando) {
      andando = a;
      avisos.replaceChildren(...(a.tipo === 'falhou' ? [h('div.aviso', { role: 'alert' }, h('span', {}, a.mensagem), botaoIcone('fechar', 'Dispensar aviso', () => bib.dispensarAviso()))] : []));
      roda.classList.toggle('ativa', a.tipo === 'atualizando');
    }
    if (aba === 2) { if (corpo.firstChild !== calendario.el) { corpo.replaceChildren(calendario.el); calendario.mostrar(); } return; }
    if (aba === 1) return corpo.replaceChildren(playlists());
    if (!bib.pessoal.pasta) return corpo.replaceChildren(vazio('nota', 'Escolha sua pasta', 'Cole o link da pasta do Google Drive onde estão as músicas. É uma vez só, e as letras são lidas direto de lá.', h('button.cheio', { onclick: () => empilhar(telaConectar) }, 'Colar link da pasta')));
    if (!bib.pessoal.chave && !bib.musicas.length) return corpo.replaceChildren(vazio('nota', 'Falta a chave do Google', 'É ela que deixa o navegador ver a lista da sua pasta. É uma vez só.', h('button.cheio', { onclick: () => empilhar(telaConectar) }, 'Colocar a chave')));
    if (corpo.firstChild !== painel) corpo.replaceChildren(painel);
    if (vistas !== bib.musicas || classificadas !== bib.pessoal.classes || soLetra !== bib.pessoal.soLetra) { soLetra = bib.pessoal.soLetra; vistas = bib.musicas; classificadas = bib.pessoal.classes; mostrar(false); }
  }
  function playlists() {
    const existentes = new Set(bib.musicas.map(m => m.id));
    const receber = h('button.contorno', { onclick: colarPlaylist }, 'Receber playlist do WhatsApp');
    if (!bib.pessoal.playlists.length) return vazio('playlist', 'Nenhuma playlist ainda', 'Monte o repertório da missa ou do ensaio e toque uma música depois da outra.', receber);
    return h('div.rolagem.playlists', {}, h('div.contador', {}, contar(bib.pessoal.playlists.length, 'playlist', 'playlists'), chaveSoLetra()), bib.pessoal.playlists.map(p => h('button.cartao', { onclick: () => empilhar(() => telaPlaylist(p.id)) }, ic('playlist'), h('span', {}, h('strong', {}, p.nome), h('small', {}, contar(p.musicas.filter(i => existentes.has(i)).length, 'música', 'músicas'))))), receber);
  }
  function tudo() {
    titulo.replaceChildren(['Cifras Católicas', 'Playlists', 'Liturgia'][aba], ...(aba ? [] : [cruz()]));
    abas.forEach((b, i) => { b.className = aba === i ? 'sim' : ''; b.setAttribute('aria-current', aba === i ? 'page' : 'false'); });
    flutuante.hidden = aba !== 1;
    const y = rolagem.scrollTop;
    atualizar();
    if (aba === 0) rolagem.scrollTop = y || rolagem.guardado || 0; else rolagem.guardado = y;
  }
  tudo();
  return { el, atualizar };
}

// ---- Liturgia ----
const corDe = c => '.cor-' + c.toLowerCase();
const maiuscula = t => t[0].toUpperCase() + t.slice(1);
const bolinha = c => h('i.cor' + corDe(c));

/** Calendário do ano litúrgico, com a cor de cada dia, e as celebrações do mês. */
function telaCalendario() {
  let mes = null;
  const el = h('div.rolagem.calendario');
  async function mostrar(novo) {
    const agora = hoje(), limitar = m => m < INICIO ? INICIO : m > FIM ? FIM : m;
    const este = mes = limitar(novo ?? mes ?? agora.slice(0, 7));
    let ano;
    try { ano = await lerAno(este.slice(0, 4)); } catch { if (este === mes) el.replaceChildren(vazio('liturgia', 'Não consegui abrir o calendário', 'Confira a internet e tente de novo.', h('button.cheio', { onclick: () => mostrar() }, 'Tentar de novo'))); return; }
    if (este !== mes) return;
    const dias = [...ano.values()].filter(d => d.data.startsWith(este)), vagos = new Date(`${este}-01T12:00:00Z`).getUTCDay();
    const abrir = d => empilhar(() => telaMissa(d.data));
    const cores = [...new Map(dias.map(d => [d.ordemDaCor, d.cor])).entries()].sort((a, b) => a[0] - b[0]);
    el.replaceChildren(
      h('div.mes', {}, botaoIcone('esquerda', 'Mês anterior', () => mostrar(somarMeses(este, -1)), { disabled: este === INICIO }),
        h('button', { title: 'Voltar para hoje', onclick: () => mostrar(hoje().slice(0, 7)) }, maiuscula(escrita(`${este}-01`, { month: 'long' })) + ' ' + este.slice(0, 4)),
        botaoIcone('direita', 'Próximo mês', () => mostrar(somarMeses(este, 1)), { disabled: este === FIM })),
      h('div.dias', {}, ['Dom', 'Seg', 'Ter', 'Qua', 'Qui', 'Sex', 'Sáb'].map(t => h('small', {}, t)),
        dias.map((d, i) => h('button' + corDe(d.cor) + (d.data === agora ? '.hoje' : '') + (d.destaque ? '.forte' : ''), {
          style: i === 0 ? { gridColumnStart: String(vagos + 1) } : null, onclick: () => abrir(d), 'aria-label': `${d.dia}, ${d.nome}, ${d.cor}` + (d.data === agora ? ', hoje' : '') }, h('b.cor', {}, d.dia)))),
      h('div.legenda', {}, cores.map(([, c]) => h('span', {}, bolinha(c), c))),
      h('h2', {}, 'Celebrações em destaque'),
      ...dias.filter(d => d.destaque).map(d => h('button.celebracao', { onclick: () => abrir(d) }, h('time', {}, `${d.data.slice(8)}/${d.data.slice(5, 7)}`), bolinha(d.cor),
        h('span', {}, h('strong', {}, d.nome), h('small', {}, `${d.tempo} • Ano ${d.anoLiturgico}`)), ic('direita'))));
    if (novo) el.scrollTop = 0;
  }
  return { el, mostrar: () => mostrar() };
}

/** Número de versículo colado na palavra: "12Vós sois". A letra só é do número antes de maiúscula: "3bNinguém", mas "16mas". */
const VERSICULO = /(?<!\d)\d{1,3}(?:[a-d](?=[\p{Lu}“"‘])|(?=[\p{L}“"‘—]))/gu;
function comVersiculos(texto) {
  const partes = [];
  let fim = 0;
  for (const v of texto.matchAll(VERSICULO)) { partes.push(texto.slice(fim, v.index), h('sup', {}, v[0] + ' ')); fim = v.index + v[0].length; }
  return [...partes, texto.slice(fim)];
}

/** A Missa de um dia: leituras e, em cada momento, sugestões das músicas da pasta. */
function telaMissa(data) {
  let leituras = { tipo: 'lendo' }, dia = null, viva = true;
  const todas = new Set(), lidas = new Set(); // seções e leituras abertas
  const topo = h('div'), area = h('div.rolagem.missa'), el = h('section.tela', {}, topo, h('div.corpo-tela', {}, area));

  async function ir(nova) {
    data = nova; dia = null; todas.clear(); lidas.clear();
    topo.replaceChildren(barra(maiuscula(escrita(data, { weekday: 'long' })), voltar, [['esquerda', 'Dia anterior', -1], ['direita', 'Próximo dia', 1]].map(([i, t, n]) =>
      botaoIcone(i, t, () => ir(somarDias(data, n)), { disabled: !noCalendario(somarDias(data, n)) })), escrita(data, { day: 'numeric', month: 'long', year: 'numeric' })));
    area.scrollTop = 0;
    buscar();
    try { const d = (await lerAno(nova.slice(0, 4))).get(nova); if (data === nova) { dia = d; desenhar(); } }
    catch { if (data === nova) area.replaceChildren(vazio('liturgia', 'Não consegui abrir o calendário', 'Confira a internet e tente de novo.', h('button.cheio', { onclick: () => ir(nova) }, 'Tentar de novo'))); }
  }
  async function buscar() {
    const esta = data;
    leituras = { tipo: 'lendo' }; desenhar();
    let r;
    try { const l = await lerLeituras(esta); r = l ? { tipo: 'pronto', l } : { tipo: 'sem' }; } catch { r = { tipo: 'falhou' }; }
    if (viva && data === esta) { leituras = r; desenhar(); }
  }

  const alternar = (conjunto, k) => { if (!conjunto.delete(k)) conjunto.add(k); desenhar(); };
  const secao = (titulo, ...dentro) => h('section', {}, h('h2', {}, titulo), dentro);
  function sugestoes(m) {
    const l = leituras.l, textos = l ? [l.EVANGELHO[0]?.texto, l.SALMO[0]?.refrao, l.PRIMEIRA[0]?.texto, l.SEGUNDA[0]?.texto].map(t => t ?? '') : [];
    const ids = dia.sugerir(m.classe, bib.musicas, bib.musicas.map(x => [...bib.classesDe(x)]), textos), porId = new Map(bib.musicas.map(x => [x.id, x]));
    const aberta = todas.has(m.id), lista = ids.map(i => porId.get(i));
    return secao(m.rotulo, m.id === 'ACLAMACAO' && dia.semAleluia && h('p', {}, 'Neste dia não se canta o Aleluia.'),
      !lista.length && h('p', {}, 'Nenhuma música da sua pasta com esta classificação para este dia.'),
      (aberta ? lista : lista.slice(0, 3)).map(x => h('button.sugestao', { onclick: () => empilhar(() => telaMusica(x.id, null)) }, ic('nota', 20), h('span', {}, x.titulo), ic('direita'))),
      lista.length > 3 && h('button.texto', { onclick: () => alternar(todas, m.id) }, aberta ? 'Ver menos' : `Ver mais ${lista.length - 3}`));
  }
  function leitura(l, k) {
    const aberta = lidas.has(k);
    return h('button.leitura', { 'aria-expanded': String(aberta), onclick: () => alternar(lidas, k) },
      h('div', {}, h('strong', {}, [l.tipo, l.referencia].filter(t => t.trim()).join(': ') || l.titulo), ic(aberta ? 'cima' : 'baixo')),
      l.refrao.trim() ? h('b', {}, l.refrao.trim()) : l.referencia.trim() && l.titulo.trim() && h('small', {}, l.titulo),
      aberta && h('p', {}, comVersiculos(l.texto)));
  }
  const semLeituras = () => leituras.tipo === 'lendo' ? h('p.lendo', {}, girando(20), 'Buscando as leituras')
    : leituras.tipo === 'sem' ? h('p', {}, 'As leituras deste dia ainda não foram publicadas na internet.')
      : [h('p', {}, 'Não consegui buscar as leituras. Confira a internet e tente de novo.'), h('button.cheio', { onclick: buscar }, 'Tentar de novo')];

  function desenhar() {
    if (!dia) return area.replaceChildren(h('div.vazio', {}, girando()));
    const y = area.scrollTop;
    area.replaceChildren(
      h('header.cor' + corDe(dia.cor), {}, h('h2', {}, dia.nome), h('p', {}, [dia.tempo, `Ano ${dia.anoLiturgico}`, dia.grau, `Cor: ${dia.cor.toLowerCase()}`].filter(Boolean).join(' • ')),
        dia.facultativas.length > 0 && h('small', {}, `Memória facultativa: ${dia.facultativas.join('; ')}`)),
      ...dia.momentos.flatMap(m => {
        if (m.classe) return [sugestoes(m), m.id === 'PERDAO' && dia.domingoSemGloria && h('p', {}, 'Neste domingo não se canta o Glória.')];
        if (leituras.tipo !== 'pronto') return m.id === 'PRIMEIRA' ? [secao('Leituras', semLeituras())] : [];
        const l = leituras.l[m.id];
        return l.length ? [secao(m.rotulo, l.map((x, i) => leitura(x, m.id + i)))] : [];
      }).filter(Boolean),
      h('small.fonte', {}, 'Leituras do serviço Liturgia Diária. As músicas são sugestões tiradas da sua pasta, pela classificação, pelo tempo litúrgico e pelos temas das leituras.'));
    area.scrollTop = y;
  }
  return { el, aoEntrar: () => ir(data), aoSair() { viva = false; }, atualizar: () => { if (dia) desenhar(); } };
}

/** Puxar a lista para baixo relê a pasta. */
function puxarParaAtualizar(area, roda, acao) {
  let y0 = null, d = 0;
  area.addEventListener('touchstart', e => { y0 = area.scrollTop <= 0 ? e.touches[0].clientY : null; d = 0; }, { passive: true });
  area.addEventListener('touchmove', e => {
    if (y0 == null) return;
    d = area.scrollTop <= 0 ? Math.min(110, Math.max(0, e.touches[0].clientY - y0) / 2) : 0;
    if (d > 0 && e.cancelable) e.preventDefault();
    roda.style.transform = d ? `translate(-50%, ${d - 44}px) rotate(${d * 4}deg)` : '';
  }, { passive: false });
  const fim = () => { if (y0 == null) return; y0 = null; roda.style.transform = ''; if (d > 60) acao(); d = 0; };
  area.addEventListener('touchend', fim); area.addEventListener('touchcancel', () => { d = 0; fim(); });
}

function folhaFiltros(mudou) {
  const s = folha(() => {
    const f = filtroGuardado, mudar = x => { filtroGuardado = { ...filtroGuardado, ...x }; s.desenhar(); mudou(); };
    const grupo = (t, ...ops) => [h('h3', {}, t), h('div.grupo', {}, ops)];
    const [cresce, decresce] = f.ordem === 'NOME' ? ['A a Z', 'Z a A'] : ['Mais antigas primeiro', 'Mais recentes primeiro'];
    return [h('div.cabeca', {}, h('h2', {}, 'Ordenar e filtrar'), h('button.texto', { disabled: !ajustesAtivos(f), onclick: () => mudar(FILTRO) }, 'Limpar')),
      grupo('Ordenar por', [['NOME', 'Nome'], ['MODIFICADO', 'Última edição']].map(([o, t]) => opcao(t, f.ordem === o, () => mudar({ ordem: o, decrescente: o !== 'NOME' })))),
      grupo('Direção', opcao(cresce, !f.decrescente, () => mudar({ decrescente: false })), opcao(decresce, f.decrescente, () => mudar({ decrescente: true }))),
      grupo('Editadas nos últimos', PERIODOS.map(([t, d]) => opcao(t, f.periodo === d, () => mudar({ periodo: f.periodo === d ? null : d })))),
      grupo('Formato', Object.entries(ROTULO).map(([k, t]) => opcao(t, f.formatos.includes(k), () => mudar({ formatos: f.formatos.includes(k) ? f.formatos.filter(x => x !== k) : [...f.formatos, k] }))))];
  });
}

// ---- Pasta das músicas ----
function telaConectar() {
  let ocupado = false, pedeChave = !bib.pessoal.chave;
  const erro = h('small.erro', { role: 'alert' }), erroChave = h('small.erro', { role: 'alert' });
  const campo = (rotulo, valor, e) => h('input', { value: valor, 'aria-label': rotulo, autocomplete: 'off', autocapitalize: 'off', autocorrect: 'off', spellcheck: 'false', oninput: () => { e.textContent = ''; estado(); } });
  const link = campo('Link da pasta', bib.pessoal.pasta ? `https://drive.google.com/drive/folders/${bib.pessoal.pasta}` : '', erro);
  const chave = campo('Chave do Google', bib.pessoal.chave ?? '', erroChave);
  const usar = h('button.cheio', { onclick: conectar });
  const passo = (n, titulo, texto, ...acao) => h('div.passo', {}, h('b', {}, n), h('div', {}, h('h2', {}, titulo), h('p', {}, texto), acao));
  const caixa = (rotulo, c, e) => [h('label.campo', {}, h('span', {}, rotulo), c), e];
  const terceiro = passo('3', 'Cole a chave do Google', 'É uma chave gratuita, criada uma vez só no Google Cloud, com a “Google Drive API” ativada. Ela só permite ler o que já está liberado pelo link.',
    h('a.contorno', { href: 'https://console.cloud.google.com/apis/library/drive.googleapis.com', target: '_blank', rel: 'noopener' }, 'Abrir o Google Cloud'), caixa('Chave do Google', chave, erroChave));
  const segundo = passo('2', 'Copie o link e cole aqui', 'Na mesma tela, toque em Copiar link. O aplicativo só lê a pasta: nunca altera nada nela.', caixa('Link da pasta', link, erro));

  function estado() {
    terceiro.hidden = !pedeChave;
    const lugar = pedeChave ? terceiro : segundo;
    if (!lugar.contains(usar)) lugar.lastChild.append(usar);
    usar.disabled = ocupado || !link.value.trim() || (pedeChave && !chave.value.trim());
    usar.replaceChildren(...(ocupado ? [girando(16), 'Conferindo a pasta'] : ['Usar esta pasta']));
  }
  async function conectar() {
    const pasta = idDoLink(link.value);
    if (!pasta) { erro.textContent = 'Esse não é o link de uma pasta. Ele deve começar com https://drive.google.com/drive/folders/'; return; }
    ocupado = true; erro.textContent = erroChave.textContent = ''; estado();
    try {
      await bib.conectar(pasta, chave.value.trim());
      ocupado = false;
      if (pilha.at(-1) === tela) voltar();
    } catch (e) {
      ocupado = false;
      if (e.chave) pedeChave = true;
      (e.chave ? erroChave : erro).textContent = e instanceof ErroDrive ? e.message : 'Não consegui falar com o Google. Confira a internet e tente de novo.';
    }
    estado();
  }
  const tela = { el: h('section.tela', {}, barra('Pasta das músicas', voltar), h('div.rolagem.passos', {},
    passo('1', 'Libere a pasta no Google Drive', 'Na pasta das músicas, toque em Compartilhar (ou Gerenciar acesso) e mude o acesso geral para “Qualquer pessoa com o link”, como Leitor.',
      h('a.contorno', { href: 'https://drive.google.com/drive/my-drive', target: '_blank', rel: 'noopener' }, 'Abrir o Google Drive')), segundo, terceiro)) };
  estado();
  return tela;
}

// ---- Playlist ----
/** Alça para levar uma linha da lista a outro lugar. [soltou] recebe de onde saiu e aonde chegou; [levando] avisa quando começa e termina. */
function alca(rotulo, area, levando, soltou) {
  const pega = h('span.alca', { role: 'img', 'aria-label': rotulo, title: rotulo }, ic('alca'));
  pega.addEventListener('pointerdown', e => {
    if (e.button || levando()) return;
    e.preventDefault();
    const minha = pega.closest('.item'), linhas = [...minha.parentElement.children], de = linhas.indexOf(minha), lugares = linhas.map(l => [l.offsetTop, l.offsetHeight]);
    const y0 = e.clientY, rolado = area.scrollTop, [topo, altura] = lugares[de];
    let y = y0, para = de, quadro = 0;
    levando(true);
    minha.classList.add('levada'); minha.parentElement.classList.add('arrastando');
    try { pega.setPointerCapture(e.pointerId); } catch { /* o dedo já saiu */ }
    const arrumar = () => {
      const anda = y - y0 + area.scrollTop - rolado, meio = topo + anda + altura / 2, sob = lugares.findIndex(([t, a]) => meio >= t && meio < t + a);
      if (sob >= 0) para = sob; else para = meio < lugares[0][0] ? 0 : linhas.length - 1;
      minha.style.transform = `translateY(${anda}px)`;
      linhas.forEach((l, i) => { if (i !== de) l.style.transform = i > de && i <= para ? `translateY(${-altura}px)` : i < de && i >= para ? `translateY(${altura}px)` : ''; });
    };
    // Perto do alto ou do fim da tela, a lista anda sozinha
    const passo = () => {
      const r = area.getBoundingClientRect(), acima = r.top + altura - y, abaixo = y - (r.bottom - altura);
      const quanto = acima > 0 ? -acima : abaixo > 0 ? abaixo : 0, antes = area.scrollTop;
      if (quanto) { area.scrollTop += Math.sign(quanto) * Math.max(1, Math.min(Math.abs(quanto), altura) * 0.12); if (area.scrollTop !== antes) arrumar(); }
      quadro = requestAnimationFrame(passo);
    };
    quadro = requestAnimationFrame(passo);
    const mover = v => { if (v.pointerId === e.pointerId) { y = v.clientY; arrumar(); } };
    const fim = v => {
      if (v.pointerId !== e.pointerId) return;
      cancelAnimationFrame(quadro);
      for (const [n, f] of [['pointermove', mover], ['pointerup', fim], ['pointercancel', fim]]) pega.removeEventListener(n, f);
      levando(false); soltou(de, para);
    };
    for (const [n, f] of [['pointermove', mover], ['pointerup', fim], ['pointercancel', fim]]) pega.addEventListener(n, f);
  });
  return pega;
}

/** Fica na tela inicial, e não dentro da música, para ligar uma vez só e valer para todas. */
const chaveSoLetra = () => chave('Só a letra', bib.pessoal.soLetra, soLetra => bib.mudar(() => ({ soLetra })));

/** Mostra a playlist que chegou antes de guardá-la. */
const noIPhone = /iPhone|iPad|iPod/.test(navigator.userAgent) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);
function receberPlaylist(c, copiada) {
  const link = linkDaPlaylist(c.nome, c.musicas.map(m => m.id), c.musicas.map(m => m.tom));
  // Quem usa o Android tem o aplicativo próprio: o botão passa a playlist para ele
  if (!copiada && /Android/.test(navigator.userAgent)) {
    const codigo = link.slice(link.indexOf('#') + 1);
    return sobrepor('dialogo', f => [h('h2', {}, `Playlist “${c.nome}”`), h('p', {}, `${contar(c.musicas.length, 'música', 'músicas')} para o aplicativo Cifras Católicas.`),
      h('p', {}, 'Se o botão não abrir o aplicativo, instale nele a versão 2.9 ou mais nova. Também dá para copiar a mensagem e, no aplicativo, tocar em Playlists e em Receber playlist do WhatsApp.'),
      h('div.botoes', {}, h('button.texto', { onclick: f }, 'Fechar'), h('a.cheio', { href: `intent://receber?${codigo}#Intent;scheme=cifras;package=br.cifras.app;end` }, 'Abrir no aplicativo'))]);
  }
  // No iPhone o link abre no Safari, que não enxerga as playlists do ícone da Tela de Início
  const noSafari = !copiada && noIPhone && !navigator.standalone;
  folha(fechar => {
    const porId = new Map(bib.musicas.map(m => [m.id, m])), achadas = c.musicas.map(m => porId.get(m.id)).filter(Boolean), faltam = c.musicas.length - achadas.length;
    const lista = !bib.musicas.length ? [h('p.suave', {}, bib.pessoal.pasta ? 'Esperando a lista de músicas da pasta.' : 'A pasta das músicas ainda não foi escolhida aqui.')] : [
      !achadas.length && h('p', {}, 'Nenhuma destas músicas está na sua pasta.'),
      h('div.recebidas', {}, achadas.map((m, i) => h('p', {}, `${i + 1}. ${m.titulo}`))),
      achadas.length > 0 && faltam > 0 && h('p.suave', {}, faltam === 1 ? '1 música não está na sua pasta e fica de fora.' : `${faltam} músicas não estão na sua pasta e ficam de fora.`),
      achadas.length > 0 && h('p.suave', {}, 'As músicas ficam nos tons de quem mandou.')];
    const guardar = h(noSafari ? 'button.contorno.largo' : 'button.cheio.largo', { disabled: !achadas.length, onclick: () => { fechar(); const id = bib.receber(c); empilhar(() => telaPlaylist(id)); } }, noSafari ? 'Guardar aqui no Safari' : 'Adicionar');
    return [h('h2', {}, `Receber “${c.nome}”?`), lista,
      noSafari && [h('p', {}, 'Usa o ícone Cifras na Tela de Início? Toque em Copiar, abra o ícone, vá em Playlists e toque em Receber playlist do WhatsApp.'),
        h('button.cheio.largo', { onclick: () => navigator.clipboard.writeText(link).then(() => dizer('Copiado. Agora abra o ícone Cifras.'), () => dizer('Não consegui copiar. Copie a mensagem no WhatsApp.')) }, 'Copiar')],
      guardar];
  });
}

/** Para o ícone da Tela de Início, que o link do WhatsApp não abre. */
function colarPlaylist() {
  const erro = h('p.erro', { role: 'alert' });
  const s = sobrepor('folha', fechar => {
    const ler = t => { const c = lerPlaylist(t); if (c) { fechar(); receberPlaylist(c, true); } else erro.textContent = 'Não achei uma playlist no que foi copiado. Copie a mensagem inteira e tente de novo.'; };
    const campo = h('textarea', { rows: '3', 'aria-label': 'Mensagem', placeholder: 'Ou cole a mensagem aqui', oninput: () => { erro.textContent = ''; if (lerPlaylist(campo.value)) ler(campo.value); } });
    return [h('div.puxador'), h('div.miolo', {}, h('h2', {}, 'Receber playlist'), h('p', {}, '1. No WhatsApp, segure o dedo na mensagem da playlist e toque em Copiar.'), h('p', {}, '2. Volte aqui e toque no botão abaixo. Se aparecer “Colar”, toque de novo.'), erro,
      h('button.cheio.largo', { onclick: () => navigator.clipboard?.readText ? navigator.clipboard.readText().then(ler, () => { erro.textContent = 'O aparelho não deixou colar. Segure o dedo no campo abaixo e toque em Colar.'; }) : campo.focus() }, 'Colar a mensagem'), campo)];
  });
  return s;
}

/** Todas as músicas da playlist num PDF só, na ordem e nos tons escolhidos, uma por folha. */
function folhaFolheto(nome, musicas) {
  let soLetra = bib.pessoal.soLetra, conteudos = null, abertas = 0, viva = true, folhas = {};
  const arquivo = nomeSeguro(nome), tons = { ...bib.pessoal.tons };
  async function ler() {
    conteudos = null; abertas = 0; folhas = {}; s.desenhar();
    const lidos = [], fila = musicas.map((m, i) => [m, i]);
    await Promise.all([1, 2, 3, 4].map(async () => {
      for (let v; viva && (v = fila.shift());) {
        const c = await bib.abrir(v[0]).catch(() => null);
        lidos[v[1]] = c && (c.paginas.length || c.cifra.linhas.length) ? c : null;
        abertas++; if (viva) s.desenhar();
      }
    }));
    if (!viva) return;
    conteudos = lidos; s.desenhar();
  }
  const prontas = () => musicas.map((m, i) => [m, conteudos?.[i]]).filter(([, c]) => c);
  const montar = () => folhas[soLetra] ??= prontas().map(([m, c]) => folhaDe(m.titulo, c, tons[m.id] ?? 0, soLetra));
  const s = folha(fechar => {
    const faltaram = conteudos ? musicas.filter((_, i) => !conteudos[i]) : [], n = prontas().reduce((t, [, c]) => t + Math.max(1, c.paginas.length), 0), pode = { disabled: !n };
    return [h('h2', {}, 'Folheto em PDF'),
      conteudos ? h('p.suave', {}, `${contar(n, 'folha A4', 'folhas A4')}, na ordem e nos tons da playlist`) : [h('p.suave', {}, `Abrindo as músicas: ${abertas} de ${musicas.length}`), h('progress', { max: String(musicas.length), value: String(abertas) })],
      faltaram.length > 0 && [h('p.erro', {}, `Não consegui abrir e vão ficar de fora: ${faltaram.map(m => m.titulo).join(', ')}.`), h('button.texto', { onclick: ler }, 'Tentar de novo')],
      chave('Só a letra', soLetra, v => { soLetra = v; s.desenhar(); }, 'Sem as cifras, para o povo cantar'),
      h('button.cheio.largo', { ...pode, onclick: () => salvar(gravarPdf(montar(), nome), arquivo, fechar) }, 'Enviar ou salvar'),
      h('button.contorno.largo', { ...pode, onclick: () => { const f = montar(); fechar(); imprimir(f, arquivo); } }, 'Imprimir')];
  }, () => { viva = false; });
  ler();
}

function telaPlaylist(id) {
  let escolhendo = false, busca = '', levando = false;
  const el = h('section.tela'), corpo = h('div.corpo-tela');
  const lista = h('div.itens'), rolagem = h('div.rolagem.com-botao', {}, lista);
  const playlist = () => bib.pessoal.playlists.find(p => p.id === id);
  const alternar = m => bib.mudarPlaylist(id, p => ({ musicas: p.musicas.includes(m) ? p.musicas.filter(x => x !== m) : [...p.musicas, m] }));
  const presentes = () => { const porId = new Map(bib.musicas.map(m => [m.id, m])); return playlist().musicas.map(i => porId.get(i)).filter(Boolean); };
  const enviar = () => {
    const ms = presentes(), texto = mensagemDaPlaylist(playlist().nome, ms.map(m => m.id), ms.map(m => m.titulo), ms.map(m => bib.pessoal.tons[m.id] ?? 0));
    h('a', { href: `https://wa.me/?text=${encodeURIComponent(texto)}`, target: '_blank', rel: 'noopener' }).click();
  };
  const modo = sim => { escolhendo = sim; busca = ''; montar(); rolagem.scrollTop = 0; };
  const sair = () => escolhendo ? modo(false) : voltar();

  function montar() {
    const p = playlist();
    if (!p) return;
    el.replaceChildren(barra(escolhendo ? 'Adicionar músicas' : p.nome, sair, escolhendo ? [] : [botaoMenu('Opções da playlist', () => [
      ...(presentes().length ? [['Enviar pelo WhatsApp', enviar], ['Folheto em PDF', () => folhaFolheto(playlist().nome, presentes())]] : []),
      ['Renomear', () => pedirNome('Renomear playlist', playlist().nome, 'Salvar', n => bib.mudarPlaylist(id, () => ({ nome: n.trim() })))],
      ['Apagar playlist', () => confirmar(`Apagar “${playlist().nome}”?`, 'As músicas continuam na biblioteca e no Google Drive.', 'Apagar', () => { voltar(); bib.apagarPlaylist(id); })]])]),
      escolhendo ? h('div.topo.so', {}, campoBusca(busca, t => { busca = t; listar(); rolagem.scrollTop = 0; })) : '', corpo);
    listar();
  }
  function listar() {
    const p = playlist();
    if (!p || levando) return; // ao soltar a música, a lista é refeita
    el.querySelector('.flutuante')?.remove();
    const botao = () => el.append(h('button.flutuante.baixo', { onclick: () => modo(!escolhendo) }, ic(escolhendo ? 'visto' : 'mais'), escolhendo ? 'Concluir' : 'Adicionar músicas'));
    if (escolhendo) {
      lista.replaceChildren(...filtrar(bib.musicas, FILTRO, busca).map(m => { const tem = p.musicas.includes(m.id); return itemMusica(m, '', () => alternar(m.id), h('span.quadro' + (tem ? '.sim' : ''), { onclick: () => alternar(m.id) }, tem && ic('visto', 18))); }));
      corpo.replaceChildren(rolagem); botao();
      return;
    }
    const porId = new Map(bib.musicas.map(m => [m.id, m])), musicas = p.musicas.map(i => porId.get(i)).filter(Boolean);
    if (!musicas.length) return corpo.replaceChildren(vazio('playlist', 'Playlist vazia', 'Escolha músicas da sua biblioteca.', h('button.cheio', { onclick: () => modo(true) }, 'Adicionar músicas')));
    /** Troca de lugar com a vizinha visível (músicas que sumiram do Drive ficam onde estão). */
    const mover = (i, passo) => { const a = musicas[i].id, b = musicas[i + passo].id; bib.mudarPlaylist(id, x => ({ musicas: x.musicas.map(m => m === a ? b : m === b ? a : m) })); };
    const estado = v => { if (v !== undefined) levando = v; return levando; };
    const soltou = (de, para) => {
      const nova = musicas.map(m => m.id), y = rolagem.scrollTop;
      nova.splice(para, 0, ...nova.splice(de, 1));
      if (de === para) listar();
      else bib.mudarPlaylist(id, x => { const mudam = new Set(nova), ordem = nova.filter(m => x.musicas.includes(m)); return { musicas: x.musicas.map(m => mudam.has(m) ? ordem.shift() : m) }; });
      rolagem.scrollTop = y;
    };
    lista.replaceChildren(...musicas.map((m, i) => itemMusica(m, `${i + 1}ª da playlist`, () => empilhar(() => telaMusica(m.id, id)), [botaoMenu(`Opções de ${m.titulo}`, () => [
      i > 0 && ['Mover para cima', () => mover(i, -1)], i < musicas.length - 1 && ['Mover para baixo', () => mover(i, 1)],
      ['Tirar da playlist', () => bib.mudarPlaylist(id, x => ({ musicas: x.musicas.filter(k => k !== m.id) }))]]), alca(`Arrastar ${m.titulo}`, rolagem, estado, soltou)])));
    corpo.replaceChildren(rolagem); botao();
  }
  montar();
  return {
    el, aoVoltar: () => escolhendo && (modo(false), true),
    atualizar() { const y = rolagem.scrollTop, t = el.querySelector('h1'); if (!escolhendo && t && playlist()) t.textContent = playlist().nome; listar(); rolagem.scrollTop = y; },
  };
}

// ---- Música ----
const regua = document.createElement('canvas').getContext('2d');
const FAMILIA = getComputedStyle(document.documentElement).getPropertyValue('--fonte');
const medir = (t, fonte) => { regua.font = fonte; return regua.measureText(t).width; };

/** O acorde tocado, com uma folga em volta para o dedo. */
function acordeEm(e) {
  const longe = a => { const r = a.getBoundingClientRect(), dx = Math.max(r.left - e.clientX, 0, e.clientX - r.right), dy = Math.max(r.top - e.clientY, 0, e.clientY - r.bottom); return Math.max(dx, dy) <= 8 ? Math.abs((r.left + r.right) / 2 - e.clientX) : Infinity; };
  return [...e.currentTarget.querySelectorAll('.ac')].map(a => [longe(a), a]).filter(([d]) => d < Infinity).sort((a, b) => a[0] - b[0])[0]?.[1];
}

/**
 * Cada acorde começa exatamente sobre a letra marcada no arquivo. A letra corre na largura natural; só abre espaço
 * quando dois acordes se encostariam. A quebra é sempre entre palavras e leva junto os acordes delas.
 */
function linhaCifrada(l, mudar, tam, max) {
  const letra = `400 ${tam}px ${FAMILIA}`, acorde = `700 ${tam * 0.88}px ${FAMILIA}`;
  const folga = medir('n', acorde) * 0.6, altAcorde = l.acordes.length ? tam * 0.97 : 0, altLetra = tam * 1.3;
  const el = h('div.verso', { 'aria-label': l.texto });
  let x = 0, y = 0, fimAcorde = -folga;
  const por = (classe, t, px, py) => el.append(h('span.' + classe, { style: { left: `${px}px`, top: `${py}px` } }, t));
  for (const palavra of l.palavras) {
    const larguras = palavra.map(p => medir(p.texto, letra)), acordes = palavra.map(p => p.acorde && mudar(p.acorde));
    const posicionar = (px, fim) => ({ xs: palavra.map((_, i) => { if (acordes[i]) { px = Math.max(px, fim + folga); fim = px + medir(acordes[i], acorde); } const aqui = px; px += larguras[i]; return aqui; }), fim });
    let r = posicionar(x, fimAcorde);
    const direita = Math.max(r.xs.at(-1) + medir(palavra.at(-1).texto.trimEnd(), letra), acordes.some(Boolean) ? r.fim : 0);
    if (direita > max && x > 0) { y += altAcorde + altLetra; r = posicionar(0, -folga); }
    palavra.forEach((p, i) => { if (acordes[i]) por('ac', acordes[i], r.xs[i], y); if (p.texto.trim()) por('le', p.texto, r.xs[i], y + altAcorde); });
    x = r.xs.at(-1) + larguras.at(-1);
    fimAcorde = r.fim;
  }
  el.style.height = `${y + altAcorde + altLetra}px`;
  return el;
}

/** Leva a rolagem até o destino em 1,3 s, começando e terminando devagar. */
function rolarDevagar(area, destino) {
  const de = area.scrollTop, t0 = performance.now(), vez = area.vez = (area.vez ?? 0) + 1;
  const suave = t => t < 0.5 ? 4 * t ** 3 : 1 - (-2 * t + 2) ** 3 / 2;
  const passo = agora => { if (area.vez !== vez) return; const t = Math.min(1, (agora - t0) / 1300); area.scrollTop = de + (destino - de) * suave(t); if (t < 1) requestAnimationFrame(passo); };
  requestAnimationFrame(passo);
}

function telaMusica(id, playlistId) {
  const musica = bib.musicas.find(m => m.id === id);
  if (!musica) return { el: h('section.tela', {}, vazio('nota', 'Música indisponível', 'Ela não está mais na pasta do Google Drive.', h('button.cheio', { onclick: voltar }, 'Voltar'))) };
  const youtube = c => h('div.youtube', {}, [['YouTube Music', 'youtubeMusic', enderecoYouTubeMusic], ['YouTube', 'youtube', enderecoYouTube]].map(([nome, icone, endereco]) => h('a.texto', { href: endereco(musica.titulo, c), target: '_blank', rel: 'noopener' }, ic(icone, 20), nome)), c && temKaraoke(c) && h('button.texto', { onclick: () => { pararRolagem(); rolagem = false; karaoke = true; rodape(); } }, ic('nota', 20), 'Karaokê'), c && h('button.texto', { onclick: () => { if (som) pararSom(); karaoke = false; rolagem = true; rodape(); } }, ic('rolagem', 20), 'Rolagem'));
  let conteudo = null, seguidor = null, viva = true, linhas = [], atual = -1, desenhado = '', topoDaFolha = null;
  let ouvindo = false, pronto = false, escutado = '', pararVoz = null, sessao = 0;
  let rolagem = false, rolando = 0; // o painel está aberto; a vez da rolagem que está andando
  let karaoke = false, som = null; // o painel está aberto; o que está tocando
  const topo = h('div'), corpo = h('div.corpo-tela'), pe = h('div'), el = h('section.tela.musica', {}, topo, corpo, pe);
  const area = h('div.rolagem.cifra');
  area.addEventListener('touchstart', () => { area.vez = (area.vez ?? 0) + 1; }, { passive: true });
  const semitons = () => bib.pessoal.tons[id] ?? 0;
  const temTexto = () => conteudo && conteudo.cifra.linhas.length > 0 && !conteudo.paginas.length;
  const mudarTom = s => { const n = normalizar(s); bib.mudar(p => { const tons = { ...p.tons }; if (n) tons[id] = n; else delete tons[id]; return { tons }; }); };

  function cabecalho() {
    const fila = (bib.pessoal.playlists.find(p => p.id === playlistId)?.musicas ?? []).filter(i => bib.musicas.some(m => m.id === i)), pos = fila.indexOf(id);
    const exportavel = temTexto() || conteudo?.paginas.length > 0, ir = i => empilhar(() => telaMusica(fila[i], playlistId), true);
    topo.replaceChildren(barra(musica.titulo, voltar, [
      pos >= 0 && [botaoIcone('esquerda', 'Música anterior', () => ir(pos - 1), { disabled: pos === 0 }), botaoIcone('direita', 'Próxima música', () => ir(pos + 1), { disabled: pos === fila.length - 1 })],
      temTexto() && h('button.icone.aa', { 'aria-label': 'Tamanho da letra', onclick: folhaLetra }, 'Aa'),
      pos < 0 ? [exportavel && botaoIcone('pdf', 'Exportar em PDF', folhaPdf), botaoIcone('playlistMais', 'Adicionar à playlist', () => folhaPlaylists(id))]
        : botaoMenu('Mais opções', () => [exportavel && ['Exportar em PDF', folhaPdf], ['Adicionar à playlist', () => folhaPlaylists(id)]]),
    ].flat(4).filter(Boolean), [pos >= 0 && `${pos + 1} de ${fila.length} • `, h('span.classes', {}, rotulos(bib.classesDe(musica)) || 'Classificar')]));
    const titulo = topo.querySelector('.titulo');
    titulo.setAttribute('role', 'button'); titulo.tabIndex = 0; titulo.setAttribute('aria-label', `${musica.titulo}. Classificar`);
    titulo.onclick = () => folhaClasses(musica);
    titulo.onkeydown = e => { if (e.key === 'Enter') folhaClasses(musica); };
  }

  function desenhar() {
    const c = conteudo.cifra, s = semitons(), { soLetra } = bib.pessoal, tam = bib.pessoal.tamanhoLetra * (soLetra ? 1.2 : 1), max = corpo.clientWidth - 40;
    const chave = `${s}|${tam}|${max}|${soLetra}`;
    if (chave === desenhado || max <= 0) return;
    // Mantém no alto a mesma linha ao mudar o tom, o tamanho ou girar o aparelho
    const primeira = linhas.findIndex(l => l.offsetTop + l.offsetHeight > area.scrollTop), folga = primeira > 0 ? area.scrollTop - linhas[primeira].offsetTop : 0;
    desenhado = chave;
    const bemol = c.tom ? tomTransposto(c.tom.indice, c.tom.menor, s).bemol : s < 0, mudar = a => transpor(a, s, bemol);
    area.style.setProperty('--tam', `${tam}px`);
    linhas = (soLetra ? c.linhasSoLetra() : c.linhas).map((l, i) => {
      if (!l) return h('div', { hidden: true });
      const dentro = l.tipo === 'LETRA' ? linhaCifrada(l, mudar, tam, max)
        : l.tipo === 'ACORDES' ? h('div.so-acordes', {}, fichas(l).map(f => h('span.' + (f.acorde ? 'ac' : 'le'), {}, f.acorde ? mudar(f.t) : f.t)))
          : h('div.' + l.tipo.toLowerCase(), {}, l.texto);
      return h('div.linha-cifra' + (i === atual && (ouvindo || som) ? '.atual' : ''), { onclick: e => { const a = acordeEm(e); if (a) return abrirAcorde({ h, botaoIcone, sobrepor }, a.textContent, a.getBoundingClientRect(), ouvindo || som); if (som) som.irPara(i); else if (ouvindo) { seguidor.irPara(i); destacar(i); } } }, dentro);
    });
    area.replaceChildren(topoDaFolha ??= youtube(c), ...linhas);
    if (primeira > 0) area.scrollTop = linhas[primeira].offsetTop + folga;
  }

  function destacar(i) {
    if (i === atual) return;
    linhas[atual]?.classList.remove('atual');
    atual = i;
    if (i < 0) return;
    area.classList.add('seguindo');
    linhas[i]?.classList.add('atual');
    if (linhas[i] && !linhas[i].hidden) rolarDevagar(area, Math.max(0, linhas[i].offsetTop - area.clientHeight * 0.28));
  }

  function rodape() {
    if (!temTexto()) return pe.replaceChildren();
    const c = conteudo.cifra, s = semitons(), t = c.tom && c.temAcordes ? tomTransposto(c.tom.indice, c.tom.menor, s) : null;
    pe.replaceChildren(h('footer.barra-musica', {}, karaoke && painelKaraoke(), rolagem && painelRolagem(),
      ouvindo && h('p', { 'aria-live': 'off' }, h('bdi', {}, !pronto ? 'Preparando o microfone' : !escutado ? 'Pode cantar. Toque numa linha para começar dali.' : `Ouvindo: ${escutado}`)),
      h('div', {},
        t && !bib.pessoal.soLetra ? h('div.tons', {}, botaoIcone('menos', 'Descer meio tom', () => mudarTom(s - 1)),
          h('button.tom' + (s ? '' : '.original'), { 'aria-label': `Escolher o tom. Agora: ${t.nome}`, onclick: folhaTom }, h('strong', {}, t.nome), h('small', {}, s ? (s > 0 ? `+${s}` : s) : 'original')),
          botaoIcone('mais', 'Subir meio tom', () => mudarTom(s + 1)),
          s !== 0 && h('button.volta', { 'aria-label': 'Voltar ao tom original', onclick: () => mudarTom(0) }, ic('desfazer', 18), c.tom.nome)) : h('span.so-letra', {}, bib.pessoal.soLetra ? 'Só a letra, sem cifras' : 'Só letra, sem acordes'),
        seguidor.frases.length > 0 && h('button.cheio.seguir' + (ouvindo ? '.claro' : ''), { onclick: alternarVoz }, ouvindo && !pronto ? girando(18) : ic(ouvindo ? 'parar' : 'microfone', 20), ouvindo ? 'Parar' : 'Seguir'))));
  }

  // --- Rolagem automática: a letra sobe sozinha, na velocidade escolhida para esta música ---
  const velocidade = () => bib.pessoal.rolagens[id] ?? 4;
  function painelRolagem() {
    const v = velocidade(), mudar = n => bib.mudar(p => ({ rolagens: { ...p.rolagens, [id]: n } }));
    return h('section.karaoke', {},
      h('div', {}, h('h2', {}, 'Rolagem automática'), botaoIcone('fechar', 'Fechar a rolagem', () => { pararRolagem(); rolagem = false; rodape(); })),
      h('div', {}, h('span', {}, 'Velocidade'), botaoIcone('menos', 'Mais devagar', () => mudar(v - 1), { disabled: v <= 1 }), h('strong', {}, v), botaoIcone('mais', 'Mais rápido', () => mudar(v + 1), { disabled: v >= 20 }),
        h('button.cheio.seguir', { onclick: () => { if (rolando) pararRolagem(); else rolar(); rodape(); } }, ic(rolando ? 'parar' : 'tocar', 20), rolando ? 'Parar' : 'Iniciar')));
  }
  function rolar() {
    if (som) pararSom();
    if (ouvindo) pararDeOuvir();
    let antes = performance.now(), onde = area.scrollTop, posta = onde;
    const passo = agora => {
      if (!viva || !rolando) return;
      // O navegador arredonda a posição; se ela mudou de verdade foi o dedo, e a rolagem segue dali
      if (dedo || Math.abs(area.scrollTop - posta) > 2) onde = area.scrollTop;
      else onde += velocidade() * 2 * bib.pessoal.tamanhoLetra * (bib.pessoal.soLetra ? 1.2 : 1) / 18 * Math.min(agora - antes, 100) / 1000;
      antes = agora;
      if (!dedo) area.scrollTop = onde;
      posta = area.scrollTop;
      if (!dedo && area.scrollTop + area.clientHeight >= area.scrollHeight - 1) { rolando = 0; return rodape(); }
      rolando = requestAnimationFrame(passo);
    };
    rolando = requestAnimationFrame(passo);
  }
  function pararRolagem() { cancelAnimationFrame(rolando); rolando = 0; }
  let dedo = false;
  area.addEventListener('touchstart', () => { dedo = true; }, { passive: true });
  for (const fim of ['touchend', 'touchcancel']) area.addEventListener(fim, e => { dedo = e.touches.length > 0; }, { passive: true });

  // --- Karaokê ---
  const ritmo = () => bib.pessoal.ritmos[id] ?? (({ id: compasso, andamento }) => ({ compasso, andamento }))(compassoDaCifra(conteudo.cifra));
  const mudarRitmo = r => bib.mudar(p => ({ ritmos: { ...p.ritmos, [id]: r } }));
  const ficha = (texto, sim, onclick) => h('button.opcao' + (sim ? '.sim' : ''), { 'aria-pressed': String(sim), onclick }, texto);
  function painelKaraoke() {
    const r = ritmo(), { timbre } = bib.pessoal, passo = v => mudarRitmo({ ...r, andamento: r.andamento + v });
    return h('section.karaoke', {},
      h('div', {}, h('h2', {}, 'Karaokê'), som && h('small', {}, 'Toque numa linha para ir até ela'), botaoIcone('fechar', 'Fechar o karaokê', () => { karaoke = false; pararSom(); })),
      h('div', {}, timbresDoKaraoke().map(t => ficha(t.rotulo, t.id === timbre, () => bib.mudar(() => ({ timbre: t.id }))))),
      h('div', {}, h('span', {}, 'Compasso'), compassosDoKaraoke().map(c => ficha(c.rotulo, c.id === r.compasso, () => {
        if (c.id === r.compasso) return;
        const linha = atual, tocava = som;
        if (tocava) pararSom();
        mudarRitmo({ compasso: c.id, andamento: c.andamento });
        if (tocava) tocar(linha);
      }))),
      h('div', {}, h('span', {}, 'Velocidade'), botaoIcone('menos', 'Mais devagar', () => passo(-4), { disabled: r.andamento - 4 < 32 }), h('strong', {}, r.andamento), botaoIcone('mais', 'Mais rápido', () => passo(4), { disabled: r.andamento + 4 > 200 }),
        h('button.cheio.seguir', { onclick: () => som ? pararSom() : tocar(-1) }, ic(som ? 'parar' : 'tocar', 20), som ? 'Parar' : 'Tocar')));
  }
  function tocar(desde) {
    pararRolagem();
    if (ouvindo) pararDeOuvir(); // o microfone ouviria os acordes
    try {
      som = tocarKaraoke(conteudo.cifra, ritmo().compasso, () => ({ tom: semitons(), timbre: bib.pessoal.timbre, andamento: ritmo().andamento }), desde, destacar,
        erro => { pararSom(); if (erro) aviso('Karaokê', 'Não consegui tocar o som. Tente de novo.'); });
    } catch (e) { console.error(e); som = null; aviso('Karaokê', 'Não consegui usar o som deste aparelho.'); }
    rodape();
  }
  function pararSom() {
    som?.parar(); som = null;
    semDestaque();
    if (viva) rodape();
  }
  function semDestaque() { linhas[atual]?.classList.remove('atual'); area.classList.remove('seguindo'); atual = -1; }

  // --- Voz ---
  function pararDeOuvir(mensagem) {
    sessao++;
    pararVoz?.(); pararVoz = null;
    ouvindo = pronto = false; escutado = '';
    semDestaque();
    if (viva) rodape();
    if (mensagem) aviso('Microfone', mensagem);
  }
  async function alternarVoz() {
    pararRolagem();
    if (som) pararSom();
    if (ouvindo) return pararDeOuvir();
    const minha = ++sessao;
    ouvindo = true; rodape();
    try {
      const parar = await ouvirCanto(seguidor.frases, (texto, definitiva) => {
        if (minha !== sessao) return;
        destacar(seguidor.ouvir(texto, definitiva));
        const limpo = texto.replaceAll('[unk]', '').trim();
        if (limpo && limpo !== escutado) { escutado = limpo; const p = pe.querySelector('bdi'); if (p) p.textContent = `Ouvindo: ${limpo}`; }
      }, () => { if (minha === sessao) pararDeOuvir('O microfone parou de responder. Tente de novo.'); }, () => minha !== sessao);
      if (minha !== sessao) return parar();
      pararVoz = parar; pronto = true; rodape();
    } catch (e) { if (minha === sessao) pararDeOuvir(e instanceof ErroVoz ? e.message : 'Não consegui usar o microfone. Tente de novo.'); }
  }

  // --- Folhas ---
  function folhaTom() {
    folha(() => {
      const { indice, menor, nome } = conteudo.cifra.tom, s = semitons();
      return [h('h2', {}, 'Tom da música'), h('div.doze', {}, Array.from({ length: 12 }, (_, i) => {
        const eh = i === indice, escolhido = i === ((indice + s) % 12 + 12) % 12;
        return h('button' + (eh ? '.original' : '') + (escolhido ? '.sim' : ''), { 'aria-pressed': String(escolhido), onclick: () => mudarTom(i - indice) }, h('strong', {}, tomTransposto(i, menor, 0).nome), eh && h('small', {}, 'original'));
      })), h('button.texto', { disabled: s === 0, onclick: () => mudarTom(0) }, `Voltar ao tom original (${nome})`)];
    });
  }
  function folhaLetra() {
    const barra = h('input', { type: 'range', min: '12', max: '34', step: '1', value: String(bib.pessoal.tamanhoLetra), 'aria-label': 'Tamanho da letra', oninput: () => bib.mudar(() => ({ tamanhoLetra: +barra.value })) });
    const tudo = [h('h2', {}, 'Tamanho da letra'), h('div.tamanho', {}, h('span', {}, 'A'), barra, h('span.grande', {}, 'A'))];
    sobrepor('folha', () => [h('div.puxador'), h('div.miolo', {}, tudo)]);
  }
  function folhaPdf() {
    const c = conteudo.cifra, s = semitons(), nome = nomeDoArquivo(musica.titulo, c, s);
    const tom = c.tom && c.temAcordes && !conteudo.paginas.length ? tomTransposto(c.tom.indice, c.tom.menor, s).nome : null;
    folha(fechar => [h('h2', {}, 'Exportar em PDF'), h('p.suave', {}, tom ? `Uma folha A4, no tom de ${tom}` : 'Folha A4'),
      h('button.cheio.largo', { onclick: () => { fechar(); imprimir([folhaDe(musica.titulo, conteudo, s)], nome); } }, 'Imprimir'),
      h('button.contorno.largo', { onclick: () => salvar(gravarPdf([folhaDe(musica.titulo, conteudo, s)], nome.slice(0, -4)), nome, fechar) }, 'Salvar o arquivo')]);
  }

  async function carregar() {
    corpo.replaceChildren(h('div.vazio', {}, girando(), h('p', {}, 'Abrindo do Google Drive')));
    try {
      const c = await bib.abrir(musica);
      if (!viva) return;
      conteudo = c; seguidor = new SeguidorDaLetra(c.cifra);
      if (c.paginas.length) corpo.replaceChildren(h('div.rolagem', {}, youtube(null), c.paginas.map(p => h('img.pagina', { src: p.url, alt: 'Página da cifra' }))));
      else if (!c.cifra.linhas.length) corpo.replaceChildren(vazio('nota', 'Arquivo sem texto', 'Não há texto para mostrar neste arquivo. Confira se ele está em branco no Google Drive.'));
      else { corpo.replaceChildren(area); cabecalho(); rodape(); desenhar(); return; }
      cabecalho();
    } catch (e) {
      if (!viva) return;
      if (!(e instanceof ErroDrive)) console.error(e);
      corpo.replaceChildren(vazio('nota', 'Não consegui abrir a música', e instanceof ErroDrive ? e.message : 'A letra é lida direto do Google Drive. Confira a internet e tente de novo.', h('button.cheio', { onclick: carregar }, 'Tentar de novo')));
    }
  }

  const observador = new ResizeObserver(() => { if (temTexto()) desenhar(); });
  const esconder = () => { if (document.hidden) { if (rolando) { pararRolagem(); rodape(); } if (som) pararSom(); if (ouvindo) pararDeOuvir(); } else manterAceso(); };
  // A tela não apaga enquanto a cifra está aberta.
  let trava = null;
  async function manterAceso() { try { const t = await navigator.wakeLock?.request('screen'); if (viva) trava = t; else t?.release(); } catch { /* sem suporte ou bateria fraca */ } }

  cabecalho();
  return {
    el,
    aoEntrar() { carregar(); manterAceso(); observador.observe(corpo); document.addEventListener('visibilitychange', esconder); },
    aoSair() { viva = false; pararRolagem(); if (som) pararSom(); pararDeOuvir(); trava?.release(); observador.disconnect(); document.removeEventListener('visibilitychange', esconder); },
    atualizar() { cabecalho(); if (temTexto()) { desenhar(); rodape(); } },
  };
}

// ---- PDF ----
function imprimir(folhas, nome) {
  const titulo = document.title, area = document.getElementById('impressao');
  area.innerHTML = folhas.map(paraImprimir).join('');
  document.title = nome.slice(0, -4); // é o nome sugerido ao salvar pela tela de impressão
  addEventListener('afterprint', () => { document.title = titulo; }, { once: true });
  Promise.all([...area.querySelectorAll('img')].map(i => i.decode().catch(() => {}))).then(() => print());
}

/** No celular abre as opções do aparelho (Salvar em Arquivos, Imprimir, WhatsApp…); no computador, baixa. */
async function salvar(bytes, nome, fechar) {
  const arquivo = new File([bytes], nome, { type: 'application/pdf' });
  if (matchMedia('(pointer: coarse)').matches && navigator.canShare?.({ files: [arquivo] })) {
    try { await navigator.share({ files: [arquivo] }); fechar(); } catch (e) { if (e.name !== 'AbortError') dizer('Não consegui salvar o PDF. Tente de novo.'); }
    return;
  }
  const url = URL.createObjectURL(arquivo);
  h('a', { href: url, download: nome }).click();
  setTimeout(() => URL.revokeObjectURL(url), 60000);
  dizer('PDF salvo');
  fechar();
}

// ---- Começo ----
app.replaceChildren();
empilhar(telaInicio);
if (chegou) receberPlaylist(chegou);
// Com o app aberto, confere a pasta do Drive ao entrar, ao voltar para ele e a cada 5 minutos.
let ultima = 0;
const conferir = () => { if (!document.hidden && Date.now() - ultima > 4000) { ultima = Date.now(); bib.atualizar(); } };
conferir();
lerAno(hoje().slice(0, 4)).catch(() => {}); // deixa o calendário do ano pronto para abrir sem internet
setInterval(conferir, 5 * 60000);
document.addEventListener('visibilitychange', conferir);
navigator.storage?.persist?.().catch(() => {});
if ('serviceWorker' in navigator) navigator.serviceWorker.register('sw.js').catch(() => {});
