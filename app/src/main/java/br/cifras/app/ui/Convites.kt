package br.cifras.app.ui

import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import br.cifras.app.dados.Musica
import br.cifras.nucleo.Convite

/** Abre o WhatsApp (ou o Business) com a mensagem pronta; sem nenhum dos dois, oferece os outros aplicativos. */
fun enviarPeloWhatsApp(contexto: Context, mensagem: String) {
    val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, mensagem)
    for (app in listOf("com.whatsapp", "com.whatsapp.w4b")) {
        try { return contexto.startActivity(Intent(i).setPackage(app)) } catch (_: ActivityNotFoundException) {}
    }
    contexto.startActivity(Intent.createChooser(i, "Enviar a playlist"))
}

/** Mostra a playlist que chegou antes de guardá-la. */
@Composable
fun DialogoConvite(c: Convite, musicas: List<Musica>, receber: () -> Unit, fechar: () -> Unit) {
    val porId = remember(musicas) { musicas.associateBy { it.id } }
    val achadas = c.musicas.mapNotNull { porId[it.first] }
    val faltam = c.musicas.size - achadas.size
    AlertDialog(
        fechar,
        { TextButton(receber, enabled = achadas.isNotEmpty()) { Text("Adicionar") } },
        dismissButton = { TextButton(fechar) { Text("Cancelar") } },
        title = { Text("Receber “${c.nome}”?") },
        text = {
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) {
                if (musicas.isEmpty()) Text("Esperando a lista de músicas da pasta.")
                else {
                    if (achadas.isEmpty()) Text("Nenhuma destas músicas está na sua pasta.")
                    achadas.forEachIndexed { i, m -> Text("${i + 1}. ${m.titulo}") }
                    if (achadas.isNotEmpty() && faltam > 0) Text(if (faltam == 1) "1 música não está na sua pasta e fica de fora." else "$faltam músicas não estão na sua pasta e ficam de fora.")
                    if (achadas.isNotEmpty()) Text("As músicas ficam nos tons de quem mandou.", Modifier.fillMaxWidth())
                }
            }
        },
    )
}

/** Outro caminho, para quando tocar no link não abre o aplicativo: colar a mensagem. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolhaColar(recebeu: (Convite) -> Unit, fechar: () -> Unit) {
    ModalBottomSheet(fechar, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { ConteudoColar(recebeu) }
}

@Composable
fun ConteudoColar(recebeu: (Convite) -> Unit) {
    val contexto = LocalContext.current
    var erro by remember { mutableStateOf(false) }
    Column(Modifier.navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 20.dp), Arrangement.spacedBy(12.dp)) {
        Text("Receber playlist", style = MaterialTheme.typography.titleLarge)
        Text("1. No WhatsApp, segure o dedo na mensagem da playlist e toque em Copiar.")
        Text("2. Volte aqui e toque no botão abaixo.")
        if (erro) Text("Não achei uma playlist no que foi copiado. Copie a mensagem inteira e tente de novo.", color = MaterialTheme.colorScheme.error)
        Button({
            val texto = contexto.getSystemService(ClipboardManager::class.java)?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(contexto)?.toString().orEmpty()
            Convite.ler(texto)?.let(recebeu) ?: run { erro = true }
        }, Modifier.fillMaxWidth()) { Text("Colar a mensagem") }
    }
}
