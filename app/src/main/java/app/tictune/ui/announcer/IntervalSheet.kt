package app.tictune.ui.announcer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.tictune.R

private val Presets = listOf(15, 30, 60)

/** Contenido de la hoja «Intervalo» (Figma 58:2): 15, 30, 60 o un selector de 5 a 180. */
@Composable
fun IntervalOptions(
    minutes: Int,
    onChange: (Int) -> Unit,
    /** El minuto suelto solo existe en las compilaciones de depuración. */
    allowOneMinute: Boolean,
) {
    val presets = if (allowOneMinute) listOf(1) + Presets else Presets
    var customChosen by rememberSaveable { mutableStateOf(minutes !in presets) }
    val custom = customChosen || minutes !in presets
    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
    ) {
        Text(
            text = stringResource(R.string.announcer_interval_section),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
        Column(Modifier.selectableGroup()) {
            presets.forEach { preset ->
                RadioRow(
                    label = pluralStringResource(R.plurals.minutes, preset, preset),
                    selected = !custom && minutes == preset,
                    onClick = {
                        customChosen = false
                        onChange(preset)
                    },
                )
            }
            RadioRow(
                label = stringResource(R.string.announcer_interval_custom),
                selected = custom,
                onClick = { customChosen = true },
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (custom) 1f else 0.38f)
                .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.announcer_interval_custom_range),
                style = MaterialTheme.typography.labelLarge,
            )
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onChange(previousInterval(minutes)) }, enabled = custom) {
                        Icon(
                            Icons.Rounded.Remove,
                            contentDescription = stringResource(R.string.announcer_interval_less),
                        )
                    }
                    Text(
                        text = stringResource(R.string.announcer_interval_value, minutes),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    IconButton(onClick = { onChange(nextInterval(minutes)) }, enabled = custom) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.announcer_interval_more),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
