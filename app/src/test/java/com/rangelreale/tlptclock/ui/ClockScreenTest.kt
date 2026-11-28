package com.rangelreale.tlptclock.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.rangelreale.tlptclock.clock.ClockController
import com.rangelreale.tlptclock.clock.ClockViewModel
import com.rangelreale.tlptclock.clock.LevelEndAlarm
import com.rangelreale.tlptclock.clock.MS_PER_MINUTE
import com.rangelreale.tlptclock.clock.PreferencesClockStore
import com.rangelreale.tlptclock.settings.AlarmSound
import com.rangelreale.tlptclock.settings.AppSettings
import com.rangelreale.tlptclock.settings.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xxhdpi")
// The length dialog has no test here: its text field never goes idle under Robolectric. It was
// checked on an emulator instead.
class ClockScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var time = 0L

    private var settingsOpened = false

    /** Rings without sound. The test stops it with the Stop alarm button. */
    private val alarm = object : LevelEndAlarm {
        override fun ring(level: Int) = true
        override fun stop() {}
    }

    private fun show(theme: ThemeMode = ThemeMode.DARK): ClockViewModel {
        val store = PreferencesClockStore(ApplicationProvider.getApplicationContext<Application>())
        val vm = ClockViewModel(ClockController(store, { time }, alarm = alarm, waitForAlarm = { true }), { time })
        compose.setContent {
            val ui by vm.ui.collectAsState()
            ClockTheme(theme) { ClockScreen(ui, vm, onOpenSettings = { settingsOpened = true }) }
        }
        return vm
    }

    private fun showSettings(theme: ThemeMode): MutableState<AppSettings> {
        val settings = mutableStateOf(AppSettings(theme = theme))
        compose.setContent {
            ClockTheme(theme) {
                SettingsScreen(
                    settings = settings.value,
                    soundName = null,
                    onChange = { settings.value = it(settings.value) },
                    onPickSound = {},
                    onTestAlarm = {},
                    onBack = {},
                )
            }
        }
        return settings
    }

    @Test
    fun `the settings button opens settings`() {
        show()
        compose.onNodeWithContentDescription("Settings").performClick()
        assertTrue(settingsOpened)
    }

    @Test
    fun `settings change the theme and the alarm`() {
        val settings = showSettings(ThemeMode.DARK)
        compose.onNodeWithText("Light").performClick()
        assertEquals(ThemeMode.LIGHT, settings.value.theme)

        compose.onNodeWithContentDescription("One ring more").performClick()
        assertEquals(6, settings.value.ringCount)

        compose.onNodeWithText("Start the next level after the alarm").performClick()
        assertEquals(false, settings.value.waitForAlarm)

        compose.onNodeWithText("Sound from the device").performClick()
        assertEquals(AlarmSound.DEVICE_SOUND, settings.value.sound)
        compose.onNodeWithText("Choose sound").assertExists()

        compose.onNodeWithText("Vibrate").performClick()
        assertTrue(settings.value.vibrate)
    }

    @Test
    fun `settings screenshot`() {
        showSettings(ThemeMode.DARK)
        save("settings")
    }

    @Test
    fun `light theme screenshot`() {
        val vm = show(ThemeMode.LIGHT)
        vm.setLengthMinutes(1)
        vm.startOrPause()
        time = 30_000
        vm.tick()
        save("portrait-light")
    }

    @Test
    fun `light settings screenshot`() {
        showSettings(ThemeMode.LIGHT)
        save("settings-light")
    }

    @Test
    fun `steppers change the countdown with one tap`() {
        show()
        compose.onNodeWithText("20:00").assertExists()

        compose.onNodeWithContentDescription("Five minutes shorter").performClick()
        compose.onNodeWithContentDescription("Five minutes shorter").performClick()
        compose.onNodeWithText("10:00").assertExists()

        compose.onNodeWithContentDescription("Five minutes longer").performClick()
        compose.onNodeWithText("15:00").assertExists()
        compose.onNodeWithContentDescription("Five minutes shorter").performClick()
        compose.onNodeWithText("10:00").assertExists()

        compose.onNodeWithContentDescription("One minute longer").performClick()
        compose.onNodeWithText("11:00").assertExists()

        compose.onNodeWithContentDescription("One minute shorter").performClick()
        compose.onNodeWithText("10:00").assertExists()
    }

    @Test
    fun `start pause reset and next level work`() {
        val vm = show()
        compose.onNodeWithText("Start").performClick()
        compose.onNodeWithText("Pause").assertExists()

        time = MS_PER_MINUTE
        vm.tick()
        compose.onNodeWithText("19:00").assertExists()

        compose.onNodeWithText("Pause").performClick()
        compose.onNodeWithText("Resume").assertExists()

        compose.onNodeWithText("Reset level").performClick()
        compose.onNodeWithText("19:00").assertExists()
        compose.onAllNodesWithText("Reset level").onLast().performClick()
        compose.onNodeWithText("20:00").assertExists()
        compose.onNodeWithText("Start").assertExists()

        compose.onNodeWithContentDescription("Next level").performClick()
        compose.onNodeWithText("Level 2").assertExists()
    }

    @Test
    fun `the next level starts when the alarm is stopped`() {
        val vm = show()
        vm.setLengthMinutes(5)
        compose.onNodeWithText("Start").performClick()

        time = 5 * MS_PER_MINUTE
        vm.tick()
        compose.onNodeWithText("05:00").assertExists()
        compose.onNodeWithText("Blinds up: level 2").assertExists()
        save("portrait-alarm")

        time += 3_000
        compose.onNodeWithText("Stop alarm").performClick()
        compose.onNodeWithText("Pause").assertExists()
        time += MS_PER_MINUTE
        vm.tick()
        compose.onNodeWithText("04:00").assertExists()
    }

    @Test
    fun `length reset and new game work only while paused`() {
        show()
        compose.onNodeWithText("Start").performClick()
        compose.onNodeWithContentDescription("Five minutes longer").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Five minutes shorter").assertIsNotEnabled()
        compose.onNodeWithContentDescription("One minute longer").assertIsNotEnabled()
        compose.onNodeWithContentDescription("One minute shorter").assertIsNotEnabled()
        compose.onNodeWithText("20 min").assertIsNotEnabled()
        compose.onNodeWithText("Reset level").assertIsNotEnabled()
        compose.onNodeWithText("New game").assertIsNotEnabled()
        save("portrait-running")

        compose.onNodeWithText("Pause").performClick()
        compose.onNodeWithContentDescription("Five minutes longer").assertIsEnabled()
        compose.onNodeWithText("Reset level").assertIsEnabled()
        compose.onNodeWithText("New game").assertIsEnabled()
    }

    @Test
    fun `reset level asks first`() {
        val vm = show()
        vm.startOrPause()
        time = MS_PER_MINUTE
        vm.startOrPause()
        compose.onNodeWithText("Reset level").performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("19:00").assertExists()
    }

    @Test
    fun `new game asks first`() {
        val vm = show()
        vm.nextLevel()
        compose.onNodeWithText("New game").performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Level 2").assertExists()
    }

    @Test
    fun `the think timer starts, counts down and goes away when stopped`() {
        val vm = show()
        compose.onNodeWithContentDescription("Think time 15 seconds longer").performClick()
        compose.onNodeWithContentDescription("Think time 15 seconds shorter").performClick()
        compose.onNodeWithContentDescription("Think time 15 seconds shorter").performClick()
        compose.onNodeWithContentDescription("Think time 15 seconds shorter").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Think time 15 seconds longer").performClick()
        compose.onNodeWithText("Think 30s").performClick()
        compose.onNodeWithText("30s").assertExists()
        // The level clock is not touched.
        compose.onNodeWithText("Start").assertExists()

        time = 8_000
        vm.tick()
        compose.onNodeWithText("22s").assertExists()
        save("portrait-think")

        compose.onNodeWithContentDescription("Stop the think timer").performClick()
        compose.onNodeWithText("22s").assertDoesNotExist()
        compose.onNodeWithText("Think 30s").assertExists()
    }

    @Test
    fun `the keep screen on button toggles and starts off`() {
        val vm = show()
        assertEquals(false, vm.ui.value.keepScreenOn)
        compose.onNodeWithContentDescription("Keep the screen on").assertIsOff().performClick()
        assertTrue(vm.ui.value.keepScreenOn)
        compose.onNodeWithContentDescription("Keep the screen on").assertIsOn()
        save("portrait-screen-on")
        compose.onNodeWithContentDescription("Keep the screen on").performClick()
        assertEquals(false, vm.ui.value.keepScreenOn)
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun `landscape think screenshot`() {
        val vm = show()
        vm.startThink()
        time = 26_000
        vm.tick()
        save("landscape-think")
    }

    @Test
    fun `portrait screenshot`() = screenshot("portrait")

    @Test
    fun `portrait running with little time screenshot`() {
        val vm = show()
        vm.setLengthMinutes(1)
        vm.startOrPause()
        time = 52_000
        vm.tick()
        save("portrait-urgent")
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun `landscape phone screenshot`() = screenshot("landscape")

    @Test
    @Config(qualifiers = "w360dp-h780dp-port-xxhdpi")
    fun `common portrait phone screenshot`() {
        // The narrowest common phone, which still gets the length controls in one row.
        val vm = show()
        vm.setLengthMinutes(99)
        save("portrait-360")
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-xhdpi")
    fun `small landscape phone screenshot`() = screenshot("landscape-small")

    @Test
    @Config(qualifiers = "w320dp-h568dp-port-xhdpi")
    fun `small portrait phone screenshot`() {
        val vm = show()
        vm.setLengthMinutes(120)
        save("portrait-small")
    }

    private fun screenshot(name: String) {
        show()
        save(name)
    }

    /** Writes a picture to app/build/screenshots so that a person can check the layout. */
    private fun save(name: String) {
        compose.waitForIdle()
        // captureToImage does not work under Robolectric, so this draws the view directly.
        val root = compose.onAllNodes(isRoot()).onLast().fetchSemanticsNode().root
        val view = (root as ViewRootForTest).view
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { view.draw(Canvas(bitmap)) }
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
