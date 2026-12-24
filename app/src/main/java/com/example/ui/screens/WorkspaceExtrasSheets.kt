package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.remote.GitHubIssue
import com.example.data.remote.GitHubRelease
import com.example.data.remote.GitHubRepo
import com.example.ui.components.TactileActionButton
import com.example.ui.components.formatFileSize
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalGitForgeColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReleasesSheet(
    releases: List<GitHubRelease>,
    isLoading: Boolean,
    isCreatingRelease: Boolean,
    canWrite: Boolean,
    currentBranch: String,
    onCreateRelease: (tag: String, name: String, body: String, prerelease: Boolean, onDone: () -> Unit) -> Unit,
    onDeleteRelease: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val gitColors = LocalGitForgeColors.current
    val context = LocalContext.current
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var releaseToDelete by rememberSaveable { mutableStateOf<Long?>(null) }
    var releaseTagToDelete by rememberSaveable { mutableStateOf("") }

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.NewReleases,
                        contentDescription = null,
                        tint = gitColors.commitGreen
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.releases_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                if (canWrite) {
                    TactileActionButton(
                        text = stringResource(R.string.releases_create),
                        onClick = { showCreateDialog = true },
                        icon = Icons.Rounded.Add,
                        containerColor = gitColors.commitGreen,
                        contentColor = Color.White,
                        testTag = "open_create_release_button"
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = gitColors.borderHairline)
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
            } else if (releases.isEmpty()) {
                Text(
                    text = stringResource(R.string.releases_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                ) {
                    items(releases, key = { it.id }) { release ->
                        val isLatest = release.id == releases.firstOrNull { !it.draft && !it.prerelease }?.id
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(
                                1.dp,
                                if (isLatest) gitColors.commitGreen.copy(alpha = 0.55f) else gitColors.borderHairline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("release_item_${release.tagName}")
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = release.tagName,
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            if (isLatest) {
                                                StatusPill(
                                                    text = stringResource(R.string.releases_latest),
                                                    color = gitColors.commitGreen
                                                )
                                            }
                                            if (release.prerelease) {
                                                StatusPill(
                                                    text = stringResource(R.string.releases_prerelease),
                                                    color = gitColors.branchAmber
                                                )
                                            }
                                            if (release.draft) {
                                                StatusPill(
                                                    text = stringResource(R.string.releases_draft),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        val title = release.name?.takeIf { it.isNotBlank() } ?: release.tagName
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    if (canWrite) {
                                        IconButton(
                                            onClick = {
                                                releaseToDelete = release.id
                                                releaseTagToDelete = release.tagName
                                            },
                                            modifier = Modifier.testTag("delete_release_${release.tagName}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Delete,
                                                contentDescription = "Видалити реліз",
                                                tint = gitColors.diffDelete
                                            )
                                        }
                                    }
                                }

                                val metaParts = buildList {
                                    release.author?.login?.takeIf { it.isNotBlank() }?.let { add("@$it") }
                                    (release.publishedAt ?: release.createdAt).take(10).takeIf { it.isNotBlank() }?.let { add(it) }
                                }
                                if (metaParts.isNotEmpty()) {
                                    Text(
                                        text = metaParts.joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                if (!release.body.isNullOrBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = release.body.trim(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 8,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (release.assets.isNotEmpty()) {
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = stringResource(R.string.releases_assets),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        release.assets.forEach { asset ->
                                            Surface(
                                                onClick = {
                                                    runCatching {
                                                        val intent = Intent(
                                                            Intent.ACTION_VIEW,
                                                            Uri.parse(asset.browserDownloadUrl)
                                                        )
                                                        context.startActivity(intent)
                                                    }
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(1.dp, gitColors.borderHairline),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("release_asset_${asset.name}")
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Download,
                                                        contentDescription = stringResource(R.string.releases_download),
                                                        tint = gitColors.folderBlue,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                    Spacer(Modifier.width(10.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = asset.name,
                                                            fontFamily = JetBrainsMonoFamily,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            fontWeight = FontWeight.Medium,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "${formatFileSize(asset.size)} • ${stringResource(R.string.releases_downloads_count, asset.downloadCount)}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
            }
        }
    }

    if (showCreateDialog) {
        var tag by rememberSaveable { mutableStateOf("") }
        var name by rememberSaveable { mutableStateOf("") }
        var body by rememberSaveable { mutableStateOf("") }
        var prerelease by rememberSaveable { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!isCreatingRelease) showCreateDialog = false },
            title = { Text(stringResource(R.string.releases_create)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Гілка: $currentBranch",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = tag,
                        onValueChange = { tag = it },
                        label = { Text(stringResource(R.string.releases_tag_label)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("release_tag_input")
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.releases_name_label)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("release_name_input")
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text(stringResource(R.string.releases_notes_label)) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("release_notes_input")
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.releases_prerelease_switch))
                        Switch(
                            checked = prerelease,
                            onCheckedChange = { prerelease = it },
                            modifier = Modifier.testTag("release_prerelease_switch")
                        )
                    }
                }
            },
            confirmButton = {
                TactileActionButton(
                    text = stringResource(R.string.releases_publish),
                    onClick = {
                        onCreateRelease(tag, name, body, prerelease) {
                            showCreateDialog = false
                        }
                    },
                    isLoading = isCreatingRelease,
                    enabled = tag.isNotBlank(),
                    containerColor = gitColors.commitGreen,
                    contentColor = Color.White,
                    testTag = "confirm_create_release_button"
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { showCreateDialog = false },
                    enabled = !isCreatingRelease
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    val pendingDeleteId = releaseToDelete
    if (pendingDeleteId != null) {
        AlertDialog(
            onDismissRequest = { releaseToDelete = null },
            title = { Text(stringResource(R.string.releases_delete_confirm_title, releaseTagToDelete)) },
            text = { Text(stringResource(R.string.releases_delete_confirm_body)) },
            confirmButton = {
                TactileActionButton(
                    text = stringResource(R.string.selection_delete),
                    onClick = {
                        onDeleteRelease(pendingDeleteId)
                        releaseToDelete = null
                    },
                    containerColor = gitColors.diffDelete,
                    contentColor = Color.White,
                    testTag = "confirm_delete_release_button"
                )
            },
            dismissButton = {
                TextButton(onClick = { releaseToDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun IssuesSheet(
    issues: List<GitHubIssue>,
    filterState: String,
    isLoading: Boolean,
    isCreatingIssue: Boolean,
    canWrite: Boolean,
    hasToken: Boolean,
    onSelectFilter: (String) -> Unit,
    onCreateIssue: (title: String, body: String, onDone: () -> Unit) -> Unit,
    onToggleIssueState: (GitHubIssue) -> Unit,
    onDismiss: () -> Unit
) {
    val gitColors = LocalGitForgeColors.current
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.BugReport,
                        contentDescription = null,
                        tint = gitColors.syntaxPurple
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.issues_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                if (hasToken) {
                    TactileActionButton(
                        text = stringResource(R.string.issues_create),
                        onClick = { showCreateDialog = true },
                        icon = Icons.Rounded.Add,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        testTag = "open_create_issue_button"
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = filterState == "open",
                    onClick = { onSelectFilter("open") },
                    label = { Text(stringResource(R.string.issues_open)) },
                    modifier = Modifier.testTag("issues_filter_open")
                )
                FilterChip(
                    selected = filterState == "closed",
                    onClick = { onSelectFilter("closed") },
                    label = { Text(stringResource(R.string.issues_closed)) },
                    modifier = Modifier.testTag("issues_filter_closed")
                )
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = gitColors.borderHairline)
            Spacer(Modifier.height(10.dp))

            if (isLoading) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp)
                ) {
                    CircularProgressIndicator()
                }
            } else if (issues.isEmpty()) {
                Text(
                    text = stringResource(R.string.issues_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 440.dp)
                ) {
                    items(issues, key = { it.id }) { issue ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, gitColors.borderHairline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("issue_item_${issue.number}")
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = if (issue.isPullRequest) {
                                                Icons.Rounded.MergeType
                                            } else if (issue.state == "open") {
                                                Icons.Rounded.BugReport
                                            } else {
                                                Icons.Rounded.CheckCircle
                                            },
                                            contentDescription = null,
                                            tint = if (issue.state == "open") {
                                                if (issue.isPullRequest) gitColors.folderBlue else gitColors.commitGreen
                                            } else {
                                                gitColors.syntaxPurple
                                            },
                                            modifier = Modifier
                                                .padding(top = 2.dp)
                                                .size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = "#${issue.number}",
                                                    fontFamily = JetBrainsMonoFamily,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                if (issue.isPullRequest) {
                                                    StatusPill(
                                                        text = stringResource(R.string.issues_pr_badge),
                                                        color = gitColors.folderBlue
                                                    )
                                                }
                                            }
                                            Text(
                                                text = issue.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    if (canWrite && !issue.isPullRequest) {
                                        IconButton(
                                            onClick = { onToggleIssueState(issue) },
                                            modifier = Modifier.testTag("toggle_issue_${issue.number}")
                                        ) {
                                            Icon(
                                                imageVector = if (issue.state == "open") {
                                                    Icons.Rounded.CheckCircle
                                                } else {
                                                    Icons.Rounded.Replay
                                                },
                                                contentDescription = if (issue.state == "open") {
                                                    stringResource(R.string.issues_close_action)
                                                } else {
                                                    stringResource(R.string.issues_reopen_action)
                                                },
                                                tint = if (issue.state == "open") gitColors.syntaxPurple else gitColors.commitGreen
                                            )
                                        }
                                    }
                                }

                                if (issue.labels.isNotEmpty()) {
                                    Spacer(Modifier.height(6.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        issue.labels.take(4).forEach { label ->
                                            StatusPill(
                                                text = label.name,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(6.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    issue.user?.login?.takeIf { it.isNotBlank() }?.let { author ->
                                        Text(
                                            text = "@$author",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (issue.comments > 0) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Rounded.ChatBubbleOutline,
                                                contentDescription = "Коментарі",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(Modifier.width(3.dp))
                                            Text(
                                                text = issue.comments.toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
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

    if (showCreateDialog) {
        var title by rememberSaveable { mutableStateOf("") }
        var body by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { if (!isCreatingIssue) showCreateDialog = false },
            title = { Text(stringResource(R.string.issues_create)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(stringResource(R.string.issues_title_label)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("issue_title_input")
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text(stringResource(R.string.issues_body_label)) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("issue_body_input")
                    )
                }
            },
            confirmButton = {
                TactileActionButton(
                    text = stringResource(R.string.create_repo_submit),
                    onClick = {
                        onCreateIssue(title, body) {
                            showCreateDialog = false
                        }
                    },
                    isLoading = isCreatingIssue,
                    enabled = title.isNotBlank(),
                    testTag = "confirm_create_issue_button"
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { showCreateDialog = false },
                    enabled = !isCreatingIssue
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
fun CreateFolderDialog(
    currentPath: String,
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit
) {
    val gitColors = LocalGitForgeColors.current
    var folderName by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.CreateNewFolder,
                contentDescription = null,
                tint = gitColors.branchAmber
            )
        },
        title = { Text(stringResource(R.string.draft_folder_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (currentPath.isEmpty()) "У корінь репозиторію" else "У папку /$currentPath",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = JetBrainsMonoFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    placeholder = { Text(stringResource(R.string.draft_folder_name_placeholder)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_folder_name_input")
                )
                Text(
                    text = stringResource(R.string.draft_folder_dialog_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TactileActionButton(
                text = stringResource(R.string.draft_folder_create_action),
                onClick = { onCreate(folderName) },
                enabled = folderName.isNotBlank(),
                containerColor = gitColors.branchAmber,
                contentColor = Color.White,
                testTag = "confirm_create_folder_button"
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
fun BulkDeleteConfirmDialog(
    remoteCount: Int,
    draftCount: Int,
    isDeleting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (commitMessage: String) -> Unit
) {
    val gitColors = LocalGitForgeColors.current
    val totalCount = remoteCount + draftCount
    var commitMessage by rememberSaveable(totalCount) {
        mutableStateOf("Delete $remoteCount item(s) via GitForge")
    }

    AlertDialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Rounded.Delete,
                contentDescription = null,
                tint = gitColors.diffDelete
            )
        },
        title = { Text(stringResource(R.string.bulk_delete_title, totalCount)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (remoteCount > 0) {
                    Text(
                        text = stringResource(R.string.bulk_delete_summary_remote, remoteCount),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                if (draftCount > 0) {
                    Text(
                        text = stringResource(R.string.bulk_delete_summary_drafts, draftCount),
                        style = MaterialTheme.typography.bodyMedium,
                        color = gitColors.branchAmber
                    )
                }
                if (remoteCount > 0) {
                    OutlinedTextField(
                        value = commitMessage,
                        onValueChange = { commitMessage = it },
                        label = { Text(stringResource(R.string.bulk_delete_commit_label)) },
                        singleLine = true,
                        enabled = !isDeleting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bulk_delete_commit_input")
                    )
                }
            }
        },
        confirmButton = {
            TactileActionButton(
                text = stringResource(R.string.selection_delete),
                onClick = { onConfirm(commitMessage) },
                isLoading = isDeleting,
                containerColor = gitColors.diffDelete,
                contentColor = Color.White,
                testTag = "confirm_bulk_delete_button"
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isDeleting
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun DeleteRepoConfirmDialog(
    repo: GitHubRepo,
    isDeleting: Boolean,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    val gitColors = LocalGitForgeColors.current
    var confirmationText by rememberSaveable(repo.id) { mutableStateOf("") }
    val matches = confirmationText.trim() == repo.name

    AlertDialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = gitColors.diffDelete
            )
        },
        title = { Text(stringResource(R.string.repo_delete_title, repo.name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.repo_delete_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.repo_delete_confirm_prompt, repo.name),
                    style = MaterialTheme.typography.labelLarge
                )
                OutlinedTextField(
                    value = confirmationText,
                    onValueChange = { confirmationText = it },
                    placeholder = { Text(repo.name) },
                    singleLine = true,
                    enabled = !isDeleting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("delete_repo_confirm_input")
                )
            }
        },
        confirmButton = {
            TactileActionButton(
                text = stringResource(R.string.repo_delete_confirm_action),
                onClick = onConfirmDelete,
                isLoading = isDeleting,
                enabled = matches,
                containerColor = gitColors.diffDelete,
                contentColor = Color.White,
                testTag = "confirm_delete_repo_button"
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isDeleting,
                colors = ButtonDefaults.textButtonColors()
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f)),
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
