package com.drew.speed.data.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseCompletionGoal
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.PlannedExerciseBlock
import androidx.health.connect.client.records.PlannedExerciseSessionRecord
import androidx.health.connect.client.records.PlannedExerciseStep
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Length
import com.drew.speed.domain.model.CompletedRun
import com.drew.speed.domain.model.Workout
import com.drew.speed.domain.repository.HealthAvailability
import com.drew.speed.domain.repository.HealthRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Health Connect: lê as corridas registradas por outros apps (Mi Fitness, Samsung Health, Strava…)
 * e publica os treinos agendados como sessões planejadas. Nada daqui vai para o backend.
 */
@Singleton
class HealthConnectRepository @Inject constructor(@ApplicationContext private val context: Context) :
    HealthRepository {

    private val client: HealthConnectClient? by lazy {
        if (sdkStatus() == HealthConnectClient.SDK_AVAILABLE) HealthConnectClient.getOrCreate(context) else null
    }

    private fun sdkStatus(): Int = HealthConnectClient.getSdkStatus(context, PROVIDER_PACKAGE)

    override fun availability(): HealthAvailability = when (sdkStatus()) {
        HealthConnectClient.SDK_AVAILABLE -> HealthAvailability.AVAILABLE
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthAvailability.NEEDS_UPDATE
        else -> HealthAvailability.NOT_SUPPORTED
    }

    private suspend fun granted(): Set<String> = client?.permissionController?.getGrantedPermissions().orEmpty()

    override suspend fun hasReadPermissions(): Boolean = granted().containsAll(READ_PERMISSIONS)

    override suspend fun completedRuns(from: LocalDateTime, to: LocalDateTime): Result<List<CompletedRun>> =
        runCatching {
            val hc = client ?: return@runCatching emptyList()
            if (!hasReadPermissions()) return@runCatching emptyList()
            val zone = ZoneId.systemDefault()
            val sessions = hc.readRecords(
                ReadRecordsRequest(
                    recordType = ExerciseSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(
                        from.atZone(zone).toInstant(),
                        to.atZone(zone).toInstant()
                    )
                )
            ).records
            sessions
                .filter { it.exerciseType in RUNNING_TYPES }
                .map { session ->
                    // A distância fica em DistanceRecord; o aggregate evita contar duas vezes dados de apps diferentes.
                    val distance = hc.aggregate(
                        AggregateRequest(
                            metrics = setOf(DistanceRecord.DISTANCE_TOTAL),
                            timeRangeFilter = TimeRangeFilter.between(session.startTime, session.endTime)
                        )
                    )[DistanceRecord.DISTANCE_TOTAL]?.inKilometers
                    CompletedRun(
                        start = LocalDateTime.ofInstant(session.startTime, zone),
                        end = LocalDateTime.ofInstant(session.endTime, zone),
                        distanceInKm = distance?.takeIf { it > 0 },
                        sourceApp = session.metadata.dataOrigin.packageName
                    )
                }
        }

    override suspend fun publishPlanned(workout: Workout): Result<Unit> = runCatching {
        val hc = client ?: return@runCatching
        if (!canWritePlanned(hc)) return@runCatching
        val zone = ZoneId.systemDefault()
        val start = workout.dateTime.atZone(zone).toInstant()
        val end = start.plus(Duration.ofMinutes(workout.durationInMinutes.toLong().coerceAtLeast(1)))
        val record = PlannedExerciseSessionRecord(
            startTime = start,
            startZoneOffset = zone.rules.getOffset(start),
            endTime = end,
            endZoneOffset = zone.rules.getOffset(end),
            // O clientRecordId faz o insert virar upsert: editar o treino substitui a sessão planejada.
            metadata = Metadata.manualEntry(
                clientRecordId = clientRecordId(workout.id),
                clientRecordVersion = Instant.now().toEpochMilli()
            ),
            blocks = listOf(
                PlannedExerciseBlock(
                    repetitions = 1,
                    steps = listOf(
                        PlannedExerciseStep(
                            exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
                            exercisePhase = PlannedExerciseStep.EXERCISE_PHASE_ACTIVE,
                            completionGoal = ExerciseCompletionGoal.DistanceGoal(
                                Length.kilometers(workout.distanceInKm)
                            ),
                            performanceTargets = emptyList()
                        )
                    )
                )
            ),
            exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
            title = workout.title
        )
        hc.insertRecords(listOf(record))
    }

    override suspend fun removePlanned(workoutId: String): Result<Unit> = runCatching {
        val hc = client ?: return@runCatching
        if (!canWritePlanned(hc)) return@runCatching
        hc.deleteRecords(
            recordType = PlannedExerciseSessionRecord::class,
            recordIdsList = emptyList(),
            clientRecordIdsList = listOf(clientRecordId(workoutId))
        )
    }

    private suspend fun canWritePlanned(hc: HealthConnectClient): Boolean =
        hc.features.getFeatureStatus(HealthConnectFeatures.FEATURE_PLANNED_EXERCISE) ==
            HealthConnectFeatures.FEATURE_STATUS_AVAILABLE &&
            WRITE_PLANNED in granted()

    companion object {
        const val PROVIDER_PACKAGE = "com.google.android.apps.healthdata"

        /** Abre o Health Connect na Play Store (instalar ou atualizar). */
        const val PLAY_STORE_URI =
            "market://details?id=$PROVIDER_PACKAGE&url=healthconnect%3A%2F%2Fonboarding"

        private val RUNNING_TYPES = setOf(
            ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
            ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL
        )

        private val READ_PERMISSIONS = setOf(
            HealthPermission.getReadPermission(ExerciseSessionRecord::class),
            HealthPermission.getReadPermission(DistanceRecord::class)
        )

        private val WRITE_PLANNED = HealthPermission.getWritePermission(PlannedExerciseSessionRecord::class)

        /** Tudo o que o app pede ao usuário; precisa bater com as permissões do AndroidManifest. */
        val PERMISSIONS: Set<String> = READ_PERMISSIONS + WRITE_PLANNED

        private fun clientRecordId(workoutId: String) = "drew-speed-workout-$workoutId"
    }
}
