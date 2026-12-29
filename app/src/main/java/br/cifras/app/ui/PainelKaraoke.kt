package br.cifras.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import br.cifras.app.R
import br.cifras.app.dados.Ritmo
import br.cifras.nucleo.Compasso
import br.cifras.nucleo.Timbre

/** Fica acima do tom, na barra de baixo, para a letra continuar à vista enquanto os acordes tocam. */
@Composable
fun PainelKaraoke(tocando: Boolean, timbre: Timbre, ritmo: Ritmo, mudarTimbre: (Timbre) -> Unit, mudarRitmo: (Ritmo) -> Unit, alternar: () -> Unit, fechar: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("Karaokê", Modifier.padding(start = 4.dp), style = MaterialTheme.typography.titleMedium)
            if (tocando) Text("Toque numa linha para ir até ela", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            IconButton(fechar) { Icon(Icons.Default.Close, "Fechar o karaokê") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Timbre.entries.forEach { FilterChip(it == timbre, { mudarTimbre(it) }, { Text(it.rotulo) }) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Compasso", Modifier.padding(start = 4.dp, end = 2.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            listOf(Compasso.DOIS, Compasso.TRES, Compasso.QUATRO, Compasso.SEIS).forEach { c -> FilterChip(c == ritmo.compasso, { if (c != ritmo.compasso) mudarRitmo(Ritmo(c)) }, { Text(c.rotulo) }) }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Velocidade", Modifier.padding(start = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                IconButton({ mudarRitmo(ritmo.copy(andamento = ritmo.andamento - 4)) }, enabled = ritmo.andamento - 4 >= Ritmo.MAIS_LENTO) { Icon(painterResource(R.drawable.ic_menos), "Mais devagar") }
                Text("${ritmo.andamento}", style = MaterialTheme.typography.titleMedium)
                IconButton({ mudarRitmo(ritmo.copy(andamento = ritmo.andamento + 4)) }, enabled = ritmo.andamento + 4 <= Ritmo.MAIS_RAPIDO) { Icon(Icons.Default.Add, "Mais rápido") }
            }
            Button(alternar, contentPadding = PaddingValues(horizontal = 16.dp)) {
                if (tocando) Icon(painterResource(R.drawable.ic_parar), null, Modifier.size(20.dp)) else Icon(Icons.Default.PlayArrow, null, Modifier.size(20.dp))
                Text(if (tocando) "Parar" else "Tocar", Modifier.padding(start = 6.dp))
            }
        }
        HorizontalDivider(Modifier.padding(top = 6.dp))
    }
}
