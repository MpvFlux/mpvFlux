package app.marlboroadvance.mpvex.ui.preferences

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import app.marlboroadvance.mpvex.domain.thumbnail.ThumbnailRepository
import app.marlboroadvance.mpvex.utils.storage.CacheSizeUtils
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

/** What the app keeps on disk besides the videos, in bytes. */
data class CacheUsage(
    val thumbnails: Long,
    val fonts: Long,
    val config: Long,
    val temporary: Long,
) {
    val total: Long get() = thumbnails + fonts + config + temporary

    companion object {
        fun fontsDir(context: Context) = File(context.filesDir, "fonts")

        fun configFile(context: Context) = File(context.filesDir, "mpv.conf")

        /** Walks the cache folders, so call it off the main thread. */
        fun measure(context: Context, thumbnails: ThumbnailRepository) = CacheUsage(
            thumbnails = thumbnails.getDiskCacheBytes(),
            fonts = CacheSizeUtils.dirSizeBytes(fontsDir(context)),
            config = CacheSizeUtils.fileSizeBytes(configFile(context)),
            temporary = CacheSizeUtils.dirSizeBytes(context.cacheDir),
        )
    }
}

/** Current cache sizes, null while they are being measured. Measured again when [key] changes. */
@Composable
fun rememberCacheUsage(key: Any?): State<CacheUsage?> {
    val context = LocalContext.current.applicationContext
    val thumbnails = koinInject<ThumbnailRepository>()
    return produceState<CacheUsage?>(initialValue = null, key) {
        value = withContext(Dispatchers.IO) { CacheUsage.measure(context, thumbnails) }
    }
}
