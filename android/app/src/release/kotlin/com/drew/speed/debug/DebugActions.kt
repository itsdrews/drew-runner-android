package com.drew.speed.debug

import androidx.compose.runtime.Composable
import com.drew.speed.domain.model.Workout

/** No release não há ferramentas de debug. A versão de debug fica em src/debug. */
@Suppress("UNUSED_PARAMETER")
@Composable
fun DebugFakeRunAction(pendingWorkouts: List<Workout>, onWritten: () -> Unit) = Unit
