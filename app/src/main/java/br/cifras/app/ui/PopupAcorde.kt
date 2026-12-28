package br.cifras.app.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import br.cifras.nucleo.Acordes
import br.cifras.nucleo.Forma
import br.cifras.nucleo.Violao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** O desenho do acorde no violão, perto de onde a pessoa tocou ([onde], na janela). As setas percorrem o braço. */
@Composable
fun PopupAcorde(acorde: String, onde: Rect, fechar: () -> Unit) {
    val margem = with(LocalDensity.current) { 8.dp.roundToPx() }
    val lugar = remember(onde) {
        object : PopupPositionProvider {
            override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
                val x = (onde.center.x - popupContentSize.width / 2f).toInt().coerceIn(margem, maxOf(margem, windowSize.width - popupContentSize.width - margem))
                val acima = onde.top.toInt() - popupContentSize.height - margem
                val abaixo = onde.bottom.toInt() + margem
                val y = if (abaixo + popupContentSize.height <= anchorBounds.bottom) abaixo else maxOf(margem, acima)
                return IntOffset(x, y)
            }
        }
    }
    Popup(lugar, fechar, PopupProperties(focusable = true)) { CartaoAcorde(acorde) }
}

@Composable
fun CartaoAcorde(acorde: String) {
    val formas = remember(acorde) { Violao.formas(acorde) }
    var atual by remember(acorde) { mutableIntStateOf(0) }
    val forma = formas.getOrNull(atual) ?: return
    val violao = remember { SomDoViolao() }
    val escopo = rememberCoroutineScope()
    DisposableEffect(violao) { onDispose { violao.parar() } }
    val cores = MaterialTheme.colorScheme

    Surface(shape = RoundedCornerShape(20.dp), color = cores.surfaceContainerHigh, shadowElevation = 8.dp) {
        Column(Modifier.padding(horizontal = 4.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(Acordes.limpar(acorde), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = cores.primary)
                FilledTonalIconButton({ escopo.launch { violao.tocar(forma) } }, Modifier.padding(start = 10.dp).size(40.dp)) { Icon(Icons.Default.PlayArrow, "Tocar o acorde") }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val varias = formas.size > 1
                IconButton({ atual = (atual + formas.size - 1) % formas.size }, enabled = varias) { if (varias) Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Posição anterior", Modifier.size(32.dp)) }
                BracoDoViolao(forma, Modifier.size(150.dp, 168.dp))
                IconButton({ atual = (atual + 1) % formas.size }, enabled = varias) { if (varias) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Próxima posição", Modifier.size(32.dp)) }
            }
            Text(forma.lugar(), style = MaterialTheme.typography.titleSmall)
            if (formas.size > 1) Text("${atual + 1} de ${formas.size}", style = MaterialTheme.typography.bodySmall, color = cores.onSurfaceVariant)
        }
    }
}

private fun Forma.lugar() = if (temSolta) "Com cordas soltas" else (if (pestana != null) "Pestana na " else "Na ") + "${casa}ª casa"

/** Seis cordas e quatro casas, de pé, como nos livros: a corda grave fica à esquerda. */
@Composable
private fun BracoDoViolao(forma: Forma, modifier: Modifier) {
    val cores = MaterialTheme.colorScheme
    val medidor = rememberTextMeasurer()
    val fala = forma.casas.mapIndexed { i, c -> "${6 - i}ª corda " + when (c) { -1 -> "não toca"; 0 -> "solta"; else -> "casa $c" } }.joinToString(", ")
    Canvas(modifier.semantics { contentDescription = fala }) {
        val esquerda = 30.dp.toPx(); val topo = 26.dp.toPx()
        val passo = (size.width - esquerda * 2) / 5; val casa = (size.height - topo - 6.dp.toPx()) / Forma.CASAS
        val raio = 9.dp.toPx()
        fun x(corda: Int) = esquerda + passo * corda
        fun y(c: Int) = topo + casa * (c - forma.inicio + 0.5f)
        for (c in 0..Forma.CASAS) drawLine(cores.outline, Offset(x(0), topo + casa * c), Offset(x(5), topo + casa * c), 1.dp.toPx())
        for (i in 0..5) drawLine(cores.onSurfaceVariant, Offset(x(i), topo), Offset(x(i), topo + casa * Forma.CASAS), (2.2f - i * 0.25f).dp.toPx())
        if (forma.inicio == 1) drawLine(cores.onSurface, Offset(x(0), topo), Offset(x(5), topo), 5.dp.toPx(), StrokeCap.Round)
        else medidor.measure("${forma.inicio}ª", TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = cores.onSurface)).let { drawText(it, topLeft = Offset(x(0) - raio - 2.dp.toPx() - it.size.width, y(forma.inicio) - it.size.height / 2f)) }
        forma.casas.forEachIndexed { i, c ->
            val centro = Offset(x(i), 11.dp.toPx()); val r = 5.dp.toPx(); val traco = 1.8.dp.toPx()
            if (c == 0) drawCircle(cores.onSurface, r, centro, style = Stroke(traco))
            if (c < 0) { drawLine(cores.onSurfaceVariant, centro - Offset(r, r), centro + Offset(r, r), traco); drawLine(cores.onSurfaceVariant, centro + Offset(r, -r), centro + Offset(-r, r), traco) }
        }
        forma.pestana?.let { drawRoundRect(cores.primary, Offset(x(it.first) - raio, y(forma.casa) - raio), Size(x(it.last) - x(it.first) + raio * 2, raio * 2), CornerRadius(raio)) }
        forma.casas.forEachIndexed { i, c ->
            if (c <= 0) return@forEachIndexed
            val ponto = Offset(x(i), y(c)); val naPestana = forma.pestana != null && c == forma.casa
            if (!naPestana) drawCircle(cores.primary, raio, ponto)
            if (!naPestana || i == forma.pestana!!.first) medidor.measure("${forma.dedos[i]}", TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = cores.onPrimary)).let { drawText(it, topLeft = ponto - Offset(it.size.width / 2f, it.size.height / 2f)) }
        }
    }
}

/** Toca o acorde, calculado na hora: nenhum arquivo de som acompanha o aplicativo. */
private class SomDoViolao {
    private var faixa: AudioTrack? = null

    suspend fun tocar(forma: Forma) {
        val som = withContext(Dispatchers.Default) { Violao.som(forma, TAXA) }
        parar()
        runCatching { // sem saída de som livre, o desenho continua servindo
            faixa = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(TAXA).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(som.size * 2).build().also { it.write(som, 0, som.size); it.play() }
        }
    }

    fun parar() { faixa?.runCatching { release() }; faixa = null }

    private companion object { const val TAXA = 44100 }
}
