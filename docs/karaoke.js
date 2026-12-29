// Toca os acordes da música no compasso. O som é calculado no aparelho pelo mesmo código do Android (Karaoke.kt).
import { Karaoke } from './nucleo/CifrasCatolicas-web.mjs';

const PEDACO = 0.1, FOLGA = 0.5; // segundos: tamanho de cada pedaço e quanto fica pronto à frente

/**
 * Chame direto do toque no botão: o iPhone só libera o som assim. [ajustes] diz { tom, timbre, andamento } a cada pedaço.
 * Devolve { irPara, parar }.
 */
export function tocarKaraoke(cifra, compasso, ajustes, desde, aoMudarDeLinha, aoAcabar) {
  if (navigator.audioSession) navigator.audioSession.type = 'playback'; // toca mesmo com a chave lateral no silencioso
  const audio = new (window.AudioContext || window.webkitAudioContext)(), taxa = audio.sampleRate;
  audio.resume();
  const volume = audio.createGain(); volume.connect(audio.destination);
  const banda = new Karaoke(cifra, compasso, taxa), n = Math.round(taxa * PEDACO), pedaco = new Int16Array(n), marcas = [], fontes = new Set();
  if (desde >= 0) banda.irPara(desde);
  let inicio = null, feitas = 0, linha = -1, relogio = null, parado = false;

  const parar = () => {
    if (parado) return;
    parado = true; clearInterval(relogio); audio.onstatechange = null;
    volume.gain.setTargetAtTime(0, audio.currentTime, 0.02);
    setTimeout(() => { if (audio.state !== 'closed') audio.close(); }, 150);
    if (navigator.audioSession) navigator.audioSession.type = 'auto';
  };
  const fim = erro => { if (!parado) { parar(); aoAcabar(erro); } };
  function andar() {
    try {
      if (audio.state !== 'running') return;
      if (banda.acabou && inicio !== null && inicio + feitas / taxa <= audio.currentTime) return fim(false);
      if (inicio === null || inicio + feitas / taxa < audio.currentTime) { inicio = audio.currentTime + 0.06; feitas = 0; } // começo, ou o aparelho engasgou
      while (!banda.acabou && inicio + feitas / taxa < audio.currentTime + FOLGA) {
        const { tom, timbre, andamento } = ajustes();
        banda.ajustar(tom, timbre, andamento);
        banda.preencher(pedaco);
        const b = audio.createBuffer(1, n, taxa), quando = inicio + feitas / taxa;
        b.copyToChannel(Float32Array.from(pedaco, v => v / 32768), 0);
        const f = audio.createBufferSource(); f.buffer = b; f.connect(volume); f.start(quando); fontes.add(f); f.onended = () => fontes.delete(f);
        marcas.push([quando, banda.linha]);
        feitas += n;
      }
      banda.adiantar();
      while (marcas.length && marcas[0][0] <= audio.currentTime + 0.1) { const [, l] = marcas.shift(); if (l >= 0 && l !== linha) aoMudarDeLinha(linha = l); }
    } catch (e) { console.error(e); fim(true); }
  }
  audio.onstatechange = () => { if (audio.state === 'interrupted') fim(false); else andar(); }; // ligação ou outro app no iPhone
  relogio = setInterval(andar, 40);
  andar();
  return {
    parar,
    /** Troca já: joga fora o que estava pronto à frente. */
    irPara(l) { fontes.forEach(f => { f.onended = null; try { f.stop(); } catch { /* já tinha acabado */ } }); fontes.clear(); marcas.length = 0; inicio = null; linha = -1; banda.irPara(l); andar(); },
  };
}
