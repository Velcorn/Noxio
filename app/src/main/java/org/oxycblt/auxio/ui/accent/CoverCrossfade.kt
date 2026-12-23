/*
 * Copyright (c) 2026 Auxio Project
 * CoverCrossfade.kt is part of Auxio.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
 
package org.oxycblt.auxio.ui.accent

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.PixelCopy
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.ImageView
import androidx.core.graphics.createBitmap
import androidx.core.view.doOnPreDraw

object CoverCrossfade {
    private const val FADE_MS = 1200L
    private const val TOUCH_FADE_MS = 100L

    private var snapshot: Bitmap? = null

    fun recreate(activity: Activity) {
        val decor = activity.window.decorView
        if (
            Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
                !decor.isLaidOut ||
                decor.width == 0 ||
                decor.height == 0
        ) {
            activity.recreate()
            return
        }
        // PixelCopy reads what is on screen, so hardware bitmaps (the covers) are included;
        // drawing the views onto a software canvas fails on them.
        val bitmap = createBitmap(decor.width, decor.height)
        PixelCopy.request(
            activity.window,
            bitmap,
            { result ->
                snapshot = if (result == PixelCopy.SUCCESS) bitmap else null
                if (!activity.isFinishing && !activity.isDestroyed) activity.recreate()
            },
            Handler(Looper.getMainLooper()),
        )
    }

    @SuppressLint("ClickableViewAccessibility")
    fun fadeIn(activity: Activity) {
        val bitmap = snapshot ?: return
        snapshot = null
        val decor = activity.window.decorView as ViewGroup
        val overlay =
            ImageView(activity).apply {
                scaleType = ImageView.ScaleType.FIT_XY
                setImageBitmap(bitmap)
            }
        decor.addView(
            overlay,
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        // Fade the snapshot quickly so it doesn't ghost over a scrolling list.
        var touched = false
        overlay.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_DOWN) {
                touched = true
                overlay.animate().cancel()
                fadeOut(decor, overlay, TOUCH_FADE_MS)
            }
            false
        }
        // Wait for the rebuilt screen to draw so slow initial frames don't eat into the fade.
        overlay.doOnPreDraw {
            overlay.postOnAnimation { if (!touched) fadeOut(decor, overlay, FADE_MS) }
        }
    }

    private fun fadeOut(decor: ViewGroup, overlay: ImageView, duration: Long) {
        overlay
            .animate()
            .alpha(0f)
            .setDuration(duration)
            .setInterpolator(LinearInterpolator())
            .withEndAction {
                decor.removeView(overlay)
                overlay.setImageDrawable(null)
            }
    }
}
