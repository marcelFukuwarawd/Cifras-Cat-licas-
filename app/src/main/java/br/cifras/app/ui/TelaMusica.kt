package br.cifras.app.ui

import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import br.cifras.app.dados.Rolagem
import br.cifras.nucleo.linhasSoLetra
import br.cifras.app.dados.buscaNoYouTube
import br.cifras.app.dados.buscaNoYouTubeMusic
import android.widget.Toast
import android.net.Uri
import android.content.Intent
import android.content.ActivityNotFoundException
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.cifras.app.R
import br.cifras.app.dados.Biblioteca
import br.cifras.app.dados.rotulos
import br.cifras.app.dados.Conteudo
import br.cifras.app.dados.ErroDrive
import br.cifras.app.dados.Ritmo
import br.cifras.app.som.Acompanhamento
import br.cifras.app.voz.Ouvinte
import br.cifras.nucleo.Acordes
import br.cifras.nucleo.Cifra
import br.cifras.nucleo.Compasso
import br.cifras.nucleo.compassoEscrito
import br.cifras.nucleo.passos
import br.cifras.nucleo.Linha
import br.cifras.nucleo.Seguidor
import br.cifras.nucleo.TipoLinha
import br.cifras.nucleo.Tom
import br.cifras.nucleo.Violao
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation

private val SEM_CIFRA = Cifra(emptyList(), null)

/** Deslocamento equivalente mais curto: -5 a +6 semitons. */
private fun normalizar(s: Int) = Math.floorMod(s + 5, 12) - 5

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelaMusica(biblioteca: Biblioteca, id: String, playlistId: String?, voltar: () -> Unit, trocar: (String) -> Unit) {
    val musicas by biblioteca.musicas.collectAsStateWithLifecycle()
    val pessoal by biblioteca.pessoal.collectAsStateWithLifecycle()
    val musica = musicas.firstOrNull { it.id == id }
    if (musica == null) {
        Vazio(R.drawable.ic_nota, "Música indisponível", "Ela não está mais na pasta do Google Drive.", Modifier.fillMaxSize()) { Button(voltar) { Text("Voltar") } }
        return
    }
    val contexto = LocalContext.current
    var tentativa by remember { mutableIntStateOf(0) }
    val carga by produceState<Result<Conteudo>?>(null, musica.id, musica.modificado, tentativa) {
        value = null
        value = try { Result.success(biblioteca.abrir(musica)) } catch (e: CancellationException) { throw e } catch (e: Exception) { Result.failure(e) }
    }
    val conteudo = carga?.getOrNull()
    val cifra = conteudo?.cifra ?: SEM_CIFRA
    val temTexto = cifra.linhas.isNotEmpty() && conteudo?.paginas.isNullOrEmpty()
    val semitons = pessoal.tons[id] ?: 0
    val mudarTom: (Int) -> Unit = { s -> normalizar(s).let { n -> biblioteca.mudar { p -> p.copy(tons = if (n == 0) p.tons - id else p.tons + (id to n)) } } }

    val seguidor = remember(cifra) { Seguidor(cifra.linhas) }
    var ouvindo by remember { mutableStateOf(false) }
    var pronto by remember { mutableStateOf(false) }
    var linhaAtual by remember(cifra) { mutableIntStateOf(-1) }
    var escutado by remember { mutableStateOf("") }
    var erroVoz by remember { mutableStateOf<String?>(null) }
    var folhaTom by remember { mutableStateOf(false) }
    var folhaLetra by remember { mutableStateOf(false) }
    val classes = pessoal.classes[id] ?: musica.sugeridas
    var folhaClasses by remember { mutableStateOf(false) }
    var folhaPlaylists by remember { mutableStateOf(false) }
    var folhaPdf by remember { mutableStateOf(false) }

    // Karaokê: toca os acordes da cifra, no tom escolhido
    val ritmo = pessoal.ritmos[id] ?: remember(cifra) { Ritmo(cifra.compassoEscrito() ?: Compasso.QUATRO) }
    val passos = remember(cifra, ritmo.compasso) { if (temTexto) cifra.passos(ritmo.compasso) else emptyList() }
    var karaoke by remember(id) { mutableStateOf(false) }
    var tocando by remember(id) { mutableStateOf(false) }
    var linhaTocada by remember(cifra) { mutableIntStateOf(-1) }
    var erroSom by remember { mutableStateOf(false) }
    val acompanhamento = remember(passos) { Acompanhamento(contexto, passos, ritmo.compasso) }
    SideEffect { acompanhamento.tom = semitons; acompanhamento.timbre = pessoal.timbre; acompanhamento.andamento = ritmo.andamento }
    LaunchedEffect(tocando, acompanhamento) {
        if (!tocando) return@LaunchedEffect
        if (linhaTocada >= 0) acompanhamento.irPara(linhaTocada) // mudou o compasso: segue da mesma linha
        try {
            acompanhamento.tocar({ linhaTocada = it }, { tocando = false })
            tocando = false
        } catch (e: java.io.IOException) { erroSom = true; tocando = false }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { tocando = false }

    // Rolagem automática: a letra sobe sozinha, na velocidade escolhida para esta música
    val velocidade = pessoal.rolagens[id] ?: Rolagem.PADRAO
    var rolagem by remember(id) { mutableStateOf(false) }
    var rolando by remember(id) { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { rolando = false }

    val permissao = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) ouvindo = true else erroVoz = "Para acompanhar o canto, permita o uso do microfone nas configurações do aplicativo. O som não sai do aparelho."
    }
    val alternarVoz = {
        rolando = false; tocando = false // o microfone ouviria os acordes
        if (ouvindo) ouvindo = false
        else if (ContextCompat.checkSelfPermission(contexto, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) ouvindo = true
        else permissao.launch(Manifest.permission.RECORD_AUDIO)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { ouvindo = false }

    LaunchedEffect(ouvindo, seguidor) {
        if (!ouvindo) return@LaunchedEffect
        var ouvinte: Ouvinte? = null
        try {
            ouvinte = Ouvinte.iniciar(contexto, seguidor.frases, { texto, definitiva ->
                linhaAtual = seguidor.ouvir(texto, definitiva)
                val limpo = texto.replace("[unk]", "").trim()
                if (limpo.isNotEmpty()) escutado = limpo
            }, { erroVoz = "O microfone parou de responder. Tente de novo."; ouvindo = false })
            pronto = true
            awaitCancellation()
        } catch (e: java.io.IOException) {
            erroVoz = "Não consegui usar o microfone. Veja se outro aplicativo está gravando."
            ouvindo = false
        } finally {
            pronto = false
            escutado = ""
            ouvinte?.parar()
        }
    }

    // A tela não apaga enquanto a cifra está aberta.
    val view = LocalView.current
    DisposableEffect(view) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }

    val fila = pessoal.playlists.firstOrNull { it.id == playlistId }?.musicas?.filter { m -> musicas.any { it.id == m } }.orEmpty()
    val posicao = fila.indexOf(id)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column(Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = "Classificar") { folhaClasses = true }) {
                        Text(musica.titulo, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val rotulos = classes.rotulos().ifEmpty { "Classificar" }
                        Row {
                            if (posicao >= 0) Text("${posicao + 1} de ${fila.size} • ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            Text(rotulos, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                },
                navigationIcon = { IconButton(voltar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
                actions = {
                    if (posicao >= 0) {
                        IconButton({ trocar(fila[posicao - 1]) }, enabled = posicao > 0) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Música anterior") }
                        IconButton({ trocar(fila[posicao + 1]) }, enabled = posicao < fila.lastIndex) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Próxima música") }
                    }
                    if (temTexto) IconButton({ folhaLetra = true }) { Text("Aa", fontWeight = FontWeight.SemiBold, fontSize = 18.sp, modifier = Modifier.semantics { contentDescription = "Tamanho da letra" }) }
                    val podeExportar = conteudo != null && (temTexto || conteudo.paginas.isNotEmpty())
                    if (posicao < 0) {
                        if (podeExportar) IconButton({ folhaPdf = true }) { Icon(painterResource(R.drawable.ic_pdf), "Exportar em PDF") }
                        IconButton({ folhaPlaylists = true }) { Icon(painterResource(R.drawable.ic_playlist_mais), "Adicionar à playlist") }
                    } else Box { // com as setas da playlist, os dois juntos não deixariam espaço para o título
                        var aberto by remember { mutableStateOf(false) }
                        IconButton({ aberto = true }) { Icon(Icons.Default.MoreVert, "Mais opções") }
                        DropdownMenu(aberto, { aberto = false }) {
                            if (podeExportar) DropdownMenuItem({ Text("Exportar em PDF") }, { aberto = false; folhaPdf = true })
                            DropdownMenuItem({ Text("Adicionar à playlist") }, { aberto = false; folhaPlaylists = true })
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = {
            if (temTexto) BarraMusica(
                cifra.tomOriginal.takeIf { cifra.temAcordes }, cifra.temAcordes, pessoal.soLetra, semitons, mudarTom, { folhaTom = true },
                podeOuvir = seguidor.frases.isNotEmpty(), ouvindo, pronto, escutado, alternarVoz,
            ) {
                AnimatedVisibility(karaoke) {
                    PainelKaraoke(
                        tocando, pessoal.timbre, ritmo, { t -> biblioteca.mudar { it.copy(timbre = t) } }, { r -> biblioteca.mudar { it.copy(ritmos = it.ritmos + (id to r)) } },
                        alternar = { ouvindo = false; rolando = false; linhaTocada = -1; tocando = !tocando }, fechar = { tocando = false; karaoke = false },
                    )
                }
                AnimatedVisibility(rolagem) {
                    PainelRolagem(
                        rolando, velocidade, { v -> biblioteca.mudar { it.copy(rolagens = it.rolagens + (id to v)) } },
                        alternar = { ouvindo = false; tocando = false; rolando = !rolando }, fechar = { rolando = false; rolagem = false },
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { borda ->
        Box(Modifier.padding(borda).fillMaxSize()) {
            when {
                carga == null -> Column(Modifier.fillMaxSize(), Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Text("Abrindo do Google Drive", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                conteudo == null -> Vazio(
                    R.drawable.ic_nota, "Não consegui abrir a música",
                    (carga?.exceptionOrNull() as? ErroDrive)?.message ?: "A letra é lida direto do Google Drive. Confira a internet e tente de novo.", Modifier.fillMaxSize(),
                ) { Button({ tentativa++ }) { Text("Tentar de novo") } }
                conteudo.paginas.isNotEmpty() -> LazyColumn(Modifier.fillMaxSize()) {
                    item { BotoesDeOuvir(musica.titulo, null) }
                    items(conteudo.paginas) { Image(it.asImageBitmap(), "Página da cifra", Modifier.fillMaxWidth().aspectRatio(it.width / it.height.toFloat())) }
                }
                cifra.linhas.isEmpty() -> Vazio(R.drawable.ic_nota, "Arquivo sem texto", "Não há texto para mostrar neste arquivo. Confira se ele está em branco no Google Drive.", Modifier.fillMaxSize())
                else -> FolhaCifra(cifra, semitons, pessoal.tamanhoLetra, if (tocando) linhaTocada else if (ouvindo) linhaAtual else -1, {
                    BotoesDeOuvir(musica.titulo, cifra, if (passos.isEmpty()) null else ({ rolando = false; rolagem = false; karaoke = true })) { tocando = false; karaoke = false; rolagem = true }
                }, pessoal.soLetra, if (rolando) velocidade else 0, { rolando = false }) { i ->
                    if (tocando) acompanhamento.irPara(i)
                    if (ouvindo) { seguidor.irPara(i); linhaAtual = i }
                }
            }
        }
    }

    if (folhaTom && cifra.tomOriginal != null) FolhaTom(cifra.tomOriginal!!, semitons, mudarTom) { folhaTom = false }
    if (folhaPdf && conteudo != null) FolhaPdf(musica.titulo, conteudo, semitons) { folhaPdf = false }
    if (folhaClasses) FolhaClasses(musica.titulo, classes, { biblioteca.classificar(id, it) }) { folhaClasses = false }
    if (folhaPlaylists) FolhaPlaylists(biblioteca, pessoal.playlists, id) { folhaPlaylists = false }
    if (folhaLetra) ModalBottomSheet({ folhaLetra = false }) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 24.dp, vertical = 8.dp)) {
            Text("Tamanho da letra", style = MaterialTheme.typography.titleLarge)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("A", fontSize = 14.sp)
                Slider(pessoal.tamanhoLetra, { v -> biblioteca.mudar { it.copy(tamanhoLetra = Math.round(v).toFloat()) } }, Modifier.weight(1f), valueRange = 12f..34f, steps = 21)
                Text("A", fontSize = 28.sp)
            }
        }
    }
    if (erroSom) AlertDialog({ erroSom = false }, { TextButton({ erroSom = false }) { Text("Entendi") } }, title = { Text("Karaokê") }, text = { Text("Não consegui usar o som do celular. Feche outros aplicativos que estejam tocando e tente de novo.") })
    erroVoz?.let { AlertDialog({ erroVoz = null }, { TextButton({ erroVoz = null }) { Text("Entendi") } }, title = { Text("Microfone") }, text = { Text(it) }) }
}

/** Os do YouTube abrem a busca da música no aplicativo ou, sem ele, no navegador. [karaoke] é null quando não há acordes para tocar. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun BotoesDeOuvir(titulo: String, cifra: Cifra?, karaoke: (() -> Unit)? = null, rolagem: (() -> Unit)? = null) {
    val contexto = LocalContext.current
    @Composable fun botao(nome: String, icone: Int, aoTocar: () -> Unit) = TextButton(aoTocar, contentPadding = PaddingValues(horizontal = 8.dp)) {
        Icon(painterResource(icone), null, Modifier.size(20.dp))
        Text(nome, Modifier.padding(start = 8.dp))
    }
    fun abrir(endereco: String) {
        try { contexto.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(endereco))) }
        catch (_: ActivityNotFoundException) { Toast.makeText(contexto, "Não encontrei o YouTube nem um navegador neste celular.", Toast.LENGTH_LONG).show() }
    }
    androidx.compose.foundation.layout.FlowRow(Modifier.padding(start = 12.dp)) {
        botao("YouTube Music", R.drawable.ic_youtube_music) { abrir(buscaNoYouTubeMusic(titulo, cifra)) }
        botao("YouTube", R.drawable.ic_youtube) { abrir(buscaNoYouTube(titulo, cifra)) }
        if (karaoke != null) botao("Karaokê", R.drawable.ic_nota, karaoke)
        if (rolagem != null) botao("Rolagem", R.drawable.ic_rolagem, rolagem)
    }
}

/**
 * A cifra em si. Com [atual] >= 0, destaca a linha cantada e rola devagar para mantê-la no terço de cima.
 * Com [soLetra], as cifras somem e a letra cresce um pouco. Com [velocidade] > 0, rola sozinha até o fim e chama [aoFim].
 */
@Composable
fun FolhaCifra(
    cifra: Cifra, semitons: Int, tamanhoEscolhido: Float, atual: Int, topo: @Composable () -> Unit = {},
    soLetra: Boolean = false, velocidade: Int = 0, aoFim: () -> Unit = {}, aoTocar: (Int) -> Unit,
) {
    val tamanho = if (soLetra) tamanhoEscolhido * 1.2f else tamanhoEscolhido
    val linhas = remember(cifra, soLetra) { if (soLetra) cifra.linhasSoLetra() else cifra.linhas }
    val rolagem = rememberLazyListState()
    val medidor = rememberTextMeasurer(cacheSize = 0)
    val cores = MaterialTheme.colorScheme
    val letra = remember(tamanho, cores) { TextStyle(fontSize = tamanho.sp, color = cores.onBackground, lineHeight = (tamanho * 1.3f).sp) }
    val acorde = remember(tamanho, cores) { TextStyle(fontSize = (tamanho * 0.88f).sp, color = cores.primary, fontWeight = FontWeight.Bold) }
    val bemol = cifra.tomOriginal?.transpor(semitons)?.usaBemol ?: (semitons < 0)
    val transpor: (String) -> String = { Acordes.transpor(it, semitons, bemol) }
    var acordeAberto by remember { mutableStateOf<Pair<String, Rect>?>(null) }
    val abrirAcorde: (String, Rect) -> Unit = { a, onde -> if (Violao.formas(a).isNotEmpty()) acordeAberto = a to onde }

    LaunchedEffect(atual) {
        if (atual < 0) return@LaunchedEffect
        val info = rolagem.layoutInfo
        val alvo = (info.viewportEndOffset - info.viewportStartOffset) * 0.28f
        val item = info.visibleItemsInfo.firstOrNull { it.index == atual }
        if (item != null) rolagem.animateScrollBy(item.offset - alvo, tween(1300, easing = FastOutSlowInEasing))
        else rolagem.animateScrollToItem(atual, -alvo.toInt())
    }

    val densidade = LocalDensity.current
    val fim by rememberUpdatedState(aoFim)
    LaunchedEffect(velocidade, tamanho) {
        if (velocidade <= 0) return@LaunchedEffect
        val porSegundo = with(densidade) { (velocidade * 2 * tamanho / 18f).dp.toPx() }
        var antes = withFrameNanos { it }
        while (rolagem.canScrollForward) {
            val agora = withFrameNanos { it }
            // Enquanto o dedo arrasta a letra, ela espera; depois segue de onde ficou
            if (!rolagem.isScrollInProgress) rolagem.dispatchRawDelta(porSegundo * minOf(agora - antes, 100_000_000L) / 1e9f)
            antes = agora
        }
        fim()
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val margem = 20.dp
        val largura = with(LocalDensity.current) { (maxWidth - margem * 2).toPx() }
        // Com o acompanhamento ligado sobra espaço no fim, para a última linha também subir.
        LazyColumn(Modifier.fillMaxSize(), rolagem, PaddingValues(top = 8.dp, bottom = if (atual >= 0) maxHeight * 0.6f else 32.dp)) {
            itemsIndexed(linhas) { i, l ->
                if (i == 0) topo()
                if (l == null) return@itemsIndexed // some no modo só letra
                val fundo by animateColorAsState(if (i == atual) cores.primaryContainer.copy(alpha = 0.75f) else Color.Transparent, tween(400), label = "destaque")
                Box(
                    Modifier.fillMaxWidth().padding(horizontal = margem - 8.dp).clip(RoundedCornerShape(8.dp)).background(fundo)
                        .clickable(remember { MutableInteractionSource() }, null) { aoTocar(i) }.padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    when (l.tipo) {
                        TipoLinha.VAZIA -> Spacer(Modifier.height((tamanho * 0.9f).dp))
                        TipoLinha.SECAO -> Text(l.texto, Modifier.padding(top = 4.dp, bottom = 2.dp), style = MaterialTheme.typography.titleMedium.copy(fontFamily = Lora, fontWeight = FontWeight.SemiBold, fontSize = (tamanho * 0.95f).sp), color = cores.onSurfaceVariant)
                        TipoLinha.NOTA, TipoLinha.AUTOR -> Text(l.texto, style = MaterialTheme.typography.bodyMedium, color = cores.onSurfaceVariant)
                        TipoLinha.TABLATURA -> Text(l.texto, Modifier.horizontalScroll(rememberScrollState()), fontFamily = FontFamily.Monospace, fontSize = (tamanho * 0.75f).sp, softWrap = false)
                        TipoLinha.LETRA -> LinhaCifrada(l, semitons, transpor, medidor, letra, acorde, largura, aoTocarAcorde = abrirAcorde)
                        // Só acordes: vira uma linha sem letra, e o que não é acorde fica como texto comum
                        TipoLinha.ACORDES -> SoAcordes(l, transpor, letra, acorde, abrirAcorde)
                    }
                }
            }
        }
        acordeAberto?.let { (a, onde) -> PopupAcorde(a, onde) { acordeAberto = null } }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun SoAcordes(l: Linha, transpor: (String) -> String, letra: TextStyle, acorde: TextStyle, abrir: (String, Rect) -> Unit) {
    val fichas = remember(l) {
        val saida = mutableListOf<Pair<String, Boolean>>()
        var pos = 0
        for (a in l.acordes) {
            l.texto.substring(minOf(pos, l.texto.length), minOf(maxOf(a.coluna, pos), l.texto.length)).trim().takeIf { it.isNotEmpty() }?.let { saida += it to false }
            saida += a.texto to true
            pos = a.coluna + a.texto.length
        }
        l.texto.drop(pos).trim().takeIf { it.isNotEmpty() }?.let { saida += it to false }
        saida
    }
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        fichas.forEach { (t, ehAcorde) ->
            if (!ehAcorde) return@forEach Text(t, style = letra)
            var onde by remember { mutableStateOf(Rect.Zero) }
            Text(transpor(t), Modifier.onGloballyPositioned { onde = it.boundsInWindow() }.clickable(remember { MutableInteractionSource() }, null) { abrir(transpor(t), onde) }, style = acorde)
        }
    }
}

@Composable
private fun BarraMusica(
    original: Tom?, temAcordes: Boolean, soLetra: Boolean, semitons: Int, mudarTom: (Int) -> Unit, abrirTons: () -> Unit,
    podeOuvir: Boolean, ouvindo: Boolean, pronto: Boolean, escutado: String, alternarVoz: () -> Unit, painel: @Composable () -> Unit,
) {
    val cores = LocalCores.current
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp)) {
            painel()
            AnimatedVisibility(ouvindo) {
                Text(
                    when { !pronto -> "Preparando o microfone"; escutado.isEmpty() -> "Pode cantar. Toque numa linha para começar dali."; else -> "Ouvindo: $escutado" },
                    Modifier.padding(start = 4.dp, bottom = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.StartEllipsis,
                )
            }
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                if (temAcordes && original != null && !soLetra) Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ mudarTom(semitons - 1) }) { Icon(painterResource(R.drawable.ic_menos), "Descer meio tom") }
                    val noOriginal = semitons == 0
                    Column(
                        Modifier.clip(RoundedCornerShape(12.dp)).background(if (noOriginal) cores.fundoOriginal else MaterialTheme.colorScheme.surfaceContainerHighest)
                            .clickable(onClickLabel = "Escolher o tom", onClick = abrirTons).widthIn(min = 72.dp).heightIn(min = 48.dp).padding(horizontal = 10.dp, vertical = 4.dp),
                        Arrangement.Center, Alignment.CenterHorizontally,
                    ) {
                        Text(original.transpor(semitons).nome, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = if (noOriginal) cores.original else MaterialTheme.colorScheme.onSurface)
                        Text(if (noOriginal) "original" else "%+d".format(semitons), style = MaterialTheme.typography.labelSmall, color = if (noOriginal) cores.original else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton({ mudarTom(semitons + 1) }) { Icon(Icons.Default.Add, "Subir meio tom") }
                    if (!noOriginal) TextButton({ mudarTom(0) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Icon(Icons.Default.Refresh, "Voltar ao tom original", Modifier.size(18.dp), tint = cores.original)
                        Text(original.nome, Modifier.padding(start = 4.dp), color = cores.original, fontWeight = FontWeight.Bold)
                    }
                } else Text(if (soLetra) "Só a letra, sem cifras" else "Só letra, sem acordes", Modifier.padding(start = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (podeOuvir) Button(
                    alternarVoz, contentPadding = PaddingValues(horizontal = 16.dp),
                    colors = if (ouvindo) ButtonDefaults.buttonColors(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer) else ButtonDefaults.buttonColors(),
                ) {
                    if (ouvindo && !pronto) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    else Icon(painterResource(if (ouvindo) R.drawable.ic_parar else R.drawable.ic_microfone), null, Modifier.size(20.dp))
                    Text(if (ouvindo) "Parar" else "Seguir", Modifier.padding(start = 6.dp))
                }
            }
        }
    }
}

/** Os 12 tons lado a lado; o original fica sempre em dourado. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolhaTom(original: Tom, semitons: Int, mudar: (Int) -> Unit, fechar: () -> Unit) {
    ModalBottomSheet(fechar) { ConteudoTom(original, semitons, mudar) }
}

@Composable
fun ConteudoTom(original: Tom, semitons: Int, mudar: (Int) -> Unit) {
    val cores = LocalCores.current
    val esquema = MaterialTheme.colorScheme
    Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 20.dp), Arrangement.spacedBy(10.dp)) {
        Text("Tom da música", style = MaterialTheme.typography.titleLarge)
        (0..11).chunked(4).forEach { grupo ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                grupo.forEach { indice ->
                    val tom = Tom(indice, original.menor)
                    val ehOriginal = indice == original.indice
                    val escolhido = indice == original.transpor(semitons).indice
                    val forma = RoundedCornerShape(14.dp)
                    Column(
                        Modifier.weight(1f).height(60.dp).clip(forma)
                            .background(when { ehOriginal -> cores.fundoOriginal; escolhido -> esquema.primaryContainer; else -> esquema.surfaceContainerHighest })
                            .then(if (escolhido) Modifier.border(2.dp, if (ehOriginal) cores.original else esquema.primary, forma) else Modifier)
                            .clickable { mudar(indice - original.indice) },
                        Arrangement.Center, Alignment.CenterHorizontally,
                    ) {
                        Text(tom.nome, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = when { ehOriginal -> cores.original; escolhido -> esquema.onPrimaryContainer; else -> esquema.onSurface })
                        if (ehOriginal) Text("original", style = MaterialTheme.typography.labelSmall, color = cores.original)
                    }
                }
            }
        }
        TextButton({ mudar(0) }, enabled = semitons != 0) { Text("Voltar ao tom original (${original.nome})") }
    }
}
