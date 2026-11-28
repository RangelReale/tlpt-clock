package com.rangelreale.tlptclock.settings

import android.app.Application
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SettingsStoreTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()

    @Before
    fun reset() = SettingsStore.resetForTest()

    @Test
    fun `defaults are five rings, waiting for the alarm and the device theme`() {
        assertEquals(AppSettings(), SettingsStore.get(context).settings.value)
    }

    @Test
    fun `settings survive an app restart`() {
        val uri = Uri.parse("content://media/internal/audio/media/7")
        SettingsStore.get(context).update {
            it.copy(
                theme = ThemeMode.LIGHT,
                sound = AlarmSound.DEVICE_SOUND,
                soundUri = uri,
                vibrate = true,
                ringCount = 7,
                waitForAlarm = false,
                keepScreenOn = true,
            )
        }
        SettingsStore.resetForTest()
        assertEquals(
            AppSettings(ThemeMode.LIGHT, AlarmSound.DEVICE_SOUND, 7, uri, true, false, true),
            SettingsStore.get(context).settings.value,
        )
    }

    @Test
    fun `ring count stays within its limits`() {
        val store = SettingsStore.get(context)
        store.update { it.copy(ringCount = 0) }
        assertEquals(MIN_RINGS, store.settings.value.ringCount)
        store.update { it.copy(ringCount = 99) }
        assertEquals(MAX_RINGS, store.settings.value.ringCount)
    }
}
