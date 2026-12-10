package com.example

import com.example.ui.DeviceProfile
import com.example.ui.DeviceTune
import com.example.ui.Quality
import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceTuneTest {
    private fun phone(ram: Double = 6.0, cores: Int = 8, sdk: Int = 33, w: Int = 412, h: Int = 915, font: Float = 1f, save: Boolean = false, low: Boolean = false) =
        DeviceProfile(ram, low, cores, sdk, w, h, font, 120, save)

    @Test fun graphicsByPhone() {
        assertEquals(Quality.HIGH, DeviceTune.quality(phone(ram = 8.0)))        // flagship
        assertEquals(Quality.MEDIUM, DeviceTune.quality(phone(ram = 6.0)))      // mid-range
        assertEquals(Quality.LOW, DeviceTune.quality(phone(ram = 2.0)))         // old
        assertEquals(Quality.LOW, DeviceTune.quality(phone(cores = 4)))
        assertEquals(Quality.LOW, DeviceTune.quality(phone(low = true, ram = 8.0)))
        assertEquals(Quality.MEDIUM, DeviceTune.quality(phone(ram = 8.0, sdk = 29)))   // older Android
        assertEquals(Quality.MEDIUM, DeviceTune.quality(phone(ram = 8.0, save = true)))   // Battery Saver: one step down
        assertEquals(Quality.LOW, DeviceTune.quality(phone(ram = 2.0, save = true)))
    }

    @Test fun layoutFit() {
        assertEquals(1f, DeviceTune.uiScale(phone()), 0.001f)
        assertEquals(320f / 360f, DeviceTune.uiScale(phone(w = 320, h = 640)), 0.001f)
        assertEquals(0.85f, DeviceTune.uiScale(phone(w = 280, h = 600)), 0.001f)
        assertEquals(1f, DeviceTune.uiScale(phone(w = 915, h = 412)), 0.001f)   // landscape uses the short side
        assertEquals(1.2f, DeviceTune.fontScale(phone(font = 1.6f)), 0.001f)
        assertEquals(1.1f, DeviceTune.fontScale(phone(font = 1.1f)), 0.001f)
    }

    @Test fun frameCheckAndSummary() {
        assertEquals(Quality.MEDIUM, DeviceTune.afterFrameCheck(Quality.HIGH, 40.0))
        assertEquals(Quality.HIGH, DeviceTune.afterFrameCheck(Quality.HIGH, 16.7))
        assertEquals(Quality.LOW, DeviceTune.afterFrameCheck(Quality.LOW, 60.0))
        assertEquals("8 GB · 8 cores · 412×915 · 120 Hz", DeviceTune.summary(phone(ram = 8.0)))
    }
}
