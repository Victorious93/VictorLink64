package org.victoriousframework.victorlink64.nativeports

import java.io.ByteArrayInputStream
import org.junit.Assert.*
import org.junit.Test
import org.victoriousframework.victorlink64.nativeports.ShipwrightCompatibility.Order
import org.victoriousframework.victorlink64.nativeports.ShipwrightCompatibility.Result

class ShipwrightCompatibilityTest {
    @Test fun byteOrdersNormalizeToSameBytes() {
        val canonical = byteArrayOf(0x80.toByte(), 0x37, 0x12, 0x40, 1, 2, 3, 4)
        val v64 = byteArrayOf(0x37, 0x80.toByte(), 0x40, 0x12, 2, 1, 4, 3)
        val n64 = byteArrayOf(0x40, 0x12, 0x37, 0x80.toByte(), 4, 3, 2, 1)
        listOf(Order.Z64 to canonical.copyOf(), Order.V64 to v64, Order.N64 to n64).forEach { (order, bytes) ->
            assertEquals(order, ShipwrightCompatibility.order(bytes))
            ShipwrightCompatibility.normalize(bytes, bytes.size, order)
            assertArrayEquals(canonical, bytes)
        }
    }
    @Test fun palMasterQuestSelectsCorrectArchive() {
        val result = ShipwrightCompatibility.identify(0x1D4136F3L, 0x7A2FAE68L, "fixture", Order.Z64)
        assertTrue(result is Result.Supported)
        result as Result.Supported
        assertTrue(result.masterQuest)
        assertEquals("oot-mq.o2r", result.outputArchive)
        assertEquals("PAL Master Quest", result.edition)
    }
    @Test fun vanillaSelectsCorrectArchive() {
        val result = ShipwrightCompatibility.identify(0xB044B569L, 0xFD9913B1L, "fixture", Order.Z64)
        assertEquals("oot.o2r", (result as Result.Supported).outputArchive)
    }
    @Test fun unknownChecksumAndEditionAreRejected() {
        assertTrue(ShipwrightCompatibility.identify(0x1D4136F3L, 0L, "", Order.Z64) is Result.Unsupported)
        assertTrue(ShipwrightCompatibility.identify(0L, 0x7A2FAE68L, "", Order.Z64) is Result.Unsupported)
    }
    @Test fun emptyAndCompressedAndTruncatedInputsAreRejected() {
        val compressed = ByteArray(64).apply { this[0] = 0x50; this[1] = 0x4b; this[2] = 3; this[3] = 4 }
        val truncated = ByteArray(64).apply { this[0] = 0x80.toByte(); this[1] = 0x37; this[2] = 0x12; this[3] = 0x40 }
        for (data in listOf(byteArrayOf(), compressed, truncated)) {
            assertTrue(ShipwrightCompatibility.inspect(ByteArrayInputStream(data)) is Result.Unsupported)
        }
    }
    @Test fun correctSizeAndHeaderAloneAreInsufficient() {
        val fake = ByteArray(32 * 1024 * 1024).apply {
            this[0] = 0x80.toByte(); this[1] = 0x37; this[2] = 0x12; this[3] = 0x40
            this[16] = 0x1d; this[17] = 0x41; this[18] = 0x36; this[19] = 0xf3.toByte()
        }
        assertTrue(ShipwrightCompatibility.inspect(ByteArrayInputStream(fake)) is Result.Unsupported)
    }
}
