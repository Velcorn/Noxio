/*
 * Copyright (c) 2026 Auxio Project
 * AccentLabel.kt is part of Auxio.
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

import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.PopupWindow
import android.widget.TextView
import com.google.android.material.R as MR
import org.oxycblt.auxio.R
import org.oxycblt.auxio.util.getAttrColorCompat
import org.oxycblt.auxio.util.getAttrResourceId

private var currentLabel: PopupWindow? = null

internal fun View.showAccentLabel(name: String): PopupWindow {
    currentLabel?.dismiss()

    val label =
        TextView(context).apply {
            text = name
            setSingleLine()
            setTextAppearance(context.getAttrResourceId(MR.attr.textAppearanceLabelLarge))
            setTextColor(context.getAttrColorCompat(MR.attr.colorOnSurfaceInverse))
            background =
                GradientDrawable().apply {
                    cornerRadius = 1000f
                    setColor(context.getAttrColorCompat(MR.attr.colorSurfaceInverse))
                }
            val horizontal = resources.getDimensionPixelSize(R.dimen.spacing_mid_medium)
            val vertical = horizontal / 2
            setPadding(horizontal, vertical, horizontal, vertical)
            measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        }
    val popup =
        PopupWindow(label, label.measuredWidth, label.measuredHeight, false).apply {
            isTouchable = false
            isOutsideTouchable = true
            isClippingEnabled = false
        }
    val dismiss = Runnable { popup.dismiss() }
    val listener =
        object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = Unit

            override fun onViewDetachedFromWindow(view: View) = popup.dismiss()
        }
    popup.setOnDismissListener {
        removeCallbacks(dismiss)
        removeOnAttachStateChangeListener(listener)
        if (currentLabel === popup) currentLabel = null
    }
    popup.showAsDropDown(
        this,
        (width - popup.width) / 2,
        -(height + popup.height) / 2,
        Gravity.LEFT,
    )
    currentLabel = popup
    addOnAttachStateChangeListener(listener)
    postDelayed(dismiss, 2500L)
    return popup
}
