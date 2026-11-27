package com.example.wastecoaplikasi

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.wastecoaplikasi.data.FoodItemEntity
import com.example.wastecoaplikasi.ui.AddItemScreen
import com.example.wastecoaplikasi.ui.AuthScreen
import com.example.wastecoaplikasi.ui.CreamBg
import com.example.wastecoaplikasi.ui.DashboardScreen
import com.example.wastecoaplikasi.ui.ForestGreen
import com.example.wastecoaplikasi.ui.FridgeStockScreen
import com.example.wastecoaplikasi.ui.NotificationScreen
import com.example.wastecoaplikasi.ui.ProfileScreen
import com.example.wastecoaplikasi.ui.RecipeScreen
import com.example.wastecoaplikasi.ui.ShoppingScreen
import com.example.wastecoaplikasi.ui.SoftSageCard
import com.example.wastecoaplikasi.ui.SplashScreen
import com.example.wastecoaplikasi.ui.WasteCoTopBar
import com.example.wastecoaplikasi.viewmodel.WasteCoViewModel
import com.example.wastecoaplikasi.worker.ExpirationCheckWorker
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    private var recipeReminderIds by mutableStateOf<IntArray?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        recipeReminderIds = intent.getIntArrayExtra(ExpirationCheckWorker.EXTRA_INGREDIENT_IDS)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val workRequest = PeriodicWorkRequestBuilder<ExpirationCheckWorker>(1, TimeUnit.DAYS).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "WasteCoDailyExpiryCheck",
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )

        recipeReminderIds = intent.getIntArrayExtra(ExpirationCheckWorker.EXTRA_INGREDIENT_IDS)
        setContent {
            WasteCoApp(reminderIds = recipeReminderIds, onReminderOpened = {
                intent.removeExtra(ExpirationCheckWorker.EXTRA_INGREDIENT_IDS)
                recipeReminderIds = null
            })
        }
    }
}

@Composable
fun WasteCoApp(
    vm: WasteCoViewModel = viewModel(),
    reminderIds: IntArray? = null,
    onReminderOpened: () -> Unit = {}
) {
    var showSplash by remember { mutableStateOf(true) }
    var currentTab by rememberSaveable { mutableIntStateOf(0) } // 0:Home, 1:Fridge, 2:Recipe, 3:Shopping, 4:Profile
    var isAddingItem by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<FoodItemEntity?>(null) }
    var recipeFocusIds by rememberSaveable { mutableStateOf<IntArray?>(null) }
    var showNotificationScreen by rememberSaveable { mutableStateOf(false) }

    // Simpan ID resep yang di-dismiss & resep AI yang sudah dimasak lintas pergantian tab
    var dismissedRecipeIds by rememberSaveable { mutableStateOf<List<Int>>(emptyList()) }
    var cookedAiRecipeIds by rememberSaveable { mutableStateOf<List<Int>>(emptyList()) }

    val foodList by vm.foodList.collectAsState()
    val shoppingList by vm.shoppingList.collectAsState()
    val allRecipes by vm.allRecipes.collectAsState()
    val recommendedTriple by vm.dashboardRecommendedRecipe.collectAsState()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    if (showSplash) {
        SplashScreen(onFinished = { showSplash = false })
        return
    }

    if (!vm.isLoggedIn) {
        AuthScreen(onLoginSuccess = { name, email ->
            vm.userName = name
            vm.userEmail = email
            vm.isLoggedIn = true
        })
        return
    }

    LaunchedEffect(reminderIds) {
        if (reminderIds != null) {
            recipeFocusIds = reminderIds
            currentTab = 2
            showNotificationScreen = false
            isAddingItem = false
            onReminderOpened()
        }
    }
    val focusedStock = recipeFocusIds?.let { ids -> foodList.filter { it.id in ids } }.orEmpty()
    BackHandler(enabled = showNotificationScreen) { showNotificationScreen = false }

    Scaffold(
        containerColor = CreamBg,
        topBar = {
            WasteCoTopBar(
                onNotificationClick = {
                    showNotificationScreen = true
                    isAddingItem = false
                },
                onProfileClick = {
                    currentTab = 4
                    showNotificationScreen = false
                    isAddingItem = false
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = CreamBg) {
                val navItems = listOf(
                    Icons.Outlined.Home to "Home",
                    Icons.Outlined.Kitchen to "Stock",
                    Icons.Outlined.MenuBook to "Recipe",
                    Icons.Outlined.ShoppingBasket to "Buy",
                    Icons.Outlined.PersonOutline to "Profile"
                )
                navItems.forEachIndexed { index, (icon, label) ->
                    NavigationBarItem(
                        selected = !showNotificationScreen && !isAddingItem && currentTab == index,
                        onClick = {
                            currentTab = index
                            recipeFocusIds = null
                            showNotificationScreen = false
                            isAddingItem = false
                        },
                        icon = { Icon(icon, contentDescription = label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = ForestGreen,
                            indicatorColor = SoftSageCard,
                            unselectedIconColor = Color.Black
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when {
                showNotificationScreen -> NotificationScreen(
                    foodList = foodList,
                    onBack = { showNotificationScreen = false },
                    onSeeItems = {
                        showNotificationScreen = false
                        currentTab = 1
                    }
                )
                // Sambungkan foodList & aksi Merge ke stok yang ada pada AddItemScreen
                isAddingItem -> AddItemScreen(
                    existingFoodList = foodList,
                    item = editingItem,
                    onBack = {
                        isAddingItem = false
                        editingItem = null
                    },
                    onMergeExistingItem = vm::mergeFoodItemAmount,
                    onSaveItem = { name, amt, unit, cat, exp, photoUri ->
                        val item = editingItem
                        if (item == null) vm.addFoodItem(name, amt, unit, cat, exp, photoUri)
                        else vm.editFoodItem(item, name, amt, unit, cat, exp, photoUri)
                    }
                )
                currentTab == 0 -> DashboardScreen(
                    userName = vm.userName,
                    foodList = foodList,
                    recommendedTriple = recommendedTriple,
                    onNavigateToStock = { currentTab = 1 },
                    onNavigateToRecipe = { currentTab = 2 },
                    // Otomatis masukkan bahan yang belum ada ke list belanjaan saat Cook dari Dashboard
                    onCookRecipe = { recipe ->
                        if (recipe.isAiGenerated && recipe.id !in cookedAiRecipeIds) {
                            cookedAiRecipeIds = cookedAiRecipeIds + recipe.id
                        }
                        vm.cookRecipeAndAddMissingToShopping(recipe, foodList)
                    }
                )
                currentTab == 1 -> FridgeStockScreen(
                    foodList = foodList,
                    onNavigateToAdd = { editingItem = null; isAddingItem = true },
                    onEditItem = { editingItem = it; isAddingItem = true },
                    onMarkSaved = { vm.resolveFood(it, isSaved = true) },
                    onMarkWasted = { vm.resolveFood(it, isSaved = false) }
                )
                currentTab == 2 -> RecipeScreen(
                    foodList = foodList,
                    recipes = allRecipes,
                    focusedIngredients = focusedStock.map { it.name }.distinct(),
                    isGeneratingAi = vm.isGeneratingAi,
                    aiPopupRecipe = vm.aiPopupRecipe,
                    aiErrorMessage = vm.aiErrorMessage,
                    onDismissAiPopup = { vm.dismissAiPopup() },
                    onGenerateAi = {
                        val candidates = focusedStock.ifEmpty { foodList }
                        vm.generateAiRecipes(candidates)
                    },
                    onCookRecipeWithSelection = { recipe, selectedMissing ->
                        vm.cookRecipeWithSelectedMissingToShopping(recipe, selectedMissing)
                    },
                    onAddSelectedToShoppingOnly = { selectedMissing ->
                        vm.addSelectedIngredientsToShoppingOnly(selectedMissing)
                    },
                    externalDismissedRecipeIds = dismissedRecipeIds,
                    externalCookedAiRecipeIds = cookedAiRecipeIds,
                    onDismissRecipeId = { id ->
                        if (id !in dismissedRecipeIds) {
                            dismissedRecipeIds = dismissedRecipeIds + id
                        }
                    },
                    onMarkAiRecipeCookedId = { id ->
                        if (id !in cookedAiRecipeIds) {
                            cookedAiRecipeIds = cookedAiRecipeIds + id
                        }
                    }
                )
                currentTab == 3 -> {
                    val formattedPendingAmt = if (vm.pendingShoppingAmount % 1.0 == 0.0) {
                        vm.pendingShoppingAmount.toInt().toString()
                    } else {
                        vm.pendingShoppingAmount.toString()
                    }
                    ShoppingScreen(
                        foodList = foodList,
                        shoppingList = shoppingList,
                        overbuyingItem = vm.overbuyingExistingItem,
                        pendingAmountText = "$formattedPendingAmt ${vm.pendingShoppingUnit}",
                        onAddShopping = vm::attemptAddShoppingItem,
                        onUpdatePrice = vm::updateShoppingPrice,
                        onTogglePurchased = vm::setShoppingPurchased,
                        onDeleteShopping = { vm.deleteShoppingItem(it) },
                        onConfirmBuyAnyway = { vm.confirmBuyAnyway() },
                        onDismissOverbuying = { vm.dismissOverbuyingModal() }
                    )
                }
                currentTab == 4 -> ProfileScreen(
                    userName = vm.userName,
                    userEmail = vm.userEmail,
                    onUpdateName = { vm.updateUserName(it) },
                    onChangePassword = { oldPass, newPass, onResult ->
                        vm.changePassword(oldPass, newPass, onResult)
                    },
                    onLogout = {
                        vm.isLoggedIn = false
                        vm.userEmail = ""
                        currentTab = 0
                    }
                )
            }
        }
    }
}
