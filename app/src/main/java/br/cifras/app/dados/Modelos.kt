package br.cifras.app.dados

import android.graphics.Bitmap
import br.cifras.nucleo.Cifra
import br.cifras.nucleo.Compasso
import br.cifras.nucleo.Timbre
import br.cifras.nucleo.chaveAlfabetica
import br.cifras.nucleo.semAcentos
import br.cifras.nucleo.tituloDoArquivo
import br.cifras.nucleo.tomDoTitulo
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

enum class Formato(val rotulo: String) { GOOGLE("Google Docs"), PDF("PDF"), WORD("Word"), TEXTO("Texto") }

/** Um arquivo da pasta. Só a ficha dele: a letra é lida do Drive quando a música é aberta. */
@Serializable
data class Musica(val id: String, val nome: String, val formato: Formato, val modificado: Long) {
    @Transient val titulo: String = tituloDoArquivo(semClasses(nome))
    @Transient val chave: String = chaveAlfabetica(titulo)
    @Transient val busca: String = titulo.semAcentos()
    @Transient val sugeridas: Set<Classe> = classesDoNome(nome) ?: classesSugeridas(titulo)
    /** Quando e sobre o que é, se vier escondido no nome do arquivo. */
    @Transient val etiquetas: Etiquetas? = etiquetasDoNome(nome)
    /** Tom escrito no nome do arquivo, como em "Mãe do céu morena (C)". */
    @Transient val tom: String? = tomDoTitulo(titulo)?.nome
    val letra: Char get() = chave.firstOrNull()?.takeIf { it in 'a'..'z' }?.uppercaseChar() ?: '#'
}

/** O que há dentro do arquivo, só em memória. [paginas] é usado quando o PDF é uma imagem escaneada. */
class Conteudo(val cifra: Cifra, val paginas: List<Bitmap> = emptyList())

@Serializable
data class Playlist(val id: String, val nome: String, val musicas: List<String> = emptyList())

/** Como o karaokê toca uma música. [andamento]: tempos por minuto. */
@Serializable
data class Ritmo(val compasso: Compasso, val andamento: Int = compasso.andamento) {
    companion object { const val MAIS_LENTO = 32; const val MAIS_RAPIDO = 200 }
}

/** Velocidade da rolagem automática, de 1 a 20. */
object Rolagem { const val PADRAO = 4; const val MAXIMA = 20 }

/** O que é do usuário (e não do Drive). */
@Serializable
data class Pessoal(
    /** Código da pasta do Drive. */
    val pasta: String? = null,
    val playlists: List<Playlist> = emptyList(),
    val tons: Map<String, Int> = emptyMap(),
    /** Classificações que o usuário mudou (vazio: ele tirou todas), pelo código do arquivo no Drive (mudar o nome dele não as perde). */
    val classes: Map<String, Set<Classe>> = emptyMap(),
    val tamanhoLetra: Float = 18f,
    val timbre: Timbre = Timbre.VIOLAO,
    /** Compasso e velocidade do karaokê escolhidos em cada música. */
    val ritmos: Map<String, Ritmo> = emptyMap(),
    /** Mostra as músicas sem as cifras, para quem só canta. Vale para todas, até desligar. */
    val soLetra: Boolean = false,
    /** Velocidade da rolagem automática escolhida em cada música. */
    val rolagens: Map<String, Int> = emptyMap(),
    /** Já passou para a pasta nova; não troca de novo se a pessoa escolher a antiga. */
    val trocou: Boolean = false,
)

/** Leva playlists, tons, ritmos e classificações para as cópias das músicas na pasta nova. */
fun Pessoal.trocar(trocas: Map<String, String>): Pessoal {
    fun novo(id: String) = trocas[id] ?: id
    return copy(
        pasta = pasta?.let(::novo), trocou = true,
        playlists = playlists.map { p -> p.copy(musicas = p.musicas.map(::novo)) },
        tons = tons.mapKeys { novo(it.key) }, classes = classes.mapKeys { novo(it.key) }, ritmos = ritmos.mapKeys { novo(it.key) }, rolagens = rolagens.mapKeys { novo(it.key) },
    )
}

enum class Ordem(val rotulo: String) { NOME("Nome"), MODIFICADO("Última edição") }
enum class Periodo(val rotulo: String, val dias: Int) { SEMANA("7 dias", 7), MES("30 dias", 30), ANO("1 ano", 365) }

data class Filtro(
    val busca: String = "",
    val letra: Char? = null,
    val classe: Classe? = null,
    val ordem: Ordem = Ordem.NOME,
    val decrescente: Boolean = false,
    val formatos: Set<Formato> = emptySet(),
    val periodo: Periodo? = null,
) {
    /** Quantos ajustes da folha de filtros estão ativos. */
    val ativos: Int get() = listOf(ordem != Ordem.NOME || decrescente, formatos.isNotEmpty(), periodo != null).count { it }

    fun aplicar(musicas: List<Musica>, classes: Map<String, Set<Classe>> = emptyMap(), agora: Long = System.currentTimeMillis()): List<Musica> {
        val termos = busca.semAcentos().split(' ').filter { it.isNotBlank() }
        val lista = musicas.filter { m ->
            (letra == null || m.letra == letra) &&
                (classe == null || classe in classes[m.id].orEmpty()) &&
                (formatos.isEmpty() || m.formato in formatos) &&
                (periodo == null || agora - m.modificado <= periodo.dias * 86_400_000L) &&
                termos.all { it in m.busca }
        }
        val porNome = compareBy<Musica>({ it.letra == '#' }, { it.chave })
        val base: Comparator<Musica> = when (ordem) {
            Ordem.NOME -> porNome
            Ordem.MODIFICADO -> compareBy { it.modificado }
        }
        return lista.sortedWith((if (decrescente) base.reversed() else base).then(porNome))
    }
}
