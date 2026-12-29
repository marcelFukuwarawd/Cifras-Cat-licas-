package br.cifras.app.ui

import androidx.compose.ui.res.painterResource
import androidx.compose.ui.zIndex
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.Alignment
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.background
import androidx.compose.ui.platform.LocalContext
import br.cifras.nucleo.Convite
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.cifras.app.R
import br.cifras.app.dados.Biblioteca
import br.cifras.app.dados.Filtro

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelaPlaylist(biblioteca: Biblioteca, id: String, voltar: () -> Unit, abrir: (String) -> Unit) {
    val pessoal by biblioteca.pessoal.collectAsStateWithLifecycle()
    val todas by biblioteca.musicas.collectAsStateWithLifecycle()
    val playlist = pessoal.playlists.firstOrNull { it.id == id } ?: return
    val porId = remember(todas) { todas.associateBy { it.id } }
    val musicas = playlist.musicas.mapNotNull { porId[it] }
    var menu by remember { mutableStateOf(false) }
    var folheto by remember { mutableStateOf(false) }
    val contexto = LocalContext.current
    var renomear by remember { mutableStateOf(false) }
    var apagar by remember { mutableStateOf(false) }
    var escolhendo by rememberSaveable { mutableStateOf(false) }
    var busca by rememberSaveable { mutableStateOf("") }
    val concluir = { escolhendo = false; busca = "" }
    BackHandler(escolhendo) { concluir() }

    /** Troca de lugar com a vizinha visível (músicas que sumiram do Drive ficam onde estão). */
    fun mover(i: Int, passo: Int) {
        val a = musicas[i].id
        val b = musicas.getOrNull(i + passo)?.id ?: return
        biblioteca.mudarPlaylist(id) { p -> p.copy(musicas = p.musicas.map { if (it == a) b else if (it == b) a else it }) }
    }

    // Enquanto a alça é arrastada vale a ordem daqui; ao soltar, ela é guardada
    val rolagem = rememberLazyListState()
    val arrasto = remember(id) { Arrasto(rolagem) }
    val visiveis by rememberUpdatedState(musicas.map { it.id })
    LaunchedEffect(playlist.musicas) { arrasto.esquecer() }
    LaunchedEffect(arrasto.qual) { if (arrasto.qual != null) arrasto.rolarNasBordas() }
    val soltar = {
        val nova = arrasto.soltar()
        if (nova != null && nova != visiveis) biblioteca.mudarPlaylist(id) { p ->
            // Músicas que sumiram do Drive ficam onde estão
            val ordem = nova.filter { it in p.musicas }.iterator()
            val mudam = nova.toSet()
            p.copy(musicas = p.musicas.map { if (it in mudam) ordem.next() else it })
        } else arrasto.esquecer()
    }
    val naOrdem = arrasto.ordem?.mapNotNull { porId[it] } ?: musicas

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (escolhendo) "Adicionar músicas" else playlist.nome, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton({ if (escolhendo) concluir() else voltar() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
                actions = {
                    if (!escolhendo) Box {
                        IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, "Opções da playlist") }
                        DropdownMenu(menu, { menu = false }) {
                            if (musicas.isNotEmpty()) {
                                DropdownMenuItem({ Text("Enviar pelo WhatsApp") }, {
                                    menu = false
                                    enviarPeloWhatsApp(contexto, Convite(playlist.nome, musicas.map { it.id to (pessoal.tons[it.id] ?: 0) }).mensagem { porId[it]?.titulo })
                                })
                                DropdownMenuItem({ Text("Folheto em PDF") }, { menu = false; folheto = true })
                            }
                            DropdownMenuItem({ Text("Renomear") }, { menu = false; renomear = true })
                            DropdownMenuItem({ Text("Apagar playlist") }, { menu = false; apagar = true })
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        floatingActionButton = {
            if (escolhendo || musicas.isNotEmpty()) ExtendedFloatingActionButton(
                { if (escolhendo) concluir() else escolhendo = true }, containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(if (escolhendo) Icons.Default.Check else Icons.Default.Add, null)
                Text(if (escolhendo) "Concluir" else "Adicionar músicas", Modifier.padding(start = 8.dp))
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { borda ->
        Column(Modifier.padding(borda).fillMaxSize()) {
            if (escolhendo) {
                CampoBusca(busca, { busca = it }, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                val lista = remember(todas, busca) { Filtro(busca = busca).aplicar(todas) }
                LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                    items(lista, { it.id }) { m ->
                        val tem = m.id in playlist.musicas
                        val alternar = { biblioteca.mudarPlaylist(id) { it.copy(musicas = if (tem) it.musicas - m.id else it.musicas + m.id) } }
                        ItemMusica(m, alternar) { Checkbox(tem, { alternar() }) }
                    }
                }
            } else if (musicas.isEmpty()) {
                Vazio(R.drawable.ic_playlist, "Playlist vazia", "Escolha músicas da sua biblioteca.", Modifier.weight(1f)) { Button({ escolhendo = true }) { Text("Adicionar músicas") } }
            } else LazyColumn(state = rolagem, contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp)) {
                itemsIndexed(naOrdem, { _, m -> m.id }) { i, m ->
                    val levada = arrasto.qual == m.id
                    Box(
                        if (levada) Modifier.zIndex(1f).graphicsLayer { translationY = arrasto.deslocamento() }.shadow(6.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        else Modifier.animateItem(),
                    ) { ItemMusica(m, { abrir(m.id) }, "${i + 1}ª da playlist") {
                        var opcoes by remember { mutableStateOf(false) }
                        Row(verticalAlignment = Alignment.CenterVertically) { Box {
                            IconButton({ opcoes = true }) { Icon(Icons.Default.MoreVert, "Opções de ${m.titulo}") }
                            DropdownMenu(opcoes, { opcoes = false }) {
                                if (i > 0) DropdownMenuItem({ Text("Mover para cima") }, { opcoes = false; mover(i, -1) })
                                if (i < musicas.lastIndex) DropdownMenuItem({ Text("Mover para baixo") }, { opcoes = false; mover(i, 1) })
                                DropdownMenuItem({ Text("Tirar da playlist") }, { opcoes = false; biblioteca.mudarPlaylist(id) { it.copy(musicas = it.musicas - m.id) } })
                            }
                        }
                            Box(
                                Modifier.size(48.dp).pointerInput(m.id) {
                                    detectVerticalDragGestures({ arrasto.pegar(m.id, visiveis) }, { soltar() }, { soltar() }) { toque, quanto -> toque.consume(); arrasto.mover(quanto) }
                                },
                                Alignment.Center,
                            ) { Icon(painterResource(R.drawable.ic_alca), "Arrastar ${m.titulo}", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    } }
                }
            }
        }
    }
    if (folheto) FolhaFolheto(biblioteca, playlist.nome, musicas, pessoal.tons) { folheto = false }
    if (renomear) DialogoNome("Renomear playlist", playlist.nome, "Salvar", { renomear = false }) { n -> biblioteca.mudarPlaylist(id) { it.copy(nome = n.trim()) }; renomear = false }
    if (apagar) AlertDialog(
        { apagar = false }, { TextButton({ apagar = false; voltar(); biblioteca.apagarPlaylist(id) }) { Text("Apagar") } },
        dismissButton = { TextButton({ apagar = false }) { Text("Cancelar") } },
        title = { Text("Apagar “${playlist.nome}”?") }, text = { Text("As músicas continuam na biblioteca e no Google Drive.") },
    )
}
