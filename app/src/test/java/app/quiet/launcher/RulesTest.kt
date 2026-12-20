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
