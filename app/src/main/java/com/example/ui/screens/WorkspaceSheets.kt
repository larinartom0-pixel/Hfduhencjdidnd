package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.remote.GitHubBranch
import com.example.data.remote.GitHubCommitEntry
import com.example.data.remote.GitHubRepo
import com.example.data.repository.PickedUploadFile
import com.example.ui.components.FileTypeBadgeIcon
import com.example.ui.components.TactileActionButton
import com.example.ui.components.formatFileSize
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalGitForgeColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BranchSelectorSheet(
    branches: List<GitHubBranch>,
    currentBranch: String,
    canWrite: Boolean,
    isCreatingBranch: Boolean,
    onSelectBranch: (String) -> Unit,
    onCreateBranch: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val gitColors = LocalGitForgeColors.current
    var newBranchName by rememberSaveable { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.AccountTree,
                    contentDescription = null,
                    tint = gitColors.branchAmber
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.workspace_branches),
                    style = MaterialTheme.typography.titleLarge
                )
            }

            if (canWrite) {
                Spacer(Modifier.height(14.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = newBranchName,
                        onValueChange = { newBranchName = it },
                        placeholder = { Text("Нова гілка з $currentBranch") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("new_branch_input")
                    )
                    TactileActionButton(
                        text = "Створити",
                        onClick = { onCreateBranch(newBranchName) },
                        icon = Icons.Rounded.Add,
                        isLoading = isCreatingBranch,
                        enabled = newBranchName.isNotBlank(),
                        containerColor = gitColors.branchAmber,
                        contentColor = Color.White,
                        testTag = "create_branch_button"
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = gitColors.borderHairline)
            Spacer(Modifier.height(10.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
            ) {
                items(branches, key = { it.name }) { branch ->
                    val isSelected = branch.name == currentBranch
                    Surface(
                        onClick = { onSelectBranch(branch.name) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else gitColors.borderHairline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("branch_item_${branch.name}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = branch.name,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = branch.commit.sha.take(7),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Активна",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UploadFilesSheet(
    targetPath: String,
    branch: String,
    uploadQueue: List<PickedUploadFile>,
    isUploading: Boolean,
    uploadProgressIndex: Int,
    uploadTotal: Int,
    onFilesPicked: (List<Uri>) -> Unit,
    onRemoveFile: (Uri) -> Unit,
    onStartUpload: (commitMessage: String) -> Unit,
    onDismiss: () -> Unit
) {
    val gitColors = LocalGitForgeColors.current
    var commitMessage by rememberSaveable { mutableStateOf("Upload files via GitForge") }

    // Zero-permission Storage Access Framework multiple document picker
    val multiFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onFilesPicked(uris)
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isUploading) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.CloudUpload,
                    contentDescription = null,
                    tint = gitColors.commitGreen
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = stringResource(R.string.upload_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = stringResource(
                            R.string.upload_target_dir,
                            if (targetPath.isEmpty()) "/ ($branch)" else "/$targetPath ($branch)"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            OutlinedButton(
                onClick = { multiFilePicker.launch(arrayOf("*/*")) },
                enabled = !isUploading,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("pick_files_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.FileOpen,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.upload_pick_files),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            if (uploadQueue.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.upload_selected_count, uploadQueue.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp)
                ) {
                    items(uploadQueue, key = { it.uri.toString() }) { file ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(1.dp, gitColors.borderHairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                FileTypeBadgeIcon(name = file.fileName, isDirectory = false)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = file.fileName,
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (file.sizeBytes >= 0) {
                                        Text(
                                            text = formatFileSize(file.sizeBytes),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (!isUploading) {
                                    IconButton(
                                        onClick = { onRemoveFile(file.uri) },
                                        modifier = Modifier.testTag("remove_upload_${file.fileName}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Прибрати"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = commitMessage,
                onValueChange = { commitMessage = it },
                label = { Text(stringResource(R.string.upload_commit_msg)) },
                singleLine = true,
                enabled = !isUploading,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("upload_commit_message_input")
            )

            if (isUploading && uploadTotal > 0) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.upload_uploading, uploadProgressIndex, uploadTotal),
                    style = MaterialTheme.typography.labelMedium,
                    color = gitColors.commitGreen
                )
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { uploadProgressIndex.toFloat() / uploadTotal.toFloat() },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(16.dp))

            TactileActionButton(
                text = stringResource(R.string.upload_start),
                onClick = { onStartUpload(commitMessage) },
                icon = Icons.Rounded.CloudUpload,
                enabled = uploadQueue.isNotEmpty() && !isUploading,
                isLoading = isUploading,
                containerColor = gitColors.commitGreen,
                contentColor = Color.White,
                modifier = Modifier.fillMaxWidth(),
                testTag = "start_upload_button"
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommitsHistorySheet(
    branch: String,
    commits: List<GitHubCommitEntry>,
    isLoading: Boolean,
    onDismiss: () -> Unit
) {
    val gitColors = LocalGitForgeColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "${stringResource(R.string.workspace_commits)} ($branch)",
                    style = MaterialTheme.typography.titleLarge
                )
            }
            Spacer(Modifier.height(12.dp))

            if (isLoading) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp)
                ) {
                    CircularProgressIndicator()
                }
            } else if (commits.isEmpty()) {
                Text(
                    text = "Історія комітів порожня",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                ) {
                    items(commits, key = { it.sha }) { entry ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, gitColors.borderHairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                if (entry.author?.avatarUrl != null) {
                                    AsyncImage(
                                        model = entry.author.avatarUrl,
                                        contentDescription = entry.author.login,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.commit.message.lineSequence().firstOrNull() ?: "",
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = entry.commit.author?.name ?: entry.author?.login ?: "Git",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = entry.sha.take(7),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMonoFamily,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NewFileDialog(
    currentPath: String,
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit
) {
    var fileName by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.workspace_new_file)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (currentPath.isEmpty()) "У корінь репозиторію" else "У папку /$currentPath",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    placeholder = { Text("напр. notes.md або Music/info.txt") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_file_name_input")
                )
                Text(
                    text = "Щоб створити нову папку, введіть її назву через «/» (напр. Music/ або Music/readme.md).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TactileActionButton(
                text = "Відкрити редактор",
                onClick = { onCreate(fileName) },
                enabled = fileName.isNotBlank(),
                testTag = "confirm_new_file_button"
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun RepoSettingsDialog(
    repo: GitHubRepo,
    canEdit: Boolean,
    onDismiss: () -> Unit,
    onCopyUrl: () -> Unit,
    onSave: (description: String, isPrivate: Boolean) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var desc by rememberSaveable(repo.id) { mutableStateOf(repo.description ?: "") }
    var isPrivate by rememberSaveable(repo.id) { mutableStateOf(repo.isPrivate) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(repo.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString("${repo.htmlUrl}.git"))
                        onCopyUrl()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("copy_clone_url_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Копіювати Clone URL")
                }

                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text(stringResource(R.string.create_repo_desc)) },
                    enabled = canEdit,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("repo_settings_desc_input")
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.create_repo_private))
                    Switch(
                        checked = isPrivate,
                        onCheckedChange = { isPrivate = it },
                        enabled = canEdit,
                        modifier = Modifier.testTag("repo_settings_private_switch")
                    )
                }
            }
        },
        confirmButton = {
            if (canEdit) {
                TactileActionButton(
                    text = stringResource(R.string.action_save),
                    onClick = { onSave(desc, isPrivate) },
                    testTag = "save_repo_settings_button"
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}
