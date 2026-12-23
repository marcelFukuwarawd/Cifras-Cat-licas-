package br.cifras.app.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import br.cifras.app.dados.Drive
import br.cifras.app.dados.ErroDrive
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelaConectar(biblioteca: Biblioteca, voltar: () -> Unit) {
    val contexto = LocalContext.current
    val escopo = rememberCoroutineScope()
    val codigo = remember { contexto.assets.open("google-drive.gs").bufferedReader().readText() }
    var link by rememberSaveable { mutableStateOf(biblioteca.pessoal.value.link.orEmpty()) }
    var copiado by remember { mutableStateOf(false) }
    var ocupado by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }

    fun conectar() {
        val valido = Drive.linkValido(link)
        if (valido == null) { erro = "O link deve começar com https://script.google.com e terminar em /exec."; return }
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
                title = { Text("Conectar ao Google Drive") },
                navigationIcon = { IconButton(voltar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { borda ->
        Column(Modifier.padding(borda).imePadding().verticalScroll(rememberScrollState()).padding(20.dp), Arrangement.spacedBy(22.dp)) {
            Text("Sua pasta continua privada. Você instala um pequeno leitor na sua própria conta do Google, e só este aplicativo usa o link dele. Leva uns 3 minutos e é mais fácil no computador.", style = MaterialTheme.typography.bodyLarge)
            Passo(1, "Copie o código do leitor", "Se for usar o computador, envie o código para você mesmo.") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button({
                        (contexto.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Código", codigo))
                        copiado = true
                    }) { Text(if (copiado) "Copiado" else "Copiar código") }
                    OutlinedButton({
                        contexto.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, "Leitor Cifras Católicas").putExtra(Intent.EXTRA_TEXT, codigo), "Enviar código"))
                    }) { Text("Enviar") }
                }
            }
            Passo(2, "Crie o projeto no Google", "Entre em script.google.com com a conta dona da pasta e toque em “Novo projeto”. Apague o que estiver lá, cole o código e salve.") {
                OutlinedButton({
                    try { contexto.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://script.google.com/home/projects/create"))) } catch (_: ActivityNotFoundException) { erro = "Abra script.google.com no navegador." }
                }) { Text("Abrir script.google.com") }
            }
            Passo(3, "Autorize e implante", "Escolha a função “testar” e toque em Executar para autorizar. O Google avisa que o app não foi verificado: é o seu próprio código, então toque em Avançado e continue. Depois vá em Implantar > Nova implantação > App da Web, com “Executar como: Eu” e “Quem pode acessar: Qualquer pessoa”.") {}
            Passo(4, "Cole aqui o link do app da Web", "Ele funciona como uma senha da pasta: não compartilhe.") {
                OutlinedTextField(link, { link = it; erro = null }, Modifier.fillMaxWidth(), label = { Text("Link") }, singleLine = true, isError = erro != null, supportingText = erro?.let { { Text(it) } })
                Button({ conectar() }, Modifier.padding(top = 8.dp), enabled = link.isNotBlank() && !ocupado) {
                    if (ocupado) CircularProgressIndicator(Modifier.padding(end = 10.dp).size(16.dp), strokeWidth = 2.dp)
                    Text(if (ocupado) "Conferindo a pasta" else "Conectar")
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
