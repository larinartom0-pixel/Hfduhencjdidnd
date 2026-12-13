package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.WrapText
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.EditorFileState
import com.example.ui.components.TactileActionButton
import com.example.ui.components.formatFileSize
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalGitForgeColors

private val CODE_SNIPPET_SYMBOLS = listOf(
    "Tab" to "    ",
    "{" to "{",
    "}" to "}",
    "(" to "(",
    ")" to ")",
    "[" to "[",
    "]" to "]",
    "<" to "<",
    ">" to ">",
    "\"" to "\"",
    "'" to "'",
    "=" to "=",
    ";" to ";",
    ":" to ":",
    "/" to "/",
    "->" to "->"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    editorState: EditorFileState,
    canWrite: Boolean,
    editorFontSp: Int,
    wordWrap: Boolean,
    onTextChanged: (String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleWordWrap: () -> Unit,
    onChangeFontSize: (Int) -> Unit,
    onCommitAndPush: (String) -> Unit,
    onDeleteFile: (String) -> Unit,
    onBack: () -> Unit
) {
    val gitColors = LocalGitForgeColors.current
    val haptic = LocalHapticFeedback.current

    var showFindBar by rememberSaveable { mutableStateOf(false) }
    var findQuery by rememberSaveable { mutableStateOf("") }
    var replaceQuery by rememberSaveable { mutableStateOf("") }
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }

    var commitMessage by rememberSaveable(editorState.path, editorState.isNewFile) {
        mutableStateOf(
            if (editorState.isNewFile) "Create ${editorState.fileName}"
            else "Update ${editorState.fileName}"
        )
    }

    var textFieldValue by remember(editorState.path) {
        mutableStateOf(TextFieldValue(editorState.currentContent))
    }

    // Keep TextFieldValue synced when network fetch or Undo/Redo alters currentContent
    LaunchedEffect(editorState.currentContent) {
        if (textFieldValue.text != editorState.currentContent) {
            val safeCursor = textFieldValue.selection.start.coerceIn(0, editorState.currentContent.length)
            textFieldValue = TextFieldValue(
                text = editorState.currentContent,
                selection = TextRange(safeCursor)
            )
        }
    }

    val handleBackAttempt = {
        if (editorState.hasChanges && !editorState.isBinary && canWrite) {
            showDiscardDialog = true
        } else {
            onBack()
        }
    }

    BackHandler {
        handleBackAttempt()
    }

    Scaffold(
        containerColor = gitColors.codeSurface,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    IconButton(
                        onClick = handleBackAttempt,
                        modifier = Modifier.testTag("editor_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = editorState.fileName,
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (editorState.hasChanges && !editorState.isBinary) {
                                Spacer(Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(gitColors.branchAmber)
                                )
                            }
                        }
                        Text(
                            text = "${editorState.branch} • ${editorState.path}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    if (!editorState.isBinary && !editorState.isLoading) {
                        IconButton(
                            onClick = onUndo,
                            enabled = editorState.undoStack.isNotEmpty(),
                            modifier = Modifier.testTag("editor_undo_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = "Назад"
                            )
                        }
                        IconButton(
                            onClick = onRedo,
                            enabled = editorState.redoStack.isNotEmpty(),
                            modifier = Modifier.testTag("editor_redo_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Redo,
                                contentDescription = "Вперед"
                            )
                        }
                        IconButton(
                            onClick = { showFindBar = !showFindBar },
                            modifier = Modifier.testTag("editor_find_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FindReplace,
                                contentDescription = "Пошук і заміна"
                            )
                        }
                        IconButton(
                            onClick = onToggleWordWrap,
                            modifier = Modifier.testTag("editor_wrap_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WrapText,
                                contentDescription = "Перенос рядків",
                                tint = if (wordWrap) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!editorState.isNewFile && canWrite && editorState.sha != null) {
                        IconButton(
                            onClick = { showDeleteDialog = true },
                            modifier = Modifier.testTag("editor_delete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Видалити файл",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (!editorState.isBinary && !editorState.isLoading && canWrite) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .imePadding()
                        .navigationBarsPadding()
                ) {
                    Column {
                        HorizontalDivider(color = gitColors.borderHairline)

                        // Quick Code Symbols Bar
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            CODE_SNIPPET_SYMBOLS.forEach { (label, insertion) ->
                                Surface(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val start = textFieldValue.selection.start.coerceIn(0, textFieldValue.text.length)
                                        val end = textFieldValue.selection.end.coerceIn(0, textFieldValue.text.length)
                                        val minIdx = minOf(start, end)
                                        val maxIdx = maxOf(start, end)
                                        val updatedText = textFieldValue.text.replaceRange(minIdx, maxIdx, insertion)
                                        val newCursor = minIdx + insertion.length
                                        textFieldValue = TextFieldValue(
                                            text = updatedText,
                                            selection = TextRange(newCursor)
                                        )
                                        onTextChanged(updatedText)
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, gitColors.borderHairline)
                                ) {
                                    Text(
                                        text = label,
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                    )
                                }
                            }

                            Spacer(Modifier.width(4.dp))
                            Surface(
                                onClick = { onChangeFontSize(if (editorFontSp >= 17) 11 else editorFontSp + 2) },
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            ) {
                                Text(
                                    text = "${editorFontSp}sp",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = gitColors.borderHairline)

                        // Commit & Push Bar
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            OutlinedTextField(
                                value = commitMessage,
                                onValueChange = { commitMessage = it },
                                placeholder = { Text(stringResource(R.string.upload_commit_msg)) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("editor_commit_message_input")
                            )
                            TactileActionButton(
                                text = stringResource(R.string.editor_commit_push),
                                onClick = { onCommitAndPush(commitMessage) },
                                icon = Icons.Rounded.Check,
                                enabled = editorState.hasChanges && !editorState.isSaving,
                                isLoading = editorState.isSaving,
                                containerColor = gitColors.commitGreen,
                                contentColor = Color.White,
                                testTag = "commit_push_button"
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AnimatedVisibility(visible = showFindBar && !editorState.isBinary) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, gitColors.borderHairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = findQuery,
                                onValueChange = { findQuery = it },
                                placeholder = { Text(stringResource(R.string.editor_find_hint)) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("editor_find_input")
                            )
                            OutlinedTextField(
                                value = replaceQuery,
                                onValueChange = { replaceQuery = it },
                                placeholder = { Text(stringResource(R.string.editor_replace_hint)) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("editor_replace_input")
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val matchCount = remember(textFieldValue.text, findQuery) {
                                if (findQuery.isEmpty()) 0
                                else Regex.escape(findQuery).toRegex(RegexOption.IGNORE_CASE)
                                    .findAll(textFieldValue.text).count()
                            }
                            Text(
                                text = if (findQuery.isEmpty()) "" else "Збігів: $matchCount",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TextButton(
                                    enabled = findQuery.isNotEmpty() && matchCount > 0,
                                    onClick = {
                                        val replaced = textFieldValue.text.replace(findQuery, replaceQuery, ignoreCase = false)
                                        textFieldValue = TextFieldValue(replaced, TextRange(0))
                                        onTextChanged(replaced)
                                    },
                                    modifier = Modifier.testTag("editor_replace_all_button")
                                ) {
                                    Text("Замінити всі")
                                }
                                IconButton(onClick = { showFindBar = false }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Закрити пошук")
                                }
                            }
                        }
                    }
                }
            }

            when {
                editorState.isLoading -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        CircularProgressIndicator()
                    }
                }

                editorState.isImage && editorState.downloadUrl != null -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            AsyncImage(
                                model = editorState.downloadUrl,
                                contentDescription = editorState.fileName,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "${editorState.fileName} • ${formatFileSize(editorState.sizeBytes)}",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                editorState.isBinary -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.InsertDriveFile,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(52.dp)
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.editor_binary_notice),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = formatFileSize(editorState.sizeBytes),
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                else -> {
                    CodeEditorSurface(
                        value = textFieldValue,
                        readOnly = !canWrite,
                        fontSp = editorFontSp,
                        wordWrap = wordWrap,
                        onValueChange = { updated ->
                            textFieldValue = updated
                            if (updated.text != editorState.currentContent) {
                                onTextChanged(updated.text)
                            }
                        }
                    )
                }
            }
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text(stringResource(R.string.editor_unsaved)) },
            text = { Text("Вийти з редактора без збереження змін?") },
            confirmButton = {
                TactileActionButton(
                    text = "Вийти",
                    onClick = {
                        showDiscardDialog = false
                        onBack()
                    },
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = Color.White
                )
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.editor_delete_title)) },
            text = {
                Text(stringResource(R.string.editor_delete_body, editorState.fileName, editorState.branch))
            },
            confirmButton = {
                TactileActionButton(
                    text = stringResource(R.string.editor_delete_confirm),
                    onClick = {
                        showDeleteDialog = false
                        onDeleteFile("Delete ${editorState.fileName}")
                    },
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = Color.White,
                    testTag = "confirm_delete_file_button"
                )
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun CodeEditorSurface(
    value: TextFieldValue,
    readOnly: Boolean,
    fontSp: Int,
    wordWrap: Boolean,
    onValueChange: (TextFieldValue) -> Unit
) {
    val gitColors = LocalGitForgeColors.current
    val verticalScroll = rememberScrollState()
    val horizontalScroll = rememberScrollState()

    val lineCount = remember(value.text) {
        maxOf(1, value.text.count { it == '\n' } + 1)
    }
    val lineNumbersText = remember(lineCount) {
        (1..lineCount).joinToString("\n")
    }
    val lineHeightSp = (fontSp + 6).sp

    Row(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(verticalScroll)
            .padding(vertical = 10.dp)
    ) {
        // Line numbers gutter
        Text(
            text = lineNumbersText,
            style = TextStyle(
                fontFamily = JetBrainsMonoFamily,
                fontSize = fontSp.sp,
                lineHeight = lineHeightSp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
            ),
            modifier = Modifier
                .padding(start = 10.dp, end = 10.dp)
        )

        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(gitColors.borderHairline)
        )

        val fieldModifier = if (wordWrap) {
            Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 480.dp)
                .padding(horizontal = 12.dp)
        } else {
            Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 480.dp)
                .horizontalScroll(horizontalScroll)
                .padding(horizontal = 12.dp)
        }

        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            readOnly = readOnly,
            textStyle = TextStyle(
                fontFamily = JetBrainsMonoFamily,
                fontSize = fontSp.sp,
                lineHeight = lineHeightSp,
                color = MaterialTheme.colorScheme.onBackground
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            decorationBox = { innerTextField ->
                Box(modifier = Modifier.defaultMinSize(minHeight = 480.dp)) {
                    if (value.text.isEmpty() && !readOnly) {
                        Text(
                            text = "Почніть вводити код або текст...",
                            style = TextStyle(
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = fontSp.sp,
                                lineHeight = lineHeightSp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            )
                        )
                    }
                    innerTextField()
                }
            },
            modifier = fieldModifier.testTag("code_editor_text_field")
        )
    }
}
