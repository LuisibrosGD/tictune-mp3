package app.tictune.core.permissions

import android.Manifest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioPermissionTest {

    @Test
    fun `API 26 usa READ_EXTERNAL_STORAGE y no pide notificaciones`() {
        assertEquals(Manifest.permission.READ_EXTERNAL_STORAGE, AudioPermission.audioPermission(26))
        assertFalse(AudioPermission.needsNotificationPermission(26))
    }

    @Test
    fun `API 32 sigue usando READ_EXTERNAL_STORAGE`() {
        assertEquals(Manifest.permission.READ_EXTERNAL_STORAGE, AudioPermission.audioPermission(32))
        assertFalse(AudioPermission.needsNotificationPermission(32))
    }

    @Test
    fun `API 33 usa READ_MEDIA_AUDIO y pide POST_NOTIFICATIONS`() {
        assertEquals(Manifest.permission.READ_MEDIA_AUDIO, AudioPermission.audioPermission(33))
        assertTrue(AudioPermission.needsNotificationPermission(33))
    }

    @Test
    fun `API 34 usa READ_MEDIA_AUDIO y pide POST_NOTIFICATIONS`() {
        assertEquals(Manifest.permission.READ_MEDIA_AUDIO, AudioPermission.audioPermission(34))
        assertTrue(AudioPermission.needsNotificationPermission(34))
    }
}