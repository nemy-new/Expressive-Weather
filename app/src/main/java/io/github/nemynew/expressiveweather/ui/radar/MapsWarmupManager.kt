package io.github.nemynew.expressiveweather.ui.radar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.util.Log
import android.util.LruCache
import androidx.compose.runtime.withFrameNanos
import com.google.android.gms.dynamite.DynamiteModule
import com.google.android.gms.maps.MapsInitializer
import io.github.nemynew.expressiveweather.data.local.LocationKeyNormalizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

/**
 * キャッシュ済み Google Maps ベース地図スナップショットと、その正確な地理座標境界 (LatLngBounds)。
 * 境界座標を一緒に保持することで、MapView を再起動せずに最新雨雲タイルをサブピクセル精度で重畳できる。
 */
data class CachedGoogleMapSnapshot(
    val bitmap: Bitmap,
    val south: Double,
    val north: Double,
    val west: Double,
    val east: Double,
    val zoom: Float
)

/**
 * Google Maps SDK の段階的ノンブロッキング初期化＆全地域対応ベース地図スナップショットキャッシュマネージャー。
 *
 * 1. Dynamite モジュール（com.google.android.gms.maps_core_dynamite）の APK/Dex I/O を
 *    バックグラウンドスレッド（Dispatchers.IO）へ先行逃がし。
 * 2. MapsInitializer.initialize(..., Renderer.LATEST, callback) をアイドルフレームで 1 回だけ実行し、
 *    OnMapsSdkInitializedCallback 完了と短いインターバルを挟んでから MapView.onCreate() を許可することで、
 *    同一フレーム連続呼び出しによる ClientParamsBlocking（30+ フレーム落ち）を大幅に軽減する。
 * 3. 本物の Google Maps ベース地図スナップショット＋地理境界を WebP + メタデータで 7 日間永続キャッシュし、
 *    2回目以降の起動・スクロール時は MapView 自体を一切起動せず 5ms 未満で即時表示する。
 */
object MapsWarmupManager {
    private const val TAG = "MapsWarmupManager"
    private const val SNAPSHOT_DIR_NAME = "radar_gmap_snapshots_v2"
    private const val SNAPSHOT_TTL_MS = 7L * 24L * 60L * 60L * 1000L
    private const val MAX_DISK_SNAPSHOTS = 16
    private const val MAPS_DYNAMITE_MODULE_ID = "com.google.android.gms.maps_core_dynamite"

    private val dynamitePrewarmStarted = AtomicBoolean(false)
    private val sdkInitStarted = AtomicBoolean(false)

    @Volatile
    private var sdkInitializedDeferred: CompletableDeferred<Boolean> = CompletableDeferred()

    @Volatile
    private var hasCompletedClientParamsSettle: Boolean = false

    private val snapshotMemoryCache = object : LruCache<String, CachedGoogleMapSnapshot>(10 * 1024) {
        override fun sizeOf(key: String, value: CachedGoogleMapSnapshot): Int =
            (value.bitmap.allocationByteCount / 1024).coerceAtLeast(1)
    }

    /**
     * Dynamite モジュールのディスク・Binder 読み込みをバックグラウンドスレッドで先行ウォームアップする。
     */
    suspend fun prewarmDynamiteInBackground(context: Context) {
        if (!dynamitePrewarmStarted.compareAndSet(false, true)) return
        val appCtx = context.applicationContext
        withContext(Dispatchers.IO) {
            try {
                DynamiteModule.load(
                    appCtx,
                    DynamiteModule.PREFER_REMOTE,
                    MAPS_DYNAMITE_MODULE_ID
                )
            } catch (ce: CancellationException) {
                dynamitePrewarmStarted.set(false)
                throw ce
            } catch (t: Throwable) {
                Log.d(TAG, "Optional Dynamite prewarm skipped: ${t.message}")
            }
        }
    }

    /**
     * MapView.onCreate() を呼ぶ前に、Dynamite 先行ロード -> MapsInitializer 初期化 ->
     * ClientParameters 非同期反映の短い待機をフレーム分散して完了させる。
     */
    suspend fun awaitReadyForMapView(
        context: Context,
        settleAfterInitMs: Long = 240L
    ) {
        if (hasCompletedClientParamsSettle) return
        val appCtx = context.applicationContext

        // Stage 1: IO スレッドで Dynamite モジュールのファイル読み込みを先行完了
        prewarmDynamiteInBackground(appCtx)

        // Stage 2: メインスレッドの次フレームで MapsInitializer を 1 回だけ実行
        val deferred = sdkInitializedDeferred
        if (sdkInitStarted.compareAndSet(false, true)) {
            withContext(Dispatchers.Main.immediate) {
                withFrameNanos { }
                try {
                    MapsInitializer.initialize(
                        appCtx,
                        MapsInitializer.Renderer.LATEST
                    ) {
                        deferred.complete(true)
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "MapsInitializer.initialize failed: ${t.message}")
                    sdkInitStarted.set(false)
                    deferred.complete(false)
                }
            }
        }

        val ok = withTimeoutOrNull(1_500L) { deferred.await() } ?: false

        // Stage 3: ClientParameters の非同期ロード完了を別フレームで待ってから MapView.onCreate() を許可
        if (ok && !hasCompletedClientParamsSettle) {
            if (settleAfterInitMs > 0L) {
                delay(settleAfterInitMs)
            }
            withContext(Dispatchers.Main.immediate) {
                withFrameNanos { }
            }
            hasCompletedClientParamsSettle = true
        }
    }

    /**
     * 既に同期初期化済みの場合でも重複呼び出しを防ぐ軽量ガード（RadarMapView 直接利用時用）。
     */
    fun ensureInitializedSync(context: Context) {
        if (sdkInitStarted.compareAndSet(false, true)) {
            val deferred = sdkInitializedDeferred
            try {
                MapsInitializer.initialize(
                    context.applicationContext,
                    MapsInitializer.Renderer.LATEST
                ) {
                    deferred.complete(true)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "ensureInitializedSync failed: ${t.message}")
                sdkInitStarted.set(false)
                deferred.complete(false)
            }
        }
    }

    private fun aspectBucket(widthPx: Int, heightPx: Int): Int {
        if (widthPx <= 0 || heightPx <= 0) return 15
        return ((widthPx.toFloat() / heightPx.toFloat()) * 10f).roundToInt().coerceIn(5, 35)
    }

    private fun buildSnapshotKey(
        latitude: Double,
        longitude: Double,
        isDark: Boolean,
        languageCode: String,
        widthPx: Int,
        heightPx: Int
    ): String {
        val locKey = LocationKeyNormalizer.normalize(latitude, longitude)
            .replace("[^a-zA-Z0-9._-]".toRegex(), "_")
        val safeLang = languageCode.replace("[^a-zA-Z0-9_-]".toRegex(), "_")
        val bucket = aspectBucket(widthPx, heightPx)
        return "gmap_${locKey}_${if (isDark) "d" else "l"}_${safeLang}_a$bucket"
    }

    private fun getSnapshotFiles(context: Context, key: String): Pair<File, File> {
        val dir = File(context.applicationContext.cacheDir, SNAPSHOT_DIR_NAME).apply { mkdirs() }
        return File(dir, "$key.webp") to File(dir, "$key.meta")
    }

    fun getMemoryCachedSnapshot(
        latitude: Double,
        longitude: Double,
        isDark: Boolean,
        languageCode: String,
        widthPx: Int,
        heightPx: Int
    ): CachedGoogleMapSnapshot? {
        val key = buildSnapshotKey(latitude, longitude, isDark, languageCode, widthPx, heightPx)
        val entry = synchronized(snapshotMemoryCache) { snapshotMemoryCache.get(key) }
        return entry?.takeIf { !it.bitmap.isRecycled }
    }

    suspend fun loadCachedSnapshot(
        context: Context,
        latitude: Double,
        longitude: Double,
        isDark: Boolean,
        languageCode: String,
        widthPx: Int,
        heightPx: Int
    ): CachedGoogleMapSnapshot? {
        getMemoryCachedSnapshot(latitude, longitude, isDark, languageCode, widthPx, heightPx)?.let { return it }
        val key = buildSnapshotKey(latitude, longitude, isDark, languageCode, widthPx, heightPx)
        return withContext(Dispatchers.IO) {
            val (imgFile, metaFile) = getSnapshotFiles(context, key)
            val now = System.currentTimeMillis()
            if (!imgFile.exists() || !metaFile.exists() || imgFile.length() <= 0L) return@withContext null
            if ((now - imgFile.lastModified()) > SNAPSHOT_TTL_MS) return@withContext null

            val metaParts = runCatching { metaFile.readText().trim().split(',') }.getOrNull() ?: return@withContext null
            if (metaParts.size < 5) return@withContext null
            val south = metaParts[0].toDoubleOrNull() ?: return@withContext null
            val north = metaParts[1].toDoubleOrNull() ?: return@withContext null
            val west = metaParts[2].toDoubleOrNull() ?: return@withContext null
            val east = metaParts[3].toDoubleOrNull() ?: return@withContext null
            val zoom = metaParts[4].toFloatOrNull() ?: 10f
            if (north <= south + 0.0005) return@withContext null

            val decoded = runCatching { BitmapFactory.decodeFile(imgFile.absolutePath) }.getOrNull()
                ?: return@withContext null
            if (decoded.isRecycled) return@withContext null

            val entry = CachedGoogleMapSnapshot(
                bitmap = decoded,
                south = south,
                north = north,
                west = west,
                east = east,
                zoom = zoom
            )
            synchronized(snapshotMemoryCache) {
                snapshotMemoryCache.put(key, entry)
            }
            entry
        }
    }

    suspend fun saveSnapshot(
        context: Context,
        latitude: Double,
        longitude: Double,
        isDark: Boolean,
        languageCode: String,
        widthPx: Int,
        heightPx: Int,
        snapshot: CachedGoogleMapSnapshot
    ) {
        val bmp = snapshot.bitmap
        if (bmp.isRecycled || bmp.width <= 0 || bmp.height <= 0) return
        if (snapshot.north <= snapshot.south + 0.0005) return
        val key = buildSnapshotKey(latitude, longitude, isDark, languageCode, widthPx, heightPx)
        val copy = runCatching { bmp.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull() ?: return
        val cachedEntry = snapshot.copy(bitmap = copy)
        synchronized(snapshotMemoryCache) {
            snapshotMemoryCache.put(key, cachedEntry)
        }
        withContext(Dispatchers.IO) {
            try {
                val (imgFile, metaFile) = getSnapshotFiles(context, key)
                val tmpImg = File(imgFile.parentFile, "${imgFile.name}.tmp")
                val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
                FileOutputStream(tmpImg).use { out ->
                    copy.compress(format, 88, out)
                }
                if (!tmpImg.renameTo(imgFile)) {
                    tmpImg.delete()
                    return@withContext
                }
                val metaContent = String.format(
                    Locale.US,
                    "%.7f,%.7f,%.7f,%.7f,%.2f",
                    snapshot.south,
                    snapshot.north,
                    snapshot.west,
                    snapshot.east,
                    snapshot.zoom
                )
                metaFile.writeText(metaContent)
                trimOldSnapshots(imgFile.parentFile)
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to persist Google Map snapshot: ${t.message}")
            }
        }
    }

    private fun trimOldSnapshots(dir: File?) {
        val imgFiles = dir?.listFiles()?.filter { it.isFile && it.name.endsWith(".webp") } ?: return
        if (imgFiles.size <= MAX_DISK_SNAPSHOTS) return
        imgFiles.sortedBy { it.lastModified() }
            .take(imgFiles.size - MAX_DISK_SNAPSHOTS)
            .forEach { img ->
                runCatching {
                    val meta = File(dir, img.name.removeSuffix(".webp") + ".meta")
                    img.delete()
                    meta.delete()
                }
            }
    }
}
