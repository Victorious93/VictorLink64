package org.victoriousframework.victorlink64.nativeports

import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.CRC32C

/**
 * Bounded, streaming ROM validation against Shipwright-Ports-V's pinned extractor.
 * Never modifies the user's ROM. Accepts the three N64 byte orders; archive
 * extraction is the responsibility of the existing GameLauncher.
 */
object ShipwrightCompatibility {
    const val ENGINE_REVISION = "169134f3ff5cda2ba62ce6c30eba759f2a304b56"
    private const val MIB = 1024L * 1024L
    private val sizes = setOf(32 * MIB, 54 * MIB, 64 * MIB)
    private val versions = mapOf(
        0x09465AC3L to "PAL GameCube", 0x1D4136F3L to "PAL Master Quest",
        0x871E1C92L to "PAL Debug (03-21)", 0x87121EFEL to "PAL Debug (03-13)",
        0x917D18F6L to "PAL Master Quest Debug", 0xB044B569L to "PAL N64 1.0",
        0xB2055FBDL to "PAL N64 1.1", 0xF3DD35BAL to "NTSC GameCube US",
        0xF611F4BAL to "NTSC GameCube JP", 0xF7F52DB8L to "NTSC GameCube JP Collector's Edition",
        0xF034001AL to "NTSC Master Quest US", 0xF43B45BAL to "NTSC Master Quest JP",
        0xEC7011B7L to "NTSC N64 1.0", 0xD43DA81FL to "NTSC N64 1.1",
        0x693BA2AEL to "NTSC N64 1.2"
    )
    private val masterQuest = setOf(0x1D4136F3L, 0x917D18F6L, 0xF034001AL, 0xF43B45BAL)
    // Extract.cpp goodCrcs at ENGINE_REVISION, not ZIP CRC32.
    private val allowedCrcs = setOf(
        0xfa8c0555L, 0x8652ac4cL, 0x5B8A1EB7L, 0x1f731ffeL, 0x044b3982L,
        0xEB15D7B9L, 0xDA8E61BFL, 0x7A2FAE68L, 0xFD9913B1L, 0xE033FBBAL,
        0x460C938CL, 0xD0C76FA9L, 0x3496EE47L, 0xA25D1262L, 0x15736A58L,
        0x83B8967DL, 0xD61453DEL, 0x4129C825L, 0x11A4BE61L, 0x2BC6C6FDL, 0x02CD974CL
    )
    enum class Order { Z64, V64, N64 }
    sealed class Result {
        data class Supported(val edition: String, val masterQuest: Boolean, val sha1: String,
                             val crc32c: Long, val order: Order) : Result() {
            val outputArchive get() = if (masterQuest) "oot-mq.o2r" else "oot.o2r"
        }
        data class Unsupported(val reason: String) : Result()
    }
    internal fun order(bytes: ByteArray): Order? {
        if (bytes.size < 4) return null
        return when (word(bytes, 0)) {
            0x80371240L -> Order.Z64
            0x37804012L -> Order.V64
            0x40123780L -> Order.N64
            else -> null
        }
    }
    private fun word(bytes: ByteArray, offset: Int): Long =
        (0..3).fold(0L) { n, i -> (n shl 8) or (bytes[offset + i].toLong() and 255L) }

    internal fun normalize(bytes: ByteArray, count: Int, order: Order) {
        require(count in 0..bytes.size && count % 4 == 0)
        fun swap(a: Int, b: Int) { val t = bytes[a]; bytes[a] = bytes[b]; bytes[b] = t }
        if (order == Order.Z64) return
        for (i in 0 until count step 4) {
            if (order == Order.V64) { swap(i, i + 1); swap(i + 2, i + 3) }
            else { swap(i, i + 3); swap(i + 1, i + 2) }
        }
    }

    /** Caller owns input; run off the UI thread. At most 64 MiB plus one byte is read. */
    fun inspect(input: InputStream): Result {
        val buf = ByteArray(64 * 1024)
        val crc = CRC32C()
        val sha = MessageDigest.getInstance("SHA-1")
        var total = 0L
        var romOrder: Order? = null
        var version = 0L
        while (true) {
            if (total == 64 * MIB) {
                if (input.read() != -1) return Result.Unsupported("Unsupported ROM length.")
                break
            }
            var n = 0
            while (n < buf.size) {
                val got = input.read(buf, n, buf.size - n)
                if (got < 0) break
                if (got == 0) {
                    val b = input.read()
                    if (b < 0) break
                    buf[n++] = b.toByte()
                } else n += got
            }
            if (n == 0) break
            if (total + n > 64 * MIB || n % 4 != 0)
                return Result.Unsupported("Unsupported ROM length.")
            if (total == 0L) {
                if (n < 64) return Result.Unsupported("ROM header is incomplete.")
                romOrder = order(buf) ?: return Result.Unsupported("Not an uncompressed N64 ROM.")
            }
            normalize(buf, n, checkNotNull(romOrder))
            if (total == 0L) {
                version = word(buf, 0x10)
                // Match the extractor's region repair for the known MQ debug dump.
                if (version == 0x917D18F6L) buf[0x3E] = 'P'.code.toByte()
            }
            sha.update(buf, 0, n)
            crc.update(buf, 0, n)
            total += n
            if (n < buf.size) break
        }
        if (total !in sizes) return Result.Unsupported("Shipwright expects a 32, 54 or 64 MiB ROM.")
        return identify(version, crc.value, sha.digest().joinToString("") { "%02x".format(it.toInt() and 255) },
            checkNotNull(romOrder))
    }

    internal fun identify(version: Long, crc: Long, sha1: String, order: Order): Result {
        val edition = versions[version] ?: return Result.Unsupported("Not a recognized Ocarina of Time edition.")
        if (crc !in allowedCrcs) return Result.Unsupported("ROM checksum is not accepted by this Shipwright revision.")
        return Result.Supported(edition, version in masterQuest, sha1, crc, order)
    }
}
