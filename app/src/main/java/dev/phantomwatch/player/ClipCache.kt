package dev.phantomwatch.player

import android.content.Context
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import java.io.File

// feed clips churn signed urls, own budget keeps that eviction off the trailer cache
object ClipCache {
    private var cache: SimpleCache? = null

    @Synchronized
    private fun get(ctx: Context): SimpleCache = cache ?: SimpleCache(
        File(ctx.applicationContext.cacheDir, "clip-cache"),
        LeastRecentlyUsedCacheEvictor(60L * 1024 * 1024),
        StandaloneDatabaseProvider(ctx.applicationContext),
    ).also { cache = it }

    fun dataSource(ctx: Context): DataSource.Factory = CacheDataSource.Factory()
        .setCache(get(ctx))
        .setUpstreamDataSourceFactory(DefaultDataSource.Factory(ctx))
        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
}
