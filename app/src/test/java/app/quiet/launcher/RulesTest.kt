package app.quiet.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class PolicyTest {
    private val yt = Policy(Rule.LIMITED, dailyMinutes = 30, sessionMinutes = 15, windowStart = 18, windowEnd = 22)

    @Test fun moreTimeIsLooser() = assertTrue(yt.copy(dailyMinutes = 35).isLooserThan(yt))
    @Test fun lessTimeIsStricter() = assertFalse(yt.copy(dailyMinutes = 25).isLooserThan(yt))
    @Test fun widerWindowIsLooser() = assertTrue(yt.copy(windowStart = 17).isLooserThan(yt))
    @Test fun blockingIsStricter() = assertFalse(Policy(Rule.BLOCKED).isLooserThan(yt))
    @Test fun unblockingIsLooser() = assertTrue(yt.isLooserThan(Policy(Rule.BLOCKED)))
    @Test fun pauseIsLooserThanLimited() = assertTrue(Policy(Rule.PAUSE).isLooserThan(yt))

    @Test fun window() {
        assertFalse(yt.isInWindow(LocalTime.of(17, 59)))
        assertTrue(yt.isInWindow(LocalTime.of(18, 0)))
        assertFalse(yt.isInWindow(LocalTime.of(22, 0)))
        assertEquals(60_000L, yt.msUntilWindowEnds(LocalTime.of(21, 59)))
    }

    @Test fun encodeRoundTrip() = assertEquals(yt, Policy.decode(yt.encode()))
}

class SitesTest {
    @Test fun hosts() {
        assertEquals("m.youtube.com", Sites.hostOf("https://m.youtube.com/watch?v=x"))
        assertEquals("instagram.com", Sites.hostOf("instagram.com"))
        assertNull(Sites.hostOf("search for cats"))
    }

    @Test fun appForSite() {
        assertEquals("com.google.android.youtube", Sites.appFor("m.youtube.com"))
        assertEquals("com.instagram.android", Sites.appFor("www.instagram.com"))
        assertNull(Sites.appFor("notyoutube.com"))
        assertNull(Sites.appFor("wikipedia.org"))
    }
}

class ProtectTest {
    private fun dangerous(vararg texts: String, home: Boolean = true) =
        Protect.isDangerous(texts.toList(), "quiet", "quiet guard", home)

    @Test fun guardPage() = assertTrue(dangerous("accessibility", "use quiet guard"))
    @Test fun appInfo() = assertTrue(dangerous("app info", "quiet", "uninstall", "force stop"))
    @Test fun otherAppInfo() = assertFalse(dangerous("app info", "chrome", "uninstall", "force stop"))
    @Test fun homePickerWhenDefault() = assertTrue(dangerous("default home app", "quiet", "pixel launcher"))
    @Test fun homePickerBeforeSetup() = assertFalse(dangerous("default home app", "quiet", "pixel launcher", home = false))
    @Test fun activatingAdminIsAllowed() =
        assertFalse(dangerous("quiet", "activate this device admin app?", "uninstall app"))
    @Test fun deactivatingAdmin() = assertTrue(dangerous("quiet", "deactivate this device admin app"))
    @Test fun unrelatedSettings() = assertFalse(dangerous("wi-fi", "bluetooth", "quiet hours"))
}

class BedtimeTest {
    private val night = Bedtime.Config(on = true, startMin = 23 * 60, endMin = 6 * 60 + 30)

    @Test fun wrapsPastMidnight() {
        assertTrue(night.contains(23 * 60 + 30))
        assertTrue(night.contains(2 * 60))
        assertFalse(night.contains(6 * 60 + 30))
        assertFalse(night.contains(12 * 60))
        assertEquals(7 * 60 + 30, night.durationMin)
    }

    @Test fun turningOffIsLooser() = assertTrue(night.copy(on = false).isLooserThan(night))
    @Test fun shorterIsLooser() = assertTrue(night.copy(startMin = 23 * 60 + 30).isLooserThan(night))
    @Test fun longerIsStricter() = assertFalse(night.copy(startMin = 22 * 60 + 30).isLooserThan(night))
    @Test fun turningOnIsStricter() = assertFalse(night.isLooserThan(night.copy(on = false)))
    @Test fun roundTrip() = assertEquals(night, Bedtime.Config.decode(night.encode()))
}

class AlarmsTest {
    private val monday7 = java.time.LocalDateTime.of(2026, 12, 21, 7, 0) // a Monday

    @Test fun onceIsLaterToday() {
        val a = Alarms.Alarm(1, 8 * 60)
        assertEquals(monday7.withHour(8), Alarms.nextTime(a, monday7))
    }

    @Test fun onceIsTomorrowIfPassed() {
        val a = Alarms.Alarm(1, 6 * 60)
        assertEquals(monday7.plusDays(1).withHour(6), Alarms.nextTime(a, monday7))
    }

    @Test fun weekdaysSkipTheWeekend() {
        val a = Alarms.Alarm(1, 6 * 60, days = 0b0011111)
        val friday8 = monday7.plusDays(4).withHour(8)
        assertEquals(monday7.plusDays(7).withHour(6), Alarms.nextTime(a, friday8))
    }

    @Test fun offHasNoNextTime() = assertNull(Alarms.nextTime(Alarms.Alarm(1, 6 * 60, on = false), monday7))

    @Test fun sleepCycles() {
        // Waking at 07:00: 9 h, 7.5 h or 6 h of sleep, plus 15 min to fall asleep.
        assertEquals(listOf(21 * 60 + 45, 23 * 60 + 15, 45), Alarms.sleepSuggestions(7 * 60))
    }

    @Test fun daysText() {
        assertEquals("weekdays", Alarms.Alarm(1, 0, days = 0b0011111).daysText())
        assertEquals("once", Alarms.Alarm(1, 0).daysText())
    }
}

class AssistantTest {
    @Test fun parsesCardsFromChattyReply() {
        val reply = "Sure! Here you go:\n```json\n[{\"q\": \"What is ATP?\", \"a\": \"The cell's energy currency\"}, {\"q\": \"\", \"a\": \"skip\"}]\n```"
        assertEquals(listOf("What is ATP?" to "The cell's energy currency"), Assistant.parseCards(reply))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsReplyWithoutCards() {
        Assistant.parseCards("I can't help with that.")
    }
}

class LookTest {
    @org.junit.Test
    fun roundTripsAndSurvivesJunk() {
        val look = app.quiet.launcher.ui.Look(skin = "paper", clock = "words", stats = true, textScale = 1.15f, wallpaperDim = 0.3f)
        org.junit.Assert.assertEquals(look, app.quiet.launcher.ui.Look.decode(look.encode()))
        org.junit.Assert.assertEquals(app.quiet.launcher.ui.Look(), app.quiet.launcher.ui.Look.decode("not json"))
        org.junit.Assert.assertEquals("night", app.quiet.launcher.ui.Look.decode("""{"skin":"nope"}""").skin)
    }

    @org.junit.Test
    fun timeInWords() {
        val w = app.quiet.launcher.ui.Words
        org.junit.Assert.assertEquals("nine o'clock", w.time(9, 1))
        org.junit.Assert.assertEquals("twenty past nine", w.time(21, 19))
        org.junit.Assert.assertEquals("half past twelve", w.time(0, 30))
        org.junit.Assert.assertEquals("quarter to ten", w.time(9, 45))
        org.junit.Assert.assertEquals("ten o'clock", w.time(9, 58))
        org.junit.Assert.assertEquals("five to one", w.time(12, 54))
    }
}
