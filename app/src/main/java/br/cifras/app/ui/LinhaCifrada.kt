package br.cifras.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import br.cifras.nucleo.Linha
import br.cifras.nucleo.palavras

private class Desenho(val texto: TextLayoutResult, val x: Float, val y: Float, val acorde: String? = null)

/** Desenho pronto de uma linha: letra e acordes já posicionados, com quebras para caber na tela. */
class Diagrama private constructor(private val itens: List<Desenho>, val largura: Float, val altura: Float) {
    fun desenhar(escopo: androidx.compose.ui.graphics.drawscope.DrawScope) = itens.forEach { escopo.drawText(it.texto, topLeft = Offset(it.x, it.y)) }

    /** O acorde em [ponto], com uma [folga] em volta para o dedo, e onde ele está. */
    fun acordeEm(ponto: Offset, folga: Float): Pair<String, Rect>? = itens.filter { it.acorde != null }
        .map { it.acorde!! to Rect(Offset(it.x, it.y), Size(it.texto.size.width.toFloat(), it.texto.size.height.toFloat())) }
        .filter { (_, r) -> r.inflate(folga).contains(ponto) }.minByOrNull { (_, r) -> Math.abs(r.center.x - ponto.x) }

    companion object {
        /**
         * Cada acorde começa exatamente sobre a letra marcada no arquivo. A letra corre na largura
         * natural; só abre espaço quando dois acordes se encostariam. A quebra é sempre entre palavras
         * e leva junto os acordes delas.
         */
        fun montar(linha: Linha, transpor: (String) -> String, medidor: TextMeasurer, letra: TextStyle, acorde: TextStyle, larguraMax: Float): Diagrama {
            fun medir(t: String, e: TextStyle) = medidor.measure(t, e, softWrap = false, maxLines = 1)
            val folga = medir("n", acorde).size.width * 0.6f
            val alturaAcorde = if (linha.acordes.isEmpty()) 0f else medir("A", acorde).size.height * 0.94f
            val alturaLetra = medir("A", letra).size.height.toFloat()
            val itens = mutableListOf<Desenho>()
            var x = 0f
            var y = 0f
            var fimAcorde = -folga
            var largura = 0f

            for (palavra in linha.palavras()) {
                val textos = palavra.map { medir(it.texto, letra) }
                val visiveis = palavra.map { medir(it.texto.trimEnd(), letra).size.width.toFloat() }
                val acordes = palavra.map { p -> p.acorde?.let { medir(transpor(it), acorde) } }

                // Posições da palavra a partir de x, afastando pedaços só se os acordes colidirem
                fun posicionar(inicio: Float, fimAnterior: Float): Pair<List<Float>, Float> {
                    var px = inicio
                    var fim = fimAnterior
                    val xs = palavra.indices.map { i ->
                        acordes[i]?.let { a -> px = maxOf(px, fim + folga); fim = px + a.size.width }
                        px.also { px += textos[i].size.width }
                    }
                    return xs to fim
                }

                var (xs, fim) = posicionar(x, fimAcorde)
                val direita = maxOf(xs.last() + visiveis.last(), if (acordes.any { it != null }) fim else 0f)
                if (direita > larguraMax && x > 0f) {
                    y += alturaAcorde + alturaLetra
                    x = 0f
                    val r = posicionar(0f, -folga)
                    xs = r.first
                    fim = r.second
                }
                palavra.indices.forEach { i ->
                    acordes[i]?.let { itens += Desenho(it, xs[i], y, it.layoutInput.text.text) }
                    if (palavra[i].texto.isNotBlank()) itens += Desenho(textos[i], xs[i], y + alturaAcorde)
                }
                x = xs.last() + textos.last().size.width
                fimAcorde = fim
                largura = maxOf(largura, xs.last() + visiveis.last(), if (acordes.any { it != null }) fim else 0f)
            }
            return Diagrama(itens, largura, y + alturaAcorde + alturaLetra)
        }
    }
}

@Composable
fun LinhaCifrada(linha: Linha, tom: Int, transpor: (String) -> String, medidor: TextMeasurer, letra: TextStyle, acorde: TextStyle, larguraMax: Float, modifier: Modifier = Modifier, aoTocarAcorde: (String, Rect) -> Unit = { _, _ -> }) {
    val d = remember(linha, tom, letra, acorde, larguraMax) { Diagrama.montar(linha, transpor, medidor, letra, acorde, larguraMax) }
    val dens = LocalDensity.current
    var lugar by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val tocar by rememberUpdatedState(aoTocarAcorde)
    // Só o toque em cima de um acorde fica aqui; os outros seguem para a linha.
    val toque = Modifier.onGloballyPositioned { lugar = it }.pointerInput(d) {
        awaitEachGesture {
            val (acorde, onde) = d.acordeEm(awaitFirstDown().position, 8.dp.toPx()) ?: return@awaitEachGesture
            currentEvent.changes.forEach { it.consume() }
            waitForUpOrCancellation()?.let { it.consume(); lugar?.takeIf { l -> l.isAttached }?.let { l -> tocar(acorde, onde.translate(l.positionInWindow())) } }
        }
    }
    Canvas(modifier.then(toque).size(with(dens) { d.largura.toDp() }, with(dens) { d.altura.toDp() }).semantics { contentDescription = linha.texto }) { d.desenhar(this) }
}
