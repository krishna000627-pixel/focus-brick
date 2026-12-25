package com.focusbrick.util

import android.content.Context
import android.media.MediaPlayer
import com.focusbrick.R

object Sound {
    fun play(context: Context, resId: Int) {
        try {
            val mp = MediaPlayer.create(context, resId) ?: return
            mp.setOnCompletionListener { it.release() }
            mp.start()
        } catch (_: Throwable) { }
    }
    fun coin(ctx: Context) = play(ctx, R.raw.coin)
    fun start(ctx: Context) = play(ctx, R.raw.start)
    fun done(ctx: Context) = play(ctx, R.raw.done)
    fun blocked(ctx: Context) = play(ctx, R.raw.blocked)
}
