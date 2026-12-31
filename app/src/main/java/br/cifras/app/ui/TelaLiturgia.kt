package br.cifras.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.cifras.app.R
import br.cifras.app.dados.*
import kotlinx.coroutines.CancellationException
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val BR = Locale("pt", "BR")
private fun LocalDate.escrita(modelo: String) = format(DateTimeFormatter.ofPattern(modelo, BR)).replaceFirstChar { it.titlecase(BR) }

/** Cor de cada tempo: [forte] para contorno e texto, [fundo] para o preenchimento. */
private class Tinta(val forte: Color, val fundo: Color)

@Composable
private fun tinta(c: CorLiturgica): Tinta {
    val escuro = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return when (c) {
        CorLiturgica.BRANCO -> if (escuro) Tinta(Color(0xFFE9E2DA), Color(0xFF3A342F)) else Tinta(Color(0xFF77706A), Color.White)
        CorLiturgica.VERDE -> if (escuro) Tinta(Color(0xFFA5D28C), Color(0xFF2B3F22)) else Tinta(Color(0xFF3F7326), Color(0xFFDDEDD2))
        CorLiturgica.ROXO -> if (escuro) Tinta(Color(0xFFD3B0F2), Color(0xFF422C57)) else Tinta(Color(0xFF7A3FA8), Color(0xFFECDDF8))
        CorLiturgica.VERMELHO -> if (escuro) Tinta(Color(0xFFFFA9A3), Color(0xFF5A2320)) else Tinta(Color(0xFFB3261E), Color(0xFFFADAD7))
        CorLiturgica.ROSA -> if (escuro) Tinta(Color(0xFFFFAED0), Color(0xFF5C2A41)) else Tinta(Color(0xFFC2377A), Color(0xFFFCDCEA))
    }
}

/** Calendário do ano litúrgico, com a cor de cada dia, e as celebrações do mês. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarioDaLiturgia(calendario: CalendarioLiturgico, abrir: (LocalDate) -> Unit, hoje: LocalDate = LocalDate.now()) {
    var guardado by rememberSaveable { mutableStateOf(YearMonth.from(hoje).toString()) }
    val mes = YearMonth.parse(guardado).coerceIn(calendario.inicio, calendario.fim)
    val dias = remember(mes) { calendario.mes(mes) }
    val cores = MaterialTheme.colorScheme
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                IconButton({ guardado = mes.minusMonths(1).toString() }, enabled = mes > calendario.inicio) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Mês anterior") }
                Text(mes.atDay(1).escrita("MMMM yyyy"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.clip(CircleShape).clickable(onClickLabel = "Voltar para hoje") { guardado = YearMonth.from(hoje).toString() }.padding(horizontal = 12.dp, vertical = 6.dp))
                IconButton({ guardado = mes.plusMonths(1).toString() }, enabled = mes < calendario.fim) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Próximo mês") }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    for (d in listOf("Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb")) Text(d, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, color = cores.onSurfaceVariant)
                }
                val vagos = mes.atDay(1).dayOfWeek.value % 7
                for (semana in (List(vagos) { null } + dias).chunked(7)) Row(Modifier.fillMaxWidth()) {
                    for (i in 0..6) Box(Modifier.weight(1f), Alignment.Center) { semana.getOrNull(i)?.let { Dia(it, it.data == hoje) { abrir(it.data) } } }
                }
            }
        }
        item {
            FlowRow(Modifier.padding(top = 16.dp), Arrangement.spacedBy(14.dp), Arrangement.spacedBy(6.dp)) {
                for (c in dias.map { it.cor }.distinct().sorted()) Row(verticalAlignment = Alignment.CenterVertically) { Bolinha(c, 14); Text(c.rotulo, Modifier.padding(start = 6.dp), style = MaterialTheme.typography.bodySmall, color = cores.onSurfaceVariant) }
            }
            Text("Celebrações em destaque", Modifier.padding(top = 20.dp, bottom = 4.dp), style = MaterialTheme.typography.titleLarge)
        }
        items(dias.filter { it.destaque }, { it.data.toString() }) { d ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { abrir(d.data) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(d.data.format(DateTimeFormatter.ofPattern("dd/MM")), Modifier.width(56.dp), style = MaterialTheme.typography.bodyLarge, letterSpacing = 0.sp, color = cores.onSurfaceVariant)
                Bolinha(d.cor, 24)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(d.nome, style = MaterialTheme.typography.bodyLarge, letterSpacing = 0.sp, fontWeight = FontWeight.Medium)
                    Text("${d.tempo.rotulo} • Ano ${d.ano}", style = MaterialTheme.typography.bodySmall, color = cores.onSurfaceVariant)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = cores.primary)
            }
            HorizontalDivider(color = cores.outlineVariant)
        }
    }
}

@Composable
private fun Bolinha(c: CorLiturgica, tamanho: Int) = tinta(c).let { Box(Modifier.size(tamanho.dp).background(it.fundo, CircleShape).border(1.5.dp, it.forte, CircleShape)) }

@Composable
private fun Dia(d: DiaLiturgico, hoje: Boolean, aoTocar: () -> Unit) {
    val t = tinta(d.cor)
    Box(
        Modifier.size(44.dp).clip(CircleShape).clickable(onClickLabel = "Abrir a Missa", onClick = aoTocar)
            .then(if (hoje) Modifier.border(2.5.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier).padding(4.dp)
            .background(t.fundo, CircleShape).border(1.dp, t.forte.copy(alpha = 0.6f), CircleShape)
            .semantics { contentDescription = "${d.data.dayOfMonth}, ${d.nome}, ${d.cor.rotulo}" + if (hoje) ", hoje" else "" },
        Alignment.Center,
    ) { Text("${d.data.dayOfMonth}", style = MaterialTheme.typography.bodyLarge, letterSpacing = 0.sp, color = t.forte, fontWeight = if (d.destaque) FontWeight.Bold else FontWeight.Normal) }
}

private sealed interface Estado {
    data object Lendo : Estado
    data object Falhou : Estado
    data object SemData : Estado
    data class Pronto(val l: Leituras) : Estado
}

/** A Missa de um dia: leituras e, em cada momento, sugestões das músicas da pasta. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelaMissa(biblioteca: Biblioteca, inicial: LocalDate, voltar: () -> Unit, abrirMusica: (String) -> Unit) {
    val musicas by biblioteca.musicas.collectAsStateWithLifecycle()
    val pessoal by biblioteca.pessoal.collectAsStateWithLifecycle()
    val classes = remember(musicas, pessoal.classes) { classesDe(musicas, pessoal.classes) }
    var guardada by rememberSaveable { mutableStateOf(inicial.toString()) }
    val data = LocalDate.parse(guardada)
    val calendario = biblioteca.calendario
    val dia = remember(data) { calendario.dia(data) }
    var tentativa by remember { mutableIntStateOf(0) }
    val estado by produceState<Estado>(Estado.Lendo, data, tentativa) {
        value = Estado.Lendo
        value = try { biblioteca.leituras.ler(data)?.let(Estado::Pronto) ?: Estado.SemData } catch (e: CancellationException) { throw e } catch (_: Exception) { Estado.Falhou }
    }
    val temas = remember(dia, estado) {
        val l = (estado as? Estado.Pronto)?.l ?: Leituras()
        dia?.let { d -> temasDoDia(d, l.evangelho.firstOrNull()?.texto.orEmpty(), l.salmo.firstOrNull()?.refrao.orEmpty(), l.primeiraLeitura.firstOrNull()?.texto.orEmpty(), l.segundaLeitura.firstOrNull()?.texto.orEmpty()) }.orEmpty()
    }
    val cores = MaterialTheme.colorScheme
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Column {
                    Text(data.escrita("EEEE"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(data.format(DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", BR)), style = MaterialTheme.typography.bodySmall, color = cores.onSurfaceVariant)
                } },
                navigationIcon = { IconButton(voltar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
                actions = {
                    IconButton({ guardada = data.minusDays(1).toString() }, enabled = calendario.dia(data.minusDays(1)) != null) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Dia anterior") }
                    IconButton({ guardada = data.plusDays(1).toString() }, enabled = calendario.dia(data.plusDays(1)) != null) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Próximo dia") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = cores.background),
            )
        },
        containerColor = cores.background,
    ) { borda ->
        if (dia != null) key(data) {
            LazyColumn(Modifier.padding(borda).fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp)) {
                item { Cabecalho(dia) }
                for (m in momentos(dia)) {
                    if (m.classe != null) item(m.name) { Sugestoes(m.rotulo, sugerir(dia, m.classe, musicas, classes, temas), if (m == Momento.ACLAMACAO && semAleluia(dia)) "Neste dia não se canta o Aleluia." else null, abrirMusica) }
                    else when (val e = estado) {
                        is Estado.Pronto -> {
                            val textos = when (m) { Momento.PRIMEIRA -> e.l.primeiraLeitura; Momento.SALMO -> e.l.salmo; Momento.SEGUNDA -> e.l.segundaLeitura; Momento.EXTRAS -> e.l.extras; else -> e.l.evangelho }
                            if (textos.isNotEmpty()) item(m.name) { Column { Rotulo(m.rotulo); textos.forEach { CartaoLeitura(it) } } }
                        }
                        else -> if (m == Momento.PRIMEIRA) item("leituras") { Column { Rotulo("Leituras"); SemLeituras(e) { tentativa++ } } }
                    }
                    if (m == Momento.PERDAO && !temGloria(dia) && dia.grau == Grau.DOMINGO) item("semgloria") { Nota("Neste domingo não se canta o Glória.") }
                }
                item { Text("Leituras do serviço Liturgia Diária. As músicas são sugestões tiradas da sua pasta, pela classificação, pelo tempo litúrgico e pelos temas das leituras.", Modifier.padding(top = 28.dp), style = MaterialTheme.typography.bodySmall, color = cores.onSurfaceVariant) }
            }
        } else Vazio(R.drawable.ic_liturgia, "Dia fora do calendário", "O calendário vai de 2026 a 2035.", Modifier.padding(borda))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Cabecalho(d: DiaLiturgico) {
    val t = tinta(d.cor)
    Column(Modifier.padding(top = 4.dp, bottom = 4.dp).fillMaxWidth().background(t.fundo, RoundedCornerShape(16.dp)).border(1.dp, t.forte.copy(alpha = 0.35f), RoundedCornerShape(16.dp)).padding(16.dp), Arrangement.spacedBy(6.dp)) {
        Text(d.nome, style = MaterialTheme.typography.headlineSmall, color = t.forte)
        Text(listOf(d.tempo.rotulo, "Ano ${d.ano}", d.grau.rotulo, "Cor: ${d.cor.rotulo.lowercase()}").filter { it.isNotEmpty() }.joinToString(" • "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        if (d.facultativas.isNotEmpty()) Text("Memória facultativa: " + d.facultativas.joinToString("; "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Rotulo(t: String) = Text(t, Modifier.padding(top = 22.dp, bottom = 6.dp), style = MaterialTheme.typography.titleLarge)

@Composable
private fun Nota(t: String) = Text(t, Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun Sugestoes(titulo: String, lista: List<Musica>, nota: String?, abrir: (String) -> Unit) {
    var todas by rememberSaveable { mutableStateOf(false) }
    val cores = MaterialTheme.colorScheme
    Column {
        Rotulo(titulo)
        if (nota != null) Text(nota, Modifier.padding(bottom = 6.dp), style = MaterialTheme.typography.bodyMedium, color = cores.onSurfaceVariant)
        if (lista.isEmpty()) Text("Nenhuma música da sua pasta com esta classificação para este dia.", style = MaterialTheme.typography.bodyMedium, color = cores.onSurfaceVariant)
        for (m in if (todas) lista else lista.take(3)) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { abrir(m.id) }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_nota), null, Modifier.size(20.dp), tint = cores.primary)
                Text(m.titulo, Modifier.weight(1f).padding(horizontal = 12.dp), style = MaterialTheme.typography.bodyLarge, letterSpacing = 0.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = cores.primary)
            }
        }
        if (lista.size > 3) TextButton({ todas = !todas }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text(if (todas) "Ver menos" else "Ver mais ${lista.size - 3}") }
    }
}

/** Número de versículo colado na palavra: "12Vós sois". A letra só é do número antes de maiúscula: "3bNinguém", mas "16mas". */
internal val VERSICULO = Regex("""(?<!\d)\d{1,3}(?:[a-d](?=[\p{Lu}“"‘])|(?=[\p{L}“"‘—]))""")

@Composable
private fun CartaoLeitura(l: Leitura) {
    var aberta by rememberSaveable { mutableStateOf(false) }
    val cores = MaterialTheme.colorScheme
    Column(Modifier.padding(bottom = 8.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(cores.surfaceContainerLow).clickable(onClickLabel = if (aberta) "Fechar" else "Ler") { aberta = !aberta }.padding(14.dp), Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(listOf(l.tipo, l.referencia).filter { it.isNotBlank() }.joinToString(": ").ifEmpty { l.titulo }, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = cores.primary, fontWeight = FontWeight.Bold)
            Icon(if (aberta) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, if (aberta) "Fechar" else "Ler", tint = cores.primary)
        }
        if (l.refrao.isNotBlank()) Text(l.refrao.trim(), style = MaterialTheme.typography.bodyLarge, letterSpacing = 0.sp, fontWeight = FontWeight.SemiBold)
        else if (l.referencia.isNotBlank() && l.titulo.isNotBlank()) Text(l.titulo, style = MaterialTheme.typography.bodyMedium, color = cores.onSurfaceVariant)
        if (aberta) Text(
            buildAnnotatedString {
                var fim = 0
                for (v in VERSICULO.findAll(l.texto)) {
                    append(l.texto.substring(fim, v.range.first))
                    withStyle(SpanStyle(cores.primary, 0.7.em, baselineShift = BaselineShift.Superscript)) { append(v.value + " ") }
                    fim = v.range.last + 1
                }
                append(l.texto.substring(fim))
            }, style = MaterialTheme.typography.bodyLarge.copy(letterSpacing = 0.sp, lineHeight = 26.sp),
        )
    }
}

@Composable
private fun SemLeituras(e: Estado, tentar: () -> Unit) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
    val cor = MaterialTheme.colorScheme.onSurfaceVariant
    when (e) {
        Estado.Lendo -> Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp); Text("Buscando as leituras", Modifier.padding(start = 12.dp), color = cor) }
        Estado.SemData -> Text("As leituras deste dia ainda não foram publicadas na internet.", color = cor)
        else -> { Text("Não consegui buscar as leituras. Confira a internet e tente de novo.", color = cor); Button(tentar) { Text("Tentar de novo") } }
    }
}
