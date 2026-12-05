package dev.hextane.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class RepoResult(
    val fullName: String,
    val name: String,
    val description: String?,
    val url: String,
    val stars: Int,
)

class GitHubException(message: String) : IOException(message)

/** Minimal unauthenticated GitHub REST client (60 requests/hour per IP). */
object GitHubApi {
    private const val BASE = "https://api.github.com"

    suspend fun searchRepositories(query: String): List<RepoResult> {
        val q = URLEncoder.encode("$query android in:name,description,topics fork:false", "UTF-8")
        val json = JSONObject(get("$BASE/search/repositories?q=$q&sort=stars&per_page=30"))
        return parse(json.getJSONArray("items"))
    }

    suspend fun starredBy(user: String): List<RepoResult> {
        val name = URLEncoder.encode(user.trim().removePrefix("@"), "UTF-8")
        return parse(JSONArray(get("$BASE/users/$name/starred?per_page=100")))
    }

    private fun parse(array: JSONArray): List<RepoResult> = (0 until array.length()).map { i ->
        val repo = array.getJSONObject(i)
        RepoResult(
            fullName = repo.getString("full_name"),
            name = repo.getString("name"),
            description = repo.optString("description").takeIf { it.isNotBlank() && it != "null" },
            url = repo.getString("html_url"),
            stars = repo.optInt("stargazers_count"),
        )
    }

    private suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Hextane-Android")
        }
        try {
            val code = try {
                connection.responseCode
            } catch (e: UnknownHostException) {
                throw GitHubException("No internet connection")
            } catch (e: ConnectException) {
                throw GitHubException("No internet connection")
            } catch (e: SocketTimeoutException) {
                throw GitHubException("GitHub took too long to answer. Try again.")
            }
            when (code) {
                in 200..299 -> connection.inputStream.bufferedReader().use { it.readText() }
                404 -> throw GitHubException("No GitHub user or repository found")
                403, 429 -> throw GitHubException("GitHub rate limit reached. Try again in a while.")
                else -> throw GitHubException("GitHub returned an error ($code)")
            }
        } finally {
            connection.disconnect()
        }
    }
}
