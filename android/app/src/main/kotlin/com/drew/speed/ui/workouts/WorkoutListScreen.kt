package com.drew.speed.ui.workouts

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.health.connect.client.PermissionController
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drew.speed.R
import com.drew.speed.data.health.HealthConnectRepository
import com.drew.speed.debug.DebugFakeRunAction
import com.drew.speed.domain.model.CompletedRun
import com.drew.speed.domain.model.Workout
import com.drew.speed.ui.common.BrandTitle
import com.drew.speed.ui.common.formatCard
import com.drew.speed.ui.common.formatKm
import com.drew.speed.ui.common.resolve
import com.drew.speed.ui.theme.DrewSpeedTheme
import java.time.LocalDateTime

@Composable
fun WorkoutListScreen(
    onAddClick: () -> Unit,
    onWorkoutClick: (String) -> Unit,
    onLogout: () -> Unit,
    viewModel: WorkoutListViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbar.showSnackbar(it.resolve(context)) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { viewModel.onHealthPermissionsResult() }

    WorkoutListContent(
        state = state,
        snackbar = snackbar,
        onRefresh = viewModel::onRefresh,
        onAddClick = onAddClick,
        onWorkoutClick = onWorkoutClick,
        onLogout = onLogout,
        onConnectHealth = { permissionLauncher.launch(HealthConnectRepository.PERMISSIONS) },
        onUpdateHealth = {
            val intent = Intent(Intent.ACTION_VIEW, HealthConnectRepository.PLAY_STORE_URI.toUri())
                .setPackage("com.android.vending")
            try {
                context.startActivity(intent)
            } catch (_: ActivityNotFoundException) {
                context.startActivity(Intent(Intent.ACTION_VIEW, HealthConnectRepository.PLAY_STORE_URI.toUri()))
            }
        },
        onDismissHealth = viewModel::onDismissHealthBanner,
        debugActions = {
            // Só existe no build de debug (src/debug); no release é vazio.
            DebugFakeRunAction(
                pendingWorkouts = state.past.filter { it.completedRun == null }.map { it.workout },
                onWritten = viewModel::onRefresh
            )
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutListContent(
    state: WorkoutListUiState,
    snackbar: SnackbarHostState,
    onRefresh: () -> Unit,
    onAddClick: () -> Unit,
    onWorkoutClick: (String) -> Unit,
    onLogout: () -> Unit,
    onConnectHealth: () -> Unit,
    onUpdateHealth: () -> Unit,
    onDismissHealth: () -> Unit,
    debugActions: @Composable () -> Unit = {}
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { BrandTitle() },
                actions = {
                    debugActions()
                    TextButton(onClick = onLogout) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.workouts_logout))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddClick, modifier = Modifier.testTag("add_workout")) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.workouts_add))
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize().padding(padding)
        ) {
            when {
                state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("workout_list"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "title") {
                        Text(
                            stringResource(R.string.workouts_title),
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.semantics { heading() }
                        )
                    }
                    if (state.healthBanner != HealthBanner.HIDDEN) {
                        item(key = "health") {
                            HealthBannerCard(state.healthBanner, onConnectHealth, onUpdateHealth, onDismissHealth)
                        }
                    }
                    if (state.isEmpty) {
                        item(key = "empty") {
                            Text(
                                text = stringResource(R.string.workouts_empty),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(top = 48.dp)
                            )
                        }
                    }
                    section(
                        R.string.workouts_upcoming,
                        state.upcoming,
                        onWorkoutClick,
                        showHeader = state.past.isNotEmpty()
                    )
                    section(R.string.workouts_past, state.past, onWorkoutClick, showHeader = true)
                }
            }
        }
    }
}

private fun LazyListScope.section(
    titleRes: Int,
    items: List<WorkoutItem>,
    onWorkoutClick: (String) -> Unit,
    showHeader: Boolean
) {
    if (items.isEmpty()) return
    if (showHeader) {
        item(key = "header_$titleRes") {
            Text(
                stringResource(titleRes),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 8.dp).semantics { heading() }
            )
        }
    }
    items(items, key = { it.workout.id }) { item ->
        WorkoutCard(item, onClick = { onWorkoutClick(item.workout.id) })
    }
}

@Composable
private fun WorkoutCard(item: WorkoutItem, onClick: () -> Unit) {
    val workout = item.workout
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                workout.dateTime.formatCard(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(workout.title, style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    stringResource(R.string.workout_distance, workout.distanceInKm.formatKm()),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    stringResource(R.string.workout_duration, workout.durationInMinutes),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item.completedRun?.let { CompletedBadge(it) }
        }
    }
}

@Composable
private fun CompletedBadge(run: CompletedRun) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        Icon(
            Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(6.dp))
        val distance = run.distanceInKm
        Text(
            text = if (distance != null) {
                stringResource(R.string.workout_completed, distance.formatKm(), run.durationInMinutes)
            } else {
                stringResource(R.string.workout_completed_no_distance, run.durationInMinutes)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun HealthBannerCard(banner: HealthBanner, onConnect: () -> Unit, onUpdate: () -> Unit, onDismiss: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.health_connect_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                stringResource(
                    if (banner ==
                        HealthBanner.UPDATE
                    ) {
                        R.string.health_update_body
                    } else {
                        R.string.health_connect_body
                    }
                ),
                style = MaterialTheme.typography.bodyMedium
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.health_dismiss)) }
                TextButton(onClick = if (banner == HealthBanner.UPDATE) onUpdate else onConnect) {
                    Text(
                        stringResource(
                            if (banner ==
                                HealthBanner.UPDATE
                            ) {
                                R.string.health_update_action
                            } else {
                                R.string.health_connect_action
                            }
                        )
                    )
                }
            }
        }
    }
}

@Preview
@Composable
private fun WorkoutListPreview() {
    val now = LocalDateTime.of(2026, 12, 4, 7, 0)
    DrewSpeedTheme {
        WorkoutListContent(
            state = WorkoutListUiState(
                upcoming = listOf(WorkoutItem(Workout("1", "Intervalado", now.plusDays(1), 8.0, 45))),
                past = listOf(
                    WorkoutItem(
                        Workout("2", "Longão", now.minusDays(2), 15.0, 90),
                        CompletedRun(now.minusDays(2), now.minusDays(2).plusMinutes(88), 15.2, null)
                    )
                ),
                isLoading = false,
                healthBanner = HealthBanner.CONNECT
            ),
            snackbar = SnackbarHostState(),
            onRefresh = {},
            onAddClick = {},
            onWorkoutClick = {},
            onLogout = {},
            onConnectHealth = {},
            onUpdateHealth = {},
            onDismissHealth = {}
        )
    }
}
