/*
 * Copyright (c) 2026 Auxio Project
 * StatsImageTest.kt is part of Auxio.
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
 
package org.oxycblt.auxio.stats

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StatsImageTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun content(rows: Int, category: StatsCategory = StatsCategory.ARTISTS) =
        StatsImageContent(
            category = category,
            title = "Top artists",
            rangeLabel = "November 2026",
            rows =
                List(rows) {
                    StatsImageContent.Row("Artist $it", "Album $it", "${it + 1} plays", "$it min")
                },
            totalTime = "4h 25m",
            totalPlays = "80 plays",
        )

    @Test
    fun theImageHasTheSameSizeOnEveryScreen() {
        val bitmap = StatsImage.render(context, content(rows = 5))
        assertEquals(StatsImage.WIDTH, bitmap.width)
        assertEquals(StatsImage.HEIGHT, bitmap.height)
    }

    @Test
    fun anEmptyListAndAVeryLongNameStillRender() {
        assertEquals(StatsImage.WIDTH, StatsImage.render(context, content(rows = 0)).width)
        val long =
            content(rows = 1)
                .copy(
                    rows = listOf(StatsImageContent.Row("N".repeat(500), null, "1 play", "1 min")),
                )
        assertEquals(StatsImage.HEIGHT, StatsImage.render(context, long).height)
    }

    private fun itemContent(rows: Int, bars: Int, name: String = "Lil Peep") =
        StatsItemImageContent(
            category = StatsCategory.SONGS,
            name = name,
            lines = listOf("Artist", "#1 song · November 2026"),
            tiles = List(4) { StatsItemImageContent.Tile("$it", "Label $it") },
            sectionTitle = "Plays over time",
            rows = List(rows) { StatsImageContent.Row("Song $it", null, "$it plays", "$it min") },
            bars =
                List(bars) {
                    StatsItemImageContent.Bar(it / 30f, if (it % 7 == 0) "$it" else null)
                },
            footerStart = "First play Mar 5, 2026",
            footerEnd = "12 plays in total",
        )

    @Test
    fun theImageOfAnItemHasTheSameSize() {
        for (content in listOf(itemContent(rows = 3, bars = 0), itemContent(rows = 0, bars = 31))) {
            val bitmap = StatsImage.renderItem(context, content)
            assertEquals(StatsImage.WIDTH, bitmap.width)
            assertEquals(StatsImage.HEIGHT, bitmap.height)
        }
    }

    @Test
    fun anItemWithNothingButANameStillRenders() {
        val bare =
            itemContent(rows = 0, bars = 0, name = "N".repeat(500))
                .copy(lines = emptyList(), tiles = emptyList(), footerStart = "", footerEnd = "")
        assertEquals(StatsImage.HEIGHT, StatsImage.renderItem(context, bare).height)
    }

    @Test
    fun clockAndYearGridCardsRenderAtTheShareSize() {
        val base = itemContent(rows = 0, bars = 0)
        val clock = base.copy(clockHours = List(24) { it % 4 })
        val grid = base.copy(yearGrid = (2021..2026).map { it to List(12) { month -> month % 5 } })
        for (item in listOf(clock, grid)) {
            val bitmap = StatsImage.renderItem(context, item)
            assertEquals(1080, bitmap.width)
            assertEquals(1350, bitmap.height)
        }
    }

    @Test
    fun everyCategoryHasItsOwnColors() {
        val colors = StatsCategory.entries.map { StatsImage.gradientOf(context, it) }
        assertEquals(StatsCategory.entries.size, colors.toSet().size)
        colors.forEach { (start, end) -> assertNotEquals(start, end) }
    }

    @Test
    fun footerTextsThatFitKeepTheirSize() {
        assertEquals(1f, StatsImage.footerScale(500f, 800f))
        assertEquals(1f, StatsImage.footerScale(800f, 800f))
    }

    @Test
    fun footerTextsThatAreTooLongTogetherGetSmallerButNotTiny() {
        assertEquals(0.8f, StatsImage.footerScale(1000f, 800f), 0.001f)
        assertEquals(StatsImage.MIN_FOOTER_SCALE, StatsImage.footerScale(4000f, 800f))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun yearHeatLevelsChangeTheSharedImage() {
        val day =
            Calendar.getInstance()
                .apply {
                    clear()
                    set(2026, Calendar.MAY, 12)
                }
                .timeInMillis
        val base = itemContent(0, 0).copy(heatYear = 2026)
        val image = StatsImage.renderItem(context, base.copy(heatLevels = mapOf(day to 4)))
        assertEquals(StatsImage.WIDTH, image.width)
        assertEquals(StatsImage.HEIGHT, image.height)
        assertFalse(image.sameAs(StatsImage.renderItem(context, base)))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun withoutTilesTheFifthRowIsVisible() {
        val card = itemContent(5, 0).copy(tiles = emptyList())
        val image = StatsImage.renderItem(context, card)
        val shorter = StatsImage.renderItem(context, card.copy(rows = card.rows.take(4)))
        assertFalse(image.sameAs(shorter))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun aTwoLineNameLeavesRoomForOnlyOneSubtitle() {
        val card = itemContent(0, 0, "A Long Song Name That Needs A Second Line")
        val image = StatsImage.renderItem(context, card)
        val oneLine = StatsImage.renderItem(context, card.copy(lines = card.lines.take(1)))
        assertTrue(image.sameAs(oneLine))
        assertFalse(image.sameAs(StatsImage.renderItem(context, card.copy(lines = emptyList()))))
    }
}
