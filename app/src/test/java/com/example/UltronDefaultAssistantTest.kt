package com.example

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.service.voice.VoiceInteractionService
import android.speech.RecognitionService
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.JarvisSettings
import com.example.engine.UltronAssistantRoleHelper
import com.example.service.UltronVoiceInteractionSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UltronDefaultAssistantTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `manifest declares VoiceInteractionService with required permission and metadata`() {
        val pm = context.packageManager
        val intent = Intent(VoiceInteractionService.SERVICE_INTERFACE).setPackage(context.packageName)
        val matches = pm.queryIntentServices(intent, PackageManager.GET_META_DATA)
        assertTrue("Expected UltronVoiceInteractionService to resolve for VoiceInteractionService intent", matches.isNotEmpty())

        val info = matches.first().serviceInfo
        assertEquals("com.example.service.UltronVoiceInteractionService", info.name)
        assertEquals("android.permission.BIND_VOICE_INTERACTION", info.permission)
        assertTrue(info.exported)
        assertNotNull("Expected android.voice_interaction metadata", info.metaData)
        assertTrue(info.metaData.containsKey(VoiceInteractionService.SERVICE_META_DATA))
    }

    @Test
    fun `manifest declares session service and delegating recognition service`() {
        val pm = context.packageManager
        val sessionComp = android.content.ComponentName(context.packageName, "com.example.service.UltronVoiceInteractionSessionService")
        val sessionInfo = pm.getServiceInfo(sessionComp, 0)
        assertEquals("android.permission.BIND_VOICE_INTERACTION", sessionInfo.permission)
        assertTrue(sessionInfo.exported)

        val recogIntent = Intent(RecognitionService.SERVICE_INTERFACE).setPackage(context.packageName)
        val recogMatches = pm.queryIntentServices(recogIntent, 0)
        assertTrue("Expected UltronRecognitionService to resolve", recogMatches.any { it.serviceInfo.name == "com.example.service.UltronRecognitionService" })
    }

    @Test
    fun `MainActivity resolves ACTION_ASSIST and stays sensorLandscape`() {
        val pm = context.packageManager
        val assistIntent = Intent(Intent.ACTION_ASSIST).setPackage(context.packageName)
        val resolved = pm.queryIntentActivities(assistIntent, PackageManager.MATCH_DEFAULT_ONLY)
        assertTrue("MainActivity must resolve ACTION_ASSIST", resolved.any { it.activityInfo.name == "com.example.MainActivity" })

        val mainInfo = pm.getActivityInfo(android.content.ComponentName(context.packageName, "com.example.MainActivity"), 0)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, mainInfo.screenOrientation)
    }

    @Test
    fun `assistant readiness snapshot and privacy defaults are valid`() {
        val defaults = JarvisSettings()
        assertFalse("Screen context must be strictly opt-in", defaults.assistantAllowScreenContext)
        assertFalse("Setup wizard flag starts false until completed", defaults.assistantSetupCompleted)

        val snap = UltronAssistantRoleHelper.snapshot(context)
        assertEquals(3, snap.essentialTotalCount)
        assertEquals(13, snap.fullTotalCount)
        assertTrue(snap.essentialReadyCount in 0..snap.essentialTotalCount)
        assertTrue(snap.fullReadyCount in 0..snap.fullTotalCount)
        assertTrue(snap.oemBrandLabel.isNotBlank())
    }

    @Test
    fun `voice interaction session builds overlay view without crashing`() {
        val session = UltronVoiceInteractionSession(context)
        val view = session.onCreateContentView()
        assertNotNull(view)
        assertTrue(view is android.widget.FrameLayout)
        session.onDestroy()
    }
}
