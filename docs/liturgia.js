// O calendário litúrgico (vem com o aplicativo) e as leituras da Missa (lidas na hora, só em memória).
const { DiaDaMissa } = await import('./nucleo/CifrasCatolicas-web.mjs');

export const INICIO = '2026-01', FIM = '2035-12';
const dois = n => String(n).padStart(2, '0');
export const hoje = () => { const d = new Date(); return `${d.getFullYear()}-${dois(d.getMonth() + 1)}-${dois(d.getDate())}`; };
export const somarDias = (data, n) => { const d = new Date(`${data}T12:00:00Z`); d.setUTCDate(d.getUTCDate() + n); return d.toISOString().slice(0, 10); };
export const somarMeses = (mes, n) => { const d = new Date(`${mes}-01T12:00:00Z`); d.setUTCMonth(d.getUTCMonth() + n); return d.toISOString().slice(0, 7); };
/** Uma data escrita, como "domingo" ou "dezembro 2026". */
export const escrita = (data, opcoes) => new Date(`${data}T12:00:00Z`).toLocaleDateString('pt-BR', { timeZone: 'UTC', ...opcoes });
export const noCalendario = data => data.slice(0, 7) >= INICIO && data.slice(0, 7) <= FIM;

const anos = new Map();
/** Os dias de um ano, pela data. */
export function lerAno(ano) {
  if (!anos.has(ano)) {
    const p = fetch(`liturgia/${ano}.txt`).then(r => { if (!r.ok) throw new Error(`calendário ${r.status}`); return r.text(); })
      .then(t => new Map(t.split('\n').filter(Boolean).map(l => { const d = new DiaDaMissa(+ano, l); d.data = `${ano}-${l.slice(0, 5)}`; return [d.data, d]; })));
    p.catch(() => anos.delete(ano));
    anos.set(ano, p);
  }
  return anos.get(ano);
}

const lidas = new Map();
/** As leituras do dia, do serviço comunitário Liturgia Diária, ou null se ainda não foram publicadas. */
export async function lerLeituras(data) {
  if (lidas.has(data)) return lidas.get(data);
  const [a, m, d] = data.split('-');
  const r = await fetch(`https://liturgia.up.railway.app/v2/?dia=${+d}&mes=${+m}&ano=${a}`, { cache: 'no-store', credentials: 'omit', signal: AbortSignal.timeout(30000) });
  if (r.status === 404) return null;
  if (!r.ok) throw new Error(`leituras ${r.status}`);
  const j = await r.json();
  // Outra data seria a leitura errada: melhor não mostrar.
  if (j.data !== `${d}/${m}/${a}`) throw new Error('data trocada');
  const l = j.leituras ?? {}, lista = x => (x ?? []).map(i => ({ referencia: i.referencia ?? '', titulo: i.titulo ?? '', texto: i.texto ?? '', refrao: i.refrao ?? '', tipo: i.tipo ?? '' }));
  const pronto = { PRIMEIRA: lista(l.primeiraLeitura), SALMO: lista(l.salmo), SEGUNDA: lista(l.segundaLeitura), EXTRAS: lista(l.extras), EVANGELHO: lista(l.evangelho) };
  lidas.set(data, pronto);
  if (lidas.size > 10) lidas.delete(lidas.keys().next().value);
  return pronto;
}
