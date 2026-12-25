// Reconhecimento de voz no próprio aparelho (Vosk, o mesmo do Android): o som não sai dele.
const TAXA = 16000, TRECHO = 3200; // 0,2 s, como no Android
let modelo = null;

function carregar() {
  return modelo ??= (async () => {
    if (!window.Vosk) await new Promise((ok, falha) => {
      const s = document.createElement('script');
      s.src = new URL('./terceiros/vosk.js', import.meta.url).href; s.onload = ok; s.onerror = falha;
      document.head.append(s);
    });
    // O modelo é baixado só na primeira vez; depois fica guardado no aparelho.
    return Vosk.createModel(new URL('./modelo-pt.tar.gz', import.meta.url).href, -1);
  })().catch(e => { modelo = null; throw e; });
}

/** Pedir o microfone foi recusado, ou não há microfone livre. */
export class ErroVoz extends Error {}

/** Chame direto do toque no botão: o iPhone só libera o som assim. Devolve uma função que para tudo. */
export async function ouvirCanto(frases, aoOuvir, aoFalhar, cancelado) {
  const audio = new (window.AudioContext || window.webkitAudioContext)();
  let fluxo, rec, no;
  const parar = () => {
    no?.disconnect(); fluxo?.getTracks().forEach(t => { t.onended = null; t.stop(); });
    audio.onstatechange = null; if (audio.state !== 'closed') audio.close();
    rec?.remove(); rec = null;
  };
  try {
    audio.resume();
    if (!navigator.mediaDevices) throw new ErroVoz('Este navegador não dá acesso ao microfone.');
    try { fluxo = await navigator.mediaDevices.getUserMedia({ audio: { echoCancellation: false, noiseSuppression: false, autoGainControl: true, channelCount: 1 } }); } catch (e) {
      throw new ErroVoz(e.name === 'NotAllowedError' ? 'Para acompanhar o canto, permita o uso do microfone nos ajustes do navegador. O som não sai do aparelho.' : 'Não consegui usar o microfone. Veja se outro aplicativo está gravando.');
    }
    if (cancelado()) { parar(); return parar; }
    let m;
    try { m = await carregar(); } catch { throw new ErroVoz('Não consegui baixar o reconhecimento de voz. Confira a internet e tente de novo.'); }
    if (cancelado()) { parar(); return parar; }
    rec = new m.KaldiRecognizer(TAXA, JSON.stringify([...frases, '[unk]']));
    rec.on('partialresult', e => rec && aoOuvir(e.result.partial ?? '', false));
    rec.on('result', e => rec && aoOuvir(e.result.text ?? '', true));
    rec.on('error', () => rec && aoFalhar());
    await audio.resume();
    const passo = audio.sampleRate / TAXA;
    let trecho = new Float32Array(TRECHO), cheio = 0, soma = 0, n = 0, limite = passo;
    no = audio.createScriptProcessor(4096, 1, 1);
    no.onaudioprocess = e => {
      // Média das amostras de cada passo: baixa a taxa do aparelho (44 ou 48 kHz) para 16 kHz
      for (const v of e.inputBuffer.getChannelData(0)) {
        soma += v;
        if (++n < limite) continue;
        trecho[cheio++] = soma / n; soma = 0; limite += passo - n; n = 0;
        if (cheio === TRECHO) { rec?.acceptWaveformFloat(trecho, TAXA); trecho = new Float32Array(TRECHO); cheio = 0; }
      }
    };
    audio.createMediaStreamSource(fluxo).connect(no);
    no.connect(audio.destination);
    fluxo.getTracks()[0].onended = aoFalhar;
    audio.onstatechange = () => { if (audio.state === 'interrupted') aoFalhar(); }; // ligação ou outro app no iPhone
    return parar;
  } catch (e) { parar(); throw e; }
}
