package br.cifras.app.dados

import android.graphics.Bitmap
import br.cifras.nucleo.Cifra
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
    @Transient val titulo: String = tituloDoArquivo(nome)
    @Transient val chave: String = chaveAlfabetica(titulo)
    @Transient val busca: String = titulo.semAcentos()
    /** Tom escrito no nome do arquivo, como em "Mãe do céu morena (C)". */
    @Transient val tom: String? = tomDoTitulo(titulo)?.nome
    val letra: Char get() = chave.firstOrNull()?.takeIf { it in 'a'..'z' }?.uppercaseChar() ?: '#'
}

/** O que há dentro do arquivo, só em memória. [paginas] é usado quando o PDF é uma imagem escaneada. */
class Conteudo(val cifra: Cifra, val paginas: List<Bitmap> = emptyList())

@Serializable
data class Playlist(val id: String, val nome: String, val musicas: List<String> = emptyList())

/** O que é do usuário (e não do Drive). */
@Serializable
data class Pessoal(
    /** Código da pasta do Drive. */
    val pasta: String? = null,
    val playlists: List<Playlist> = emptyList(),
    val tons: Map<String, Int> = emptyMap(),
    val tamanhoLetra: Float = 18f,
)

enum class Ordem(val rotulo: String) { NOME("Nome"), MODIFICADO("Última edição") }
enum class Periodo(val rotulo: String, val dias: Int) { SEMANA("7 dias", 7), MES("30 dias", 30), ANO("1 ano", 365) }

data class Filtro(
    val busca: String = "",
    val letra: Char? = null,
    val ordem: Ordem = Ordem.NOME,
    val decrescente: Boolean = false,
    val formatos: Set<Formato> = emptySet(),
    val periodo: Periodo? = null,
) {
    /** Quantos ajustes da folha de filtros estão ativos. */
    val ativos: Int get() = listOf(ordem != Ordem.NOME || decrescente, formatos.isNotEmpty(), periodo != null).count { it }

    fun aplicar(musicas: List<Musica>, agora: Long = System.currentTimeMillis()): List<Musica> {
        val termos = busca.semAcentos().split(' ').filter { it.isNotBlank() }
        val lista = musicas.filter { m ->
            (letra == null || m.letra == letra) &&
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
