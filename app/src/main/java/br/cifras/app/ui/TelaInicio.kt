package br.cifras.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.cifras.app.R
import br.cifras.app.dados.Andamento
import br.cifras.app.dados.Biblioteca
import br.cifras.app.dados.Filtro
import br.cifras.app.dados.Formato
import br.cifras.app.dados.Musica
import br.cifras.app.dados.Ordem
import br.cifras.app.dados.Periodo
import br.cifras.app.dados.Pessoal
import br.cifras.app.dados.Porte

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelaInicio(biblioteca: Biblioteca, abrirMusica: (String) -> Unit, abrirPlaylist: (String) -> Unit, conectar: () -> Unit) {
    val musicas by biblioteca.musicas.collectAsStateWithLifecycle()
    val pessoal by biblioteca.pessoal.collectAsStateWithLifecycle()
    val andamento by biblioteca.andamento.collectAsStateWithLifecycle()
    var aba by rememberSaveable { mutableIntStateOf(0) }
    var criando by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (aba == 0) "Cifras Católicas" else "Playlists", style = MaterialTheme.typography.headlineSmall) },
                actions = {
                    Box {
                        IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, "Mais opções") }
                        DropdownMenu(menu, { menu = false }) {
                            if (pessoal.link != null) DropdownMenuItem({ Text("Atualizar agora") }, { menu = false; biblioteca.atualizarEmSegundoPlano() })
                            DropdownMenuItem({ Text("Conexão com o Google Drive") }, { menu = false; conectar() })
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                NavigationBarItem(aba == 0, { aba = 0 }, { Icon(painterResource(R.drawable.ic_nota), null) }, label = { Text("Músicas") })
                NavigationBarItem(aba == 1, { aba = 1 }, { Icon(painterResource(R.drawable.ic_playlist), null) }, label = { Text("Playlists") })
            }
        },
        floatingActionButton = {
            if (aba == 1) ExtendedFloatingActionButton({ criando = true }, containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) {
                Icon(Icons.Default.Add, null); Text("Nova playlist", Modifier.padding(start = 8.dp))
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { borda ->
        Column(Modifier.padding(borda).fillMaxSize()) {
            Avisos(andamento, biblioteca::dispensarAviso)
            when {
                aba == 1 -> ListaPlaylists(pessoal, musicas.map { it.id }.toSet(), abrirPlaylist)
                pessoal.link == null && musicas.isEmpty() -> Vazio(
                    R.drawable.ic_nota, "Conecte sua pasta", "As músicas vêm da pasta Musica_Catolicas do seu Google Drive. A conexão é feita uma única vez, e as letras são lidas direto de lá.", Modifier.weight(1f),
                ) { Button(conectar) { Text("Conectar ao Google Drive") } }
                else -> ListaMusicas(musicas, andamento, biblioteca::atualizarEmSegundoPlano, abrirMusica)
            }
        }
    }
    if (criando) DialogoNome("Nova playlist", "", "Criar", { criando = false }) { criando = false; abrirPlaylist(biblioteca.criarPlaylist(it)) }
}

@Composable
private fun Avisos(andamento: Andamento, dispensar: () -> Unit) {
    when (andamento) {
        is Andamento.Falhou -> Surface(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), RoundedCornerShape(12.dp), MaterialTheme.colorScheme.secondaryContainer) {
            Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(andamento.mensagem, Modifier.weight(1f).padding(vertical = 12.dp), style = MaterialTheme.typography.bodyMedium)
                IconButton(dispensar) { Icon(Icons.Default.Close, "Dispensar aviso") }
            }
        }
        Andamento.Parado, Andamento.Atualizando -> {}
    }
}

/** Busca com lupa, usada na biblioteca e ao escolher músicas para uma playlist. */
@Composable
fun CampoBusca(texto: String, aoMudar: (String) -> Unit, modifier: Modifier = Modifier) {
    val foco = LocalFocusManager.current
    TextField(
        texto, aoMudar, modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(28.dp),
        placeholder = { Text("Buscar música") },
        leadingIcon = { Icon(Icons.Default.Search, null) },
        trailingIcon = { if (texto.isNotEmpty()) IconButton({ aoMudar("") }) { Icon(Icons.Default.Close, "Limpar busca") } },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { foco.clearFocus() }),
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh, unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListaMusicas(musicas: List<Musica>, andamento: Andamento, atualizar: () -> Unit, abrir: (String) -> Unit) {
    var busca by rememberSaveable { mutableStateOf("") }
    var letra by rememberSaveable { mutableStateOf<Char?>(null) }
    var ajustes by remember { mutableStateOf(filtroGuardado) }
    var folha by remember { mutableStateOf(false) }
    val filtro = ajustes.copy(busca = busca, letra = letra)
    val lista = remember(musicas, filtro) { filtro.aplicar(musicas) }
    val letras = remember(musicas) { musicas.map { it.letra }.distinct().sortedWith(compareBy({ it == '#' }, { it })) }
    val rolagem = rememberLazyListState()
    var anterior by remember { mutableStateOf(filtro) }
    LaunchedEffect(filtro) { if (filtro != anterior) { anterior = filtro; rolagem.scrollToItem(0) } }

    Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        CampoBusca(busca, { busca = it }, Modifier.weight(1f))
        IconButton({ folha = true }) {
            BadgedBox({ if (ajustes.ativos > 0) Badge { Text("${ajustes.ativos}") } }) { Icon(painterResource(R.drawable.ic_filtro), "Ordenar e filtrar") }
        }
    }
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        item { FilterChip(letra == null, { letra = null }, { Text("Todas") }) }
        items(letras) { l -> FilterChip(letra == l, { letra = if (letra == l) null else l }, { Text("$l") }) }
    }
    PullToRefreshBox(andamento == Andamento.Atualizando, atualizar, Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), rolagem, contentPadding = PaddingValues(bottom = 16.dp)) {
            item {
                Text(contar(lista.size, "música", "músicas"), Modifier.padding(horizontal = 16.dp, vertical = 6.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (lista.isEmpty() && musicas.isNotEmpty()) item {
                Vazio(R.drawable.ic_filtro, "Nada encontrado", "Tente outra palavra ou limpe os filtros.") {
                    TextButton({ busca = ""; letra = null; ajustes = Filtro(); filtroGuardado = ajustes }) { Text("Limpar tudo") }
                }
            }
            items(lista, { it.id }) { m ->
                ItemMusica(m, "${m.formato.rotulo} · ${if (filtro.ordem == Ordem.MODIFICADO) "editada em ${data(m.modificado)}" else data(m.enviado)} · ${tamanho(m.tamanho)}", { abrir(m.id) })
            }
        }
    }
    if (folha) FolhaFiltros(ajustes, { ajustes = it; filtroGuardado = it }) { folha = false }
}

/** Mantém ordem e filtros enquanto o app está aberto. */
private var filtroGuardado = Filtro()

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FolhaFiltros(f: Filtro, mudar: (Filtro) -> Unit, fechar: () -> Unit) {
    @Composable
    fun Grupo(titulo: String, conteudo: @Composable () -> Unit) {
        Text(titulo, Modifier.padding(top = 14.dp, bottom = 2.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { conteudo() }
    }
    ModalBottomSheet(fechar, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Ordenar e filtrar", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                TextButton({ mudar(Filtro()) }, enabled = f.ativos > 0) { Text("Limpar") }
            }
            Grupo("Ordenar por") {
                Ordem.entries.forEach { o -> FilterChip(f.ordem == o, { mudar(f.copy(ordem = o, decrescente = o != Ordem.NOME)) }, { Text(o.rotulo) }) }
            }
            Grupo("Direção") {
                val (cresce, decresce) = when (f.ordem) {
                    Ordem.NOME -> "A a Z" to "Z a A"
                    Ordem.TAMANHO -> "Menores primeiro" to "Maiores primeiro"
                    else -> "Mais antigas primeiro" to "Mais recentes primeiro"
                }
                FilterChip(!f.decrescente, { mudar(f.copy(decrescente = false)) }, { Text(cresce) })
                FilterChip(f.decrescente, { mudar(f.copy(decrescente = true)) }, { Text(decresce) })
            }
            Grupo("Enviadas nos últimos") {
                Periodo.entries.forEach { p -> FilterChip(f.periodo == p, { mudar(f.copy(periodo = if (f.periodo == p) null else p)) }, { Text(p.rotulo) }) }
            }
            Grupo("Tamanho do arquivo") {
                Porte.entries.forEach { p -> FilterChip(f.porte == p, { mudar(f.copy(porte = if (f.porte == p) null else p)) }, { Text(p.rotulo) }) }
            }
            Grupo("Formato") {
                Formato.entries.forEach { x -> FilterChip(x in f.formatos, { mudar(f.copy(formatos = if (x in f.formatos) f.formatos - x else f.formatos + x)) }, { Text(x.rotulo) }) }
            }
        }
    }
}

@Composable
private fun ListaPlaylists(pessoal: Pessoal, existentes: Set<String>, abrir: (String) -> Unit) {
    if (pessoal.playlists.isEmpty()) {
        Vazio(R.drawable.ic_playlist, "Nenhuma playlist ainda", "Monte o repertório da missa ou do ensaio e toque uma música depois da outra.", Modifier.fillMaxSize())
        return
    }
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(pessoal.playlists, { it.id }) { p ->
            Surface(Modifier.fillMaxWidth().clickable { abrir(p.id) }, RoundedCornerShape(16.dp), MaterialTheme.colorScheme.surfaceContainer) {
                Row(Modifier.padding(18.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_playlist), null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(p.nome, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(contar(p.musicas.count { it in existentes }, "música", "músicas"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
