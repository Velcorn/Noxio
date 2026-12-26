/*
 * Copyright (c) 2021 Auxio Project
 * AccentAdapter.kt is part of Auxio.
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

import android.R as SR
import android.view.ViewGroup
import androidx.appcompat.widget.TooltipCompat
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.R as MR
import org.oxycblt.auxio.R
import org.oxycblt.auxio.databinding.ItemAccentBinding
import org.oxycblt.auxio.list.ClickableListListener
import org.oxycblt.auxio.util.getAttrColorCompat
import org.oxycblt.auxio.util.getColorCompat
import org.oxycblt.auxio.util.inflater

/**
 * A [RecyclerView.Adapter] that displays [Accent] choices.
 *
 * @param listener A [ClickableListListener] to bind interactions to.
 * @author Alexander Capehart (OxygenCobalt)
 */
class AccentAdapter(private val listener: ClickableListListener<Accent>) :
    RecyclerView.Adapter<AccentViewHolder>() {
    /** The currently selected [Accent]. */
    var selectedAccent: Accent? = null
        private set

    override fun getItemCount() = Accent.available.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        AccentViewHolder.from(parent)

    override fun onBindViewHolder(holder: AccentViewHolder, position: Int) =
        throw NotImplementedError()

    override fun onBindViewHolder(
        holder: AccentViewHolder,
        position: Int,
        payloads: MutableList<Any>,
    ) {
        val item = Accent.available[position]
        if (payloads.isEmpty()) {
            // Not a re-selection, re-bind with new data.
            holder.bind(item, listener)
        }
        holder.setSelected(item, item == selectedAccent)
    }

    /**
     * Update the currently selected [Accent].
     *
     * @param accent The new [Accent] to select.
     */
    fun setSelectedAccent(accent: Accent) {
        if (accent == selectedAccent) {
            // Nothing to do.
            return
        }

        // Update ViewHolders for the old selected accent and new selected accent.
        selectedAccent?.let(::notifySelectionChanged)
        selectedAccent = accent
        notifySelectionChanged(accent)
    }

    private fun notifySelectionChanged(accent: Accent) {
        val position = Accent.available.indexOf(accent)
        if (position >= 0) notifyItemChanged(position, PAYLOAD_SELECTION_CHANGED)
    }

    private companion object {
        val PAYLOAD_SELECTION_CHANGED = Any()
    }
}

/**
 * A [RecyclerView.ViewHolder] that displays an [Accent] choice. Use [from] to create an instance.
 *
 * @author Alexander Capehart (OxygenCobalt)
 */
class AccentViewHolder private constructor(private val binding: ItemAccentBinding) :
    RecyclerView.ViewHolder(binding.root) {
    /**
     * Bind new data to this instance.
     *
     * @param accent The new [Accent] to bind.
     * @param listener A [ClickableListListener] to bind interactions to.
     */
    fun bind(accent: Accent, listener: ClickableListListener<Accent>) {
        listener.bind(accent, this, binding.accent)
        binding.accent.apply {
            val name = context.getString(accent.name)
            contentDescription = name
            TooltipCompat.setTooltipText(this, name)
            // Keep hover tooltips, but handle long presses after TooltipCompat installs its
            // listener.
            setOnLongClickListener {
                showAccentLabel(name)
                true
            }
            backgroundTintList = context.getColorCompat(accent.primary)
        }
    }

    /**
     * Set whether this [Accent] is selected or not.
     *
     * @param isSelected Whether this [Accent] is currently selected.
     */
    fun setSelected(accent: Accent, isSelected: Boolean) {
        binding.accent.apply {
            setIconResource(
                when {
                    isSelected -> R.drawable.ic_check_24
                    accent.isDracula -> R.drawable.ic_dot_24
                    else -> R.drawable.ic_check_24
                },
            )
            iconTint =
                when {
                    isSelected -> context.getAttrColorCompat(MR.attr.colorSurface)
                    accent.isDracula -> context.getColorCompat(R.color.dracula_tertiary)
                    else -> context.getColorCompat(SR.color.transparent)
                }
        }
    }

    companion object {
        /**
         * Create a new instance.
         *
         * @param parent The parent to inflate this instance from.
         * @return A new instance.
         */
        fun from(parent: ViewGroup) =
            AccentViewHolder(ItemAccentBinding.inflate(parent.context.inflater, parent, false))
    }
}
