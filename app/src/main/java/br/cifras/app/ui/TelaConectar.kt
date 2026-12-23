package br.cifras.app.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.cifras.app.dados.Biblioteca
import br.cifras.app.dados.ErroDrive
import br.cifras.nucleo.PastaPublica
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelaConectar(biblioteca: Biblioteca, voltar: () -> Unit) {
    val contexto = LocalContext.current
    val escopo = rememberCoroutineScope()
    var link by rememberSaveable { mutableStateOf(biblioteca.pessoal.value.pasta?.let { "https://drive.google.com/drive/folders/$it" }.orEmpty()) }
    var ocupado by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }

    fun conectar() {
        val valido = PastaPublica.idDoLink(link)
        if (valido == null) { erro = "Esse não é o link de uma pasta. Ele deve começar com https://drive.google.com/drive/folders/"; return }
        ocupado = true
        erro = null
        escopo.launch {
            try {
                biblioteca.conectar(valido)
                biblioteca.atualizarEmSegundoPlano()
                voltar()
            } catch (e: CancellationException) { throw e
            } catch (e: ErroDrive) { erro = e.message
            } catch (e: Exception) { erro = "Não consegui falar com o Google. Confira a internet e tente de novo."
            } finally { ocupado = false }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pasta das músicas") },
                navigationIcon = { IconButton(voltar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { borda ->
        Column(Modifier.padding(borda).imePadding().verticalScroll(rememberScrollState()).padding(20.dp), Arrangement.spacedBy(22.dp)) {
            Passo(1, "Libere a pasta no Google Drive", "Na pasta das músicas, toque em Compartilhar (ou Gerenciar acesso) e mude o acesso geral para “Qualquer pessoa com o link”, como Leitor.") {
                OutlinedButton({
                    try { contexto.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://drive.google.com/drive/my-drive"))) } catch (_: ActivityNotFoundException) { erro = "Abra o Google Drive no navegador." }
                }) { Text("Abrir o Google Drive") }
            }
            Passo(2, "Copie o link e cole aqui", "Na mesma tela, toque em Copiar link. O aplicativo só lê a pasta: nunca altera nada nela.") {
                OutlinedTextField(link, { link = it; erro = null }, Modifier.fillMaxWidth(), label = { Text("Link da pasta") }, singleLine = true, isError = erro != null, supportingText = erro?.let { { Text(it) } })
                Button({ conectar() }, Modifier.padding(top = 8.dp), enabled = link.isNotBlank() && !ocupado) {
                    if (ocupado) CircularProgressIndicator(Modifier.padding(end = 10.dp).size(16.dp), strokeWidth = 2.dp)
                    Text(if (ocupado) "Conferindo a pasta" else "Usar esta pasta")
                }
            }
        }
    }
}

@Composable
private fun Passo(n: Int, titulo: String, texto: String, acao: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(30.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), Alignment.Center) { Text("$n", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer) }
        Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(texto, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            acao()
        }
    }
}
