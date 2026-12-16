package app.unbothered.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTest {
    private val s = Settings()
    private val stranger = CallFacts(number = 2065550182L, isContact = false)
    private val debtSpam = FtcHit(1, debt = true, robocall = true)

    private fun check(f: CallFacts, action: Action, reason: Reason, settings: Settings = s): Decision {
        val d = Rules.decide(f, settings)
        assertEquals("action", action, d.action)
        assertEquals("reason", reason, d.reason)
        return d
    }

    // ---- strangers ----

    @Test fun strangerRingsSilentlyAndCanBeUpgradedByName() {
        val d = check(stranger, Action.SILENT, Reason.UNKNOWN)
        assertTrue(d.upgradeOnName)
        assertFalse(d.ringAfterCheck)
    }

    @Test fun noNameUpgradeWithoutNotificationAccess() =
        assertFalse(check(stranger.copy(canCheckPixel = false), Action.SILENT, Reason.UNKNOWN).upgradeOnName)

    @Test fun nameUpgradeCanBeTurnedOff() =
        assertFalse(check(stranger, Action.SILENT, Reason.UNKNOWN, s.copy(recognizedNamesRing = false)).upgradeOnName)

    // ---- hard trust rings at once ----

    @Test fun contactsRing() { check(stranger.copy(isContact = true), Action.RING, Reason.CONTACT) }

    @Test fun noContactsPermissionNeverBlocks() {
        check(stranger.copy(isContact = null, ftc = debtSpam, pixelFlaggedBefore = true), Action.RING, Reason.CONTACT)
    }

    @Test fun screeningOffRingsEverything() {
        check(stranger.copy(blockedByYou = true), Action.RING, Reason.SCREENING_OFF, s.copy(screening = false))
    }

    @Test fun emergencyWindowBeatsEverything() {
        check(stranger.copy(blockedByYou = true, emergencyRecently = true), Action.RING, Reason.EMERGENCY_WINDOW)
    }

    @Test fun trustedRings() { check(stranger.copy(trustedByYou = true), Action.RING, Reason.TRUSTED_BY_YOU) }
    @Test fun numbersYouCalledRing() { check(stranger.copy(calledBefore = true), Action.RING, Reason.CALLED_BEFORE) }
    @Test fun numbersYouTalkedToRing() { check(stranger.copy(talkedBefore = true), Action.RING, Reason.TALKED_BEFORE) }

    @Test fun yourHistoryBeatsSpamLists() {
        // A pharmacy you call often can be wrongly flagged; your own history wins.
        check(stranger.copy(calledBefore = true, ftc = debtSpam, pixelFlaggedBefore = true), Action.RING, Reason.CALLED_BEFORE)
    }

    // ---- spam evidence declines ----

    @Test fun blockedByYouBeatsYourHistory() {
        check(stranger.copy(blockedByYou = true, calledBefore = true), Action.DECLINE, Reason.BLOCKED_BY_YOU)
    }

    @Test fun fakedCallerIdIsDeclinedEvenIfCalledBefore() {
        check(stranger.copy(verification = Verification.FAILED, calledBefore = true), Action.DECLINE, Reason.FAKED_CALLER_ID)
    }

    @Test fun pixelFlaggedBeforeIsDeclined() {
        check(stranger.copy(pixelFlaggedBefore = true), Action.DECLINE, Reason.PIXEL_FLAGGED_BEFORE)
    }

    @Test fun ftcDebtReportIsDeclined() {
        check(stranger.copy(ftc = FtcHit(1, debt = true, robocall = false)), Action.DECLINE, Reason.FTC_DEBT)
    }

    @Test fun repeatedFtcReportsAreDeclined() {
        check(stranger.copy(ftc = FtcHit(2, debt = false, robocall = true)), Action.DECLINE, Reason.FTC_REPEATED)
    }

    @Test fun ftcCanBeTurnedOff() {
        check(stranger.copy(ftc = debtSpam), Action.SILENT, Reason.UNKNOWN, s.copy(useFtc = false))
    }

    // ---- spam can't ride in on soft trust ----

    @Test fun spamDuringARideIsStillDeclined() {
        check(stranger.copy(expectedWindow = true, pixelFlaggedBefore = true), Action.DECLINE, Reason.PIXEL_FLAGGED_BEFORE)
        check(stranger.copy(expectedWindow = true, ftc = debtSpam), Action.DECLINE, Reason.FTC_DEBT)
    }

    @Test fun spamCallingTwiceIsStillDeclined() {
        check(stranger.copy(repeatWithinMinutes = true, ftc = debtSpam), Action.DECLINE, Reason.FTC_DEBT)
        check(stranger.copy(repeatWithinMinutes = true, pixelFlaggedBefore = true), Action.DECLINE, Reason.PIXEL_FLAGGED_BEFORE)
    }

    @Test fun rideOrDeliveryStartsSilentThenRingsAfterPixelCheck() {
        val d = check(stranger.copy(expectedWindow = true), Action.SILENT, Reason.EXPECTED_CALL)
        assertTrue(d.ringAfterCheck)
    }

    @Test fun secondCallStartsSilentThenRingsAfterPixelCheck() {
        assertTrue(check(stranger.copy(repeatWithinMinutes = true), Action.SILENT, Reason.REPEAT_CALLER).ringAfterCheck)
    }

    @Test fun realCarrierNameStartsSilentThenRingsAfterPixelCheck() {
        assertTrue(check(stranger.copy(carrierName = "BUTTERFLYMX"), Action.SILENT, Reason.RECOGNIZED_NAME).ringAfterCheck)
    }

    @Test fun softTrustRingsDirectlyWhenPixelCantBeChecked() {
        check(stranger.copy(expectedWindow = true, canCheckPixel = false), Action.RING, Reason.EXPECTED_CALL)
    }

    @Test fun softRulesCanBeTurnedOff() {
        check(stranger.copy(repeatWithinMinutes = true), Action.SILENT, Reason.UNKNOWN, s.copy(repeatRings = false))
        check(stranger.copy(expectedWindow = true), Action.SILENT, Reason.UNKNOWN, s.copy(expectedCalls = false))
    }

    @Test fun singleOtherFtcReportIsSilentAndNotUpgraded() {
        val d = check(stranger.copy(ftc = FtcHit(1, debt = false, robocall = false)), Action.SILENT, Reason.FTC_ONCE)
        assertFalse(d.upgradeOnName)
        assertFalse(d.ringAfterCheck)
    }

    @Test fun genericCarrierNameStaysSilent() {
        check(stranger.copy(carrierName = "WIRELESS CALLER"), Action.SILENT, Reason.UNKNOWN)
    }

    // ---- private numbers ----

    @Test fun privateNumbersRingSilentlyByDefault() {
        check(CallFacts(number = null, isContact = false), Action.SILENT, Reason.PRIVATE_NUMBER)
    }

    @Test fun privateNumbersCanBeDeclined() {
        check(CallFacts(number = null, isContact = false), Action.DECLINE, Reason.PRIVATE_NUMBER, s.copy(privateDecline = true))
    }

    @Test fun privateNumbersDontGetRepeatOrRidePass() {
        check(CallFacts(number = null, isContact = false, repeatWithinMinutes = true, expectedWindow = true),
            Action.SILENT, Reason.PRIVATE_NUMBER)
    }

    // ---- unknown-number setting ----

    @Test fun unknownModeDecline() { check(stranger, Action.DECLINE, Reason.UNKNOWN, s.copy(unknown = UnknownMode.DECLINE)) }

    @Test fun unknownModeRingStillWaitsForPixel() {
        assertTrue(check(stranger, Action.SILENT, Reason.UNKNOWN, s.copy(unknown = UnknownMode.RING)).ringAfterCheck)
    }
}

class CallerNameTest {
    @Test fun businessNamesLookReal() {
        listOf("Butterflyxm", "BUTTERFLYMX", "CVS PHARMACY", "ACME PLUMBING CO", "John Smith", "Swedish Medical")
            .forEach { assertTrue(it, CallerName.looksReal(it)) }
    }

    @Test fun placeholdersDont() {
        listOf(
            null, "", "WIRELESS CALLER", "SEATTLE WA", "Seattle, WA", "Spam Risk", "Suspected spam caller",
            "Unknown", "(206) 555-0182", "+1 206-555-0182", "WA", "Private number", "Toll Free Call",
            "Incoming call", "Screening call", "Scam Likely", "Likely spam",
        ).forEach { assertFalse(it.toString(), CallerName.looksReal(it)) }
    }

    @Test fun placesAreNotNames() {
        // What a caller-ID screen may show before Google's lookup finishes.
        listOf("Toronto, ON", "Montreal, QC", "Minnesota", "Quebec", "New York", "Toronto, Ontario", "Canada")
            .forEach { assertFalse(it, CallerName.looksReal(it)) }
    }

    @Test fun pixelSpamLabelsFromRealCalls() {
        // Exactly as they appeared in the app on a Pixel.
        listOf("Scam Likely", "Potential Spam").forEach { assertTrue(it, CallerName.isSpamLabel(it)) }
    }

    @Test fun spamLabels() {
        listOf("Suspected spam caller", "Spam", "Scam Likely", "Spam Risk", "Potential Spam", "Likely spam · (206) 555-0182",
            "Telemarketer", "Robocall", "Fraud risk")
            .forEach { assertTrue(it, CallerName.isSpamLabel(it)) }
        listOf("Butterflyxm", "Incoming call", "(206) 555-0182", "Camelot Theater Box Office", null)
            .forEach { assertFalse(it.toString(), CallerName.isSpamLabel(it)) }
    }
}

class ExpectedCallsTest {
    private fun sig(t: String) = ExpectedCalls.classify(t)

    @Test fun deliveriesOpenUntilMidnight() {
        assertEquals(ExpectedCalls.Signal.UNTIL_MIDNIGHT, sig("Out for delivery: Your Amazon package"))
        assertEquals(ExpectedCalls.Signal.UNTIL_MIDNIGHT, sig("UPS: Your package is arriving today"))
        assertEquals(ExpectedCalls.Signal.UNTIL_MIDNIGHT, sig("Your package will be delivered today by 8 PM"))
    }

    @Test fun ridesAndFoodOpenForAnHour() {
        assertEquals(ExpectedCalls.Signal.FOR_AN_HOUR, sig("Your driver is on the way · Toyota Camry · 4 min"))
        assertEquals(ExpectedCalls.Signal.FOR_AN_HOUR, sig("Your driver has arrived"))
        assertEquals(ExpectedCalls.Signal.FOR_AN_HOUR, sig("Your Dasher is heading to you"))
        assertEquals(ExpectedCalls.Signal.FOR_AN_HOUR, sig("Your shopper is nearby"))
    }

    @Test fun finishedTripsAndDeliveriesClose() {
        assertEquals(ExpectedCalls.Signal.CLOSE, sig("You've arrived at your destination"))
        assertEquals(ExpectedCalls.Signal.CLOSE, sig("Thanks for riding with Uber"))
        assertEquals(ExpectedCalls.Signal.CLOSE, sig("Delivered: Your Amazon package"))
        assertEquals(ExpectedCalls.Signal.CLOSE, sig("Your order was delivered. Enjoy your meal!"))
    }

    @Test fun ordinaryMessagesDoNothing() {
        assertEquals(ExpectedCalls.Signal.NONE, sig("Mike: on my way, see you at 7"))
        assertEquals(ExpectedCalls.Signal.NONE, sig("Shipped: will be delivered Tuesday"))
        assertEquals(ExpectedCalls.Signal.NONE, sig("Your verification code is 123456"))
    }
}

class PhoneTest {
    @Test fun keysMatchAcrossFormats() {
        assertEquals(2065550182L, Phone.key("+1 (206) 555-0182"))
        assertEquals(Phone.key("12065550182"), Phone.key("206-555-0182"))
        assertEquals(null, Phone.key(""))
        assertEquals(null, Phone.key("anonymous"))
    }

    @Test fun internationalNeverCollidesWithUs() {
        assertNotEquals(Phone.key("+44 20 7946 0958"), Phone.key("207-946-0958"))
        assertEquals(Phone.key("+44 20 7946 0958"), Phone.key("442079460958"))
        assertFalse(Phone.isNanp(Phone.key("+44 20 7946 0958")))
    }

    @Test fun shortCodesHaveKeys() {
        assertTrue(Phone.key("611") != null)
        assertFalse(Phone.isNanp(Phone.key("611")))
    }

    @Test fun emergencyNumbers() {
        assertTrue(Phone.isEmergency("911"))
        assertFalse(Phone.isEmergency("2065550182"))
    }

    @Test fun pretty() {
        assertEquals("(206) 555-0182", Phone.pretty("+12065550182"))
        assertEquals("+44 20 7946 0958", Phone.pretty("+44 20 7946 0958"))
    }
}
