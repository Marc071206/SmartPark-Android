package com.example.smartpark.ui.navigation

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import com.example.smartpark.ui.theme.*
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.smartpark.data.model.ParkingLotWithDistance
import com.example.smartpark.data.model.User
import com.example.smartpark.ui.screens.admin.AdminHistoryScreen
import com.example.smartpark.ui.screens.admin.AdminParkingScreen
import com.example.smartpark.ui.screens.admin.AdminTariffScreen
import com.example.smartpark.ui.screens.auth.LoginScreen
import com.example.smartpark.ui.screens.auth.RegisterScreen
import com.example.smartpark.ui.screens.details.ParkingLotDetailScreen
import com.example.smartpark.ui.screens.history.HistoryDetailScreen
import com.example.smartpark.ui.screens.history.HistoryScreen
import com.example.smartpark.ui.screens.home.HomeScreen
import com.example.smartpark.ui.screens.reservation.ReservationScreen
import com.example.smartpark.ui.screens.session.ActiveSessionScreen
import com.example.smartpark.ui.screens.tariff.TariffScreen
import com.example.smartpark.ui.viewmodel.AdminHistoryViewModel
import com.example.smartpark.ui.viewmodel.AdminParkingViewModel
import com.example.smartpark.ui.viewmodel.AdminTariffViewModel
import com.example.smartpark.ui.viewmodel.AuthUiState
import com.example.smartpark.ui.viewmodel.AuthViewModel
import com.example.smartpark.ui.viewmodel.HomeViewModel
import com.example.smartpark.ui.viewmodel.ReservationViewModel
import com.example.smartpark.ui.viewmodel.SessionViewModel
import com.example.smartpark.ui.viewmodel.TariffViewModel
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocalParking
import androidx.compose.material.icons.outlined.Sell

private object Routes {
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val HOME = "home"
    const val DETAIL = "detail"
    const val RESERVATION = "reservation"
    const val SESSION = "session"
    const val HISTORY = "history"
    const val HISTORY_DETAIL = "history_detail"
    const val TARIFFS = "tariffs"
    const val ADMIN_TARIFFS = "admin_tariffs"
    const val ADMIN_HISTORY = "admin_history"
}

private data class BottomTab(val route: String, val label: String, val icon: ImageVector, val unselectedIcon: ImageVector)

private val USER_BOTTOM_TABS = listOf(
    BottomTab(Routes.HOME, "Parking", Icons.Filled.LocalParking, Icons.Outlined.LocalParking),
    BottomTab(Routes.RESERVATION, "Bookings", Icons.Filled.EventAvailable, Icons.Outlined.EventAvailable),
    BottomTab(Routes.HISTORY, "History", Icons.Filled.History, Icons.Outlined.History),
    BottomTab(Routes.TARIFFS, "Tariffs", Icons.Filled.Sell, Icons.Outlined.Sell)
)

private val ADMIN_BOTTOM_TABS = listOf(
    BottomTab(Routes.HOME, "Lots", Icons.Filled.LocalParking, Icons.Outlined.LocalParking),
    BottomTab(Routes.ADMIN_HISTORY, "History", Icons.Filled.History, Icons.Outlined.History),
    BottomTab(Routes.ADMIN_TARIFFS, "Tariffs", Icons.Filled.Sell, Icons.Outlined.Sell)
)

@Composable
fun SmartParkNavGraph() {
    val navController: NavHostController = rememberNavController()

    val authViewModel: AuthViewModel = viewModel()
    val homeViewModel: HomeViewModel = viewModel()
    val reservationViewModel: ReservationViewModel = viewModel()
    val sessionViewModel: SessionViewModel = viewModel()
    val tariffViewModel: TariffViewModel = viewModel()
    val adminParkingViewModel: AdminParkingViewModel = viewModel()
    val adminTariffViewModel: AdminTariffViewModel = viewModel()
    val adminHistoryViewModel: AdminHistoryViewModel = viewModel()

    // currentUser, selectedLot and sessionChecked all come from ViewModels,
    // which the Android framework keeps alive across configuration changes
    // (rotation). A plain `remember` here would be wiped every time the
    // Activity recreates on rotate, which is what was causing the Detail
    // screen (and the whole nav graph) to go blank after rotating.
    val authState by authViewModel.state.collectAsState()
    val currentUser = (authState as? AuthUiState.LoggedIn)?.user
    val selectedLot by homeViewModel.selectedLot.collectAsState()
    val sessionChecked by authViewModel.sessionChecked.collectAsState()

    LaunchedEffect(Unit) {
        authViewModel.ensureSessionRestored()
    }

    if (!sessionChecked) {
        SplashScreen()
        return
    }

    val startDestination = if (currentUser != null) Routes.HOME else Routes.LOGIN

    val bottomTabs = if (currentUser?.userType == "admin") ADMIN_BOTTOM_TABS else USER_BOTTOM_TABS
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showNavigation = currentUser != null && bottomTabs.any { it.route == currentRoute }

    val onTabSelected: (String) -> Unit = { route ->
        if (currentRoute != route) {
            navController.navigate(route) {
                popUpTo(Routes.HOME) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    Row(Modifier.fillMaxSize()) {
        if (isLandscape && showNavigation) {
            NavigationRail(modifier = Modifier.fillMaxHeight(), containerColor = CardSurface) {
                bottomTabs.forEach { tab ->
                    val selected = currentRoute == tab.route
                    NavigationRailItem(
                        selected = selected,
                        onClick = { onTabSelected(tab.route) },
                        icon = { Icon(if (selected) tab.icon else tab.unselectedIcon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = BrandPrimary,
                            selectedTextColor = BrandPrimary,
                            indicatorColor = BrandPrimaryContainer,
                            unselectedIconColor = TextMuted,
                            unselectedTextColor = TextMuted
                        )
                    )
                }
            }
        }

        Scaffold(
            modifier = Modifier.weight(1f),
            bottomBar = {
                if (!isLandscape && showNavigation) {
                    NavigationBar(containerColor = CardSurface, tonalElevation = 0.dp) {
                        bottomTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { onTabSelected(tab.route) },
                                icon = { Icon(if (selected) tab.icon else tab.unselectedIcon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = BrandPrimary,
                                    selectedTextColor = BrandPrimary,
                                    indicatorColor = BrandPrimaryContainer,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                )
                            )
                        }
                    }
                }
            }
        ) { scaffoldPadding ->
            SmartParkNavHost(
                navController = navController,
                startDestination = startDestination,
                currentUser = currentUser,
                selectedLot = selectedLot,
                homeViewModel = homeViewModel,
                authViewModel = authViewModel,
                reservationViewModel = reservationViewModel,
                sessionViewModel = sessionViewModel,
                tariffViewModel = tariffViewModel,
                adminParkingViewModel = adminParkingViewModel,
                adminTariffViewModel = adminTariffViewModel,
                adminHistoryViewModel = adminHistoryViewModel,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = scaffoldPadding.calculateBottomPadding())
            )
        }
    }
}

@Composable
private fun SmartParkNavHost(
    navController: NavHostController,
    startDestination: String,
    currentUser: User?,
    selectedLot: ParkingLotWithDistance?,
    authViewModel: AuthViewModel,
    homeViewModel: HomeViewModel,
    reservationViewModel: ReservationViewModel,
    sessionViewModel: SessionViewModel,
    tariffViewModel: TariffViewModel,
    adminParkingViewModel: AdminParkingViewModel,
    adminTariffViewModel: AdminTariffViewModel,
    adminHistoryViewModel: AdminHistoryViewModel,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {

        composable(Routes.LOGIN) {
            LoginScreen(
                viewModel = authViewModel,
                onLoginSuccess = {
                    navController.navigate(Routes.HOME) { popUpTo(Routes.LOGIN) { inclusive = true } }
                },
                onNavigateToRegister = {
                    authViewModel.resetToIdle()
                    navController.navigate(Routes.REGISTER)
                }
            )
        }

        composable(Routes.REGISTER) {
            RegisterScreen(
                viewModel = authViewModel,
                onRegisterSuccess = {
                    navController.navigate(Routes.HOME) { popUpTo(Routes.LOGIN) { inclusive = true } }
                },
                onNavigateToLogin = {
                    authViewModel.resetToIdle()
                    navController.popBackStack()
                }
            )
        }

        composable(Routes.HOME) {
            val user = currentUser ?: return@composable
            if (user.userType == "admin") {
                AdminParkingScreen(
                    viewModel = adminParkingViewModel,
                    onLogout = {
                        authViewModel.logout()
                        navController.navigate(Routes.LOGIN) { popUpTo(0) }
                    }
                )
            } else {
                HomeScreen(
                    user = user,
                    viewModel = homeViewModel,
                    onLotSelected = { lot -> homeViewModel.selectLot(lot); navController.navigate(Routes.DETAIL) },
                    onOpenHistory = { navController.navigate(Routes.HISTORY) },
                    onOpenTariffs = { navController.navigate(Routes.TARIFFS) },
                    onLogout = {
                        authViewModel.logout()
                        navController.navigate(Routes.LOGIN) { popUpTo(0) }
                    }
                )
            }
        }

        composable(Routes.DETAIL) {
            val item = selectedLot ?: return@composable
            ParkingLotDetailScreen(
                item = item,
                onBack = { navController.popBackStack() },
                onReserve = { navController.navigate(Routes.RESERVATION) },
                onJoinQueue = { navController.navigate(Routes.RESERVATION) },
                onParkNow = {
                    val user = currentUser ?: return@ParkingLotDetailScreen
                    sessionViewModel.startSession(
                        user = user,
                        lotId = item.lot.id ?: "",
                        lotNumber = "${item.lot.zone}-${(1..item.lot.totalSlots).random()}",
                        zone = item.lot.zone
                    )
                    navController.navigate(Routes.SESSION)
                }
            )
        }

        composable(Routes.RESERVATION) {
            val item = selectedLot
            val user = currentUser ?: return@composable
            if (item == null) {
                com.example.smartpark.ui.screens.reservation.NoActiveBookingScreen(
                    onFindParking = {
                        navController.navigate(Routes.HOME) {
                            popUpTo(Routes.HOME) { inclusive = true }
                        }
                    }
                )
                return@composable
            }
            ReservationScreen(
                user = user,
                lot = item.lot,
                viewModel = reservationViewModel,
                onDone = { navController.popBackStack(Routes.HOME, inclusive = false) },
                onStartParkingFromReservation = {
                    val reservation = reservationViewModel.state.value.reservation
                    sessionViewModel.startSession(
                        user = user,
                        lotId = item.lot.id ?: "",
                        lotNumber = "${item.lot.zone}-${(1..item.lot.totalSlots).random()}",
                        zone = item.lot.zone,
                        reservation = reservation
                    )
                    navController.navigate(Routes.SESSION)
                }
            )
        }

        composable(Routes.SESSION) {
            ActiveSessionScreen(
                viewModel = sessionViewModel,
                onCheckedOut = { navController.popBackStack(Routes.HOME, inclusive = false) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.HISTORY) {
            val user = currentUser ?: return@composable
            HistoryScreen(
                user = user,
                viewModel = sessionViewModel,
                onPayNow = { session ->
                    sessionViewModel.payNow(user, session) {
                        navController.navigate(Routes.SESSION)
                    }
                },
                onOpenDetail = { session ->
                    sessionViewModel.selectHistorySession(session)
                    navController.navigate(Routes.HISTORY_DETAIL)
                }
            )
        }

        composable(Routes.HISTORY_DETAIL) {
            val user = currentUser ?: return@composable
            val sessionState by sessionViewModel.state.collectAsState()
            // Snapshot the session that was selected when we navigated here.
            // Reading selectedHistorySession directly would blank this whole
            // screen the instant it's cleared (e.g. right after a delete,
            // while the success dialog is still meant to be showing) —
            // remembering it once means this screen keeps its content until
            // popBackStack() actually removes it from composition.
            val selected = remember { sessionState.selectedHistorySession } ?: return@composable
            HistoryDetailScreen(
                session = selected,
                viewModel = sessionViewModel,
                onBack = {
                    sessionViewModel.clearSelectedHistorySession()
                    navController.popBackStack()
                },
                onDeleted = {
                    sessionViewModel.clearSelectedHistorySession()
                    navController.popBackStack()
                },
                onPayNow = {
                    sessionViewModel.payNow(user, selected) {
                        navController.navigate(Routes.SESSION)
                    }
                }
            )
        }

        composable(Routes.TARIFFS) {
            val user = currentUser ?: return@composable
            TariffScreen(
                user = user,
                viewModel = tariffViewModel
            )
        }

        composable(Routes.ADMIN_TARIFFS) {
            AdminTariffScreen(
                viewModel = adminTariffViewModel
            )
        }

        composable(Routes.ADMIN_HISTORY) {
            AdminHistoryScreen(
                viewModel = adminHistoryViewModel,
                onLogout = {
                    authViewModel.logout()
                    navController.navigate(Routes.LOGIN) { popUpTo(0) }
                }
            )
        }
    }
}

@Composable
private fun SplashScreen() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Filled.LocalParking, contentDescription = null, modifier = Modifier.size(64.dp))
            Spacer(Modifier.height(16.dp))
            CircularProgressIndicator()
        }
    }
}