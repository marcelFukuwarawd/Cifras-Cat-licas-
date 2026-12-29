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
import br.cifras.app.dados.Rolagem

/** Fica acima do tom, na barra de baixo: liga a rolagem automática e escolhe a velocidade. */
@Composable
fun PainelRolagem(rolando: Boolean, velocidade: Int, mudar: (Int) -> Unit, alternar: () -> Unit, fechar: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("Rolagem automática", Modifier.padding(start = 4.dp), style = MaterialTheme.typography.titleMedium)
            IconButton(fechar) { Icon(Icons.Default.Close, "Fechar a rolagem") }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Velocidade", Modifier.padding(start = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                IconButton({ mudar(velocidade - 1) }, enabled = velocidade > 1) { Icon(painterResource(R.drawable.ic_menos), "Mais devagar") }
                Text("$velocidade", style = MaterialTheme.typography.titleMedium)
                IconButton({ mudar(velocidade + 1) }, enabled = velocidade < Rolagem.MAXIMA) { Icon(Icons.Default.Add, "Mais rápido") }
            }
            Button(alternar, contentPadding = PaddingValues(horizontal = 16.dp)) {
                if (rolando) Icon(painterResource(R.drawable.ic_parar), null, Modifier.size(20.dp)) else Icon(Icons.Default.PlayArrow, null, Modifier.size(20.dp))
                Text(if (rolando) "Parar" else "Iniciar", Modifier.padding(start = 6.dp))
            }
        }
        HorizontalDivider(Modifier.padding(top = 6.dp))
    }
}
