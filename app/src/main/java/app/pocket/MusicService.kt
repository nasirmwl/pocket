package app.pocket

import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/** Background player. Songs are "yt:<id>", turned into a stream URL only when played. */
class MusicService : MediaSessionService() {
    private var session: MediaSession? = null
    private val main = Handler(Looper.getMainLooper())
    private var errorsInARow = 0

    override fun onCreate() {
        super.onCreate()
        val http = DefaultHttpDataSource.Factory().setUserAgent(Http.UA).setAllowCrossProtocolRedirects(true)
        val yt = ResolvingDataSource.Factory(http) { spec ->
            if (spec.uri.scheme == "yt") spec.withUri(Uri.parse(Music.audioUrl(spec.uri.schemeSpecificPart))) else spec
        }
        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(yt))
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
            .setHandleAudioBecomingNoisy(true)   // pause when headphones are unplugged
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(item: MediaItem?, reason: Int) { saveResume(player); update(player) }
            override fun onMediaMetadataChanged(m: MediaMetadata) = update(player)
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) errorsInARow = 0
                saveResume(player); update(player)
            }
            override fun onPlayerError(e: PlaybackException) {
                // unavailable / blocked song: skip it, like mpv does; give up after 5 in a row (offline)
                if (++errorsInARow <= 5 && player.hasNextMediaItem()) { player.seekToNextMediaItem(); player.prepare(); player.play() }
                update(player)
            }
        })
        session = MediaSession.Builder(this, player)
            .setCallback(object : MediaSession.Callback {
                // items arrive from the controller without their URI: rebuild it from the id
                override fun onAddMediaItems(s: MediaSession, c: MediaSession.ControllerInfo, items: MutableList<MediaItem>): ListenableFuture<MutableList<MediaItem>> =
                    Futures.immediateFuture(items.map { it.buildUpon().setUri("yt:${it.mediaId}").build() }.toMutableList())
            })
            .build()
        main.postDelayed(object : Runnable {   // also save the position every 15 s while playing
            override fun run() { session?.player?.let { if (it.isPlaying) saveResume(it) }; main.postDelayed(this, 15000) }
        }, 15000)
    }

    private fun saveResume(p: Player) {
        val s = Music.session ?: return
        if (s.shuffle || p.mediaItemCount == 0) return
        val item = p.currentMediaItem ?: return
        Resume.save(this, s.cat, p.currentMediaItemIndex, item.mediaId, p.currentPosition)
    }

    private fun update(p: Player) {
        Music.nowPlaying = if (p.mediaItemCount == 0) null else p.mediaMetadata.title?.toString()
        Music.playing = p.isPlaying
        Music.changed()
    }

    override fun onGetSession(info: MediaSession.ControllerInfo) = session

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        session?.run { player.release(); release() }
        session = null
        super.onDestroy()
    }
}
