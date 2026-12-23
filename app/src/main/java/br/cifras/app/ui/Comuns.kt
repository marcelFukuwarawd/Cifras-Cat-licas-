package br.cifras.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.cifras.app.R
import br.cifras.app.dados.Biblioteca
import br.cifras.app.dados.Musica
import br.cifras.app.dados.Playlist
import java.text.DateFormat
import java.util.Date

fun contar(n: Int, um: String, varios: String) = if (n == 1) "1 $um" else "$n $varios"
fun data(t: Long): String = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(t))
fun tamanho(b: Long): String = if (b < 1024) "$b B" else if (b < 1024 * 1024) "${b / 1024} KB" else "%.1f MB".format(b / 1048576.0)

/** Etiqueta do tom à esquerda do título. */
@Composable
fun SeloTom(tom: String?) {
    Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer), Alignment.Center) {
        if (tom != null) Text(tom, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
        else Icon(painterResource(R.drawable.ic_nota), null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

@Composable
fun ItemMusica(m: Musica, detalhe: String, aoTocar: () -> Unit, fim: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = aoTocar).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp).heightIn(min = 48.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
    ) {
        SeloTom(m.tom)
        Column(Modifier.weight(1f)) {
            Text(m.titulo, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(detalhe, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        fim()
    }
}

@Composable
fun Vazio(icone: Int, titulo: String, texto: String, modifier: Modifier = Modifier, acao: @Composable () -> Unit = {}) {
    Column(modifier.fillMaxWidth().padding(32.dp), Arrangement.spacedBy(12.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        Icon(painterResource(icone), null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
        Text(titulo, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(texto, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        acao()
    }
}

@Composable
fun DialogoNome(titulo: String, inicial: String, confirmar: String, aoFechar: () -> Unit, aoConfirmar: (String) -> Unit) {
    var nome by remember { mutableStateOf(TextFieldValue(inicial, TextRange(0, inicial.length))) }
    val foco = remember { FocusRequester() }
    val pronto = { if (nome.text.isNotBlank()) aoConfirmar(nome.text) }
    AlertDialog(
        onDismissRequest = aoFechar,
        title = { Text(titulo) },
        text = {
            LaunchedEffect(Unit) { foco.requestFocus() }
            OutlinedTextField(
                nome, { nome = it }, Modifier.fillMaxWidth().focusRequester(foco), label = { Text("Nome") }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { pronto() }),
            )
        },
        confirmButton = { TextButton(pronto, enabled = nome.text.isNotBlank()) { Text(confirmar) } },
        dismissButton = { TextButton(aoFechar) { Text("Cancelar") } },
    )
}

/** Folha para pôr ou tirar uma música das playlists, com a opção de criar uma nova. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolhaPlaylists(biblioteca: Biblioteca, playlists: List<Playlist>, musica: String, aoFechar: () -> Unit) {
    var criando by remember { mutableStateOf(false) }
    ModalBottomSheet(aoFechar) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 12.dp)) {
            Text("Adicionar à playlist", Modifier.padding(horizontal = 24.dp, vertical = 8.dp), style = MaterialTheme.typography.titleLarge)
            Row(Modifier.fillMaxWidth().clickable { criando = true }.padding(horizontal = 24.dp, vertical = 14.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                Icon(Icons.Default.Add, null, tint = MaterialTheme.colorScheme.primary)
                Text("Nova playlist", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
            }
            LazyColumn {
                items(playlists, { it.id }) { p ->
                    val tem = musica in p.musicas
                    Row(
                        Modifier.fillMaxWidth().clickable { biblioteca.mudarPlaylist(p.id) { it.copy(musicas = if (tem) it.musicas - musica else it.musicas + musica) } }
                            .padding(horizontal = 24.dp, vertical = 14.dp),
                        Arrangement.spacedBy(16.dp), Alignment.CenterVertically,
                    ) {
                        Icon(painterResource(R.drawable.ic_playlist), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(p.nome, Modifier.weight(1f))
                        if (tem) Icon(Icons.Default.Check, "Já está nesta playlist", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
    if (criando) DialogoNome("Nova playlist", "", "Criar", { criando = false }) { biblioteca.criarPlaylist(it, musica); criando = false }
}
