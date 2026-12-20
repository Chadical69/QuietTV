package dev.quiet.tv

import android.os.SystemClock
import android.view.KeyEvent.*
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationTest {
    private val device = InstrumentationRegistry.getInstrumentation()

    @Test fun remoteNavigatesHeaderSettingsAndBack() {
        ActivityScenario.launch(HomeActivity::class.java).use { scenario ->
            fun focused(): String? {
                var tag: String? = null
                scenario.onActivity { tag = it.currentFocus?.tag as? String }
                return tag
            }
            fun press(key: Int) {
                device.sendKeyDownUpSync(key)
                device.waitForIdleSync()
            }
            val deadline = SystemClock.elapsedRealtime() + 10000
            while (focused() == null && SystemClock.elapsedRealtime() < deadline) SystemClock.sleep(50)
            press(KEYCODE_DPAD_UP)
            check(focused() == "All Apps")
            press(KEYCODE_DPAD_RIGHT)
            check(focused() == "Search")
            press(KEYCODE_DPAD_RIGHT)
            check(focused() == "Settings")
            press(KEYCODE_DPAD_CENTER)
            check(focused() == "Clock")
            press(KEYCODE_DPAD_DOWN)
            check(focused() == "Wallpaper")
            press(KEYCODE_DPAD_UP)
            check(focused() == "Clock")
            press(KEYCODE_BACK)
            check(focused() == "Settings")
            press(KEYCODE_DPAD_LEFT)
            press(KEYCODE_DPAD_CENTER)
            check(focused() == "query")
        }
    }
}
