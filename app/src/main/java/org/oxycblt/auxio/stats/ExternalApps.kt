/*
 * Copyright (c) 2026 Auxio Project
 * ExternalApps.kt is part of Auxio.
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

import java.text.Normalizer

val KNOWN_STREAMING_APPS =
    listOf(
        "com.qobuz.music",
        "com.spotify.music",
        "com.aspiro.tidal",
        "deezer.android.app",
        "com.google.android.apps.youtube.music",
        "com.apple.android.music",
        "com.amazon.mp3",
        "com.soundcloud.android",
        "com.meld.app",
    )

data class ExternalTrack(
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
) {
    fun key(pkg: String): String =
        "ext:$pkg:" + listOf(title, artist, album).joinToString(PlayEvent.ARTIST_SEPARATOR)
}

private val spaces = Regex("""\s+""")
private val guest =
    Regex(
        """[(\[] *(?:feat\.|ft\.|featuring\b)[^)\]]*[)\]]| (?:- )?(?:feat\.|ft\.|featuring\b).*""",
    )
private val bracketed = Regex("""[(\[][^()\[\]]*[)\]]$""")
private val edition =
    Regex("""\b(remaster(?:ed)?|deluxe|edition|version|mono|stereo|single|radio edit)\b""")
private val performance = Regex("""\b(live|remix|acoustic)\b""")
private val artistSeparator = Regex(""", | & | x | feat\. *""", RegexOption.IGNORE_CASE)

fun normalizeForMatch(s: String): String {
    var value =
        Normalizer.normalize(s, Normalizer.Form.NFKC)
            .lowercase()
            .replace(spaces, " ")
            .replace(guest, " ")
            .replace(spaces, " ")
            .trim()
    while (true) {
        val start = bracketed.find(value)?.range?.first ?: value.lastIndexOf(" - ")
        if (start < 0) return value
        val tail = value.substring(start)
        if (!edition.containsMatchIn(tail) || performance.containsMatchIn(tail)) return value
        value = value.substring(0, start).trimEnd()
    }
}

fun <S> matchLibrarySong(
    track: ExternalTrack,
    candidates: List<S>,
    title: (S) -> String,
    artists: (S) -> List<String>,
    album: (S) -> String,
): S? {
    val name = normalizeForMatch(track.title)
    val artist = normalizeForMatch(track.artist)
    if (name.isBlank() || artist.isBlank()) return null
    val parts =
        track.artist.split(artistSeparator).map(::normalizeForMatch).filter { it.isNotBlank() }
    val record = normalizeForMatch(track.album)
    var first: S? = null
    for (song in candidates) {
        if (normalizeForMatch(title(song)) != name) continue
        val names = artists(song).map(::normalizeForMatch)
        if (artist !in names && names.firstOrNull() !in parts) continue
        if (normalizeForMatch(album(song)) == record) return song
        if (first == null) first = song
    }
    return first
}

fun externalPlayEvent(pkg: String, track: ExternalTrack, startedAt: Long): PlayEvent =
    PlayEvent(
        songUid = track.key(pkg),
        title = track.title,
        artists = track.artist,
        album = track.album,
        startedAt = startedAt,
        listenedMs = 0,
        durationMs = track.durationMs,
    )
