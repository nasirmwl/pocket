package app.pocket

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * Music rules:
 *  - one playlist, no -s  -> in order, resumes where you stopped
 *  - several playlists or -s -> all mixed, duplicates once, shuffled
 *  - starting a category replaces what's playing
 * Playback runs in [MusicService]; controls are Android's media controls.
 */
object Music {
    data class Session(val cat: String, val shuffle: Boolean)

    @Volatile var session: Session? = null
    var nowPlaying: String? = null; internal set
    var playing = false; internal set

    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private val listeners = mutableSetOf<() -> Unit>()
    fun listen(f: () -> Unit) { listeners += f }
    fun unlisten(f: () -> Unit) { listeners -= f }
    internal fun changed() = main.post { listeners.toList().forEach { it() } }

    // ---- control (through a MediaController, so the notification and lock screen stay in sync) ----
    private var controller: ListenableFuture<MediaController>? = null
    private fun withController(ctx: Context, block: (MediaController) -> Unit) {
        val app = ctx.applicationContext
        val f = controller ?: MediaController.Builder(app, SessionToken(app, ComponentName(app, MusicService::class.java)))
            .buildAsync().also { controller = it }
        f.addListener({
            try { block(f.get()) } catch (e: Exception) { controller = null }
        }) { main.post(it) }
    }

    fun play(act: MainActivity, cat: Category, wantShuffle: Boolean) {
        val shuffle = wantShuffle || cat.playlists.size > 1
        act.toast("♪ ${cat.name}${if (shuffle) " (shuffle)" else ""}…")
        io.execute {
            val tracks = try { Tracks.load(act, cat) } catch (e: Exception) {
                main.post { act.toast("Can't load ${cat.name}: ${e.message ?: e.javaClass.simpleName}") }; return@execute
            }
            if (tracks.isEmpty()) { main.post { act.toast("${cat.name}: no songs") }; return@execute }
            val list = if (shuffle) tracks.shuffled() else tracks
            val (index, pos) = if (shuffle) 0 to 0L else Resume.get(act, cat.name, list)
            val items = list.map { it.toMediaItem(cat.name) }
            main.post {
                session = Session(cat.name, shuffle)
                withController(act) { c -> c.setMediaItems(items, index, pos); c.prepare(); c.play() }
            }
        }
    }

    fun stop(ctx: Context) = withController(ctx) { it.stop(); it.clearMediaItems() }
    fun toggle(ctx: Context) = withController(ctx) { if (it.isPlaying) it.pause() else it.play() }
    fun next(ctx: Context) = withController(ctx) { it.seekToNextMediaItem() }

    // ---- YouTube (NewPipeExtractor: reads playlists and finds audio streams) ----
    private var inited = false
    @Synchronized fun initExtractor() { if (!inited) { NewPipe.init(Http); inited = true } }

    /** Best audio-only stream for a video id; URLs live ~6 h, cached 4 h. */
    private val streamCache = ConcurrentHashMap<String, Pair<String, Long>>()
    fun audioUrl(id: String): String {
        streamCache[id]?.let { (u, t) -> if (System.currentTimeMillis() - t < 4 * 3600_000L) return u }
        initExtractor()
        val info = StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$id")
        val best = info.audioStreams.filter { it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }
            .maxByOrNull { it.averageBitrate } ?: error("no audio stream")
        streamCache[id] = best.content to System.currentTimeMillis()
        return best.content
    }
}

class Track(val id: String, val title: String, val artist: String, val thumb: String) {
    fun toMediaItem(cat: String): MediaItem = MediaItem.Builder()
        .setMediaId(id).setUri("yt:$id")
        .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(artist).setAlbumTitle(cat)
            .apply { if (thumb.isNotEmpty()) setArtworkUri(Uri.parse(thumb)) }.build())
        .build()
}

/** Playlist contents (all pages, all playlists of the category, duplicates once); cached 12 h on the phone. */
object Tracks {
    private const val TTL = 12 * 3600_000L

    fun load(ctx: Context, cat: Category): List<Track> {
        val f = File(ctx.filesDir, "music/${cat.name}.tsv")
        if (f.exists() && System.currentTimeMillis() - f.lastModified() < TTL) read(f).takeIf { it.isNotEmpty() }?.let { return it }
        val fresh = try { fetch(cat) } catch (e: Exception) { if (f.exists()) return read(f) else throw e }
        f.parentFile?.mkdirs()
        f.writeText(fresh.joinToString("\n") { listOf(it.id, it.title, it.artist, it.thumb).joinToString("\t") { s -> s.replace('\t', ' ').replace('\n', ' ') } })
        return fresh
    }

    private fun read(f: File) = f.readLines().mapNotNull { l -> l.split('\t').takeIf { it.size >= 4 }?.let { Track(it[0], it[1], it[2], it[3]) } }

    private fun fetch(cat: Category): List<Track> {
        Music.initExtractor()
        val yt = ServiceList.YouTube
        val seen = LinkedHashMap<String, Track>()
        for (pl in cat.playlists) {
            val url = "https://www.youtube.com/playlist?list=$pl"
            val info = PlaylistInfo.getInfo(yt, url)
            var items: List<StreamInfoItem> = info.relatedItems
            var next: Page? = info.nextPage
            while (true) {
                for (it in items) {
                    val id = it.url.substringAfter("v=", "").substringBefore('&')
                    if (id.isEmpty() || id in seen) continue
                    val thumb = it.thumbnails.maxByOrNull { t -> t.height }?.url ?: ""
                    seen[id] = Track(id, it.name, it.uploaderName ?: "", thumb)
                }
                if (next == null || !Page.isValid(next)) break
                val more = PlaylistInfo.getMoreItems(yt, url, next)
                items = more.items; next = more.nextPage
            }
        }
        return seen.values.toList()
    }
}

/** Where an in-order category stopped: song (by id, so playlist changes don't break it) + position. */
object Resume {
    private fun prefs(c: Context) = c.getSharedPreferences("music", Context.MODE_PRIVATE)
    fun save(c: Context, cat: String, index: Int, id: String, posMs: Long) =
        prefs(c).edit().putString("resume:$cat", "$index|$id|$posMs").apply()
    fun get(c: Context, cat: String, list: List<Track>): Pair<Int, Long> {
        val p = prefs(c).getString("resume:$cat", null)?.split('|') ?: return 0 to 0L
        val byId = list.indexOfFirst { it.id == p.getOrNull(1) }
        return if (byId >= 0) byId to (p.getOrNull(2)?.toLongOrNull() ?: 0L)
        else (p.getOrNull(0)?.toIntOrNull() ?: 0).coerceIn(0, list.size - 1) to 0L
    }
}

/** NewPipeExtractor's network access, on plain HttpURLConnection (no extra library). */
object Http : Downloader() {
    const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0"
    override fun execute(r: Request): Response {
        val c = URL(r.url()).openConnection() as HttpURLConnection
        c.requestMethod = r.httpMethod(); c.connectTimeout = 15000; c.readTimeout = 20000
        c.setRequestProperty("User-Agent", UA)
        r.headers().forEach { (k, vs) -> vs.forEachIndexed { i, v -> if (i == 0) c.setRequestProperty(k, v) else c.addRequestProperty(k, v) } }
        r.dataToSend()?.let { body -> c.doOutput = true; c.outputStream.use { it.write(body) } }
        val code = c.responseCode
        if (code == 429) throw ReCaptchaException("YouTube rate limit", r.url())
        val body = (if (code >= 400) c.errorStream else c.inputStream)?.use { it.readBytes().toString(Charsets.UTF_8) }
        return Response(code, c.responseMessage, c.headerFields.filterKeys { it != null }, body, c.url.toString())
    }
}
