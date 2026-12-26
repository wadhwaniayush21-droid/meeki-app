package com.example

import android.content.Context
import android.graphics.BitmapFactory
import androidx.core.content.res.ResourcesCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertTrue("Expected non-blank app_name", appName.isNotBlank())
    }

    @Test
    fun `resources load cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val badge = BitmapFactory.decodeResource(context.resources, R.drawable.mascot_badge)
        assertNotNull("Expected mascot_badge to decode", badge)
        val fredoka = ResourcesCompat.getFont(context, R.font.fredoka)
        assertNotNull("Expected fredoka font to load", fredoka)
    }

    @Test
    fun `main activity launches without crashing`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertNotNull(activity)
            }
        }
    }
}
