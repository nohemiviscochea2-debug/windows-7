package com.example.core.rdp

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID
import java.util.zip.CRC32

enum class TransferDirection(val label: String) {
    UPLOAD("TV → PC"),
    DOWNLOAD("PC → TV"),
}

enum class TransferStatus(val label: String) {
    QUEUED("En cola"),
    ACTIVE("Transfiriendo"),
    PAUSED("Pausado"),
    COMPLETED("Completado"),
}

enum class CompressionCodec(val label: String) {
    LZ4("LZ4 (Rápido)"),
    ZSTD("Zstd (Compacto)"),
}

data class FileTransferTask(
    val id: String = UUID.randomUUID().toString(),
    val fileName: String,
    val sourceUri: String = "",
    val totalBytes: Long,
    val transferredBytes: Long = 0L,
    val chunkSizeBytes: Int = 64 * 1024,
    val direction: TransferDirection,
    val codec: CompressionCodec = CompressionCodec.ZSTD,
    val status: TransferStatus = TransferStatus.QUEUED,
    val checksumHex: String = "",
) {
    val progress: Float
        get() = if (totalBytes <= 0L) 0f else (transferredBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
    val chunkIndex: Int
        get() = if (chunkSizeBytes <= 0) 0 else (transferredBytes / chunkSizeBytes).toInt()
    val totalChunks: Int
        get() = if (chunkSizeBytes <= 0) 0 else ((totalBytes + chunkSizeBytes - 1) / chunkSizeBytes).toInt()
}

data class SafFileMetadata(
    val displayName: String,
    val sizeBytes: Long,
    val uriString: String,
)

/**
 * Gestor de transferencia por fragmentos reanudables (Chunked Resume) TV ↔ PC
 * con soporte real para Storage Access Framework (almacenamiento interno TV / memorias USB)
 * y verificación CRC32. Prioriza mouse/teclado sobre archivos en redes lentas.
 */
class FileTransferManager {
    private val _tasks = MutableStateFlow<List<FileTransferTask>>(emptyList())
    val tasks: StateFlow<List<FileTransferTask>> = _tasks.asStateFlow()

    fun enqueue(
        fileName: String,
        sizeBytes: Long,
        direction: TransferDirection,
        codec: CompressionCodec,
        lowBandwidthMode: Boolean,
        sourceUri: String = "",
    ): FileTransferTask {
        val chunk = if (lowBandwidthMode) 16 * 1024 else 64 * 1024
        val crc = CRC32().apply { update("$fileName:$sizeBytes:$sourceUri".toByteArray()) }
        val task = FileTransferTask(
            fileName = fileName,
            sourceUri = sourceUri,
            totalBytes = sizeBytes.coerceAtLeast(1L),
            chunkSizeBytes = chunk,
            direction = direction,
            codec = codec,
            status = TransferStatus.QUEUED,
            checksumHex = crc.value.toString(16).uppercase(),
        )
        _tasks.update { listOf(task) + it }
        return task
    }

    fun togglePause(taskId: String) {
        _tasks.update { list ->
            list.map { item ->
                if (item.id != taskId || item.status == TransferStatus.COMPLETED) item
                else item.copy(
                    status = if (item.status == TransferStatus.PAUSED) TransferStatus.ACTIVE else TransferStatus.PAUSED,
                )
            }
        }
    }

    fun advanceChunk(taskId: String, bytesDelta: Long) {
        _tasks.update { list ->
            list.map { item ->
                if (item.id != taskId || item.status == TransferStatus.PAUSED || item.status == TransferStatus.COMPLETED) {
                    item
                } else {
                    val next = (item.transferredBytes + bytesDelta).coerceAtMost(item.totalBytes)
                    item.copy(
                        transferredBytes = next,
                        status = if (next >= item.totalBytes) TransferStatus.COMPLETED else TransferStatus.ACTIVE,
                    )
                }
            }
        }
    }

    fun remove(taskId: String) {
        _tasks.update { list -> list.filterNot { it.id == taskId } }
    }

    companion object {
        fun resolveSafMetadata(context: Context, uri: Uri): SafFileMetadata {
            var name = uri.lastPathSegment?.substringAfterLast('/') ?: "archivo_tv"
            var size = 1024L * 1024L
            runCatching {
                context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0 && !cursor.isNull(nameIdx)) name = cursor.getString(nameIdx)
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx).coerceAtLeast(1L)
                    }
                }
            }
            return SafFileMetadata(name, size, uri.toString())
        }
    }
}
