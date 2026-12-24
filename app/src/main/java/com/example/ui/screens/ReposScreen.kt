package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.ForkRight
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.remote.GitHubRepo
import com.example.data.remote.GitHubUser
import com.example.ui.ExploreSort
import com.example.ui.RepoFilter
import com.example.ui.ReposTab
import com.example.ui.components.LanguageBadge
import com.example.ui.components.TactileActionButton
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalGitForgeColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReposScreen(
    user: GitHubUser?,
    hasToken: Boolean,
    repos: List<GitHubRepo>,
    isLoading: Boolean,
    isCreatingRepo: Boolean,
    isDeletingRepo: Boolean,
    searchQuery: String,
    filter: RepoFilter,
    reposTab: ReposTab,
    exploreQuery: String,
    exploreSort: ExploreSort,
    exploreResults: List<GitHubRepo>,
    isSearchingExplore: Boolean,
    exploreHasSearched: Boolean,
    darkTheme: Boolean,
    onSelectTab: (ReposTab) -> Unit,
    onSearchChange: (String) -> Unit,
    onFilterChange: (RepoFilter) -> Unit,
    onExploreQueryChange: (String) -> Unit,
    onExploreSortChange: (ExploreSort) -> Unit,
    onSearchExplore: () -> Unit,
    onRefresh: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenRepo: (GitHubRepo) -> Unit,
    onOpenRepoBySlug: (String) -> Unit,
    onCreateRepo: (name: String, desc: String, isPrivate: Boolean, autoInit: Boolean, onDone: () -> Unit) -> Unit,
    onDeleteRepo: (owner: String, repo: String, onDone: () -> Unit) -> Unit,
    onLogout: () -> Unit
) {
    val gitColors = LocalGitForgeColors.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var showSlugDialog by rememberSaveable { mutableStateOf(false) }
    var repoToDelete by remember { mutableStateOf<GitHubRepo?>(null) }

    val filteredRepos = remember(repos, searchQuery, filter) {
        repos.filter { repo ->
            val matchesFilter = when (filter) {
                RepoFilter.ALL -> true
                RepoFilter.PRIVATE -> repo.isPrivate
                RepoFilter.PUBLIC -> !repo.isPrivate
            }
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                repo.name.lowercase().contains(q) ||
                repo.fullName.lowercase().contains(q) ||
                (repo.description?.lowercase()?.contains(q) == true) ||
                (repo.language?.lowercase()?.contains(q) == true)
            matchesFilter && matchesQuery
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (user?.avatarUrl != null) {
                            AsyncImage(
                                model = user.avatarUrl,
                                contentDescription = user.login,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.repos_title),
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1
                            )
                            if (user != null) {
                                Text(
                                    text = "@${user.login}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                },
                actions = {
                    if (hasToken && reposTab == ReposTab.MY_REPOS) {
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier.testTag("refresh_repos_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.action_refresh)
                            )
                        }
                    }
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("repos_theme_toggle")
                    ) {
                        Icon(
                            imageVector = if (darkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Тема"
                        )
                    }
                    if (hasToken) {
                        IconButton(
                            onClick = onLogout,
                            modifier = Modifier.testTag("logout_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = stringResource(R.string.repos_logout)
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
            ) {
                if (hasToken) {
                    TabRow(
                        selectedTabIndex = if (reposTab == ReposTab.MY_REPOS) 0 else 1,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Tab(
                            selected = reposTab == ReposTab.MY_REPOS,
                            onClick = { onSelectTab(ReposTab.MY_REPOS) },
                            text = { Text(stringResource(R.string.repos_tab_my)) },
                            modifier = Modifier.testTag("tab_my_repos")
                        )
                        Tab(
                            selected = reposTab == ReposTab.EXPLORE,
                            onClick = { onSelectTab(ReposTab.EXPLORE) },
                            text = { Text(stringResource(R.string.repos_tab_explore)) },
                            modifier = Modifier.testTag("tab_explore_repos")
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                ) {
                    Spacer(Modifier.height(12.dp))

                    val activeTab = if (hasToken) reposTab else ReposTab.EXPLORE
                    if (activeTab == ReposTab.MY_REPOS) {
                        // Quick Action Row: Create Repo + Open by URL
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TactileActionButton(
                                text = stringResource(R.string.repos_new_repo),
                                onClick = { showCreateDialog = true },
                                icon = Icons.Rounded.Add,
                                containerColor = gitColors.commitGreen,
                                contentColor = Color.White,
                                modifier = Modifier.weight(1f),
                                testTag = "new_repo_button"
                            )
                            OutlinedButton(
                                onClick = { showSlugDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, gitColors.borderHairline),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("open_slug_dialog_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Link,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.repos_open_slug),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        // Search Bar
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchChange,
                            placeholder = { Text(stringResource(R.string.repos_search_hint)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchChange("") }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Очистити"
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("repo_search_input")
                        )

                        Spacer(Modifier.height(8.dp))

                        // Filter Chips
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            FilterChip(
                                selected = filter == RepoFilter.ALL,
                                onClick = { onFilterChange(RepoFilter.ALL) },
                                label = { Text("${stringResource(R.string.repos_filter_all)} (${repos.size})") },
                                modifier = Modifier.testTag("filter_all")
                            )
                            FilterChip(
                                selected = filter == RepoFilter.PRIVATE,
                                onClick = { onFilterChange(RepoFilter.PRIVATE) },
                                label = { Text(stringResource(R.string.repos_filter_private)) },
                                modifier = Modifier.testTag("filter_private")
                            )
                            FilterChip(
                                selected = filter == RepoFilter.PUBLIC,
                                onClick = { onFilterChange(RepoFilter.PUBLIC) },
                                label = { Text(stringResource(R.string.repos_filter_public)) },
                                modifier = Modifier.testTag("filter_public")
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        if (isLoading && repos.isEmpty()) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                CircularProgressIndicator()
                            }
                        } else if (filteredRepos.isEmpty()) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Rounded.FolderOff,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    Text(
                                        text = stringResource(R.string.repos_empty_title),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(R.string.repos_empty_subtitle),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 24.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(filteredRepos, key = { it.id }) { repo ->
                                    val canDelete = hasToken && (
                                        repo.permissions?.admin == true ||
                                            (user != null && repo.owner.login.equals(user.login, ignoreCase = true))
                                        )
                                    RepoCard(
                                        repo = repo,
                                        showOwnerAvatar = false,
                                        onClick = { onOpenRepo(repo) },
                                        onRequestDelete = if (canDelete) ({ repoToDelete = repo }) else null
                                    )
                                }
                            }
                        }
                    } else {
                        // EXPLORE / Global GitHub Search Tab
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = exploreQuery,
                                onValueChange = onExploreQueryChange,
                                placeholder = { Text(stringResource(R.string.explore_search_hint)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null
                                    )
                                },
                                trailingIcon = {
                                    if (exploreQuery.isNotEmpty()) {
                                        IconButton(onClick = { onExploreQueryChange("") }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Очистити"
                                            )
                                        }
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        keyboardController?.hide()
                                        onSearchExplore()
                                    }
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("explore_search_input")
                            )
                            TactileActionButton(
                                text = stringResource(R.string.explore_search_action),
                                onClick = {
                                    keyboardController?.hide()
                                    onSearchExplore()
                                },
                                isLoading = isSearchingExplore,
                                enabled = exploreQuery.isNotBlank(),
                                testTag = "explore_search_button"
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            FilterChip(
                                selected = exploreSort == ExploreSort.STARS,
                                onClick = { onExploreSortChange(ExploreSort.STARS) },
                                label = { Text(stringResource(R.string.explore_sort_stars)) },
                                modifier = Modifier.testTag("explore_sort_stars")
                            )
                            FilterChip(
                                selected = exploreSort == ExploreSort.UPDATED,
                                onClick = { onExploreSortChange(ExploreSort.UPDATED) },
                                label = { Text(stringResource(R.string.explore_sort_updated)) },
                                modifier = Modifier.testTag("explore_sort_updated")
                            )
                            FilterChip(
                                selected = exploreSort == ExploreSort.BEST_MATCH,
                                onClick = { onExploreSortChange(ExploreSort.BEST_MATCH) },
                                label = { Text(stringResource(R.string.explore_sort_relevance)) },
                                modifier = Modifier.testTag("explore_sort_relevance")
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        if (isSearchingExplore) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                CircularProgressIndicator()
                            }
                        } else if (exploreResults.isEmpty()) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Rounded.Explore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    Text(
                                        text = if (exploreHasSearched) {
                                            stringResource(R.string.explore_no_results)
                                        } else {
                                            stringResource(R.string.explore_empty_hint)
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 24.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(exploreResults, key = { it.id }) { repo ->
                                    RepoCard(
                                        repo = repo,
                                        showOwnerAvatar = true,
                                        onClick = { onOpenRepo(repo) },
                                        onRequestDelete = null
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateRepoDialog(
            isCreating = isCreatingRepo,
            onDismiss = { showCreateDialog = false },
            onCreate = { name, desc, isPrivate, autoInit ->
                onCreateRepo(name, desc, isPrivate, autoInit) {
                    showCreateDialog = false
                }
            }
        )
    }

    if (showSlugDialog) {
        OpenRepoBySlugDialog(
            onDismiss = { showSlugDialog = false },
            onOpen = { slug ->
                showSlugDialog = false
                onOpenRepoBySlug(slug)
            }
        )
    }

    val pendingDelete = repoToDelete
    if (pendingDelete != null) {
        DeleteRepoConfirmDialog(
            repo = pendingDelete,
            isDeleting = isDeletingRepo,
            onDismiss = { if (!isDeletingRepo) repoToDelete = null },
            onConfirmDelete = {
                onDeleteRepo(pendingDelete.owner.login, pendingDelete.name) {
                    repoToDelete = null
                }
            }
        )
    }
}

@Composable
private fun RepoCard(
    repo: GitHubRepo,
    showOwnerAvatar: Boolean,
    onClick: () -> Unit,
    onRequestDelete: (() -> Unit)?
) {
    val gitColors = LocalGitForgeColors.current
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, gitColors.borderHairline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("repo_card_${repo.name}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (showOwnerAvatar && !repo.owner.avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = repo.owner.avatarUrl,
                            contentDescription = repo.owner.login,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                        )
                        Spacer(Modifier.width(8.dp))
                    } else {
                        Icon(
                            imageVector = if (repo.isPrivate) Icons.Rounded.Lock else Icons.Rounded.Public,
                            contentDescription = if (repo.isPrivate) "Приватний" else "Публічний",
                            tint = if (repo.isPrivate) gitColors.branchAmber else gitColors.folderBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = repo.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onRequestDelete != null) {
                        IconButton(
                            onClick = onRequestDelete,
                            modifier = Modifier.testTag("delete_repo_card_${repo.name}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.repo_delete_button),
                                tint = gitColors.diffDelete,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Відкрити",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!repo.description.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = repo.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                if (!repo.language.isNullOrBlank()) {
                    LanguageBadge(language = repo.language)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AccountTree,
                        contentDescription = null,
                        tint = gitColors.branchAmber,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = repo.defaultBranch,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (repo.stargazersCount > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = "Зірки",
                            tint = gitColors.branchAmber,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = repo.stargazersCount.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (repo.forksCount > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.ForkRight,
                            contentDescription = "Форки",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(2.dp))
                        Text(
                            text = repo.forksCount.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (repo.openIssuesCount > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.BugReport,
                            contentDescription = "Issues",
                            tint = gitColors.syntaxPurple,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(2.dp))
                        Text(
                            text = repo.openIssuesCount.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateRepoDialog(
    isCreating: Boolean,
    onDismiss: () -> Unit,
    onCreate: (name: String, desc: String, isPrivate: Boolean, autoInit: Boolean) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var isPrivate by rememberSaveable { mutableStateOf(false) }
    var autoInit by rememberSaveable { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.create_repo_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.create_repo_name)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_repo_name_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.create_repo_desc)) },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_repo_desc_input")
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
                        modifier = Modifier.testTag("create_repo_private_switch")
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = autoInit,
                        onCheckedChange = { autoInit = it },
                        modifier = Modifier.testTag("create_repo_readme_checkbox")
                    )
                    Text(stringResource(R.string.create_repo_init_readme))
                }
            }
        },
        confirmButton = {
            TactileActionButton(
                text = stringResource(R.string.create_repo_submit),
                onClick = { onCreate(name, description, isPrivate, autoInit) },
                isLoading = isCreating,
                enabled = name.isNotBlank(),
                testTag = "confirm_create_repo_button"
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
private fun OpenRepoBySlugDialog(
    onDismiss: () -> Unit,
    onOpen: (String) -> Unit
) {
    var slug by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.repos_open_slug)) },
        text = {
            OutlinedTextField(
                value = slug,
                onValueChange = { slug = it },
                placeholder = { Text("owner/repo або URL") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("slug_dialog_input")
            )
        },
        confirmButton = {
            TactileActionButton(
                text = "Відкрити",
                onClick = { onOpen(slug) },
                enabled = slug.isNotBlank(),
                testTag = "slug_dialog_open_button"
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
