package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ThemeMode
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.BudgetScreen
import com.example.ui.screens.CalculatorScreen
import com.example.ui.screens.PowerOhmScreen
import com.example.ui.screens.SupplierTablesScreen
import com.example.ui.screens.TechnicalGuideScreen
import com.example.ui.screens.VoltageDropScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.AppTab
import com.example.viewmodel.CableViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: CableViewModel = viewModel()
            val themeMode by viewModel.themeMode.collectAsState()
            // Sem preferência salva, o padrão é o tema claro.
            val darkTheme = themeMode == ThemeMode.DARK
            MyApplicationTheme(darkTheme = darkTheme) {
                MainAppScreen(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScreen(
    viewModel: CableViewModel = viewModel()
) {
    val currentTab by viewModel.currentTab.collectAsState()
    val budgetItems by viewModel.budgetItems.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvent.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Return to main screen on back press
    if (currentTab == AppTab.TABLES) {
        BackHandler { viewModel.setTab(AppTab.CABLE_PRICES) }
    } else if (currentTab != AppTab.VOLTAGE_DROP) {
        BackHandler { viewModel.setTab(AppTab.VOLTAGE_DROP) }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        // Celular na horizontal passa de 720.dp de largura, mas a altura é
        // pouca e os itens da barra lateral ficavam cortados embaixo.
        // Nesse caso usa a barra inferior, igual ao celular em pé.
        val isWideScreen = maxWidth >= 720.dp && maxHeight >= 540.dp

        if (isWideScreen) {
            // DESKTOP / PC FULLSCREEN LAYOUT (NavigationRail on Left + Full Width Content)
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    modifier = Modifier.fillMaxHeight(),
                    containerColor = MaterialTheme.colorScheme.surface,
                    header = {
                        Column(
                            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                            modifier = Modifier.padding(top = 16.dp, bottom = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ElectricBolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Electric",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Black),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                ) {
                    // Item 1: Voltage Drop
                    NavigationRailItem(
                        selected = currentTab == AppTab.VOLTAGE_DROP,
                        onClick = { viewModel.setTab(AppTab.VOLTAGE_DROP) },
                        icon = { Icon(Icons.Default.TrendingDown, contentDescription = "Queda Tensão") },
                        label = { Text("Queda Tensão", fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 1, softWrap = false) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )

                    // Item 2: Power & Amperes
                    NavigationRailItem(
                        selected = currentTab == AppTab.POWER_OHM,
                        onClick = { viewModel.setTab(AppTab.POWER_OHM) },
                        icon = { Icon(Icons.Default.ElectricBolt, contentDescription = "Calculadora") },
                        label = { Text("Calculadora", fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 1, softWrap = false) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )

                    // Item 3: Cables & Prices
                    NavigationRailItem(
                        selected = currentTab == AppTab.CABLE_PRICES || currentTab == AppTab.TABLES,
                        onClick = { viewModel.setTab(AppTab.CABLE_PRICES) },
                        icon = { Icon(Icons.Default.Calculate, contentDescription = "Cabos") },
                        label = { Text("Cabos", fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 1, softWrap = false) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )

                    // Item 4: Budget
                    NavigationRailItem(
                        selected = currentTab == AppTab.BUDGET,
                        onClick = { viewModel.setTab(AppTab.BUDGET) },
                        icon = {
                            if (budgetItems.isNotEmpty()) {
                                BadgedBox(badge = { Badge { Text(budgetItems.size.toString()) } }) {
                                    Icon(Icons.Default.ShoppingCart, contentDescription = "Orçamento")
                                }
                            } else {
                                Icon(Icons.Default.ShoppingCart, contentDescription = "Orçamento")
                            }
                        },
                        label = { Text("Orçamento", fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 1, softWrap = false) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )

                    // Item 5: Technical Guide & Saved Quotes History
                    NavigationRailItem(
                        selected = currentTab == AppTab.GUIDE,
                        onClick = { viewModel.setTab(AppTab.GUIDE) },
                        icon = { Icon(Icons.Default.MenuBook, contentDescription = "Guia NBR") },
                        label = { Text("Guia NBR", fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 1, softWrap = false) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    // Item 6: Account / Settings
                    NavigationRailItem(
                        selected = currentTab == AppTab.SETTINGS,
                        onClick = { viewModel.setTab(AppTab.SETTINGS) },
                        icon = { Icon(Icons.Default.AccountCircle, contentDescription = "Conta") },
                        label = { Text("Conta", fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 1, softWrap = false) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                }

                // Desktop Main Content Area
                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = {
                                Text(
                                    text = "Electric Calculator - Desktop",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            },
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
                        )
                    },
                    snackbarHost = { SnackbarHost(snackbarHostState) }
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        PriceUpdatingBanner(viewModel = viewModel)
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            AppScreenContent(currentTab = currentTab, viewModel = viewModel)
                        }
                    }
                }
            }
        } else {
            // MOBILE / COMPACT SCREEN LAYOUT (NavigationBar on Bottom)
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                topBar = {
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                text = "Electric Calculator",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.5.sp
                                )
                            )
                        },
                        actions = {
                            IconButton(onClick = { viewModel.setTab(AppTab.GUIDE) }) {
                                Icon(
                                    Icons.Default.MenuBook,
                                    contentDescription = "Guia NBR 5410 e histórico",
                                    tint = if (currentTab == AppTab.GUIDE) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            titleContentColor = MaterialTheme.colorScheme.primary
                        )
                    )
                },
                bottomBar = {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 6.dp,
                        modifier = Modifier.testTag("bottom_nav_bar")
                    ) {
                        NavigationBarItem(
                            selected = currentTab == AppTab.VOLTAGE_DROP,
                            onClick = { viewModel.setTab(AppTab.VOLTAGE_DROP) },
                            icon = { Icon(Icons.Default.TrendingDown, contentDescription = "Queda Tensão") },
                            label = { Text("Queda Tensão", fontSize = 9.sp, lineHeight = 10.sp, textAlign = TextAlign.Center, maxLines = 2, softWrap = true) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )

                        NavigationBarItem(
                            selected = currentTab == AppTab.POWER_OHM,
                            onClick = { viewModel.setTab(AppTab.POWER_OHM) },
                            icon = { Icon(Icons.Default.ElectricBolt, contentDescription = "Calculadora") },
                            label = { Text("Calculadora", fontSize = 9.sp, lineHeight = 10.sp, textAlign = TextAlign.Center, maxLines = 2, softWrap = true) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )

                        NavigationBarItem(
                            selected = currentTab == AppTab.CABLE_PRICES || currentTab == AppTab.TABLES,
                            onClick = { viewModel.setTab(AppTab.CABLE_PRICES) },
                            icon = { Icon(Icons.Default.Calculate, contentDescription = "Cabos") },
                            label = { Text("Cabos", fontSize = 9.sp, lineHeight = 10.sp, textAlign = TextAlign.Center, maxLines = 2, softWrap = true) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )

                        NavigationBarItem(
                            selected = currentTab == AppTab.BUDGET,
                            onClick = { viewModel.setTab(AppTab.BUDGET) },
                            icon = {
                                if (budgetItems.isNotEmpty()) {
                                    BadgedBox(badge = { Badge { Text(budgetItems.size.toString()) } }) {
                                        Icon(Icons.Default.ShoppingCart, contentDescription = "Orçamento")
                                    }
                                } else {
                                    Icon(Icons.Default.ShoppingCart, contentDescription = "Orçamento")
                                }
                            },
                            label = { Text("Orçamento", fontSize = 9.sp, lineHeight = 10.sp, textAlign = TextAlign.Center, maxLines = 2, softWrap = true) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )

                        NavigationBarItem(
                            selected = currentTab == AppTab.SETTINGS,
                            onClick = { viewModel.setTab(AppTab.SETTINGS) },
                            icon = { Icon(Icons.Default.AccountCircle, contentDescription = "Conta") },
                            label = { Text("Conta", fontSize = 9.sp, lineHeight = 10.sp, textAlign = TextAlign.Center, maxLines = 2, softWrap = true) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                },
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    PriceUpdatingBanner(viewModel = viewModel)
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        AppScreenContent(currentTab = currentTab, viewModel = viewModel)
                    }
                }
            }
        }
    }
}

/**
 * Faixa fina e discreta no topo enquanto o precos.json central é buscado.
 * Aparece em qualquer tela, sem trocar de tela e sem bloquear o uso.
 */
@Composable
fun PriceUpdatingBanner(viewModel: CableViewModel) {
    val priceUpdating by viewModel.priceUpdating.collectAsState()
    AnimatedVisibility(visible = priceUpdating) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 2.dp
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Atualizando valores...",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun AppScreenContent(
    currentTab: AppTab,
    viewModel: CableViewModel
) {
    AnimatedContent(
        targetState = currentTab,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "tab_animation"
    ) { tab ->
        when (tab) {
            AppTab.VOLTAGE_DROP -> VoltageDropScreen(viewModel = viewModel)
            AppTab.POWER_OHM -> PowerOhmScreen(viewModel = viewModel)
            AppTab.CABLE_PRICES -> CalculatorScreen(viewModel = viewModel)
            AppTab.TABLES -> SupplierTablesScreen(viewModel = viewModel)
            AppTab.BUDGET -> BudgetScreen(viewModel = viewModel)
            AppTab.GUIDE -> TechnicalGuideScreen(viewModel = viewModel)
            AppTab.SETTINGS -> AccountScreen(viewModel = viewModel)
        }
    }
}
