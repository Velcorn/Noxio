/*
 * Copyright (c) 2026 Auxio Project
 * AccentTest.kt is part of Auxio.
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

import android.app.Activity
import android.content.Context
import android.view.ContextThemeWrapper
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.oxycblt.auxio.R
import org.oxycblt.auxio.list.ClickableListListener
import org.oxycblt.auxio.ui.UISettingsImpl
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class AccentTest {
    @Test
    @Config(sdk = [34])
    fun boundButtonShowsAccentNameAsTooltip() {
        val accent = Accent.from(0)
        val parent = FrameLayout(ContextThemeWrapper(context, accent.theme))
        val button = bindButton(parent, accent)
        assertEquals(context.getString(accent.name), button.tooltipText)
    }

    @Test
    @Config(sdk = [34])
    fun longClickShowsAccentNameOnButton() {
        Robolectric.buildActivity(Activity::class.java).setup().use { controller ->
            val activity = controller.get()
            val accent = Accent.from(0)
            val parent = FrameLayout(ContextThemeWrapper(activity, accent.theme))
            activity.setContentView(parent)
            val button = bindButton(parent, accent)
            val size = View.MeasureSpec.makeMeasureSpec(480, View.MeasureSpec.EXACTLY)
            parent.measure(size, size)
            parent.layout(0, 0, 480, 480)

            assertTrue(button.performLongClick())
            val popup = requireNotNull(shadowOf(activity.application).latestPopupWindow)
            assertTrue(popup.isShowing)
            assertEquals(context.getString(accent.name), (popup.contentView as TextView).text)
            parent.removeAllViews()
            assertFalse(popup.isShowing)
        }
    }

    private fun bindButton(parent: FrameLayout, accent: Accent): View {
        val holder = AccentViewHolder.from(parent)
        holder.bind(
            accent,
            object : ClickableListListener<Accent> {
                override fun onClick(item: Accent, viewHolder: RecyclerView.ViewHolder) = Unit
            },
        )

        parent.addView(holder.itemView)
        return requireNotNull(holder.itemView.findViewById<View>(R.id.accent))
    }

    @Test
    @Config(sdk = [31])
    fun draculaIsLast() {
        assertEquals((0..15).toList() + 16 + 18, Accent.available.map { it.index })
        assertEquals(16, Accent.DEFAULT)
        assertEquals(16, Accent.from(16).index)
        assertEquals(16, Accent.from(17).index)
        assertFalse(Accent.from(16).isDracula)

        val dracula = Accent.from(18)
        assertEquals(18, dracula.index)
        assertTrue(dracula.isDracula)
        assertEquals(R.string.clr_dracula, dracula.name)
        assertEquals(R.style.Theme_Auxio_Dracula, dracula.theme)
        assertEquals(R.style.Theme_Auxio_Dracula_Black, dracula.blackTheme)
        assertEquals(R.color.dracula_primary, dracula.primary)
    }

    @Test
    @Config(sdk = [30])
    fun coverAndDynamicHiddenBeforeS() {
        assertEquals((0..15).toList() + 18, Accent.available.map { it.index })
        assertEquals(5, Accent.DEFAULT)
        assertEquals(5, Accent.from(17).index)
        assertEquals(5, Accent.from(16).index)
        assertEquals(18, Accent.from(18).index)
        assertEquals(5, Accent.from(19).index)
        assertEquals(5, Accent.from(-1).index)
    }

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val prefs = PreferenceManager.getDefaultSharedPreferences(context)

    @Test
    @Config(sdk = [31])
    fun legacyCoverMigratesOnceAndChoosingAnotherAccentKeepsCoverColors() {
        prefs.edit { putInt(context.getString(R.string.set_key_accent), 17) }
        val settings = UISettingsImpl(context)
        settings.migrate()
        assertTrue(settings.accent.isDracula)
        assertTrue(settings.coverColors)
        settings.accent = Accent.from(4)
        settings.migrate()
        assertEquals(4, settings.accent.index)
        assertTrue(settings.coverColors)
    }

    @Test
    @Config(sdk = [31])
    fun otherAccentsKeepCoverColorsOff() {
        val settings = UISettingsImpl(context)
        for (accent in Accent.available) {
            settings.accent = accent
            settings.migrate()
            assertEquals(accent, settings.accent)
            assertFalse(settings.coverColors)
        }
    }

    @Test
    @Config(sdk = [30])
    fun coverColorsDisabledBeforeS() {
        val settings = UISettingsImpl(context)
        settings.coverColors = true
        assertFalse(settings.coverColors)
    }
}
