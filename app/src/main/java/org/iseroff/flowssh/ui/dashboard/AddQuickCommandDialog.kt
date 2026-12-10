package org.iseroff.flowssh.ui.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.iseroff.flowssh.ui.theme.MonospaceBodyStyle

@Composable
fun AddQuickCommandDialog(
    state: AddCommandDialogState,
    onDismiss: () -> Unit,
    onUpdate: ((AddCommandDialogState) -> AddCommandDialogState) -> Unit,
    onSave: () -> Unit
) {
    if (!state.isVisible) return

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новая быстрая команда") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = state.title,
                    onValueChange = { value -> onUpdate { it.copy(title = value) } },
                    label = { Text("Название") },
                    placeholder = { Text("Например: Статус Nginx") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )

                OutlinedTextField(
                    value = state.command,
                    onValueChange = { value -> onUpdate { it.copy(command = value) } },
                    label = { Text("Bash-команда") },
                    placeholder = { Text("systemctl status nginx --no-pager") },
                    minLines = 2,
                    maxLines = 4,
                    textStyle = MonospaceBodyStyle,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onUpdate { it.copy(applyToAllHosts = !it.applyToAllHosts) }
                        }
                ) {
                    Checkbox(
                        checked = state.applyToAllHosts,
                        onCheckedChange = { checked ->
                            onUpdate { it.copy(applyToAllHosts = checked) }
                        }
                    )
                    Text(
                        text = "Доступна для всех серверов",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                AnimatedVisibility(visible = state.error != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.error.orEmpty(),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSave,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Добавить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}
