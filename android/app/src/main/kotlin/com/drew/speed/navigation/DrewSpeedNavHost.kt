package com.drew.speed.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.drew.speed.ui.auth.LoginScreen
import com.drew.speed.ui.auth.RegisterScreen
import com.drew.speed.ui.form.WorkoutFormScreen
import com.drew.speed.ui.workouts.WorkoutListScreen

@Composable
fun DrewSpeedNavHost(session: SessionViewModel = hiltViewModel()) {
    val loggedIn by session.isLoggedIn.collectAsStateWithLifecycle()
    val state = loggedIn
    if (state == null) {
        // Leitura do DataStore: leva poucos milissegundos, mostramos só o fundo.
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        return
    }

    val navController = rememberNavController()
    val start: Any = remember { if (state) WorkoutsRoute else LoginRoute() }

    // Entrar leva à lista e tira o login da pilha; perder a sessão leva ao login e limpa a pilha.
    LaunchedEffect(state) {
        val inAuthFlow = navController.isInAuthFlow()
        if (state && inAuthFlow) {
            navController.navigate(WorkoutsRoute) { popUpTo(navController.graph.id) { inclusive = true } }
        } else if (!state && !inAuthFlow) {
            val expired = session.consumeSessionExpired()
            navController.navigate(LoginRoute(sessionExpired = expired)) {
                popUpTo(navController.graph.id) { inclusive = true }
            }
        }
    }

    NavHost(navController = navController, startDestination = start) {
        composable<LoginRoute> {
            LoginScreen(onRegisterClick = { navController.navigate(RegisterRoute) { launchSingleTop = true } })
        }
        composable<RegisterRoute> {
            RegisterScreen(onBack = { navController.popBackStack() })
        }
        composable<WorkoutsRoute> {
            WorkoutListScreen(
                onAddClick = { navController.navigate(WorkoutFormRoute()) },
                onWorkoutClick = { id -> navController.navigate(WorkoutFormRoute(id)) },
                onLogout = session::logout
            )
        }
        composable<WorkoutFormRoute> {
            WorkoutFormScreen(onDone = { navController.popBackStack() })
        }
    }
}

private fun NavHostController.isInAuthFlow(): Boolean {
    val destination = currentDestination ?: return true
    return destination.hasRoute<LoginRoute>() || destination.hasRoute<RegisterRoute>()
}
