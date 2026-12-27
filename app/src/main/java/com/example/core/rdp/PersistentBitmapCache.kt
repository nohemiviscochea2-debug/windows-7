package com.example.core.rdp

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

data class BitmapCacheStats(
    val usedBytes: Long = 0L,
    val maxQuotaMb: Int = 512,
    val entryCount: Int = 0,
    val cacheHits: Long = 0L,
    val cacheMisses: Long = 0L,
) {
    val usedMb: Float get() = usedBytes / (1024f * 1024f)
    val hitRatePercent: Int
        get() {
            val total = cacheHits + cacheMisses
            return if (total == 0L) 0 else ((cacheHits * 100L) / total).toInt()
        }
}

/**
 * Caché persistente en disco para bitmaps/íconos/bloques estáticos de Windows.
 * Evita re-descargar recursos repetidos tras reconexiones o cambios de ventana.
 */
class PersistentBitmapCache(context: Context) {

    private val cacheDir = File(context.cacheDir, "rdp_bitmap_cache").apply { mkdirs() }
    private val _stats = MutableStateFlow(BitmapCacheStats())
    val stats: StateFlow<BitmapCacheStats> = _stats.asStateFlow()

    @Volatile
    private var maxQuotaBytes: Long = 512L * 1024L * 1024L
    private var hits = 0L
    private var misses = 0L

    fun setQuotaMb(quotaMb: Int) {
        val clamped = quotaMb.coerceIn(200, 2048)
        maxQuotaBytes = clamped * 1024L * 1024L
        evictIfNeeded()
        refreshStats()
    }

    suspend fun putBlock(key: String, data: ByteArray) = withContext(Dispatchers.IO) {
        val target = File(cacheDir, sanitizeKey(key))
        runCatching {
            target.writeBytes(data)
            evictIfNeeded()
        }
        refreshStats()
    }

    suspend fun getBlock(key: String): ByteArray? = withContext(Dispatchers.IO) {
        val target = File(cacheDir, sanitizeKey(key))
        if (target.exists() && target.isFile) {
            hits++
            target.setLastModified(System.currentTimeMillis())
            refreshStats()
            runCatching { target.readBytes() }.getOrNull()
        } else {
            misses++
            refreshStats()
            null
        }
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        cacheDir.listFiles()?.forEach { it.delete() }
        hits = 0L
        misses = 0L
        refreshStats()
    }

    fun refreshStats() {
        val files = cacheDir.listFiles()?.filter { it.isFile }.orEmpty()
        val totalBytes = files.sumOf { it.length() }
        _stats.value = BitmapCacheStats(
            usedBytes = totalBytes,
            maxQuotaMb = (maxQuotaBytes / (1024L * 1024L)).toInt(),
            entryCount = files.size,
            cacheHits = hits,
            cacheMisses = misses,
        )
    }

    private fun evictIfNeeded() {
        val files = cacheDir.listFiles()?.filter { it.isFile }?.sortedBy { it.lastModified() }?.toMutableList()
            ?: return
        var total = files.sumOf { it.length() }
        while (total > maxQuotaBytes && files.isNotEmpty()) {
            val oldest = files.removeAt(0)
            total -= oldest.length()
            oldest.delete()
        }
    }

    private fun sanitizeKey(raw: String): String =
        raw.replace(Regex("[^A-Za-z0-9_.-]"), "_").take(96)
}
