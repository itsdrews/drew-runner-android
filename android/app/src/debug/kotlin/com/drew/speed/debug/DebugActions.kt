package com.drew.speed.debug

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.units.Length
import com.drew.speed.data.health.HealthConnectRepository
import com.drew.speed.domain.model.Workout
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.launch

private val WRITE_PERMISSIONS = setOf(
    HealthPermission.getWritePermission(ExerciseSessionRecord::class),
    HealthPermission.getWritePermission(DistanceRecord::class)
)

/**
 * Somente debug: grava no Health Connect uma corrida falsa para cada treino passado ainda não concluído,
 * no horário agendado, com a distância e a duração do treino. Serve para testar a marcação de concluído
 * no emulador, onde nenhum app registra corridas.
 */
@Composable
fun DebugFakeRunAction(pendingWorkouts: List<Workout>, onWritten: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    fun write() = scope.launch {
        val message = runCatching { writeFakeRuns(context, pendingWorkouts) }
            .fold(
                onSuccess = { count -> "Debug: $count corrida(s) falsa(s) gravada(s)" },
                onFailure = { "Debug: falha ao gravar (${it.message})" }
            )
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        onWritten()
    }

    val launcher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { granted -> if (granted.containsAll(WRITE_PERMISSIONS)) write() }

    IconButton(
        modifier = Modifier.testTag("debug_fake_run"),
        onClick = {
            if (pendingWorkouts.isEmpty()) {
                Toast.makeText(context, "Debug: nenhum treino passado sem corrida", Toast.LENGTH_SHORT).show()
                return@IconButton
            }
            if (HealthConnectClient.getSdkStatus(context, HealthConnectRepository.PROVIDER_PACKAGE) !=
                HealthConnectClient.SDK_AVAILABLE
            ) {
                Toast.makeText(context, "Debug: Health Connect indisponível", Toast.LENGTH_SHORT).show()
                return@IconButton
            }
            scope.launch {
                val granted = HealthConnectClient.getOrCreate(context).permissionController.getGrantedPermissions()
                if (granted.containsAll(WRITE_PERMISSIONS)) write() else launcher.launch(WRITE_PERMISSIONS)
            }
        }
    ) {
        Icon(Icons.Filled.BugReport, contentDescription = "Debug: gravar corrida falsa")
    }
}

private suspend fun writeFakeRuns(context: Context, workouts: List<Workout>): Int {
    val zone = ZoneId.systemDefault()
    val now = Instant.now()
    val records = workouts.flatMap { workout ->
        val start = workout.dateTime.atZone(zone).toInstant()
        // O Health Connect recusa registros no futuro: um treino que acabou de começar vira uma corrida até agora.
        val end = minOf(start.plus(Duration.ofMinutes(workout.durationInMinutes.toLong())), now)
            .coerceAtLeast(start.plusSeconds(60))
        val startOffset = zone.rules.getOffset(start)
        val endOffset = zone.rules.getOffset(end)
        listOf(
            ExerciseSessionRecord(
                startTime = start,
                startZoneOffset = startOffset,
                endTime = end,
                endZoneOffset = endOffset,
                metadata = Metadata.manualEntry(clientRecordId = "drew-speed-debug-run-${workout.id}"),
                exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
                title = "Corrida falsa (debug)"
            ),
            DistanceRecord(
                startTime = start,
                startZoneOffset = startOffset,
                endTime = end,
                endZoneOffset = endOffset,
                distance = Length.kilometers(workout.distanceInKm),
                metadata = Metadata.manualEntry(clientRecordId = "drew-speed-debug-distance-${workout.id}")
            )
        )
    }
    HealthConnectClient.getOrCreate(context).insertRecords(records)
    return workouts.size
}
