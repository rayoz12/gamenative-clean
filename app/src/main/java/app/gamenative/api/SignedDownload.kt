package app.gamenative.api

import app.gamenative.utils.executeCancellable
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InterruptedIOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber

/** Downloads from signed, short-lived URLs; shared by shader-cache downloads. */
object SignedDownload {
    private const val TAG = "SignedDownload"
    private const val TRANSFER_BUFFER = 256 * 1024

    private val transferClient by lazy {
        GameNativeApi.httpClient.newBuilder()
            .callTimeout(0, TimeUnit.MILLISECONDS)
            .readTimeout(5, TimeUnit.MINUTES)
            .writeTimeout(5, TimeUnit.MINUTES)
            .build()
    }

    private fun logFailure(name: String, e: Exception) {
        Timber.tag(TAG).w(e, "%s failed", name)
    }

    suspend fun downloadSigned(
        url: String,
        destination: File,
        maxBytes: Long = Long.MAX_VALUE,
        client: OkHttpClient = transferClient,
        onProgress: ((Float) -> Unit)? = null,
    ): ApiResult<String> = withContext(Dispatchers.IO) {
        if (!url.startsWith("https://")) return@withContext ApiResult.HttpError(400, "bad_url")
        try {
            destination.parentFile?.mkdirs()
            val job = coroutineContext.job
            val request = Request.Builder().url(url).get().build()
            val result: Pair<String?, Int> = client.newCall(request).executeCancellable { response ->
                if (!response.isSuccessful) return@executeCancellable null to response.code
                val total = response.body.contentLength()
                if (total > maxBytes) throw IOException("download of $total bytes exceeds $maxBytes")
                val digest = MessageDigest.getInstance("SHA-256")
                response.body.byteStream().use { input ->
                    destination.outputStream().use { output ->
                        val buffer = ByteArray(TRANSFER_BUFFER)
                        var read = 0L
                        while (true) {
                            if (!job.isActive) throw InterruptedIOException("cancelled")
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            digest.update(buffer, 0, count)
                            read += count
                            if (read > maxBytes) throw IOException("download exceeds $maxBytes bytes")
                            if (total > 0) onProgress?.invoke((read.toFloat() / total).coerceIn(0f, 1f))
                        }
                    }
                }
                digest.digest().joinToString("") { "%02x".format(it) } to response.code
            }
            val hash = result.first
            if (hash == null) {
                destination.delete()
                Timber.tag(TAG).w("signed download HTTP ${result.second}")
                return@withContext ApiResult.HttpError(result.second, "")
            }
            ApiResult.Success(hash)
        } catch (e: CancellationException) {
            destination.delete()
            throw e
        } catch (e: Exception) {
            destination.delete()
            coroutineContext.ensureActive()
            logFailure("signed download", e)
            ApiResult.NetworkError(e)
        }
    }

    /**
     * Appends the bytes of [url] from [offset] on to [destination], which holds the bytes before them; [maxBytes] is
     * the most it may add. Answers the number of bytes added. On failure [destination] is left as far as it got.
     */
    suspend fun downloadSignedTail(
        url: String,
        destination: File,
        offset: Long,
        maxBytes: Long,
        client: OkHttpClient = transferClient,
    ): ApiResult<Long> = withContext(Dispatchers.IO) {
        if (!url.startsWith("https://")) return@withContext ApiResult.HttpError(400, "bad_url")
        try {
            val job = coroutineContext.job
            val request = Request.Builder().url(url).header("Range", "bytes=$offset-").get().build()
            val result: Pair<Long?, Int> = client.newCall(request).executeCancellable { response ->
                // A 200 is the whole object: the server did not honor the range.
                val ranged = response.code == 206 && response.header("Content-Range").orEmpty().startsWith("bytes $offset-")
                if (!ranged) return@executeCancellable null to response.code
                response.body.byteStream().use { input ->
                    FileOutputStream(destination, true).use { output ->
                        val buffer = ByteArray(TRANSFER_BUFFER)
                        var read = 0L
                        while (true) {
                            if (!job.isActive) throw InterruptedIOException("cancelled")
                            val count = input.read(buffer)
                            if (count < 0) break
                            read += count
                            if (read > maxBytes) throw IOException("download exceeds $maxBytes bytes")
                            output.write(buffer, 0, count)
                        }
                        read to response.code
                    }
                }
            }
            val added = result.first
            if (added == null) {
                Timber.tag(TAG).w("signed range download HTTP ${result.second}")
                return@withContext ApiResult.HttpError(result.second, "")
            }
            ApiResult.Success(added)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            coroutineContext.ensureActive()
            logFailure("signed range download", e)
            ApiResult.NetworkError(e)
        }
    }
}
