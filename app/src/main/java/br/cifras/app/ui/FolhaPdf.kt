package br.cifras.app.ui

import android.content.Context
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import br.cifras.app.dados.Conteudo
import br.cifras.app.dados.FolhaA4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Salvar ou imprimir a música em uma folha A4, no tom escolhido na tela. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolhaPdf(titulo: String, conteudo: Conteudo, semitons: Int, fechar: () -> Unit) {
    ModalBottomSheet(fechar) { ConteudoPdf(titulo, conteudo, semitons, fechar) }
}

@Composable
fun ConteudoPdf(titulo: String, conteudo: Conteudo, semitons: Int, fechar: () -> Unit) {
    val contexto = LocalContext.current
    val escopo = rememberCoroutineScope()
    var gravando by remember { mutableStateOf(false) }
    val cifra = conteudo.cifra
    val nome = FolhaA4.nomeDoArquivo(titulo, cifra, semitons)
    // O arquivo vai direto para o lugar que a pessoa escolher; nada fica guardado no aplicativo
    val salvar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { destino ->
        if (destino == null) return@rememberLauncherForActivityResult
        gravando = true
        escopo.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { contexto.contentResolver.openOutputStream(destino, "wt")!!.use { FolhaA4(contexto, titulo, conteudo, semitons).gravar(it) } }.isSuccess
            }
            Toast.makeText(contexto, if (ok) "PDF salvo" else "Não consegui salvar o PDF. Tente em outra pasta.", Toast.LENGTH_LONG).show()
            gravando = false
            if (ok) fechar()
        }
    }
    Column(Modifier.navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 20.dp), Arrangement.spacedBy(10.dp)) {
        Text("Exportar em PDF", style = MaterialTheme.typography.titleLarge)
        val tom = cifra.tomOriginal?.takeIf { cifra.temAcordes && conteudo.paginas.isEmpty() }?.transpor(semitons)?.nome
        Text(if (tom != null) "Uma folha A4, no tom de $tom" else "Folha A4", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button({ imprimir(contexto, nome, maxOf(1, conteudo.paginas.size), FolhaA4(contexto, titulo, conteudo, semitons)::gravar); fechar() }, Modifier.fillMaxWidth(), enabled = !gravando) { Text("Imprimir") }
        OutlinedButton({ salvar.launch(nome) }, Modifier.fillMaxWidth(), enabled = !gravando) { Text(if (gravando) "Salvando" else "Salvar o arquivo") }
    }
}

internal fun imprimir(contexto: Context, nome: String, paginas: Int, gravar: (java.io.OutputStream) -> Unit) {
    val servico = contexto.getSystemService(PrintManager::class.java)
    val adaptador = object : PrintDocumentAdapter() {
        override fun onLayout(antes: PrintAttributes?, depois: PrintAttributes, cancelar: CancellationSignal, retorno: LayoutResultCallback, extras: Bundle?) {
            if (cancelar.isCanceled) return retorno.onLayoutCancelled()
            retorno.onLayoutFinished(PrintDocumentInfo.Builder(nome).setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(paginas).build(), depois != antes)
        }

        override fun onWrite(faixas: Array<out PageRange>, destino: ParcelFileDescriptor, cancelar: CancellationSignal, retorno: WriteResultCallback) {
            try {
                ParcelFileDescriptor.AutoCloseOutputStream(destino).use(gravar)
                retorno.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
                retorno.onWriteFailed("Não consegui montar a folha.")
            }
        }
    }
    val a4 = PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).setMinMargins(PrintAttributes.Margins.NO_MARGINS).build()
    runCatching { servico!!.print(nome, adaptador, a4) }.onFailure { Toast.makeText(contexto, "Este aparelho não tem impressão. Use Salvar o arquivo.", Toast.LENGTH_LONG).show() }
}
