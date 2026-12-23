/*
 * Copyright (c) 2021 Auxio Project
 * Accent.kt is part of Auxio.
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

import android.os.Build
import org.oxycblt.auxio.R
import timber.log.Timber as L

private val accentNames =
    intArrayOf(
        R.string.clr_red,
        R.string.clr_pink,
        R.string.clr_purple,
        R.string.clr_deep_purple,
        R.string.clr_indigo,
        R.string.clr_blue,
        R.string.clr_deep_blue,
        R.string.clr_cyan,
        R.string.clr_teal,
        R.string.clr_green,
        R.string.clr_deep_green,
        R.string.clr_lime,
        R.string.clr_yellow,
        R.string.clr_orange,
        R.string.clr_brown,
        R.string.clr_grey,
        R.string.clr_dynamic,
        R.string.clr_cover,
        R.string.clr_dracula,
    )

private val accentThemes =
    intArrayOf(
        R.style.Theme_Auxio_Red,
        R.style.Theme_Auxio_Pink,
        R.style.Theme_Auxio_Purple,
        R.style.Theme_Auxio_DeepPurple,
        R.style.Theme_Auxio_Indigo,
        R.style.Theme_Auxio_Blue,
        R.style.Theme_Auxio_DeepBlue,
        R.style.Theme_Auxio_Cyan,
        R.style.Theme_Auxio_Teal,
        R.style.Theme_Auxio_Green,
        R.style.Theme_Auxio_DeepGreen,
        R.style.Theme_Auxio_Lime,
        R.style.Theme_Auxio_Yellow,
        R.style.Theme_Auxio_Orange,
        R.style.Theme_Auxio_Brown,
        R.style.Theme_Auxio_Grey,
        R.style.Theme_Auxio_App, // Dynamic colors are on the base theme
        R.style.Theme_Auxio_App,
        R.style.Theme_Auxio_Dracula,
    )

private val accentBlackThemes =
    intArrayOf(
        R.style.Theme_Auxio_Red_Black,
        R.style.Theme_Auxio_Pink_Black,
        R.style.Theme_Auxio_Purple_Black,
        R.style.Theme_Auxio_DeepPurple_Black,
        R.style.Theme_Auxio_Indigo_Black,
        R.style.Theme_Auxio_Blue_Black,
        R.style.Theme_Auxio_DeepBlue_Black,
        R.style.Theme_Auxio_Cyan_Black,
        R.style.Theme_Auxio_Teal_Black,
        R.style.Theme_Auxio_Green_Black,
        R.style.Theme_Auxio_DeepGreen_Black,
        R.style.Theme_Auxio_Lime_Black,
        R.style.Theme_Auxio_Yellow_Black,
        R.style.Theme_Auxio_Orange_Black,
        R.style.Theme_Auxio_Brown_Black,
        R.style.Theme_Auxio_Grey_Black,
        R.style.Theme_Auxio_Black, // Dynamic colors are on the base theme
        R.style.Theme_Auxio_Black,
        R.style.Theme_Auxio_Dracula_Black,
    )

private val accentPrimaryColors =
    intArrayOf(
        R.color.red_primary,
        R.color.pink_primary,
        R.color.purple_primary,
        R.color.deep_purple_primary,
        R.color.indigo_primary,
        R.color.blue_primary,
        R.color.deep_blue_primary,
        R.color.cyan_primary,
        R.color.teal_primary,
        R.color.green_primary,
        R.color.deep_green_primary,
        R.color.lime_primary,
        R.color.yellow_primary,
        R.color.orange_primary,
        R.color.brown_primary,
        R.color.grey_primary,
        R.color.dynamic_primary,
        R.color.dynamic_primary,
        R.color.dracula_primary,
    )

/**
 * The data object for a colored theme to use in the UI. This can be nominally used to gleam some
 * attributes about a given color scheme, but this is not recommended. Attributes are the better
 * option in nearly all cases.
 *
 * @param index The unique number for this particular accent.
 * @author Alexander Capehart (OxygenCobalt)
 */
class Accent private constructor(val index: Int) {
    val isCover: Boolean
        get() = index == COVER_INDEX

    val isDracula: Boolean
        get() = index == DRACULA_INDEX

    /** The name of this [Accent]. */
    val name: Int
        get() = accentNames[index]

    /** The theme resource for this accent. */
    val theme: Int
        get() = accentThemes[index]

    /**
     * The black theme resource for this accent. Identical to [theme], but with a black background.
     */
    val blackTheme: Int
        get() = accentBlackThemes[index]

    /** The accent's primary color. */
    val primary: Int
        get() = accentPrimaryColors[index]

    override fun equals(other: Any?) = other is Accent && index == other.index

    override fun hashCode() = index.hashCode()

    companion object {
        // Settings persist these indices independently of picker order.
        const val DYNAMIC_INDEX = 16
        const val COVER_INDEX = 17
        const val DRACULA_INDEX = 18

        val DEFAULT = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) DYNAMIC_INDEX else 5

        val available: List<Accent> = buildList {
            for (index in 0 until DYNAMIC_INDEX) add(Accent(index))
            add(Accent(DRACULA_INDEX))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Accent(DYNAMIC_INDEX))
                add(Accent(COVER_INDEX))
            }
        }

        fun from(index: Int): Accent {
            available
                .firstOrNull { it.index == index }
                ?.let {
                    return it
                }
            L.w("Accent is out of bounds [idx: $index]")
            return Accent(DEFAULT)
        }
    }
}
