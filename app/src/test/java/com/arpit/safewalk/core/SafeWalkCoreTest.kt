package com.arpit.safewalk.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoTest {
    @Test
    fun haversineIsZeroForSamePoint() {
        assertEquals(0.0, Geo.haversineMeters(10.0, 77.0, 10.0, 77.0), 1e-9)
    }

    @Test
    fun haversineOneDegreeOfLatitudeIsAbout111km() {
        assertEquals(111_195.0, Geo.haversineMeters(0.0, 0.0, 1.0, 0.0), 200.0)
    }

    @Test
    fun haversineShortDistanceIsAbout111m() {
        assertEquals(111.19, Geo.haversineMeters(0.0, 0.0, 0.0, 0.001), 0.5)
    }

    @Test
    fun haversineIsSymmetric() {
        val ab = Geo.haversineMeters(12.97, 77.59, 13.08, 80.27)
        val ba = Geo.haversineMeters(13.08, 80.27, 12.97, 77.59)
        assertEquals(ab, ba, 1e-6)
    }

    @Test
    fun mapsLinkUsesSixDecimals() {
        assertEquals(
            "https://maps.google.com/?q=12.500000,77.250000",
            Geo.mapsLink(12.5, 77.25),
        )
    }

    @Test
    fun mapsLinkKeepsNegativeCoordinates() {
        assertEquals(
            "https://maps.google.com/?q=-33.500000,151.200000",
            Geo.mapsLink(-33.5, 151.2),
        )
    }
}

class DistanceTrackerTest {
    @Test
    fun firstFixOnlySetsBaseline() {
        val d = DistanceTracker()
        assertEquals(0.0, d.add(0.0, 0.0, 5f), 1e-9)
    }

    @Test
    fun accumulatesDistanceBetweenGoodFixes() {
        val d = DistanceTracker()
        d.add(0.0, 0.0, 5f)
        val total = d.add(0.001, 0.0, 5f)
        assertEquals(111.19, total, 1.0)
    }

    @Test
    fun ignoresPoorAccuracyFixes() {
        val d = DistanceTracker()
        d.add(0.0, 0.0, 10f)
        val total = d.add(0.01, 0.0, 80f)
        assertEquals(0.0, total, 1e-9)
    }

    @Test
    fun ignoresJitterBelowMinimumStep() {
        val d = DistanceTracker()
        d.add(0.0, 0.0, null)
        // About 2.2 m, below the 3 m minimum step.
        val total = d.add(0.00002, 0.0, null)
        assertEquals(0.0, total, 1e-9)
    }

    @Test
    fun resetClearsTotalAndBaseline() {
        val d = DistanceTracker()
        d.add(0.0, 0.0, null)
        d.add(0.001, 0.0, null)
        d.reset()
        assertEquals(0.0, d.total, 1e-9)
        assertEquals(0.0, d.add(0.002, 0.0, null), 1e-9)
    }

    @Test
    fun seedRestoresSavedTotal() {
        val d = DistanceTracker()
        d.seed(500.0)
        assertEquals(500.0, d.total, 1e-9)
        assertEquals(500.0, d.add(0.0, 0.0, null), 1e-9)
    }
}

class FmtTest {
    @Test
    fun countdownRoundsUpSoLastSecondShows() {
        assertEquals("00:01", Fmt.countdown(1))
        assertEquals("00:00", Fmt.countdown(0))
    }

    @Test
    fun countdownFormatsMinutesAndSeconds() {
        assertEquals("00:59", Fmt.countdown(59_000))
        assertEquals("01:01", Fmt.countdown(61_000))
    }

    @Test
    fun countdownNeverGoesNegative() {
        assertEquals("00:00", Fmt.countdown(-5))
    }

    @Test
    fun durationShowsSecondsMinutesAndHours() {
        assertEquals("42 s", Fmt.duration(42_000))
        assertEquals("12 min", Fmt.duration(720_000))
        assertEquals("1h 05m", Fmt.duration(3_900_000))
    }

    @Test
    fun distanceUsesMetresThenKilometres() {
        assertEquals("850 m", Fmt.distance(850.4))
        assertEquals("1.50 km", Fmt.distance(1500.0))
    }

    @Test
    fun speedShowsDashWhenUnknown() {
        assertEquals("--", Fmt.speedKmh(null))
        assertEquals("--", Fmt.speedKmh(-1f))
        assertEquals("7.2 km/h", Fmt.speedKmh(2f))
    }

    @Test
    fun coordsWaitsForGps() {
        assertEquals("Waiting for GPS", Fmt.coords(null, 77.0))
    }

    @Test
    fun accuracyRoundsToMetres() {
        assertEquals("±12 m", Fmt.accuracy(12.4f))
        assertEquals("--", Fmt.accuracy(null))
    }

    @Test
    fun etaReadsNicely() {
        assertEquals("5 min", Fmt.eta(5))
        assertEquals("1 h", Fmt.eta(60))
        assertEquals("1 h 30 min", Fmt.eta(90))
    }
}

class EtaRulesTest {
    @Test
    fun customMinutesMustBeInRange() {
        assertNull(EtaRules.parseCustom("0"))
        assertNull(EtaRules.parseCustom("121"))
        assertNull(EtaRules.parseCustom("abc"))
        assertEquals(45, EtaRules.parseCustom(" 45 "))
    }

    @Test
    fun countdownFallsBackToDefault() {
        assertEquals(60, EtaRules.clampCountdown(45))
        assertEquals(90, EtaRules.clampCountdown(90))
    }

    @Test
    fun autoUpdateFallsBackToOff() {
        assertEquals(0, EtaRules.clampAutoUpdate(7))
        assertEquals(10, EtaRules.clampAutoUpdate(10))
    }
}

class PhonesTest {
    @Test
    fun cleanKeepsPlusAndDigitsOnly() {
        assertEquals("+919876543210", Phones.clean("+91 98765-43210"))
    }

    @Test
    fun validNumberHasSevenToFifteenDigits() {
        assertTrue(Phones.isValid("+919876543210"))
        assertFalse(Phones.isValid("123"))
        assertFalse(Phones.isValid("abc"))
    }
}

class WalkMachineTest {
    private val minute = 60_000L

    @Test
    fun startSetsEtaEnd() {
        val t = WalkMachine.start(0L, 5, 60)
        assertEquals(WalkPhase.WALKING, t.phase)
        assertEquals(300_000L, t.etaEndsAt)
    }

    @Test
    fun startRejectsEtaOutOfRange() {
        assertThrows(IllegalArgumentException::class.java) { WalkMachine.start(0L, 4, 60) }
    }

    @Test
    fun tickStaysWalkingBeforeEta() {
        val t = WalkMachine.start(0L, 5, 60)
        assertEquals(WalkPhase.WALKING, WalkMachine.tick(t, 299_999L).phase)
    }

    @Test
    fun tickMovesToCheckingAtEtaWithDeadline() {
        val t = WalkMachine.tick(WalkMachine.start(0L, 5, 60), 300_000L)
        assertEquals(WalkPhase.CHECKING, t.phase)
        assertEquals(360_000L, t.checkDeadline)
    }

    @Test
    fun tickMovesToAlertedAtDeadline() {
        val checking = WalkMachine.tick(WalkMachine.start(0L, 5, 60), 300_000L)
        assertEquals(WalkPhase.ALERTED, WalkMachine.tick(checking, 360_000L).phase)
    }

    @Test
    fun extendWhileWalkingAddsToEta() {
        val t = WalkMachine.start(0L, 5, 60)
        val e = WalkMachine.extend(t, 100_000L)
        assertEquals(900_000L, e.etaEndsAt)
        assertEquals(1, e.extensions)
    }

    @Test
    fun extendFromCheckInStartsFromNow() {
        val checking = WalkMachine.tick(WalkMachine.start(0L, 5, 60), 300_000L)
        val e = WalkMachine.extend(checking, 330_000L)
        assertEquals(WalkPhase.WALKING, e.phase)
        assertEquals(930_000L, e.etaEndsAt)
        assertEquals(0L, e.checkDeadline)
    }

    @Test
    fun extendDoesNothingAfterAlert() {
        val alerted = WalkMachine.tick(WalkMachine.tick(WalkMachine.start(0L, 5, 60), 300_000L), 360_000L)
        assertSame(alerted, WalkMachine.extend(alerted, 361_000L))
    }

    @Test
    fun remainingEtaNeverNegative() {
        val t = WalkMachine.start(0L, 5, 60)
        assertEquals(0L, WalkMachine.remainingEtaMs(t, 999_999_999L))
    }

    @Test
    fun remainingCheckIsZeroWhileWalking() {
        val t = WalkMachine.start(0L, 5, 60)
        assertEquals(0L, WalkMachine.remainingCheckMs(t, 1_000L))
    }

    @Test
    fun walkProgressRunsFromOneToZero() {
        val t = WalkMachine.start(0L, 5, 60)
        assertEquals(1f, WalkMachine.progress(t, 0L), 1e-6f)
        assertEquals(0.5f, WalkMachine.progress(t, 150_000L), 1e-6f)
    }

    @Test
    fun checkProgressRunsFromOneToZero() {
        val checking = WalkMachine.tick(WalkMachine.start(0L, 5, 60), 300_000L)
        assertEquals(1f, WalkMachine.checkProgress(checking, 300_000L), 1e-6f)
        assertEquals(0.5f, WalkMachine.checkProgress(checking, 330_000L), 1e-6f)
    }

    @Test
    fun nextDeadlineMatchesPhase() {
        val walking = WalkMachine.start(0L, 5, 60)
        val checking = WalkMachine.tick(walking, 300_000L)
        val alerted = WalkMachine.tick(checking, 360_000L)
        assertEquals(300_000L, WalkMachine.nextDeadline(walking))
        assertEquals(360_000L, WalkMachine.nextDeadline(checking))
        assertEquals(0L, WalkMachine.nextDeadline(alerted))
    }

    @Test
    fun autoUpdateDueOnlyWhenWalkingAndIntervalPassed() {
        val walking = WalkMachine.start(0L, 30, 60)
        assertTrue(WalkMachine.autoUpdateDue(walking, 0L, 5 * minute, 5))
        assertFalse(WalkMachine.autoUpdateDue(walking, 0L, 5 * minute - 1, 5))
        assertFalse(WalkMachine.autoUpdateDue(walking, 0L, 5 * minute, 0))
        val checking = WalkMachine.tick(walking, 30 * minute)
        assertFalse(WalkMachine.autoUpdateDue(checking, 0L, 31 * minute, 5))
    }

    @Test
    fun minutesLeftRoundsUp() {
        val t = WalkMachine.start(0L, 5, 60)
        assertEquals(5, WalkMachine.minutesLeft(t, 0L))
        assertEquals(5, WalkMachine.minutesLeft(t, 1L))
        assertEquals(1, WalkMachine.minutesLeft(t, 240_000L))
        assertEquals(0, WalkMachine.minutesLeft(t, 300_000L))
    }
}

class SmsTextTest {
    @Test
    fun blankNameFallsBack() {
        assertEquals("Safe Walk user", SmsText.displayName("  "))
        assertEquals("Ravi", SmsText.displayName(" Ravi "))
    }

    @Test
    fun startShareIncludesEtaNoteAndLink() {
        val text = SmsText.startShare("Asha", 15, " Near the station ", "https://maps.google.com/?q=1.000000,2.000000")
        assertTrue(text.contains("about 15 min"))
        assertTrue(text.contains("Note: Near the station"))
        assertTrue(text.contains("Location: https://maps.google.com/?q=1.000000,2.000000"))
    }

    @Test
    fun startShareWithoutNoteOrLinkSaysNotAvailable() {
        val text = SmsText.startShare("", 10, "  ", null)
        assertFalse(text.contains("Note:"))
        assertTrue(text.contains("Location: not available yet"))
        assertTrue(text.startsWith("Safe Walk from Safe Walk user:"))
    }

    @Test
    fun autoUpdateShowsMinutesLeft() {
        val text = SmsText.autoUpdate("Asha", 7, null)
        assertTrue(text.contains("about 7 min left"))
    }

    @Test
    fun overdueAlertMatchesAgreedWording() {
        assertEquals(
            "Safe Walk alert from Asha: no check-in after my walk timer ended. Last known location: L",
            SmsText.overdueAlert("Asha", "L"),
        )
    }

    @Test
    fun sosWithoutLocationSaysNotAvailable() {
        assertEquals(
            "Safe Walk SOS from Safe Walk user: I pressed SOS and need help. Last known location: not available",
            SmsText.sos("", null),
        )
    }

    @Test
    fun outcomeNamesRoundTrip() {
        assertEquals(WalkOutcome.SOS, WalkOutcome.fromName("SOS"))
        assertNull(WalkOutcome.fromName("nope"))
    }
}
