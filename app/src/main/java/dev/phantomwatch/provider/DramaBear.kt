package dev.phantomwatch.provider

import dev.phantomwatch.core.AppLog
import dev.phantomwatch.core.Http
import java.io.IOException
import java.net.URI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray

object DramaBear {
    private const val BASE = "https://dramabear.app"
    private const val TTL_MS = 10 * 60_000L

    data class Drama(val id: Int, val title: String, val cover: String, val eps: Int)

    private val card = Regex(
        """<article class="card" data-id="(\d+)" data-eps="(\d+)">\s*<a href="/drama/([^"]+)">.*?src="([^"]+)".*?alt="([^"]*)""",
        RegexOption.DOT_MATCHES_ALL,
    )

    @Volatile
    private var at = 0L

    @Volatile
    private var list: List<Drama> = emptyList()

    suspend fun catalog(): List<Drama> = withContext(Dispatchers.IO) {
        if (list.isNotEmpty() && System.currentTimeMillis() - at < TTL_MS) return@withContext list
        val html = runCatching { text("$BASE/new") }.getOrElse {
            AppLog.d("dramabear catalog ${it.javaClass.simpleName}")
            return@withContext list
        }
        val parsed = card.findAll(html).mapNotNull { m ->
            val id = m.groupValues[1].toIntOrNull() ?: return@mapNotNull null
            val title = m.groupValues[5].ifBlank { m.groupValues[3].replace('-', ' ') }
            Drama(id, title, absolute(m.groupValues[4]), m.groupValues[2].toIntOrNull() ?: 0)
        }.distinctBy { it.id }.toList()
        if (parsed.isNotEmpty()) {
            list = parsed
            at = System.currentTimeMillis()
        }
        list
    }

    suspend fun episodes(id: Int): List<String> = withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray(text("$BASE/api/eps/$id"))
            val urls = arr.optJSONObject(0)?.optJSONArray("urls") ?: return@runCatching emptyList()
            (0 until urls.length()).map { absolute(urls.optString(it)) }.filter { it.startsWith("http") }
        }.getOrElse {
            AppLog.d("dramabear eps $id ${it.javaClass.simpleName}")
            emptyList()
        }
    }

    private fun absolute(u: String): String = if (u.startsWith("http")) u else URI(BASE).resolve(u).toString()

    private fun text(url: String): String {
        val req = Request.Builder().url(url).header("User-Agent", Http.UA).build()
        return Http.client.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw IOException("dramabear ${r.code}")
            r.body?.string().orEmpty()
        }
    }
}
