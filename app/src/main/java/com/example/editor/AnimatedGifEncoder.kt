package com.example.editor

import android.graphics.Bitmap
import java.io.OutputStream
import kotlin.math.roundToInt

/**
 * Pure Kotlin lightweight animated GIF89a encoder (6x6x6 web-safe palette + LZW compression).
 * Ideal for short video-to-GIF clips with zero external native libraries.
 */
object AnimatedGifEncoder {

    private const val COLOR_BITS = 8 // 256-entry palette (216 RGB cube + 40 greys)

    fun encode(
        frames: List<Bitmap>,
        delayMs: Int,
        output: OutputStream,
        loopCount: Int = 0,
    ) {
        require(frames.isNotEmpty()) { "No frames captured for GIF." }
        val width = frames.first().width
        val height = frames.first().height
        val palette = buildPalette()

        // Header: GIF89a
        output.write("GIF89a".toByteArray(Charsets.US_ASCII))

        // Logical Screen Descriptor
        writeShort(output, width)
        writeShort(output, height)
        output.write(0xF7) // Global Color Table flag=1, color res=7, sort=0, size=7 (256 colors)
        output.write(0)    // Background color index
        output.write(0)    // Pixel aspect ratio

        // Global Color Table (256 * 3 bytes)
        output.write(palette)

        // NETSCAPE2.0 looping extension
        output.write(0x21)
        output.write(0xFF)
        output.write(11)
        output.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        output.write(3)
        output.write(1)
        writeShort(output, loopCount)
        output.write(0)

        val delayCs = (delayMs / 10).coerceAtLeast(2)
        val pixels = IntArray(width * height)
        val indexed = ByteArray(width * height)

        for (frame in frames) {
            val scaled = if (frame.width == width && frame.height == height) {
                frame
            } else {
                Bitmap.createScaledBitmap(frame, width, height, true)
            }
            scaled.getPixels(pixels, 0, width, 0, 0, width, height)
            for (i in pixels.indices) {
                val p = pixels[i]
                val r = (p ushr 16) and 0xFF
                val g = (p ushr 8) and 0xFF
                val b = p and 0xFF
                val ri = (r * 5 / 255)
                val gi = (g * 5 / 255)
                val bi = (b * 5 / 255)
                indexed[i] = (ri * 36 + gi * 6 + bi).toByte()
            }
            if (scaled !== frame) scaled.recycle()

            // Graphic Control Extension
            output.write(0x21)
            output.write(0xF9)
            output.write(4)
            output.write(0x04) // Disposal method = do not dispose
            writeShort(output, delayCs)
            output.write(0) // Transparent color index (unused)
            output.write(0)

            // Image Descriptor
            output.write(0x2C)
            writeShort(output, 0)
            writeShort(output, 0)
            writeShort(output, width)
            writeShort(output, height)
            output.write(0) // No local color table

            // LZW compressed image data
            output.write(COLOR_BITS)
            writeLzwBlocks(indexed, COLOR_BITS, output)
            output.write(0) // Block terminator
        }

        // Trailer
        output.write(0x3B)
        output.flush()
    }

    private fun buildPalette(): ByteArray {
        val table = ByteArray(256 * 3)
        var idx = 0
        for (r in 0..5) {
            for (g in 0..5) {
                for (b in 0..5) {
                    table[idx++] = (r * 51).toByte()
                    table[idx++] = (g * 51).toByte()
                    table[idx++] = (b * 51).toByte()
                }
            }
        }
        // Remaining 40 slots filled with smooth grayscale ramp
        for (i in 0 until 40) {
            val v = (i * 255f / 39f).roundToInt().toByte()
            table[idx++] = v
            table[idx++] = v
            table[idx++] = v
        }
        return table
    }

    private fun writeShort(out: OutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
    }

    /**
     * Simple, standards-compliant LZW encoder emitting clear-code restarts to stay under 12 bits
     * cleanly with zero table corruption across all decoders.
     */
    private fun writeLzwBlocks(data: ByteArray, minCodeSize: Int, out: OutputStream) {
        val clearCode = 1 shl minCodeSize
        val eofCode = clearCode + 1
        var nextCode = eofCode + 1
        var codeSize = minCodeSize + 1
        var maxCode = (1 shl codeSize) - 1

        val writer = BitBlockWriter(out)
        writer.writeBits(clearCode, codeSize)

        val dict = HashMap<Int, Int>(4096)
        var prefix = data[0].toInt() and 0xFF

        for (i in 1 until data.size) {
            val c = data[i].toInt() and 0xFF
            val key = (prefix shl 8) or c
            val existing = dict[key]
            if (existing != null) {
                prefix = existing
            } else {
                writer.writeBits(prefix, codeSize)
                if (nextCode < 4096) {
                    dict[key] = nextCode++
                    if (nextCode > maxCode && codeSize < 12) {
                        codeSize++
                        maxCode = (1 shl codeSize) - 1
                    }
                } else {
                    writer.writeBits(clearCode, codeSize)
                    dict.clear()
                    codeSize = minCodeSize + 1
                    maxCode = (1 shl codeSize) - 1
                    nextCode = eofCode + 1
                }
                prefix = c
            }
        }
        writer.writeBits(prefix, codeSize)
        writer.writeBits(eofCode, codeSize)
        writer.flush()
    }

    private class BitBlockWriter(private val out: OutputStream) {
        private val block = ByteArray(255)
        private var blockLen = 0
        private var bitBuf = 0
        private var bitCount = 0

        fun writeBits(code: Int, numBits: Int) {
            bitBuf = bitBuf or (code shl bitCount)
            bitCount += numBits
            while (bitCount >= 8) {
                emitByte(bitBuf and 0xFF)
                bitBuf = bitBuf ushr 8
                bitCount -= 8
            }
        }

        private fun emitByte(b: Int) {
            block[blockLen++] = b.toByte()
            if (blockLen == 255) {
                out.write(255)
                out.write(block, 0, 255)
                blockLen = 0
            }
        }

        fun flush() {
            if (bitCount > 0) {
                emitByte(bitBuf and 0xFF)
                bitBuf = 0
                bitCount = 0
            }
            if (blockLen > 0) {
                out.write(blockLen)
                out.write(block, 0, blockLen)
                blockLen = 0
            }
        }
    }
}
