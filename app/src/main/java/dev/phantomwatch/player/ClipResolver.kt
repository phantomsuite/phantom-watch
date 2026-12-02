package dev.phantomwatch.player

import dev.phantomwatch.provider.DramaBear
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

object ClipResolver {
    private const val TTL_MS = 10 * 60_000L

    private val gate = Semaphore(3)
    private val memo = ConcurrentHashMap<Int, Pair<Long, List<String>>>()

    private fun fresh(id: Int): List<String>? = memo[id]?.let { (at, urls) ->
        urls.takeIf { System.currentTimeMillis() - at < TTL_MS }
    }

    suspend fun urls(dramaId: Int): List<String> {
        fresh(dramaId)?.let { return it }
        return gate.withPermit {
            fresh(dramaId) ?: DramaBear.episodes(dramaId)
                .takeIf { it.isNotEmpty() }
                ?.also { memo[dramaId] = System.currentTimeMillis() to it }
                .orEmpty()
        }
    }

    suspend fun episode(dramaId: Int, n: Int): String? = urls(dramaId).getOrNull(n - 1)
}
