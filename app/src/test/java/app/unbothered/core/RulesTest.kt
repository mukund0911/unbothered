package app.unbothered.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTest {
    private val s = Settings()
    private val stranger = CallFacts(number = 2065550182L, isContact = false)

    private fun check(f: CallFacts, action: Action, reason: Reason, settings: Settings = s) {
        val d = Rules.decide(f, settings)
        assertEquals("action", action, d.action)
        assertEquals("reason", reason, d.reason)
    }

    @Test fun strangerRingsSilentlyAndCanBeUpgradedByName() {
        val d = Rules.decide(stranger, s)
        assertEquals(Action.SILENT, d.action)
        assertEquals(Reason.UNKNOWN, d.reason)
        assertTrue(d.upgradeOnName)
    }

    @Test fun contactsRing() = check(stranger.copy(isContact = true), Action.RING, Reason.CONTACT)

    @Test fun noContactsPermissionNeverBlocks() =
        check(stranger.copy(isContact = null, ftc = FtcHit(5, true, true)), Action.RING, Reason.CONTACT)

    @Test fun screeningOffRingsEverything() =
        check(stranger.copy(blockedByYou = true), Action.RING, Reason.SCREENING_OFF, s.copy(screening = false))

    @Test fun emergencyWindowBeatsEverything() =
        check(stranger.copy(blockedByYou = true, emergencyRecently = true), Action.RING, Reason.EMERGENCY_WINDOW)

    @Test fun blockedByYouIsDeclinedEvenIfCalledBefore() =
        check(stranger.copy(blockedByYou = true, calledBefore = true), Action.DECLINE, Reason.BLOCKED_BY_YOU)

    @Test fun fakedCallerIdIsDeclined() =
        check(stranger.copy(verification = Verification.FAILED, calledBefore = true), Action.DECLINE, Reason.FAKED_CALLER_ID)

    @Test fun trustedRings() = check(stranger.copy(trustedByYou = true), Action.RING, Reason.TRUSTED_BY_YOU)

    @Test fun numbersYouCalledRing() = check(stranger.copy(calledBefore = true), Action.RING, Reason.CALLED_BEFORE)

    @Test fun numbersYouTalkedToRing() = check(stranger.copy(talkedBefore = true), Action.RING, Reason.TALKED_BEFORE)

    @Test fun historyBeatsFtcReports() =
        check(stranger.copy(calledBefore = true, ftc = FtcHit(3, true, true)), Action.RING, Reason.CALLED_BEFORE)

    @Test fun ftcDebtReportIsDeclined() =
        check(stranger.copy(ftc = FtcHit(1, debt = true, robocall = false)), Action.DECLINE, Reason.FTC_DEBT)

    @Test fun repeatedFtcReportsAreDeclined() =
        check(stranger.copy(ftc = FtcHit(2, debt = false, robocall = true)), Action.DECLINE, Reason.FTC_REPEATED)

    @Test fun ftcSpamCallingTwiceStillDeclined() =
        check(stranger.copy(ftc = FtcHit(1, true, false), repeatWithinMinutes = true), Action.DECLINE, Reason.FTC_DEBT)

    @Test fun singleOtherFtcReportIsSilentAndNotUpgraded() {
        val d = Rules.decide(stranger.copy(ftc = FtcHit(1, debt = false, robocall = false)), s)
        assertEquals(Action.SILENT, d.action)
        assertEquals(Reason.FTC_ONCE, d.reason)
        assertFalse(d.upgradeOnName)
    }

    @Test fun ftcCanBeTurnedOff() =
        check(stranger.copy(ftc = FtcHit(9, true, true)), Action.SILENT, Reason.UNKNOWN, s.copy(useFtc = false))

    @Test fun secondCallWithinMinutesRings() =
        check(stranger.copy(repeatWithinMinutes = true), Action.RING, Reason.REPEAT_CALLER)

    @Test fun repeatRuleCanBeTurnedOff() =
        check(stranger.copy(repeatWithinMinutes = true), Action.SILENT, Reason.UNKNOWN, s.copy(repeatRings = false))

    @Test fun deliveryDayRings() = check(stranger.copy(deliveryWindow = true), Action.RING, Reason.DELIVERY_DAY)

    @Test fun privateNumbersRingSilentlyByDefault() =
        check(CallFacts(number = null, isContact = false), Action.SILENT, Reason.PRIVATE_NUMBER)

    @Test fun privateNumbersCanBeDeclined() =
        check(CallFacts(number = null, isContact = false), Action.DECLINE, Reason.PRIVATE_NUMBER, s.copy(privateDecline = true))

    @Test fun privateNumbersDontGetRepeatOrDeliveryPass() =
        check(CallFacts(number = null, isContact = false, repeatWithinMinutes = true, deliveryWindow = true),
            Action.SILENT, Reason.PRIVATE_NUMBER)

    @Test fun realCarrierNameRings() =
        check(stranger.copy(carrierName = "BUTTERFLYMX"), Action.RING, Reason.RECOGNIZED_NAME)

    @Test fun genericCarrierNameStaysSilent() =
        check(stranger.copy(carrierName = "WIRELESS CALLER"), Action.SILENT, Reason.UNKNOWN)

    @Test fun unknownModeDecline() =
        check(stranger, Action.DECLINE, Reason.UNKNOWN, s.copy(unknown = UnknownMode.DECLINE))

    @Test fun unknownModeRing() = check(stranger, Action.RING, Reason.UNKNOWN, s.copy(unknown = UnknownMode.RING))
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
        ).forEach { assertFalse(it.toString(), CallerName.looksReal(it)) }
    }
}

class PhoneTest {
    @Test fun keysMatchAcrossFormats() {
        assertEquals(2065550182L, Phone.key("+1 (206) 555-0182"))
        assertEquals(Phone.key("12065550182"), Phone.key("206-555-0182"))
        assertEquals(null, Phone.key("911"))
        assertEquals(null, Phone.key(""))
    }

    @Test fun emergencyNumbers() {
        assertTrue(Phone.isEmergency("911"))
        assertFalse(Phone.isEmergency("2065550182"))
    }

    @Test fun pretty() = assertEquals("(206) 555-0182", Phone.pretty("+12065550182"))
}
