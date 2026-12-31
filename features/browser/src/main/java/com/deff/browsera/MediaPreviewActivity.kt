package com.deff.browsera

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView

/**
 * Media3 preview surface for direct HTTP media, finite HLS and DASH.
 * DRM and protected content are intentionally not bypassed.
 */
class MediaPreviewActivity : Activity() {
    private var player: ExoPlayer? = null
    private var playerView: PlayerView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val mediaUrl = intent.getStringExtra(EXTRA_URL)
        if (mediaUrl.isNullOrBlank() ||
            (!mediaUrl.startsWith("https://", true) && !mediaUrl.startsWith("http://", true))
        ) {
            finish()
            return
        }

        // Only a non-secret User-Agent is forwarded. Cookies and Referer are deliberately
        // excluded because the underlying HTTP client may follow same-scheme cross-origin redirects.
        val headers = linkedMapOf<String, String>()
        intent.getStringExtra(EXTRA_USER_AGENT)?.takeIf { it.isNotBlank() }?.let {
            headers["User-Agent"] = it
        }

        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(false)
            .setDefaultRequestProperties(headers)
        val dataSourceFactory = DefaultDataSource.Factory(this, httpFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

        val view = PlayerView(this).apply {
            useController = true
            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
            keepScreenOn = true
        }
        playerView = view
        setContentView(FrameLayout(this).apply {
            addView(view, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ))
        })

        val exo = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
        player = exo
        view.player = exo
        exo.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                val message = TextView(this@MediaPreviewActivity).apply {
                    text = "Não foi possível reproduzir este recurso. Pode estar protegido, indisponível ou num formato não suportado."
                    setTextColor(android.graphics.Color.WHITE)
                    setPadding(24, 24, 24, 24)
                    setBackgroundColor(0xCC111318.toInt())
                }
                (view.parent as? FrameLayout)?.addView(message)
            }
        })
        exo.setMediaItem(MediaItem.fromUri(mediaUrl))
        exo.prepare()
        exo.playWhenReady = true
    }

    override fun onStop() {
        player?.pause()
        super.onStop()
    }

    override fun onDestroy() {
        playerView?.player = null
        player?.release()
        player = null
        super.onDestroy()
    }

    companion object {
        const val EXTRA_URL = "deff.media.url"
        const val EXTRA_USER_AGENT = "deff.media.user_agent"
        const val EXTRA_REFERER = "deff.media.referer"
        const val EXTRA_COOKIE = "deff.media.cookie"
    }
}
