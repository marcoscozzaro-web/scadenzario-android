package it.scadenzario.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import it.scadenzario.ui.screens.AggiungiScreen
import it.scadenzario.ui.screens.ConfermaScreen
import it.scadenzario.ui.screens.DettaglioScreen
import it.scadenzario.ui.screens.HomeScreen

object Rotte {
    const val HOME = "home"
    const val AGGIUNGI = "aggiungi"
    const val CONFERMA = "conferma"
    const val DETTAGLIO = "dettaglio/{id}"
    fun dettaglio(id: Long) = "dettaglio/$id"
}

@Composable
fun AppNav(viewModel: AppViewModel) {
    val nav = rememberNavController()

    LaunchedEffect(Unit) {
        viewModel.naviga.collect { rotta ->
            nav.navigate(rotta) { launchSingleTop = true }
        }
    }

    NavHost(navController = nav, startDestination = Rotte.HOME) {
        composable(Rotte.HOME) {
            HomeScreen(
                viewModel = viewModel,
                onAggiungi = { nav.navigate(Rotte.AGGIUNGI) },
                onApri = { id -> nav.navigate(Rotte.dettaglio(id)) },
            )
        }
        composable(Rotte.AGGIUNGI) {
            AggiungiScreen(
                onDocumento = viewModel::importa,
                onManuale = viewModel::nuovaManuale,
                onIndietro = { nav.popBackStack() },
            )
        }
        composable(Rotte.CONFERMA) {
            ConfermaScreen(
                viewModel = viewModel,
                onSalvato = { nav.popBackStack(Rotte.HOME, inclusive = false) },
                onIndietro = { nav.popBackStack() },
            )
        }
        composable(
            Rotte.DETTAGLIO,
            arguments = listOf(navArgument("id") { type = NavType.LongType }),
        ) { entry ->
            DettaglioScreen(
                viewModel = viewModel,
                id = entry.arguments?.getLong("id") ?: -1,
                onIndietro = { nav.popBackStack() },
            )
        }
    }
}
