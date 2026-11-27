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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.wastecoaplikasi.ui.AddItemScreen
import com.example.wastecoaplikasi.ui.AlertRed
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
    var showSplash by rememberSaveable { mutableStateOf(true) }
    var currentTab by rememberSaveable { mutableIntStateOf(0) } // 0:Home, 1:Fridge, 2:Recipe, 3:Shopping, 4:Profile
    var isAddingItem by vm::stockEditorOpen
    var editingItem by vm::stockBeingEdited
    var recipeFocusIds by rememberSaveable { mutableStateOf<IntArray?>(null) }
    var showNotificationScreen by rememberSaveable { mutableStateOf(false) }

    // State dialog akun (ikon kepala kanan atas)
    var showAccountMenuDialog by remember { mutableStateOf(false) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var showLogoutConfirmDialog by remember { mutableStateOf(false) }

    // Simpan ID resep yang di-dismiss & resep AI yang sudah dimasak lintas pergantian tab
    var dismissedRecipeIds by rememberSaveable { mutableStateOf<List<Int>>(emptyList()) }
    var cookedAiRecipeIds by rememberSaveable { mutableStateOf<List<Int>>(emptyList()) }

    val foodList by vm.foodList.collectAsState()
    val shoppingList by vm.shoppingList.collectAsState()
    val totalPoints by vm.totalPoints.collectAsState()
    val allRecipes by vm.allRecipes.collectAsState()
    val recipeHistory by vm.cookedRecipeHistory.collectAsState()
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
                    showAccountMenuDialog = true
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
                    ecoPoints = totalPoints,
                    recipeHistory = recipeHistory
                )
            }
        }
    }

    // 1. Dialog Pilihan Menu Akun (Ikon Kepala Kanan Atas)
    if (showAccountMenuDialog) {
        AlertDialog(
            onDismissRequest = { showAccountMenuDialog = false },
            containerColor = Color.White,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Account Settings", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            showAccountMenuDialog = false
                            showEditNameDialog = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text("Edit Profile Name", color = ForestGreen, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = {
                            showAccountMenuDialog = false
                            showChangePasswordDialog = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text("Change Password", color = ForestGreen, fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = {
                            showAccountMenuDialog = false
                            showLogoutConfirmDialog = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = AlertRed)
                    ) {
                        Text("Log Out", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showAccountMenuDialog = false }) {
                    Text("Close", color = Color.Gray)
                }
            }
        )
    }

    // 2. Dialog Ubah Nama Profil
    if (showEditNameDialog) {
        var nameInput by remember { mutableStateOf(vm.userName) }
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            containerColor = Color.White,
            title = { Text("Edit Profile Name", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.updateUserName(nameInput)
                        showEditNameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ForestGreen)
                ) {
                    Text("Save", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text("Cancel", color = Color.Gray)
                }
            }
        )
    }

    // 3. Dialog Ubah Password
    if (showChangePasswordDialog) {
        var oldPass by remember { mutableStateOf("") }
        var newPass by remember { mutableStateOf("") }
        var confirmPass by remember { mutableStateOf("") }
        var feedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

        AlertDialog(
            onDismissRequest = { showChangePasswordDialog = false },
            containerColor = Color.White,
            title = { Text("Change Password", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = oldPass,
                        onValueChange = { oldPass = it },
                        label = { Text("Current Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPass,
                        onValueChange = { newPass = it },
                        label = { Text("New Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPass,
                        onValueChange = { confirmPass = it },
                        label = { Text("Confirm New Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    feedback?.let { (ok, msg) ->
                        Text(
                            text = msg,
                            color = if (ok) ForestGreen else AlertRed,
                            fontSize = 12.sp
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newPass != confirmPass) {
                            feedback = false to "Konfirmasi password baru tidak cocok."
                        } else {
                            vm.changePassword(oldPass, newPass) { success, msg ->
                                feedback = success to msg
                                if (success) showChangePasswordDialog = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ForestGreen)
                ) {
                    Text("Update", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showChangePasswordDialog = false }) {
                    Text("Cancel", color = Color.Gray)
                }
            }
        )
    }

    // 4. Dialog Konfirmasi Log Out
    if (showLogoutConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirmDialog = false },
            containerColor = Color.White,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Confirm Log Out", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to log out from your WasteCo account?") },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutConfirmDialog = false
                        vm.isLoggedIn = false
                        vm.userEmail = ""
                        currentTab = 0
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlertRed),
                    shape = RoundedCornerShape(50)
                ) {
                    Text("Yes, Log Out", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirmDialog = false }) {
                    Text("Cancel", color = Color.Gray)
                }
            }
        )
    }
}