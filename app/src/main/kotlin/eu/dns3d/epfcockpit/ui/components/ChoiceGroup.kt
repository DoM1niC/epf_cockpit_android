package eu.dns3d.epfcockpit.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Ein Eintrag in [ChoiceGroup]. */
data class Choice<T>(val value: T, val label: String, val icon: ImageVector? = null)

/**
 * Auswahl aus wenigen festen Möglichkeiten als Reihe von Pillen. Aktiv und inaktiv haben dieselbe
 * Form, der Zustand zeigt sich nur über die Farbe; beim Drücken morphen die Ecken.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> ChoiceGroup(
    options: List<Choice<T>>,
    selected: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEach { option ->
            ToggleButton(
                checked = selected == option.value,
                // Immer melden: ein Tipp auf die schon aktive Pille sendet wie bisher erneut.
                onCheckedChange = { onSelect(option.value) },
                enabled = enabled,
                shapes = ToggleButtonShapes(
                    shape = CircleShape,
                    pressedShape = ToggleButtonDefaults.pressedShape,
                    checkedShape = CircleShape,
                ),
                // Gesperrt bleibt erkennbar, was gerade gilt (Vorgabe: beide gleich grau)
                colors = if (selected == option.value) {
                    ToggleButtonDefaults.colors(
                        disabledContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        disabledContentColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f),
                    )
                } else {
                    ToggleButtonDefaults.colors()
                },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 12.dp),
                // Vorlesen als eine Möglichkeit von mehreren, nicht als eigener Schalter
                modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
            ) {
                option.icon?.let {
                    Icon(it, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                }
                // Vier Pillen nebeneinander: bei großer Schrift schrumpfen statt abschneiden
                Text(
                    option.label,
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 14.sp, stepSize = 0.5.sp),
                )
            }
        }
    }
}
