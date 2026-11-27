package com.example.wastecoaplikasi

import android.view.WindowManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.ViewModelProvider
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.wastecoaplikasi.data.WasteCoDatabase
import com.example.wastecoaplikasi.viewmodel.WasteCoViewModel
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WasteCoNavigationTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private lateinit var viewModel: WasteCoViewModel

    @Before
    fun signInTestSession() {
        compose.runOnUiThread {
            compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            viewModel = ViewModelProvider(compose.activity)[WasteCoViewModel::class.java].apply {
                userName = "WasteCo Test"
                userEmail = "wasteco-test@example.com"
                isLoggedIn = true
            }
        }
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasContentDescription("Recipe"))
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun notificationIconOpensInboxAndSystemBackReturnsToRecipe() {
        compose.onNodeWithContentDescription("Recipe").performClick()
        compose.onNodeWithContentDescription("Notifications").performClick()
        compose.onNodeWithText("Notification", ignoreCase = true).assertIsDisplayed()
        pressBack()
        compose.onNodeWithText("Recipe Recommendation").assertIsDisplayed()
    }

    @Test
    fun builtInRecipeOpensDetailWithoutCallingAi() {
        compose.onNodeWithContentDescription("Recipe").performClick()
        val title = WasteCoDatabase.defaultRecipes().last().title
        compose.waitUntil(10_000) {
            viewModel.allRecipes.value.any { it.title == title }
        }
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(title))
        compose.onNodeWithText(title).performClick()
        compose.onNodeWithText("Cook & Use Stock").assertIsDisplayed()
    }
}
