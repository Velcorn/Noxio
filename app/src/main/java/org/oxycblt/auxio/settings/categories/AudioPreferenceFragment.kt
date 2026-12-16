/*
 * Copyright (c) 2022 Auxio Project
 * AudioPreferenceFragment.kt is part of Auxio.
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
 
package org.oxycblt.auxio.settings.categories

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.media.audiofx.AudioEffect
import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.activityViewModels
import androidx.preference.Preference
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import dagger.hilt.android.AndroidEntryPoint
import java.util.Calendar
import javax.inject.Inject
import kotlin.reflect.KMutableProperty0
import org.oxycblt.auxio.R
import org.oxycblt.auxio.playback.PlaybackViewModel
import org.oxycblt.auxio.playback.timer.BedtimeSettings
import org.oxycblt.auxio.settings.BasePreferenceFragment
import org.oxycblt.auxio.util.showToast
import timber.log.Timber as L

/** Audio settings, including the equalizer, the automatic sleep timer and ReplayGain. */
@AndroidEntryPoint
class AudioPreferenceFragment : BasePreferenceFragment(R.xml.preferences_audio) {
    private val playbackModel: PlaybackViewModel by activityViewModels()
    @Inject lateinit var bedtimeSettings: BedtimeSettings

    private val equalizerLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {}

    // The timer also starts without the permission, only its notification is missing then.
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        findPreference<Preference>(getString(R.string.set_key_equalizer))
            ?.setOnPreferenceClickListener {
                openEqualizer()
                true
            }
        findPreference<Preference>(getString(R.string.set_key_sleep_auto))
            ?.setOnPreferenceChangeListener { _, enabled ->
                if (enabled == true) onBedtimeEnabled()
                true
            }
        setUpTime(R.string.set_key_sleep_auto_start, bedtimeSettings::startMinute)
        setUpTime(R.string.set_key_sleep_auto_end, bedtimeSettings::endMinute)
    }

    private fun onBedtimeEnabled() {
        bedtimeSettings.clearSkip()
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    requireContext(),
                    Manifest.permission.POST_NOTIFICATIONS,
                ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    /** A row that shows the time in [minute] and opens a time picker for it. */
    private fun setUpTime(keyRes: Int, minute: KMutableProperty0<Int>) {
        val tag = getString(keyRes)
        val preference = findPreference<Preference>(tag) ?: return
        preference.summary = formatTime(minute.get())

        fun listen(picker: MaterialTimePicker) {
            picker.addOnPositiveButtonClickListener {
                minute.set(picker.hour * 60 + picker.minute)
                preference.summary = formatTime(minute.get())
            }
        }

        // A picker that was open during a rotation comes back without its listener.
        (childFragmentManager.findFragmentByTag(tag) as? MaterialTimePicker)?.let(::listen)
        preference.setOnPreferenceClickListener {
            if (childFragmentManager.findFragmentByTag(tag) == null) {
                val is24Hour = DateFormat.is24HourFormat(requireContext())
                MaterialTimePicker.Builder()
                    .setTimeFormat(if (is24Hour) TimeFormat.CLOCK_24H else TimeFormat.CLOCK_12H)
                    .setHour(minute.get() / 60)
                    .setMinute(minute.get() % 60)
                    .setTitleText(preference.title)
                    .build()
                    .also(::listen)
                    .show(childFragmentManager, tag)
            }
            true
        }
    }

    private fun formatTime(minute: Int): String {
        val time =
            Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, minute / 60)
                set(Calendar.MINUTE, minute % 60)
            }
        return DateFormat.getTimeFormat(requireContext()).format(time.time)
    }

    private fun openEqualizer() {
        L.d("Launching equalizer")
        val equalizerIntent =
            Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL)
                .putExtra(AudioEffect.EXTRA_AUDIO_SESSION, playbackModel.currentAudioSessionId)
                .putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
        try {
            equalizerLauncher.launch(equalizerIntent)
        } catch (e: ActivityNotFoundException) {
            requireContext().showToast(R.string.err_no_app)
        }
    }
}
