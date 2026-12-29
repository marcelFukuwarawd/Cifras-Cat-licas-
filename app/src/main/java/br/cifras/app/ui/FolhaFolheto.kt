package br.cifras.app.ui

import android.content.ClipData
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import br.cifras.app.dados.Biblioteca
import br.cifras.app.dados.Conteudo
import br.cifras.app.dados.FolhaA4
import br.cifras.app.dados.Folheto
import br.cifras.app.dados.Musica
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** Todas as músicas da playlist num PDF só, na ordem e nos tons escolhidos, uma por folha. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolhaFolheto(biblioteca: Biblioteca, nome: String, musicas: List<Musica>, tons: Map<String, Int>, fechar: () -> Unit) {
    ModalBottomSheet(fechar, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { ConteudoFolheto(biblioteca, nome, musicas, tons, fechar) }
}

@Composable
fun ConteudoFolheto(biblioteca: Biblioteca, nome: String, musicas: List<Musica>, tons: Map<String, Int>, fechar: () -> Unit) {
    val contexto = LocalContext.current
    val escopo = rememberCoroutineScope()
    var tentativa by remember { mutableIntStateOf(0) }
    var abertas by remember { mutableIntStateOf(0) }
    /** Só na memória, enquanto esta folha está aberta; null nas que não abriram. */
    var conteudos by remember { mutableStateOf<List<Conteudo?>?>(null) }
    var soLetra by remember { mutableStateOf(biblioteca.pessoal.value.soLetra) }
    var montando by remember { mutableStateOf(false) }
    val arquivo = FolhaA4.nomeSeguro(nome)

    LaunchedEffect(tentativa) {
        conteudos = null; abertas = 0
        val vez = Semaphore(4)
        conteudos = coroutineScope {
            musicas.map { m ->
                async {
                    vez.withPermit {
                        try { biblioteca.abrir(m).takeIf { it.paginas.isNotEmpty() || it.cifra.linhas.isNotEmpty() } }
                        catch (e: CancellationException) { throw e } catch (e: Exception) { null }
                    }.also { abertas++ }
                }
            }.awaitAll()
        }
    }
    val prontas = musicas.zip(conteudos ?: musicas.map { null }).mapNotNull { (m, c) -> c?.let { m to it } }

    suspend fun montar(): ByteArray? = withContext(Dispatchers.Default) {
        runCatching {
            java.io.ByteArrayOutputStream().also { s -> FolhaA4.gravar(prontas.map { (m, c) -> FolhaA4(contexto, m.titulo, c, tons[m.id] ?: 0, soLetra) }, s) }.toByteArray()
        }.getOrNull()
    }
    fun comPdf(acao: suspend (ByteArray) -> Unit) {
        montando = true
        escopo.launch {
            val pdf = montar()
            if (pdf == null) Toast.makeText(contexto, "Não consegui montar o folheto. Tente de novo.", Toast.LENGTH_LONG).show() else acao(pdf)
            montando = false
        }
    }
    val salvar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { destino ->
        if (destino != null) comPdf { pdf ->
            val ok = withContext(Dispatchers.IO) { runCatching { contexto.contentResolver.openOutputStream(destino, "wt")!!.use { it.write(pdf) } }.isSuccess }
            Toast.makeText(contexto, if (ok) "PDF salvo" else "Não consegui salvar o PDF. Tente em outra pasta.", Toast.LENGTH_LONG).show()
            if (ok) fechar()
        }
    }

    Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 20.dp), Arrangement.spacedBy(10.dp)) {
        Text("Folheto em PDF", style = MaterialTheme.typography.titleLarge)
        val lidas = conteudos
        if (lidas == null) {
            Text("Abrindo as músicas: $abertas de ${musicas.size}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            LinearProgressIndicator({ abertas / musicas.size.toFloat() }, Modifier.fillMaxWidth())
        } else {
            val folhas = prontas.sumOf { (_, c) -> maxOf(1, c.paginas.size) }
            Text("${contar(folhas, "folha A4", "folhas A4")}, na ordem e nos tons da playlist", color = MaterialTheme.colorScheme.onSurfaceVariant)
            val faltaram = musicas.zip(lidas).filter { it.second == null }.map { it.first.titulo }
            if (faltaram.isNotEmpty()) {
                Text("Não consegui abrir e vão ficar de fora: ${faltaram.joinToString(", ")}.", color = MaterialTheme.colorScheme.error)
                TextButton({ tentativa++ }) { Text("Tentar de novo") }
            }
        }
        Row(Modifier.fillMaxWidth().clickable { soLetra = !soLetra }.heightIn(min = 56.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Só a letra")
                Text("Sem as cifras, para o povo cantar", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(soLetra, { soLetra = it })
        }
        val pode = prontas.isNotEmpty() && !montando
        Button({
            comPdf { pdf ->
                val i = Intent(Intent.ACTION_SEND).setType("application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                val onde = Folheto.oferecer(contexto, arquivo, pdf)
                i.putExtra(Intent.EXTRA_STREAM, onde); i.clipData = ClipData.newRawUri(arquivo, onde)
                contexto.startActivity(Intent.createChooser(i, "Enviar o folheto"))
            }
        }, Modifier.fillMaxWidth(), enabled = pode) { Text(if (montando) "Montando o folheto" else "Enviar") }
        OutlinedButton({ comPdf { pdf -> imprimir(contexto, arquivo, prontas.sumOf { (_, c) -> maxOf(1, c.paginas.size) }) { it.write(pdf) }; fechar() } }, Modifier.fillMaxWidth(), enabled = pode) { Text("Imprimir") }
        OutlinedButton({ salvar.launch(arquivo) }, Modifier.fillMaxWidth(), enabled = pode) { Text("Salvar o arquivo") }
    }
}
