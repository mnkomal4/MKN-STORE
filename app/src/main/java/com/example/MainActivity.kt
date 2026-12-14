package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.data.local.ConnectivityObserver
import com.example.data.local.MknDatabase
import com.example.data.repository.StoreRepository
import com.example.model.Shop
import com.example.model.UiState
import com.example.ui.components.MknTopBrandHeader
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.BarcodeScannerScreen
import com.example.ui.screens.BillingDashboardScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.PaymentScreen
import com.example.ui.screens.ReceiptScreen
import com.example.ui.screens.StoreSettingsScreen
import com.example.ui.theme.MknProvisionTheme
import com.example.ui.theme.WarningContainer
import com.example.viewmodel.StoreViewModel

const val ROUTE_MAIN_SHELL = "main_shell"
const val ROUTE_SCANNER = "scanner"
const val ROUTE_PAYMENT = "payment"
const val ROUTE_RECEIPT = "receipt"
const val ROUTE_SETTINGS = "settings"

private data class MainTabItem(
    val label: String,
    val icon: ImageVector,
    val tag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MknProvisionTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    val viewModel: StoreViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dao = MknDatabase.getInstance(app).storeDao()
                val connectivity = ConnectivityObserver(app)
                val repo = StoreRepository(dao, connectivity)
                StoreViewModel(repository = repo)
            }
        }
    )
    MknStoreAppShell(viewModel = viewModel)
}

@Composable
fun MknStoreAppShell(viewModel: StoreViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val shopsState by viewModel.shopsState.collectAsStateWithLifecycle()
    val activeShop by viewModel.activeShop.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val bills by viewModel.bills.collectAsStateWithLifecycle()
    val cartItems by viewModel.cartItems.collectAsStateWithLifecycle()
    val totals by viewModel.billingTotals.collectAsStateWithLifecycle()
    val discountType by viewModel.discountType.collectAsStateWithLifecycle()
    val discountInput by viewModel.discountInput.collectAsStateWithLifecycle()
    val customerName by viewModel.customerName.collectAsStateWithLifecycle()
    val customerPhone by viewModel.customerPhone.collectAsStateWithLifecycle()
    val pendingRemoval by viewModel.pendingRemovalProduct.collectAsStateWithLifecycle()
    val activeReceiptBill by viewModel.activeReceiptBill.collectAsStateWithLifecycle()
    val stockMovements by viewModel.stockMovements.collectAsStateWithLifecycle()
    val analytics by viewModel.analytics.collectAsStateWithLifecycle()
    val isProcessing by viewModel.isProcessing.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var prefillBarcodeForCatalog by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navItems = remember {
        listOf(
            MainTabItem("Billing", Icons.Default.PointOfSale, "nav_billing"),
            MainTabItem("Items & Stock", Icons.Default.Inventory2, "nav_inventory"),
            MainTabItem("Analytics", Icons.Default.Analytics, "nav_analytics")
        )
    }

    NavHost(navController = navController, startDestination = ROUTE_MAIN_SHELL) {
        composable(ROUTE_MAIN_SHELL) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 820.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    topBar = {
                        Column(modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
                            MknTopBrandHeader(
                                shop = activeShop,
                                isOnline = isOnline,
                                onSettingsClick = { navController.navigate(ROUTE_SETTINGS) },
                                onLogoClick = { navController.navigate(ROUTE_SETTINGS) }
                            )
                            AnimatedVisibility(visible = !isOnline) {
                                Surface(
                                    color = WarningContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.CloudOff, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Offline Mode — Scanning, Cash billing & Item editing work normally",
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    },
                    bottomBar = {
                        if (!useRail) {
                            NavigationBar(windowInsets = WindowInsets.navigationBars) {
                                navItems.forEachIndexed { index, item ->
                                    NavigationBarItem(
                                        selected = selectedTab == index,
                                        onClick = { selectedTab = index },
                                        icon = { Icon(item.icon, contentDescription = item.label) },
                                        label = { Text(item.label) },
                                        modifier = Modifier.testTag(item.tag)
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useRail) {
                            NavigationRail(modifier = Modifier.fillMaxHeight()) {
                                navItems.forEachIndexed { index, item ->
                                    NavigationRailItem(
                                        selected = selectedTab == index,
                                        onClick = { selectedTab = index },
                                        icon = { Icon(item.icon, contentDescription = item.label) },
                                        label = { Text(item.label) },
                                        modifier = Modifier.testTag(item.tag)
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            if (activeShop == null && shopsState is UiState.Loading) {
                                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                            } else {
                                when (selectedTab) {
                                    0 -> BillingDashboardScreen(
                                        products = products,
                                        cartItems = cartItems,
                                        totals = totals,
                                        analytics = analytics,
                                        recentBills = bills,
                                        discountType = discountType,
                                        discountInput = discountInput,
                                        pendingRemovalProduct = pendingRemoval,
                                        onOpenScanner = { navController.navigate(ROUTE_SCANNER) },
                                        onAddProductToCart = { viewModel.addProductToCart(it) },
                                        onIncrementQty = { viewModel.incrementCartQuantity(it) },
                                        onDecrementQty = { viewModel.decrementCartQuantity(it) },
                                        onSetDirectQty = { id, qty -> viewModel.setDirectCartQuantity(id, qty) },
                                        onRemoveCartItem = { viewModel.removeCartItem(it) },
                                        onConfirmPendingRemoval = { viewModel.confirmRemovePendingProduct() },
                                        onDismissPendingRemoval = { viewModel.dismissRemoveConfirmation() },
                                        onClearCart = { viewModel.clearCart() },
                                        onUpdateDiscount = { type, amt -> viewModel.updateDiscount(type, amt) },
                                        onOpenManualAddProduct = {
                                            prefillBarcodeForCatalog = "890MKN${(100000..999999).random()}"
                                            selectedTab = 1
                                        },
                                        onProceedToPayment = { navController.navigate(ROUTE_PAYMENT) },
                                        onOpenReceipt = { bill ->
                                            viewModel.openReceipt(bill)
                                            navController.navigate(ROUTE_RECEIPT)
                                        }
                                    )
                                    1 -> InventoryScreen(
                                        shop = activeShop,
                                        products = products,
                                        movements = stockMovements,
                                        prefillNewBarcode = prefillBarcodeForCatalog,
                                        onConsumePrefillBarcode = { prefillBarcodeForCatalog = null },
                                        onSaveProduct = { prod, isNew -> viewModel.saveProduct(prod, isNew) },
                                        onDeleteProduct = { viewModel.deleteProduct(it) },
                                        onImportCsv = { csv -> viewModel.importCsvCatalog(csv) },
                                        onToast = { msg -> viewModel.emitToast(msg) },
                                        onAdjustStock = { prod, delta, type, cost, supplier, note ->
                                            viewModel.adjustInventory(prod, delta, type, cost, supplier, note)
                                        }
                                    )
                                    else -> AnalyticsScreen(
                                        shop = activeShop,
                                        bills = bills,
                                        analytics = analytics,
                                        onOpenBillReceipt = { bill ->
                                            viewModel.openReceipt(bill)
                                            navController.navigate(ROUTE_RECEIPT)
                                        },
                                        onToast = { msg -> viewModel.emitToast(msg) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        composable(ROUTE_SCANNER) {
            BarcodeScannerScreen(
                cartItemCount = totals.itemCount,
                cartTotal = totals.finalTotal,
                onBarcodeDetected = { code -> viewModel.handleScannedBarcode(code) },
                onRegisterNewBarcode = { missingCode ->
                    prefillBarcodeForCatalog = missingCode
                    selectedTab = 1
                    navController.popBackStack()
                },
                onBackToBilling = { navController.popBackStack() }
            )
        }

        composable(ROUTE_PAYMENT) {
            PaymentScreen(
                shop = activeShop,
                totals = totals,
                isOnline = isOnline,
                isProcessing = isProcessing,
                initialCustomerName = customerName,
                initialCustomerPhone = customerPhone,
                onCustomerChange = { name, phone -> viewModel.updateCustomerDetails(name, phone) },
                onUploadPaymentQr = { qrUri -> viewModel.updateShopPaymentQr(qrUri) },
                onCompleteSale = { method, cash, upiRef, verified ->
                    viewModel.completeSale(method, cash, upiRef, verified) {
                        navController.navigate(ROUTE_RECEIPT) {
                            popUpTo(ROUTE_MAIN_SHELL)
                        }
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(ROUTE_RECEIPT) {
            val bill = activeReceiptBill
            val shop = activeShop ?: Shop()
            if (bill != null) {
                ReceiptScreen(
                    shop = shop,
                    bill = bill,
                    isOnline = isOnline,
                    onVerifyPendingPayment = { confirmed, ref ->
                        viewModel.verifyUpiPayment(bill, confirmed, ref)
                    },
                    onToast = { msg -> viewModel.emitToast(msg) },
                    onBack = { navController.popBackStack() }
                )
            }
        }

        composable(ROUTE_SETTINGS) {
            val shop = activeShop ?: Shop()
            StoreSettingsScreen(
                shop = shop,
                onSaveSettings = { updated -> viewModel.updateShopSettings(updated) },
                onExportBackupJson = { cb -> viewModel.exportStoreBackupJson(cb) },
                onRestoreBackupJson = { json -> viewModel.restoreStoreBackupJson(json) },
                onToast = { msg -> viewModel.emitToast(msg) },
                onBack = { navController.popBackStack() }
            )
        }
    }
}
