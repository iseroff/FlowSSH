package org.iseroff.flowssh.ui.hosts

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import org.iseroff.flowssh.domain.model.AuthType
import org.iseroff.flowssh.ui.theme.MonospaceBodyStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HostEditorSheet(
    state: HostEditorState,
    onDismiss: () -> Unit,
    onUpdate: ((HostEditorState) -> HostEditorState) -> Unit,
    onSave: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    var showPassword by remember(state.editingHostId) { mutableStateOf(false) }
    var showPassphrase by remember(state.editingHostId) { mutableStateOf(false) }
    var fileLoadError by remember { mutableStateOf<String?>(null) }

    var usernameFieldValue by remember(state.editingHostId, state.isVisible) {
        mutableStateOf(TextFieldValue(state.username))
    }
    var autoSelectedRootOnFocus by remember(state.editingHostId, state.isVisible) {
        mutableStateOf(false)
    }

    LaunchedEffect(state.username) {
        if (usernameFieldValue.text != state.username) {
            usernameFieldValue = TextFieldValue(
                text = state.username,
                selection = TextRange(state.username.length)
            )
        }
    }

    val keyFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val content = context.contentResolver.openInputStream(uri)
                ?.bufferedReader()
                ?.use { it.readText() }
            if (content.isNullOrBlank()) {
                fileLoadError = "Выбранный файл пуст"
            } else {
                fileLoadError = null
                onUpdate { it.copy(privateKey = content) }
            }
        } catch (e: Exception) {
            fileLoadError = "Не удалось прочитать файл ключа: ${e.localizedMessage ?: "ошибка"}"
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (state.editingHostId == null) "Новый сервер" else "Редактировать сервер",
                style = MaterialTheme.typography.headlineSmall
            )

            OutlinedTextField(
                value = state.name,
                onValueChange = { value -> onUpdate { it.copy(name = value) } },
                label = { Text("Название (необязательно)") },
                placeholder = { Text("По умолчанию — хост / IP") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = state.host,
                    onValueChange = { value -> onUpdate { it.copy(host = value) } },
                    label = { Text("Хост / IP") },
                    placeholder = { Text("192.168.1.10") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                )

                OutlinedTextField(
                    value = state.port,
                    onValueChange = { value ->
                        if (value.length <= 5 && value.all { it.isDigit() }) {
                            onUpdate { it.copy(port = value) }
                        }
                    },
                    label = { Text("Порт") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.width(104.dp),
                    shape = RoundedCornerShape(14.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = usernameFieldValue,
                    onValueChange = { tfv ->
                        usernameFieldValue = tfv
                        onUpdate { it.copy(username = tfv.text) }
                    },
                    label = { Text("Логин") },
                    placeholder = { Text("root") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { focusState ->
                            if (focusState.isFocused &&
                                !autoSelectedRootOnFocus &&
                                state.editingHostId == null &&
                                usernameFieldValue.text == "root"
                            ) {
                                autoSelectedRootOnFocus = true
                                usernameFieldValue = usernameFieldValue.copy(
                                    selection = TextRange(0, usernameFieldValue.text.length)
                                )
                            }
                        },
                    shape = RoundedCornerShape(14.dp)
                )

                OutlinedTextField(
                    value = state.tag,
                    onValueChange = { value -> onUpdate { it.copy(tag = value) } },
                    label = { Text("Тег") },
                    placeholder = { Text("prod") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.weight(0.8f),
                    shape = RoundedCornerShape(14.dp)
                )
            }

            Text(
                text = "Метод аутентификации",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val authOptions = listOf(
                AuthType.PASSWORD to "Пароль",
                AuthType.PRIVATE_KEY to "Приватный ключ"
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                authOptions.forEachIndexed { index, (type, label) ->
                    SegmentedButton(
                        selected = state.authType == type,
                        onClick = { onUpdate { it.copy(authType = type) } },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = authOptions.size),
                        icon = {
                            Icon(
                                imageVector = if (type == AuthType.PASSWORD) {
                                    Icons.Rounded.Password
                                } else {
                                    Icons.Rounded.Key
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    ) {
                        Text(label)
                    }
                }
            }

            if (state.authType == AuthType.PASSWORD) {
                OutlinedTextField(
                    value = state.password,
                    onValueChange = { value -> onUpdate { it.copy(password = value) } },
                    label = { Text("Пароль") },
                    placeholder = {
                        if (state.editingHostId != null && state.hasExistingSecret) {
                            Text("Оставьте пустым, чтобы не менять")
                        }
                    },
                    singleLine = true,
                    visualTransformation = if (showPassword) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) {
                                    Icons.Rounded.VisibilityOff
                                } else {
                                    Icons.Rounded.Visibility
                                },
                                contentDescription = if (showPassword) "Скрыть пароль" else "Показать пароль"
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
            } else {
                OutlinedTextField(
                    value = state.privateKey,
                    onValueChange = { value -> onUpdate { it.copy(privateKey = value) } },
                    label = { Text("Приватный ключ (Ed25519 / RSA)") },
                    placeholder = {
                        val hint = if (state.editingHostId != null && state.hasExistingSecret) {
                            "Оставьте пустым, чтобы сохранить текущий ключ"
                        } else {
                            "-----BEGIN OPENSSH PRIVATE KEY-----"
                        }
                        Text(hint)
                    },
                    minLines = 4,
                    maxLines = 7,
                    textStyle = MonospaceBodyStyle,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )

                FilledTonalButton(
                    onClick = { keyFilePickerLauncher.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileOpen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Выбрать файл ключа")
                }

                OutlinedTextField(
                    value = state.passphrase,
                    onValueChange = { value -> onUpdate { it.copy(passphrase = value) } },
                    label = { Text("Парольная фраза (необязательно)") },
                    singleLine = true,
                    visualTransformation = if (showPassphrase) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(onClick = { showPassphrase = !showPassphrase }) {
                            Icon(
                                imageVector = if (showPassphrase) {
                                    Icons.Rounded.VisibilityOff
                                } else {
                                    Icons.Rounded.Visibility
                                },
                                contentDescription = if (showPassphrase) {
                                    "Скрыть парольную фразу"
                                } else {
                                    "Показать парольную фразу"
                                }
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
            }

            val errorText = state.validationError ?: fileLoadError
            AnimatedVisibility(visible = errorText != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorText.orEmpty(),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !state.isSaving,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Отмена")
                }

                Button(
                    onClick = onSave,
                    enabled = !state.isSaving,
                    modifier = Modifier.weight(1.4f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(if (state.isSaving) "Сохранение..." else "Сохранить")
                }
            }
        }
    }
}
