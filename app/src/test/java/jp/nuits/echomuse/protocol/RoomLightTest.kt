package jp.nuits.echomuse.protocol

import jp.nuits.echomuse.service.RoomLight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoomLightTest {
    @Test
    fun switchesOnlyWhenTheLevelClearlyChanged() {
        val room = RoomLight()
        assertNull(room.delayFor(250f))
        assertNull(room.delayFor(11f))
        assertEquals(RoomLight.DARK_AFTER_MS, room.delayFor(10f))
        room.dark = true
        assertNull(room.delayFor(0f))
        assertNull(room.delayFor(29f))
        assertEquals(RoomLight.BRIGHT_AFTER_MS, room.delayFor(30f))
    }
}
