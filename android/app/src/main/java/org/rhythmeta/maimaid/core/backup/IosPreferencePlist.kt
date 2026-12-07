package org.rhythmeta.maimaid.core.backup

import com.google.protobuf.ByteString

/** Reads the one-entry binary plist ("value" mapped to a scalar) used in iOS v1 backups. */
internal class IosPreferencePlist(private val bytes: ByteString) {
    private val trailer = bytes.size() - 32
    private val offsetWidth: Int
    private val referenceWidth: Int
    private val objectCount: Int
    private val offsets: Int
    private val valueOffset: Int

    init {
        require(trailer >= 8 && bytes.substring(0, 8).toStringUtf8() == "bplist00")
        offsetWidth = byte(trailer + 6)
        referenceWidth = byte(trailer + 7)
        objectCount = index(trailer + 8, 8, bytes.size())
        val root = index(trailer + 16, 8, bytes.size())
        offsets = index(trailer + 24, 8, bytes.size())
        require(offsetWidth in 1..8 && referenceWidth in 1..8 && offsets in 8..trailer)
        require(objectCount in 1..(trailer - offsets) / offsetWidth)
        val dictionary = objectOffset(root)
        require(byte(dictionary) == 0xd1)
        val key = index(dictionary + 1, referenceWidth, offsets)
        require(stringAt(objectOffset(key)) == "value")
        valueOffset = objectOffset(index(dictionary + 1 + referenceWidth, referenceWidth, offsets))
    }

    fun bool(): Boolean = when (byte(valueOffset)) {
        0x08 -> false
        0x09 -> true
        else -> throw IllegalArgumentException("Invalid plist boolean.")
    }

    fun int(): Long = number(valueOffset + 1, integerWidth(byte(valueOffset)), offsets)

    fun string(): String = stringAt(valueOffset)

    fun data(): String {
        require(byte(valueOffset) shr 4 == 4)
        return payload(valueOffset).toStringUtf8()
    }

    private fun stringAt(offset: Int): String = when (byte(offset) shr 4) {
        5 -> payload(offset).toStringUtf8()
        6 -> payload(offset, unitWidth = 2).toString(Charsets.UTF_16BE)
        else -> throw IllegalArgumentException("Invalid plist string.")
    }

    private fun payload(offset: Int, unitWidth: Int = 1): ByteString {
        var start = offset + 1
        var count = byte(offset) and 0x0f
        if (count == 0x0f) {
            require(start < offsets)
            val width = integerWidth(byte(start++))
            count = index(start, width, offsets)
            start += width
        }
        require(count <= (offsets - start) / unitWidth)
        return bytes.substring(start, start + count * unitWidth)
    }

    private fun objectOffset(reference: Int): Int {
        require(reference in 0 until objectCount)
        return index(offsets + reference * offsetWidth, offsetWidth, trailer).also { require(it in 8 until offsets) }
    }

    private fun integerWidth(marker: Int): Int {
        require(marker in 0x10..0x13)
        return 1 shl (marker and 0x0f)
    }

    private fun index(start: Int, width: Int, end: Int): Int = number(start, width, end).let {
        require(it in 0..Int.MAX_VALUE)
        it.toInt()
    }

    private fun number(start: Int, width: Int, end: Int): Long {
        require(width in 1..8 && start <= end - width)
        var value = 0L
        for (offset in start until start + width) value = (value shl 8) or byte(offset).toLong()
        return value
    }

    private fun byte(offset: Int): Int = bytes.byteAt(offset).toInt() and 0xff
}
