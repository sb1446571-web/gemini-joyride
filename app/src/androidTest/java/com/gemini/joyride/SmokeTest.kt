package com.gemini.joyride

import android.content.pm.PackageManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gemini.joyride.storage.SecureKeyStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Device smoke tests. These are definitions only — they have NOT been executed
 * in this environment (no ADB / build tools). Run on a physical ARM64 device.
 */
@RunWith(AndroidJUnit4::class)
class SmokeTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun packageIdentifierIsIndependent() {
        // The debug variant uses applicationIdSuffix ".debug".
        assertTrue(context.packageName.startsWith("com.gemini.joyride"))
    }

    @Test
    fun declaresRequiredPermissions() {
        val permissions = context.packageManager
            .getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions.orEmpty()
        assertTrue(permissions.contains("android.permission.INTERNET"))
        assertTrue(permissions.contains("android.permission.RECORD_AUDIO"))
        assertTrue(permissions.contains("android.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION"))
    }

    @Test
    fun launchesMainActivity() {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        assertTrue(intent != null)
    }

    /** Save → new store instance (simulates reopen) → verify → clear. */
    @Test
    fun encryptedApiKeyPersistsAndCanBeRemoved() {
        val fakeKey = "device-test-key-1234567890"
        val store = SecureKeyStore(context)
        store.saveApiKey(fakeKey)
        val reopened = SecureKeyStore(context)
        assertEquals(fakeKey, reopened.loadApiKey())
        assertTrue(reopened.hasApiKey())
        reopened.clearApiKey()
        assertEquals(null, reopened.loadApiKey())
    }
}
