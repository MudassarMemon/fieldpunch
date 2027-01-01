// Verifies the app's package, application ID, and version metadata.
package com.fieldpunch.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppIdentityTest {

    @Test
    fun `app identity and resources match v1_3_0 release`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("FieldPunch", context.getString(R.string.app_name))
        assertEquals("com.fieldpunch.app", BuildConfig.APPLICATION_ID)
        assertEquals("1.3.0", BuildConfig.VERSION_NAME)
        assertEquals(4, BuildConfig.VERSION_CODE)
    }
}
