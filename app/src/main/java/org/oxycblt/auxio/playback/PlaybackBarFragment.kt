/*
 * Copyright (c) 2022 Auxio Project
 * PlaybackBarFragment.kt is part of Auxio.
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
 
package org.oxycblt.auxio.playback

import android.os.Bundle
import android.view.LayoutInflater
import androidx.core.view.isVisible
import androidx.fragment.app.activityViewModels
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import org.oxycblt.auxio.R
import org.oxycblt.auxio.databinding.FragmentPlaybackBarBinding
import org.oxycblt.auxio.list.ListViewModel
import org.oxycblt.auxio.music.displayArtists
import org.oxycblt.auxio.music.primaryAlbumArtistsOnly
import org.oxycblt.auxio.music.resolve
import org.oxycblt.auxio.music.resolveNames
import org.oxycblt.auxio.ui.KeyboardMode
import org.oxycblt.auxio.ui.UISettings
import org.oxycblt.auxio.ui.ViewBindingFragment
import org.oxycblt.auxio.ui.accent.CoverAccentViewModel
import org.oxycblt.auxio.ui.accent.CoverTint
import org.oxycblt.auxio.util.collectImmediately
import org.oxycblt.auxio.util.isNight
import org.oxycblt.musikr.Song

/**
 * A [ViewBindingFragment] that shows the current playback state in a compact manner.
 *
 * @author Alexander Capehart (OxygenCobalt)
 */
@AndroidEntryPoint
class PlaybackBarFragment : ViewBindingFragment<FragmentPlaybackBarBinding>() {
    @Inject lateinit var uiSettings: UISettings
    private val coverModel: CoverAccentViewModel by activityViewModels()
    private val playbackModel: PlaybackViewModel by activityViewModels()
    private val listModel: ListViewModel by activityViewModels()

    override fun onCreateBinding(inflater: LayoutInflater) =
        FragmentPlaybackBarBinding.inflate(inflater)

    override fun onBindingCreated(
        binding: FragmentPlaybackBarBinding,
        savedInstanceState: Bundle?,
    ) {
        super.onBindingCreated(binding, savedInstanceState)

        // --- UI SETUP ---
        binding.root.apply {
            setOnClickListener { playbackModel.openPlayback() }
            // The same menu as a long press on the song in the playback panel.
            setOnLongClickListener {
                playbackModel.song.value?.let {
                    listModel.openMenu(R.menu.playback_song, it, PlaySong.ByItself)
                }
                true
            }
        }

        // Set up marquee on song information
        binding.playbackSong.isSelected = true
        binding.playbackInfo.isSelected = true

        // The keyboard phone mode plays, pauses and skips with keys (Space, Ctrl+N, Ctrl+B), so the
        // strip only shows what is playing.
        if (KeyboardMode.isActive(requireContext())) {
            binding.playbackPlayPause.isVisible = false
            binding.playbackSecondaryAction.isVisible = false
        }

        // Set up actions
        binding.playbackPlayPause.setOnClickListener { playbackModel.togglePlaying() }
        // Noxio: the bar always has play and the next song, there is no custom action.
        binding.playbackSecondaryAction.apply {
            setIconResource(R.drawable.ic_skip_next_24)
            contentDescription = getString(R.string.desc_skip_next)
            setOnClickListener { playbackModel.next() }
        }

        // -- VIEWMODEL SETUP ---
        if (uiSettings.accent.isCover) {
            val tint =
                CoverTint(
                    binding.playbackPlayPause,
                    progress = binding.playbackProgressBar,
                )
            coverModel.onThemeChanged(binding.root.context.isNight)
            collectImmediately(coverModel.colors, tint::apply)
        }
        collectImmediately(playbackModel.song, ::updateSong)
        collectImmediately(playbackModel.isPlaying, ::updatePlaying)
        collectImmediately(playbackModel.positionDs, ::updatePosition)
    }

    override fun onDestroyBinding(binding: FragmentPlaybackBarBinding) {
        super.onDestroyBinding(binding)
        binding.playbackSecondaryAction.clearPendingIcon()
        // Marquee elements leak if they are not disabled when the views are destroyed.
        binding.playbackSong.isSelected = false
        binding.playbackInfo.isSelected = false
    }

    private fun updateSong(song: Song?) {
        if (song == null) {
            // Nothing to do.
            return
        }

        val context = requireContext()
        val binding = requireBinding()
        binding.playbackCover.bind(song)
        binding.playbackSong.text = song.name.resolve(context)
        binding.playbackInfo.text =
            song.displayArtists(context.primaryAlbumArtistsOnly()).resolveNames(context)
        binding.playbackProgressBar.max = song.durationMs.msToDs().toInt()
    }

    private fun updatePlaying(isPlaying: Boolean) {
        requireBinding().playbackPlayPause.isChecked = isPlaying
    }

    private fun updatePosition(positionDs: Long) {
        requireBinding().playbackProgressBar.progress = positionDs.toInt()
    }
}
