package com.example.lista1

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import androidx.navigation.toRoute
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

// 1.1 6 produktow
data class Product(val id: Int, val name: String, val price: Double, val category: String)

val localProducts = listOf(
    Product(1, "Laptop Pro", 4500.0, "Elektronika"),
    Product(2, "Smartfon X", 2999.0, "Elektronika"),
    Product(3, "Słuchawki", 350.0, "Elektronika"),
    Product(4, "Krzesło biurowe", 400.0, "Meble"),
    Product(5, "Biurko", 800.0, "Meble"),
    Product(6, "Lampa", 120.0, "Meble")
)

// 2.4 wszystkie cele i graf Checkout jako trasy
@Serializable object StartRoute
@Serializable object CategoriesRoute
@Serializable object CartRoute
@Serializable object FavoritesRoute

// 2.1 trasa do detali ma ID int
// 2.4 przekazujemy tylko ID a nie obiekt
@Serializable data class DetailsRoute(val id: Int)

@Serializable object ProfileRoute
@Serializable object HistoryRoute
@Serializable object SettingsRoute

@Serializable object CheckoutGraph
@Serializable object AddressRoute
@Serializable object PaymentRoute
@Serializable object SummaryRoute

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                ComposeShopApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComposeShopApp() {
    // 3.3 szuflada i pasek korzystaja z jednego navController
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    // 6.2 w Checkout nie ma paska
    val isCheckout = currentDestination?.hierarchy?.any { it.hasRoute<CheckoutGraph>() } == true
    val showBottomBarAndDrawer = !isCheckout



    // 1.3 ulubione
    var favoriteIds by rememberSaveable { mutableStateOf(setOf<Int>()) }
    val cartProducts = localProducts.take(2)

    // 5.2 dane i platnosc zostaja po zmianie okna, cofnieciu itd
    // 5.3 przechowywanie stanu
    var address by rememberSaveable { mutableStateOf("") }
    var city by rememberSaveable { mutableStateOf("") }
    var paymentMethod by rememberSaveable { mutableStateOf("") }

    ModalNavigationDrawer(
        drawerState = drawerState,
        // 6.2 gest
        gesturesEnabled = showBottomBarAndDrawer,
        drawerContent = {
            if (showBottomBarAndDrawer) {
                ModalDrawerSheet {
                    Text("Menu", modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.headlineSmall)

                    // 3.1 szuflada
                    NavigationDrawerItem(
                        label = { Text("Profil") },
                        // 3.3 wyznaczamy menu na podstawie naszego stanu navi
                        selected = currentDestination?.hasRoute<ProfileRoute>() == true,
                        // 3.2 po kliknieciu przechodzimy i zamykamy szuflade
                        onClick = { navController.navigateSingleTop(ProfileRoute); scope.launch { drawerState.close() } }
                    )
                    NavigationDrawerItem(
                        label = { Text("Historia zamówień") },
                        selected = currentDestination?.hasRoute<HistoryRoute>() == true,
                        onClick = { navController.navigateSingleTop(HistoryRoute); scope.launch { drawerState.close() } }
                    )
                    NavigationDrawerItem(
                        label = { Text("Ustawienia") },
                        selected = currentDestination?.hasRoute<SettingsRoute>() == true,
                        onClick = { navController.navigateSingleTop(SettingsRoute); scope.launch { drawerState.close() } }
                    )
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("ComposeShop") },
                    navigationIcon = {
                        if (showBottomBarAndDrawer) {
                            // 3.2 menu otwiera szuflade
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(Icons.Default.Menu, contentDescription = "Menu")
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (showBottomBarAndDrawer) {
                    NavigationBar {
                        // 1.2 dolny pasek
                        NavigationBarItem(
                            icon = { Icon(Icons.Default.Home, contentDescription = null) },
                            label = { Text("Start") },
                            selected = currentDestination?.hasRoute<StartRoute>() == true,
                            onClick = { navController.navigateSingleTop(StartRoute) }
                        )
                        NavigationBarItem(
                            icon = { Icon(Icons.Default.List, contentDescription = null) },
                            label = { Text("Kategorie") },
                            selected = currentDestination?.hasRoute<CategoriesRoute>() == true,
                            onClick = { navController.navigateSingleTop(CategoriesRoute) }
                        )
                        NavigationBarItem(
                            icon = { Icon(Icons.Default.ShoppingCart, contentDescription = null) },
                            label = { Text("Koszyk") },
                            selected = currentDestination?.hasRoute<CartRoute>() == true,
                            onClick = { navController.navigateSingleTop(CartRoute) }
                        )
                        NavigationBarItem(
                            icon = { Icon(Icons.Default.Favorite, contentDescription = null) },
                            label = { Text("Ulubione") },
                            selected = currentDestination?.hasRoute<FavoritesRoute>() == true,
                            onClick = { navController.navigateSingleTop(FavoritesRoute) }
                        )
                    }
                }
            }
        ) { padding ->
            NavHost(
                navController = navController,
                startDestination = StartRoute,
                modifier = Modifier.padding(padding)
            ) {
                composable<StartRoute> {
                    ProductListScreen(localProducts, favoriteIds,
                        onToggleFavorite = { id ->
                            favoriteIds = if (favoriteIds.contains(id)) favoriteIds - id else favoriteIds + id
                        },
                        // 2.1 klikniecie w produkt otwiera okno ze szczegolami
                        onProductClick = { navController.navigate(DetailsRoute(it)) }
                    )
                }
                composable<CategoriesRoute> {
                    Text("Kategorie (Wybór i filtrowanie)", modifier = Modifier.padding(16.dp))
                }
                composable<CartRoute> {
                    // 4.1 przycisk otwiera graf Checkout
                    CartScreen(cartProducts, onCheckout = { navController.navigate(CheckoutGraph) })
                }
                composable<FavoritesRoute> {
                    val favs = localProducts.filter { favoriteIds.contains(it.id) }
                    ProductListScreen(favs, favoriteIds,
                        onToggleFavorite = { id -> favoriteIds = favoriteIds - id },
                        onProductClick = { navController.navigate(DetailsRoute(it)) }
                    )
                }

                composable<DetailsRoute> { backStackEntry ->
                    // 2.2 przekazujemy id produktu przez toRoute()
                    val details: DetailsRoute = backStackEntry.toRoute()
                    // 2.2 wybieramy dane przez ID
                    val product = localProducts.find { it.id == details.id }
                    if (product != null) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            // 2.3 ekran szczegolow
                            Text("Nazwa: ${product.name}", style = MaterialTheme.typography.headlineMedium)
                            Text("Kategoria: ${product.category}")
                            Text("Cena: ${product.price} zł")
                            Spacer(modifier = Modifier.height(16.dp))
                            // 2.3 powrot prowadzi do poprzedniego ekranu
                            Button(onClick = { navController.popBackStack() }) { Text("Powrót") }
                        }
                    }
                }

                composable<ProfileRoute> { Text("Marcin Godyn\nm.godyn@email.com", modifier = Modifier.padding(16.dp)) }
                composable<HistoryRoute> { Text("2026-05-10 - Zrealizowano\n2026-04-12 - Zrealizowano", modifier = Modifier.padding(16.dp)) }
                composable<SettingsRoute> {
                    var notifications by remember { mutableStateOf(true) }
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Powiadomienia")
                        Spacer(Modifier.weight(1f))
                        // 3.1 ustawienia
                        Switch(checked = notifications, onCheckedChange = { notifications = it })
                    }
                }

                // 4.1 graf Checkout
                navigation<CheckoutGraph>(startDestination = AddressRoute) {

                    // 4.2 formularz
                    composable<AddressRoute> {
                        var error by remember { mutableStateOf("") }
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Adres dostawy", style = MaterialTheme.typography.titleLarge)
                            OutlinedTextField(value = address, singleLine = true, onValueChange = { address = it }, label = { Text("Ulica i numer") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = city, singleLine =true, onValueChange = { city = it }, label = { Text("Kod pocztowy i miasto") }, modifier = Modifier.fillMaxWidth())
                            if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
                            Button(onClick = {
                                // 5.1 jesli puste pole, nie mozna przejsc dalej
                                if (address.isEmpty() || city.isEmpty()) {
                                    error = "Pola nie mogą być puste!"
                                } else {
                                    error = ""
                                    // 4.2 przycisk 'dalej" prowadzi do Payment
                                    // 6.3 wstecz prowadzi z Payment do Address, obslugiwane natywnie
                                    navController.navigate(PaymentRoute)
                                }
                            }) { Text("Dalej") }
                        }
                    }

                    // 4.3 wybor jednej z trzech metodd
                    composable<PaymentRoute> {
                        var error by remember { mutableStateOf("") }
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Wybór płatności", style = MaterialTheme.typography.titleLarge)
                            listOf("Karta", "BLIK", "Przelew").forEach { method ->
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { paymentMethod = method }) {
                                    RadioButton(selected = paymentMethod == method, onClick = { paymentMethod = method })
                                    Text(method)
                                }
                            }
                            if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
                            Button(onClick = {
                                // 5.1 brak mozliwosci przejscia dalej bez wybranego radiobuttona
                                if (paymentMethod.isEmpty()) error = "Wybierz metodę płatności!"
                                // 4.3 przycisk przekierowuje do Summary
                                else navController.navigate(SummaryRoute)
                            }) { Text("Podsumowanie") }
                        }
                    }

                    // 4.4 podsumowanie zamowienia
                    composable<SummaryRoute> {
                        val ctx = LocalContext.current
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Podsumowanie zamówienia", style = MaterialTheme.typography.titleLarge)
                            Text("Adres: $address, $city")
                            Text("Płatność: $paymentMethod")
                            Text("Suma: ${cartProducts.sumOf { it.price }} zł")
                            Button(onClick = {
                                // 6.4 tekst zamowienie przyjete
                                Toast.makeText(ctx, "Zamówienie przyjęte!", Toast.LENGTH_SHORT).show()
                                // 5.4 reset parametrow
                                address = ""; city = ""; paymentMethod = ""

                                // 4.4 przycisk konczy proces
                                // 6.4 usuwa graf Checkout i otwiera Start
                                navController.navigate(StartRoute) {
                                    popUpTo(CheckoutGraph) { inclusive = true }
                                }
                            }) { Text("Potwierdź zamówienie") }
                        }
                    }
                }
            }
        }
    }
}

// 6.1 Wielokrotne wybranie tej samej zakładki nie dodaje kolejnych kopii ekranu.
fun androidx.navigation.NavController.navigateSingleTop(route: Any) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        // flaga dbająca by nie utworzyć kopii tego samego ekranu na wierzchu stosu
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun ProductListScreen(products: List<Product>, favs: Set<Int>, onToggleFavorite: (Int) -> Unit, onProductClick: (Int) -> Unit) {
    LazyColumn {
        items(products) { product ->
            ListItem(
                headlineContent = { Text(product.name) },
                supportingContent = { Text("${product.price} zł") },
                trailingContent = {
                    IconButton(onClick = { onToggleFavorite(product.id) }) {
                        Icon(
                            if (favs.contains(product.id)) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = null
                        )
                    }
                },
                modifier = Modifier.clickable { onProductClick(product.id) }
            )
            HorizontalDivider()
        }
    }
}

// 1.4 koszyk, produkty, cena
@Composable
fun CartScreen(cart: List<Product>, onCheckout: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Twój Koszyk", style = MaterialTheme.typography.headlineMedium)
        cart.forEach { Text("- ${it.name} (${it.price} zł)") }
        Spacer(modifier = Modifier.weight(1f))
        Text("Łącznie: ${cart.sumOf { it.price }} zł", style = MaterialTheme.typography.titleLarge)
        Button(onClick = onCheckout, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text("Przejdź do zamówienia")
        }
    }
}