package com.example.wastecoaplikasi

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.core.app.ActivityOptionsCompat
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.wastecoaplikasi.data.readStockPhoto
import com.example.wastecoaplikasi.ui.AddItemScreen
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class StockPhotoFlowTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun cameraResultUsesTemporaryFileAndSavesVisiblePhoto() = verifyPhoto("Camera", Color.BLUE)

    @Test
    fun galleryResultSavesIndependentPhotoAndCanBePreviewed() = verifyPhoto("Gallery", Color.GREEN)

    private fun verifyPhoto(source: String, color: Int) {
        val activity = compose.activity
        val directory = File(activity.filesDir, "food_photos").apply { mkdirs() }
        val galleryFile = File.createTempFile("fixture_", ".png", directory)
        val galleryUri = FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", galleryFile)
        var cameraUri: Uri? = null
        var savedUri: String? = null
        val registry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?
            ) {
                when (contract) {
                    is ActivityResultContracts.TakePicture -> {
                        val target = input as Uri
                        cameraUri = target
                        writeFixture(activity, target, color)
                        activity.window.decorView.post { dispatchResult(requestCode, Activity.RESULT_OK, null) }
                    }
                    is ActivityResultContracts.PickVisualMedia -> {
                        writeFixture(activity, galleryUri, color)
                        activity.window.decorView.post {
                            dispatchResult(requestCode, Activity.RESULT_OK, Intent().setData(galleryUri))
                        }
                    }
                    else -> error("Unexpected photo contract")
                }
            }
        }
        try {
            compose.runOnUiThread {
                if (Build.VERSION.SDK_INT >= 27) {
                    activity.setShowWhenLocked(true)
                    activity.setTurnScreenOn(true)
                }
                activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            val owner = object : ActivityResultRegistryOwner {
                override val activityResultRegistry = registry
            }
            compose.setContent {
                CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                    AddItemScreen(
                        item = null,
                        onBack = {},
                        onSaveItem = { _, _, _, _, _, photo -> savedUri = photo },
                        onMergeExistingItem = { _, _, _, _, _ -> error("Unexpected merge") }
                    )
                }
            }
            compose.onNodeWithContentDescription("Add Picture").performClick()
            compose.onNodeWithText(source).performClick()
            compose.waitUntilAtLeastOneExists(hasContentDescription("Selected Food Picture"), 10_000)
            compose.onNodeWithContentDescription("Selected Food Picture").assertIsDisplayed()
            val editableName = SemanticsMatcher.keyIsDefined(SemanticsActions.SetText) and
                hasText("Ex: Tomatoes, eggs, etc")
            compose.onNode(editableName).performTextReplacement("Photo fixture")
            compose.onNodeWithText("Save").performScrollTo().performClick()
            compose.waitUntil(10_000) { compose.runOnIdle { savedUri != null } }
            val saved = Uri.parse(checkNotNull(savedUri))
            val photo = checkNotNull(readStockPhoto(activity, saved))
            assertEquals(color, photo.getPixel(0, 0))
            photo.recycle()
            cameraUri?.let { assertNull(readStockPhoto(activity, it)) }
        } finally {
            galleryFile.delete()
            savedUri?.let { Uri.parse(it).path?.let { path -> File(path).delete() } }
        }
    }

    private fun writeFixture(activity: Activity, uri: Uri, color: Int) {
        val bitmap = Bitmap.createBitmap(16, 12, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(color)
        checkNotNull(activity.contentResolver.openOutputStream(uri)).use {
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
        bitmap.recycle()
    }
}
