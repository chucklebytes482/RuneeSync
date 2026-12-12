package runee.`fun`.runeesync.remote

import org.junit.Assert.assertEquals
import org.junit.Test

class MirrorAutoSyncTest {
    @Test
    fun jobKeyCombinesEmailParentAndFolder() {
        assertEquals("a@b.com|root|Foto", MirrorAutoSync.mirrorJobKey("a@b.com", "root", "Foto"))
    }
}
