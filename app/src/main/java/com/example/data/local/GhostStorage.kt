package com.example.data.local

import android.content.Context
import com.example.data.GhostFrame
import com.example.data.GhostRunRecord
import java.io.File
import java.util.Locale

object GhostStorage {
    private fun fileForTrack(context: Context, trackId: String): File {
        val safeId = trackId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return File(context.filesDir, "ghost_best_$safeId.dat")
    }

    fun saveBestGhost(context: Context, record: GhostRunRecord) {
        if (record.frames.isEmpty()) return
        try {
            val file = fileForTrack(context, record.trackId)
            val sb = StringBuilder(record.frames.size * 28)
            sb.append(record.trackId).append('|')
                .append(record.chassisId).append('|')
                .append(record.wheelId).append('|')
                .append(record.paintHex).append('|')
                .append(record.distanceMeters).append('\n')
            for (f in record.frames) {
                sb.append(String.format(Locale.US, "%.2f,%.2f,%.2f,%.3f\n", f.tSec, f.x, f.y, f.angle))
            }
            file.writeText(sb.toString())
        } catch (_: Throwable) {
        }
    }

    fun loadBestGhost(context: Context, trackId: String): GhostRunRecord? {
        return try {
            val file = fileForTrack(context, trackId)
            if (!file.exists()) return null
            val lines = file.readLines()
            if (lines.size < 2) return null
            val header = lines.first().split('|')
            if (header.size < 5) return null
            val frames = ArrayList<GhostFrame>(lines.size - 1)
            for (i in 1 until lines.size) {
                val parts = lines[i].split(',')
                if (parts.size == 4) {
                    val t = parts[0].toFloatOrNull()
                    val x = parts[1].toFloatOrNull()
                    val y = parts[2].toFloatOrNull()
                    val a = parts[3].toFloatOrNull()
                    if (t != null && x != null && y != null && a != null) {
                        frames.add(GhostFrame(t, x, y, a))
                    }
                }
            }
            if (frames.isEmpty()) return null
            GhostRunRecord(
                trackId = header[0],
                chassisId = header[1],
                wheelId = header[2],
                paintHex = header[3],
                distanceMeters = header[4].toLongOrNull() ?: 0L,
                frames = frames
            )
        } catch (_: Throwable) {
            null
        }
    }
}
