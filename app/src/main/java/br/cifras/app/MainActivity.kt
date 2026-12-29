package br.cifras.app

import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.remember
import br.cifras.app.ui.DialogoConvite
import br.cifras.nucleo.Convite
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.LaunchedEffect
import br.cifras.app.dados.Biblioteca
import br.cifras.app.ui.TelaConectar
import br.cifras.app.ui.TelaInicio
import br.cifras.app.ui.TelaMissa
import br.cifras.app.ui.TelaMusica
import br.cifras.app.ui.TelaPlaylist
import br.cifras.app.ui.Tema
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    /** Playlist que chegou pelo link e espera a confirmação. */
    private var recebida by mutableStateOf<Convite?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val app = application as CifrasApp
        setContent { Tema { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Navegacao(app.biblioteca, recebida) { recebida = null } } } }
        if (savedInstanceState == null) lerLink(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        lerLink(intent)
    }

    private fun lerLink(i: Intent) {
        // Aberto pela lista de recentes, o Android entrega de novo o link antigo
        if (i.action != Intent.ACTION_VIEW || i.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        recebida = Convite.ler(i.dataString.orEmpty())
        if (recebida == null) Toast.makeText(this, "Este link não traz uma playlist.", Toast.LENGTH_LONG).show()
    }
}

private const val INICIO = "inicio"
private const val CONECTAR = "conectar"

/** Pilha de telas: "inicio", "conectar", "playlist:<id>", "missa:<data>", "musica:<id>" ou "musica:<id>:<playlist>". */
@Composable
fun Navegacao(biblioteca: Biblioteca, recebida: Convite? = null, tratada: () -> Unit = {}) {
    var pilha by rememberSaveable { mutableStateOf(listOf(INICIO)) }
    val pessoal by biblioteca.pessoal.collectAsStateWithLifecycle()
    var colada by remember { mutableStateOf<Convite?>(null) }
    val ciclo = LocalLifecycleOwner.current

    // Com o app aberto, confere a pasta do Drive ao entrar e a cada 5 minutos.
    LaunchedEffect(pessoal.pasta) {
        if (pessoal.pasta == null) return@LaunchedEffect
        ciclo.repeatOnLifecycle(Lifecycle.State.STARTED) { while (true) { biblioteca.atualizarEmSegundoPlano(); delay(5 * 60_000L) } }
    }

    val abrir: (String) -> Unit = { if (pilha.last() != it) pilha = pilha + it }
    val voltar: () -> Unit = { if (pilha.size > 1) pilha = pilha.dropLast(1) }
    BackHandler(pilha.size > 1, voltar)

    val guardador = rememberSaveableStateHolder()
    val tela = pilha.last()
    guardador.SaveableStateProvider(if (tela.startsWith("musica")) "musica" + pilha.size else tela) {
        val partes = tela.split(':')
        when (partes[0]) {
            CONECTAR -> TelaConectar(biblioteca, voltar)
            "playlist" -> TelaPlaylist(biblioteca, partes[1], voltar) { abrir("musica:$it:${partes[1]}") }
            "missa" -> TelaMissa(biblioteca, java.time.LocalDate.parse(partes[1]), voltar) { abrir("musica:$it") }
            "musica" -> key(partes[1]) {
                TelaMusica(biblioteca, partes[1], partes.getOrNull(2), voltar) { outra -> pilha = pilha.dropLast(1) + "musica:$outra:${partes[2]}" }
            }
            else -> TelaInicio(biblioteca, { abrir("musica:$it") }, { abrir("playlist:$it") }, { abrir(CONECTAR) }, { abrir("missa:$it") }) { colada = it }
        }
    }

    (recebida ?: colada)?.let { c ->
        val musicas by biblioteca.musicas.collectAsStateWithLifecycle()
        val fechar = { colada = null; tratada() }
        DialogoConvite(c, musicas, { fechar(); pilha = listOf(INICIO, "playlist:" + biblioteca.receber(c)) }, fechar)
    }
}
