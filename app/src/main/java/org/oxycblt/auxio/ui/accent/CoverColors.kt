/*
 * Copyright (c) 2026 Auxio Project
 * CoverColors.kt is part of Auxio.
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

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.view.ContextThemeWrapper
import androidx.appcompat.app.AppCompatDelegate
import coil3.request.ImageRequest
import coil3.request.allowHardware
import com.google.android.material.R as MR
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.DynamicColorsOptions
import com.google.android.material.color.MaterialColors
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.oxycblt.auxio.R
import org.oxycblt.auxio.image.BitmapProvider
import org.oxycblt.musikr.Song

data class CoverColors(
    val primary: Int,
    val onPrimary: Int,
    val primaryContainer: Int,
    val onPrimaryContainer: Int,
    val secondaryContainer: Int,
    val onSecondaryContainer: Int,
    val surfaceContainerHighest: Int,
)

interface CoverSchemeSource {
    suspend fun colorsFor(song: Song): CoverColors?
}

class MaterialCoverSchemeSource
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val bitmapProvider: BitmapProvider,
) : CoverSchemeSource {
    override suspend fun colorsFor(song: Song): CoverColors? {
        if (song.cover == null) return null
        return try {
            val bitmap = load(song)
            if (bitmap == null) return null
            withContext(Dispatchers.Default) {
                val base = themedContext()
                val options =
                    DynamicColorsOptions.Builder()
                        .setThemeOverlay(MR.style.ThemeOverlay_Material3_DynamicColors_DayNight)
                        .setContentBasedSource(bitmap)
                        .build()
                val wrapped = DynamicColors.wrapContextIfAvailable(base, options)
                if (wrapped === base) return@withContext null
                fun color(attr: Int) = MaterialColors.getColor(wrapped, attr, 0)
                CoverColors(
                    color(androidx.appcompat.R.attr.colorPrimary),
                    color(MR.attr.colorOnPrimary),
                    color(MR.attr.colorPrimaryContainer),
                    color(MR.attr.colorOnPrimaryContainer),
                    color(MR.attr.colorSecondaryContainer),
                    color(MR.attr.colorOnSecondaryContainer),
                    color(MR.attr.colorSurfaceContainerHighest),
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    private suspend fun load(song: Song): Bitmap? = suspendCancellableCoroutine { continuation ->
        bitmapProvider.load(
            song,
            object : BitmapProvider.Target {
                override fun onConfigRequest(builder: ImageRequest.Builder) =
                    builder.size(128).allowHardware(false)

                override fun onCompleted(bitmap: Bitmap?) {
                    continuation.resume(bitmap)
                }
            },
        )
        continuation.invokeOnCancellation { bitmapProvider.release() }
    }

    // Material reads isLightTheme from the theme to pick a light or dark scheme, so the context
    // must carry the app theme. AppCompat applies forced night modes to activities only.
    private fun themedContext(): Context {
        val night =
            when (AppCompatDelegate.getDefaultNightMode()) {
                AppCompatDelegate.MODE_NIGHT_YES -> Configuration.UI_MODE_NIGHT_YES
                AppCompatDelegate.MODE_NIGHT_NO -> Configuration.UI_MODE_NIGHT_NO
                else -> return ContextThemeWrapper(context, R.style.Theme_Auxio_App)
            }
        val config = Configuration(context.resources.configuration)
        config.uiMode = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
        return ContextThemeWrapper(
            context.createConfigurationContext(config),
            R.style.Theme_Auxio_App,
        )
    }
}
