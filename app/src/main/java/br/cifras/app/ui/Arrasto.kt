package br.cifras.app.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos

/** Arrastar uma linha da lista para outro lugar. A chave de cada linha é o código da música. */
class Arrasto(private val rolagem: LazyListState) {
    /** A linha que está sendo levada. */
    var qual by mutableStateOf<String?>(null)
        private set
    /** A ordem na tela durante o arrasto e até a nova ser guardada. */
    var ordem by mutableStateOf<List<String>?>(null)
        private set
    /** Onde está o alto da linha levada, acompanhando o dedo. */
    private var alto by mutableFloatStateOf(0f)

    private fun linha() = rolagem.layoutInfo.visibleItemsInfo.firstOrNull { it.key == qual }

    fun pegar(id: String, atual: List<String>) {
        if (qual != null) return // um segundo dedo não troca a linha
        qual = id; ordem = atual
        alto = linha()?.offset?.toFloat() ?: 0f
    }

    fun mover(quanto: Float) { alto += quanto; trocar() }

    /** Quanto a linha levada se afasta do lugar que ocupa na lista. */
    fun deslocamento() = linha()?.let { alto - it.offset } ?: 0f

    /**
     * Põe a linha levada no lugar que está sob o meio dela. Com linhas de alturas diferentes, só passa para
     * um lugar onde o meio dela continuaria dentro; senão, ficaria indo e voltando.
     */
    private fun trocar() {
        val lista = ordem ?: return
        val altura = linha()?.size ?: return
        val de = lista.indexOf(qual)
        val meio = alto + altura / 2f
        val vistas = rolagem.layoutInfo.visibleItemsInfo
        val sob = vistas.firstOrNull { meio >= it.offset && meio < it.offset + it.size } ?: vistas.lastOrNull()?.takeIf { meio >= it.offset } ?: vistas.first()
        val para = when {
            sob.index > de && meio < sob.offset + sob.size - altura -> sob.index - 1
            sob.index < de && meio >= sob.offset + altura -> sob.index + 1
            else -> sob.index
        }.coerceIn(lista.indices)
        if (para == de) return
        // Sem isto, a lista rolaria junto com a primeira linha à vista
        val primeira = rolagem.firstVisibleItemIndex
        if (minOf(de, para) <= primeira) rolagem.requestScrollToItem(primeira, rolagem.firstVisibleItemScrollOffset)
        ordem = lista.toMutableList().apply { add(para, removeAt(de)) }
    }

    /** Perto do alto ou do fim da tela, a lista anda sozinha para a linha chegar mais longe. */
    suspend fun rolarNasBordas() {
        while (true) {
            withFrameNanos { }
            val minha = linha() ?: continue
            val tela = rolagem.layoutInfo
            val acima = tela.viewportStartOffset - alto
            val abaixo = alto + minha.size - (tela.viewportEndOffset - minha.size)
            val passo = when { acima > 0 -> -acima; abaixo > 0 -> abaixo; else -> 0f }.coerceIn(-minha.size.toFloat(), minha.size.toFloat()) * 0.12f
            if (passo != 0f) rolagem.dispatchRawDelta(passo)
            trocar()
        }
    }

    /** Devolve a ordem nova, que continua na tela até [esquecer]. */
    fun soltar(): List<String>? { if (qual == null) return null; qual = null; return ordem }
    fun esquecer() { if (qual == null) ordem = null }
}
