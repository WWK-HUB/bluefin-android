package com.wwkhub.bluefin.update

import java.io.File
import java.io.IOException
import java.io.InterruptedIOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.security.MessageDigest

/**
 * Streaming APK download with a running SHA-256, a hard size cap and cooperative
 * cancellation. Plain java.net so the failure matrix runs as a JVM unit test.
 */
internal class UpdateDownloader(
    private val allowInsecureLan: Boolean = false,
    private val readTimeoutMs: Int = 15_000,
) {
    sealed class Result {
        data class Done(val sha256: String, val bytes: Long) : Result()
        data class Failed(val reason: String) : Result()
        object Cancelled : Result()
    }

    @Volatile
    var cancelled: Boolean = false
        private set

    @Volatile
    private var activeConnection: HttpURLConnection? = null

    fun cancel() {
        cancelled = true
        val connection = activeConnection ?: return
        // Closing a blocked socket may itself wait on transport I/O.
        Thread({ runCatching { connection.disconnect() } }, "bluefin-update-disconnect").apply {
            isDaemon = true
            start()
        }
    }

    fun download(url: String, target: File, onProgress: (Long, Long?) -> Unit): Result {
        target.parentFile?.mkdirs()
        var connection: HttpURLConnection? = null
        var completed = false
        var written = 0L
        try {
            if (cancelled) return Result.Cancelled
            connection = UpdateHttp.open(url, allowInsecureLan, 10_000, readTimeoutMs) {
                activeConnection = it
                if (cancelled) throw InterruptedIOException("Update download cancelled")
            }
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) return Result.Failed("HTTP $code")
            val total = connection.contentLengthLong.takeIf { it > 0 }
            if (total != null && total > UpdatePolicy.MAX_APK_BYTES) return Result.Failed("TOO_LARGE")
            val digest = MessageDigest.getInstance("SHA-256")
            connection.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        if (cancelled) return Result.Cancelled
                        val read = input.read(buffer)
                        if (cancelled) return Result.Cancelled
                        if (read < 0) break
                        written += read
                        if (written > UpdatePolicy.MAX_APK_BYTES) return Result.Failed("TOO_LARGE")
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                        onProgress(written, total)
                    }
                }
            }
            if (total != null && written != total) {
                return Result.Failed("下载长度不完整")
            }
            completed = true
            return Result.Done(digest.digest().joinToString("") { "%02x".format(it) }, written)
        } catch (_: SocketTimeoutException) {
            return if (cancelled) Result.Cancelled else Result.Failed(TIMEOUT_REASON)
        } catch (error: IOException) {
            return if (cancelled) Result.Cancelled else Result.Failed(error.message ?: "无法读取下载内容")
        } finally {
            activeConnection = null
            if (!completed) target.delete()
            connection?.disconnect()
        }
    }

    companion object {
        const val TIMEOUT_REASON = "长时间未收到安装包数据，请检查下载源的网络连接"
    }
}
