package br.cifras.app.ui

import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.cifras.app.R
import br.cifras.app.dados.Biblioteca
import br.cifras.app.dados.Classe
import br.cifras.app.dados.Formato
import br.cifras.app.dados.Musica
import br.cifras.app.dados.Playlist
import java.text.DateFormat
import java.util.Date

fun contar(n: Int, um: String, varios: String) = if (n == 1) "1 $um" else "$n $varios"
fun data(t: Long): String = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(t))

/** Círculo com o tipo do arquivo, à esquerda do título. */
@Composable
private fun SeloFormato(formato: Formato) {
    val cores = MaterialTheme.colorScheme
    val pdf = formato == Formato.PDF
    Box(Modifier.size(48.dp)) {
        Box(Modifier.size(44.dp).background(cores.primaryContainer, CircleShape), Alignment.Center) {
            Icon(painterResource(if (pdf) R.drawable.ic_pdf else R.drawable.ic_nota), null, Modifier.size(24.dp), tint = cores.primary)
        }
        if (pdf) Text(
            "PDF", Modifier.align(Alignment.BottomEnd).background(cores.background, RoundedCornerShape(6.dp)).padding(1.5.dp).background(Color(0xFF9E3B40), RoundedCornerShape(4.5.dp)).padding(horizontal = 3.dp),
            color = Color.White, fontSize = 9.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold,
        ) else Box(Modifier.align(Alignment.BottomEnd).background(cores.background, CircleShape).padding(1.5.dp).size(18.dp).background(cores.tertiaryContainer, CircleShape), Alignment.Center) {
            Icon(painterResource(R.drawable.ic_documento), null, Modifier.size(11.dp), tint = cores.onTertiaryContainer)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ItemMusica(m: Musica, detalhe: String, aoTocar: () -> Unit, classes: String = "", aoSegurar: (() -> Unit)? = null, fim: @Composable () -> Unit = {}) {
    val divisoria = MaterialTheme.colorScheme.outlineVariant
    Row(Modifier.fillMaxWidth().combinedClickable(onLongClickLabel = aoSegurar?.let { "Classificar" }, onLongClick = aoSegurar, onClick = aoTocar).padding(start = 16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        SeloFormato(m.formato)
        Row(
            Modifier.weight(1f).padding(end = 16.dp).drawBehind { drawLine(divisoria, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }.heightIn(min = 64.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Text(m.titulo, style = MaterialTheme.typography.bodyLarge, fontSize = 17.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(detalhe, style = MaterialTheme.typography.bodyMedium, letterSpacing = 0.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (classes.isNotEmpty()) Text(classes, style = MaterialTheme.typography.bodyMedium, letterSpacing = 0.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            fim()
        }
    }
}

/** Opção arredondada dos filtros; a escolhida fica cheia e com um visto. */
@Composable
fun Opcao(texto: String, escolhida: Boolean, aoTocar: () -> Unit) {
    val cores = MaterialTheme.colorScheme
    FilterChip(
        escolhida, aoTocar, { Text(texto, Modifier.widthIn(min = 24.dp), style = MaterialTheme.typography.bodyLarge, letterSpacing = 0.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center) }, Modifier.height(36.dp),
        leadingIcon = if (escolhida) { { Icon(Icons.Default.Check, null, Modifier.size(18.dp)) } } else null,
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(labelColor = cores.onPrimaryContainer, selectedContainerColor = cores.primary, selectedLabelColor = cores.onPrimary, selectedLeadingIconColor = cores.onPrimary),
        border = FilterChipDefaults.filterChipBorder(true, escolhida, borderColor = cores.outline),
    )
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

/** Folha para marcar em que momentos a música é usada; dá para marcar vários. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolhaClasses(titulo: String, escolhidas: Set<Classe>, alternar: (Classe) -> Unit, aoFechar: () -> Unit) {
    ModalBottomSheet(aoFechar, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { ConteudoClasses(titulo, escolhidas, alternar) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConteudoClasses(titulo: String, escolhidas: Set<Classe>, alternar: (Classe) -> Unit) {
    Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 20.dp)) {
        Text("Classificar", style = MaterialTheme.typography.titleLarge)
        Text(titulo, Modifier.padding(top = 4.dp, bottom = 12.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Classe.entries.forEach { c -> Opcao(c.rotulo, c in escolhidas) { alternar(c) } }
        }
    }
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
