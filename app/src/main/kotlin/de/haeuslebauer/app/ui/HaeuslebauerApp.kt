package de.haeuslebauer.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import de.haeuslebauer.app.R
import de.haeuslebauer.app.daten.AppViewModel
import de.haeuslebauer.app.ui.einstellungen.EinstellungenScreen
import de.haeuslebauer.app.ui.finanzierung.FinanzierungScreen
import de.haeuslebauer.app.ui.zeitstrahl.ZeitstrahlScreen
import de.haeuslebauer.app.ui.haushalt.HaushaltScreen
import de.haeuslebauer.app.ui.konten.KontenScreen
import de.haeuslebauer.app.ui.konten.KontoEditor
import de.haeuslebauer.app.ui.objekte.ObjektEditor
import de.haeuslebauer.app.ui.objekte.ObjekteScreen
import de.haeuslebauer.app.ui.uebersicht.UebersichtScreen

private enum class Bereich(val route: String, val titel: String, @DrawableRes val icon: Int) {
    UEBERSICHT("uebersicht", "Übersicht", R.drawable.ic_uebersicht),
    OBJEKTE("objekte", "Objekte", R.drawable.ic_objekte),
    HAUSHALT("haushalt", "Haushalt", R.drawable.ic_haushalt),
    KONTEN("konten", "Konten", R.drawable.ic_konten),
    EINSTELLUNGEN("einstellungen", "Annahmen", R.drawable.ic_einstellungen),
}

@Composable
fun HaeuslebauerApp(vm: AppViewModel = viewModel()) {
    val nav = rememberNavController()
    val eintrag by nav.currentBackStackEntryAsState()
    val aktuelleRoute = eintrag?.destination?.route

    fun gehe(route: String) = nav.navigate(route) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    Scaffold(
        bottomBar = {
            if (Bereich.entries.any { it.route == aktuelleRoute }) {
                NavigationBar {
                    Bereich.entries.forEach { b ->
                        NavigationBarItem(
                            selected = aktuelleRoute == b.route,
                            onClick = { gehe(b.route) },
                            icon = { Icon(painterResource(b.icon), contentDescription = null) },
                            label = { Text(b.titel) },
                        )
                    }
                }
            }
        },
    ) { innen ->
        NavHost(nav, startDestination = Bereich.UEBERSICHT.route, modifier = Modifier.padding(innen)) {
            composable(Bereich.UEBERSICHT.route) {
                UebersichtScreen(
                    vm, zuHaushalt = { gehe(Bereich.HAUSHALT.route) }, zuObjekte = { gehe(Bereich.OBJEKTE.route) }, zuKonten = { gehe(Bereich.KONTEN.route) },
                    zuZeitstrahl = { nav.navigate("zeitstrahl") }, zuFinanzierung = { i -> nav.navigate("finanzierung/$i") },
                )
            }
            composable("zeitstrahl") { ZeitstrahlScreen(vm, zurueck = { nav.popBackStack() }) }
            composable("finanzierung/{index}") { e ->
                FinanzierungScreen(vm, e.arguments?.getString("index")?.toIntOrNull() ?: -1, zurueck = { nav.popBackStack() })
            }
            composable(Bereich.OBJEKTE.route) { ObjekteScreen(vm, bearbeiten = { id -> nav.navigate("objekt/$id") }) }
            composable("objekt/{id}") { e -> ObjektEditor(vm, e.arguments?.getString("id") ?: "neu", fertig = { nav.popBackStack() }) }
            composable(Bereich.HAUSHALT.route) { HaushaltScreen(vm) }
            composable(Bereich.KONTEN.route) { KontenScreen(vm, bearbeiten = { id -> nav.navigate("konto/$id") }) }
            composable("konto/{id}") { e -> KontoEditor(vm, e.arguments?.getString("id") ?: "neu", fertig = { nav.popBackStack() }) }
            composable(Bereich.EINSTELLUNGEN.route) { EinstellungenScreen(vm) }
        }
    }
}
