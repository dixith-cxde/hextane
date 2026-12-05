package dev.hextane.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.security.MessageDigest

class SourceException(message: String) : IOException(message)

/**
 * Plain HTTP GET for release APIs, no keys or accounts.
 *
 * Answers are kept with their ETag; asking again sends If-None-Match, and an unchanged answer
 * comes back as "304 Not Modified" with no body. GitHub doesn't count those against the
 * 60-requests-an-hour limit for anonymous clients, so checking often stays cheap.
 */
object Http {
    const val USER_AGENT = "Hextane-Android"
    private lateinit var cacheDir: File

    fun init(context: Context) {
        cacheDir = File(context.cacheDir, "http").apply { mkdirs() }
    }

    suspend fun get(url: String, accept: String = "application/json", cache: Boolean = true): String =
        withContext(Dispatchers.IO) {
            val key = sha1(url)
            val body = File(cacheDir, "$key.body")
            val tag = File(cacheDir, "$key.etag")
            val conn = open(url).apply {
                setRequestProperty("Accept", accept)
                if (cache && body.exists() && tag.exists()) setRequestProperty("If-None-Match", tag.readText())
            }
            try {
                val code = respond(conn)
                when {
                    code == HttpURLConnection.HTTP_NOT_MODIFIED && body.exists() -> body.readText()
                    code in 200..299 -> conn.inputStream.bufferedReader().use { it.readText() }.also { text ->
                        val etag = conn.getHeaderField("ETag")
                        if (cache && etag != null) { body.writeText(text); tag.writeText(etag) }
                    }
                    code == 404 -> throw SourceException("Not found. Is the repository public?")
                    code == 401 -> throw SourceException("This repository is private")
                    code == 403 || code == 429 -> throw SourceException(
                        if (url.contains("api.github.com")) "GitHub's hourly limit reached. Try again later."
                        else "The server refused the request ($code)",
                    )
                    else -> throw SourceException("Server answered $code")
                }
            } finally {
                conn.disconnect()
            }
        }

    /** Raw bytes (icons). Null on any failure: icons are a nice-to-have. */
    suspend fun bytes(url: String, max: Int = 2_000_000): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = open(url)
            try {
                if (conn.responseCode != 200) return@runCatching null
                if (conn.contentLengthLong > max) return@runCatching null
                conn.inputStream.use { it.readBytes() }.takeIf { it.size <= max }
            } finally { conn.disconnect() }
        }.getOrNull()
    }

    fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 20_000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", USER_AGENT)
    }

    private fun respond(conn: HttpURLConnection): Int = try {
        conn.responseCode
    } catch (e: UnknownHostException) {
        throw SourceException("No internet connection")
    } catch (e: ConnectException) {
        throw SourceException("Couldn't reach ${conn.url.host}")
    } catch (e: SocketTimeoutException) {
        throw SourceException("${conn.url.host} took too long to answer")
    }

    private fun sha1(s: String): String =
        MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
}
