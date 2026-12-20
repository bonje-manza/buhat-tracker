package com.buhat.tracker

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecoveryFlowTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val app get() = ApplicationProvider.getApplicationContext<BuhatApplication>()

    private fun capturedBackup(file: String = "phase6-backup.json"): String =
        InstrumentationRegistry.getInstrumentation().context.assets
            .open(file).bufferedReader().use { it.readText() }

    private fun recover(text: String) {
        val before = app.containerGeneration.value
        app.recoverWithBackup(text)
        compose.waitUntil(10_000) { app.containerGeneration.value > before }
    }

    @Test
    fun successfulRecoveryRestoresTheBackup() {
        recover(capturedBackup())
        runBlocking {
            assertEquals("Avery Kamp", app.container.profileStore.profile.first().name)
            assertEquals(1, app.container.database.dao().exerciseCount())
        }
        assertNull(app.recoveryError.value)
    }

    @Test
    fun failedRecoveryShowsAnErrorAndSeedsAFreshApp() {
        // Start with a restored 1.3.0 install even if an earlier UI test switched to in-memory stores.
        recover(capturedBackup("backup-v3.json"))
        runBlocking { assertEquals(1, app.container.database.dao().exerciseCount()) }

        recover("{not a backup}")
        assertNotNull(app.recoveryError.value)
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Backup did not import").fetchSemanticsNodes().isNotEmpty()
        }
        runBlocking { assertEquals(57, app.container.database.dao().exerciseCount()) }
    }
}
