package com.example.audio

import android.content.Context
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.charset.Charset

/**
 * Pure-Kotlin safe ID3v2.3 / ID3v2.4 writer.
 * Updates TIT2 (Title), TPE1 (Artist), and TALB (Album) in UTF-16 while
 * preserving embedded APIC (cover art) and all other ID3 frames verbatim.
 */
object Id3TagWriter {

    private val UTF16_WITH_BOM = Charset.forName("UTF-16")

    fun writeTagsToUri(
        context: Context,
        uri: Uri,
        filePath: String,
        title: String,
        artist: String,
        album: String
    ): Boolean {
        // First try direct File if writable, otherwise ParcelFileDescriptor via ContentResolver
        val directFile = filePath.takeIf { it.isNotBlank() }?.let { File(it) }
        if (directFile != null && directFile.exists() && directFile.canWrite()) {
            return runCatching { writeTagsToFile(directFile, title, artist, album) }.getOrDefault(false)
        }

        return runCatching {
            val originalBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return false
            val updatedBytes = rewriteMp3BytesWithId3(originalBytes, title, artist, album)
                ?: return false
            context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                out.write(updatedBytes)
                out.flush()
                true
            } ?: false
        }.getOrDefault(false)
    }

    fun writeTagsToFile(file: File, title: String, artist: String, album: String): Boolean {
        if (!file.exists() || !file.canWrite()) return false
        val originalBytes = file.readBytes()
        val updated = rewriteMp3BytesWithId3(originalBytes, title, artist, album) ?: return false
        val temp = File(file.parentFile, "${file.name}.tmp")
        temp.writeBytes(updated)
        if (!temp.renameTo(file)) {
            RandomAccessFile(file, "rw").use { raf ->
                raf.setLength(0)
                raf.write(updated)
            }
            temp.delete()
        }
        return true
    }

    fun rewriteMp3BytesWithId3(
        bytes: ByteArray,
        title: String,
        artist: String,
        album: String
    ): ByteArray? {
        if (bytes.size < 10) return null

        val preservedFrames = mutableListOf<Pair<String, ByteArray>>()
        var audioStartOffset = 0
        var majorVersion = 3

        val hasId3v2 = bytes[0] == 'I'.code.toByte() &&
            bytes[1] == 'D'.code.toByte() &&
            bytes[2] == '3'.code.toByte()

        if (hasId3v2) {
            majorVersion = bytes[3].toInt() and 0xFF
            val flags = bytes[5].toInt() and 0xFF
            val tagSize = decodeSyncSafeInt(bytes, 6)
            audioStartOffset = (10 + tagSize).coerceAtMost(bytes.size)

            var pos = 10
            // Skip extended header if present
            if ((flags and 0x40) != 0 && pos + 4 <= audioStartOffset) {
                val extSize = if (majorVersion >= 4) decodeSyncSafeInt(bytes, pos) else decodeBigEndianInt(bytes, pos)
                pos += extSize
            }

            while (pos + 10 <= audioStartOffset) {
                if (bytes[pos].toInt() == 0) break // padding
                val frameId = String(bytes, pos, 4, Charsets.ISO_8859_1)
                if (!frameId.all { it.isLetterOrDigit() }) break
                val frameSize = if (majorVersion >= 4) {
                    decodeSyncSafeInt(bytes, pos + 4)
                } else {
                    decodeBigEndianInt(bytes, pos + 4)
                }
                if (frameSize <= 0 || pos + 10 + frameSize > audioStartOffset) break

                // Preserve APIC (cover art) and all frames other than TIT2/TPE1/TALB
                if (frameId !in setOf("TIT2", "TPE1", "TALB")) {
                    val frameBytes = bytes.copyOfRange(pos, pos + 10 + frameSize)
                    preservedFrames += frameId to frameBytes
                }
                pos += 10 + frameSize
            }
        }

        val targetVersion = if (majorVersion == 4) 4 else 3
        val outFrames = ByteArrayOutputStream()
        outFrames.write(buildTextFrame("TIT2", title, targetVersion))
        outFrames.write(buildTextFrame("TPE1", artist, targetVersion))
        outFrames.write(buildTextFrame("TALB", album, targetVersion))
        for ((_, frameBytes) in preservedFrames) {
            if (targetVersion == majorVersion) {
                outFrames.write(frameBytes)
            } else {
                // Convert frame size header if version differs
                val idBytes = frameBytes.copyOfRange(0, 4)
                val bodySize = frameBytes.size - 10
                val sizeBytes = if (targetVersion == 4) encodeSyncSafeInt(bodySize) else encodeBigEndianInt(bodySize)
                outFrames.write(idBytes)
                outFrames.write(sizeBytes)
                outFrames.write(frameBytes, 8, 2)
                outFrames.write(frameBytes, 10, bodySize)
            }
        }

        val framesData = outFrames.toByteArray()
        val tagHeader = byteArrayOf(
            'I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(),
            targetVersion.toByte(), 0x00, 0x00
        ) + encodeSyncSafeInt(framesData.size)

        val result = ByteArrayOutputStream(tagHeader.size + framesData.size + (bytes.size - audioStartOffset))
        result.write(tagHeader)
        result.write(framesData)
        result.write(bytes, audioStartOffset, bytes.size - audioStartOffset)
        return result.toByteArray()
    }

    private fun buildTextFrame(frameId: String, value: String, id3MajorVersion: Int): ByteArray {
        val textBytes = value.toByteArray(UTF16_WITH_BOM)
        val payload = ByteArray(1 + textBytes.size)
        payload[0] = 0x01 // UTF-16 with BOM encoding byte
        System.arraycopy(textBytes, 0, payload, 1, textBytes.size)

        val sizeBytes = if (id3MajorVersion >= 4) {
            encodeSyncSafeInt(payload.size)
        } else {
            encodeBigEndianInt(payload.size)
        }
        return frameId.toByteArray(Charsets.ISO_8859_1) + sizeBytes + byteArrayOf(0x00, 0x00) + payload
    }

    private fun decodeSyncSafeInt(bytes: ByteArray, offset: Int): Int {
        return ((bytes[offset].toInt() and 0x7F) shl 21) or
            ((bytes[offset + 1].toInt() and 0x7F) shl 14) or
            ((bytes[offset + 2].toInt() and 0x7F) shl 7) or
            (bytes[offset + 3].toInt() and 0x7F)
    }

    private fun encodeSyncSafeInt(value: Int): ByteArray {
        return byteArrayOf(
            ((value shr 21) and 0x7F).toByte(),
            ((value shr 14) and 0x7F).toByte(),
            ((value shr 7) and 0x7F).toByte(),
            (value and 0x7F).toByte()
        )
    }

    private fun decodeBigEndianInt(bytes: ByteArray, offset: Int): Int {
        return ((bytes[offset].toInt() and 0xFF) shl 24) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
            (bytes[offset + 3].toInt() and 0xFF)
    }

    private fun encodeBigEndianInt(value: Int): ByteArray {
        return byteArrayOf(
            ((value shr 24) and 0xFF).toByte(),
            ((value shr 16) and 0xFF).toByte(),
            ((value shr 8) and 0xFF).toByte(),
            (value and 0xFF).toByte()
        )
    }
}
