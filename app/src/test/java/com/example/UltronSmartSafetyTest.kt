package com.example

import com.example.engine.ActionRiskTier
import com.example.engine.JarvisTools
import com.example.engine.SafetyActionClass
import com.example.engine.SafetyRuleState
import com.example.engine.UltronSmartSafetyEngine
import com.example.engine.VoiceConfirmDecision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UltronSmartSafetyTest {

    @Test
    fun `risk tiering executes safe and explicit work directly while keeping hard risks guarded`() {
        val empty = SafetyRuleState()
        assertEquals(
            ActionRiskTier.SAFE,
            UltronSmartSafetyEngine.evaluateRisk(SafetyActionClass.SAFE_UTILITY, explicitTargetGiven = false, rules = empty)
        )
        assertEquals(
            ActionRiskTier.EXPLICIT_DIRECT,
            UltronSmartSafetyEngine.evaluateRisk(SafetyActionClass.DIAL_CALL, explicitTargetGiven = true, rules = empty)
        )
        assertEquals(
            ActionRiskTier.RISKY_CONFIRM_ONCE,
            UltronSmartSafetyEngine.evaluateRisk(SafetyActionClass.DIAL_CALL, explicitTargetGiven = false, rules = empty)
        )

        // Money/UPI, bulk delete, uninstall, broadcast, reset ALWAYS confirm once even if user tries to allow
        val forcedAllow = SafetyRuleState(
            alwaysAllowClasses = setOf(
                SafetyActionClass.PAYMENT_UPI.name,
                SafetyActionClass.DELETE_BULK.name,
                SafetyActionClass.UNINSTALL_APP.name
            )
        )
        assertEquals(
            ActionRiskTier.RISKY_CONFIRM_ONCE,
            UltronSmartSafetyEngine.evaluateRisk(SafetyActionClass.PAYMENT_UPI, explicitTargetGiven = true, rules = forcedAllow)
        )
        assertEquals(
            ActionRiskTier.RISKY_CONFIRM_ONCE,
            UltronSmartSafetyEngine.evaluateRisk(SafetyActionClass.DELETE_BULK, explicitTargetGiven = true, rules = forcedAllow)
        )
        assertEquals(
            ActionRiskTier.RISKY_CONFIRM_ONCE,
            UltronSmartSafetyEngine.evaluateRisk(SafetyActionClass.UNINSTALL_APP, explicitTargetGiven = true, rules = forcedAllow)
        )
    }

    @Test
    fun `decision memory learns always-allow after 2 confirms and suppresses after 2 cancels`() {
        var rules = SafetyRuleState()
        rules = UltronSmartSafetyEngine.recordConfirm(rules, SafetyActionClass.GMAIL_SEND)
        assertEquals(
            ActionRiskTier.RISKY_CONFIRM_ONCE,
            UltronSmartSafetyEngine.evaluateRisk(SafetyActionClass.GMAIL_SEND, explicitTargetGiven = false, rules = rules)
        )
        rules = UltronSmartSafetyEngine.recordConfirm(rules, SafetyActionClass.GMAIL_SEND)
        assertEquals(
            ActionRiskTier.EXPLICIT_DIRECT,
            UltronSmartSafetyEngine.evaluateRisk(SafetyActionClass.GMAIL_SEND, explicitTargetGiven = false, rules = rules)
        )

        // JSON round-trip preserves learned rules
        val decoded = SafetyRuleState.fromJson(rules.toJson())
        assertEquals(rules, decoded)

        var cancelRules = SafetyRuleState()
        cancelRules = UltronSmartSafetyEngine.recordCancel(cancelRules, SafetyActionClass.WHATSAPP_SEND)
        cancelRules = UltronSmartSafetyEngine.recordCancel(cancelRules, SafetyActionClass.WHATSAPP_SEND)
        assertEquals(
            ActionRiskTier.BLOCKED_SUPPRESSED,
            UltronSmartSafetyEngine.evaluateRisk(SafetyActionClass.WHATSAPP_SEND, explicitTargetGiven = true, rules = cancelRules)
        )
    }

    @Test
    fun `voice confirm parser, rule remember trigger, and undo trigger work across languages`() {
        assertEquals(VoiceConfirmDecision.CONFIRM, UltronSmartSafetyEngine.parseVoiceConfirmDecision("haan"))
        assertEquals(VoiceConfirmDecision.CONFIRM, UltronSmartSafetyEngine.parseVoiceConfirmDecision("yes confirm"))
        assertEquals(VoiceConfirmDecision.CONFIRM, UltronSmartSafetyEngine.parseVoiceConfirmDecision("হ্যাঁ করো"))
        assertEquals(VoiceConfirmDecision.CANCEL, UltronSmartSafetyEngine.parseVoiceConfirmDecision("na"))
        assertEquals(VoiceConfirmDecision.CANCEL, UltronSmartSafetyEngine.parseVoiceConfirmDecision("cancel bondho"))
        assertEquals(VoiceConfirmDecision.UNCLEAR, UltronSmartSafetyEngine.parseVoiceConfirmDecision("hmm maybe later"))

        assertTrue(UltronSmartSafetyEngine.isRememberAlwaysAllowCommand("ei niyom mone rakho"))
        assertTrue(UltronSmartSafetyEngine.isRememberAlwaysAllowCommand("ar jiggesh koro na"))
        assertFalse(UltronSmartSafetyEngine.isRememberAlwaysAllowCommand("open youtube"))

        assertTrue(UltronSmartSafetyEngine.isUndoCommand("undo koro"))
        assertFalse(UltronSmartSafetyEngine.isUndoCommand("tell me a joke"))

        val bnPrompt = UltronSmartSafetyEngine.buildSpokenConfirmPrompt("Payment 500", "bn")
        assertTrue(bnPrompt.contains("হ্যাঁ"))
        val enPrompt = UltronSmartSafetyEngine.buildSpokenConfirmPrompt("Delete folder", "en")
        assertTrue(enPrompt.contains("Sir"))
    }

    @Test
    fun `ultron-jarvis mix persona directive and unit converter behave properly`() {
        val mix = UltronSmartSafetyEngine.characterPersonaDirective("ULTRON")
        assertTrue(mix.contains("JARVIS"))
        assertTrue(mix.contains("Ultron"))
        assertTrue(mix.contains("Sir"))
        assertTrue(mix.contains("never say \"tap Confirm\""))

        val jarvisOnly = UltronSmartSafetyEngine.characterPersonaDirective("JARVIS")
        assertTrue(jarvisOnly.contains("British butler"))

        val kmToMiles = JarvisTools.convertUnit(10.0, "km", "mi", "Length")
        assertEquals(6.2137, kmToMiles, 0.01)
        val cToF = JarvisTools.convertUnit(100.0, "C", "F", "Temperature")
        assertEquals(212.0, cToF, 0.01)
    }
}
