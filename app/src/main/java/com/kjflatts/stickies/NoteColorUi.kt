package com.kjflatts.stickies

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import com.kjflatts.stickies.note.NoteColor
import com.kjflatts.stickies.note.NotePalette
import com.kjflatts.stickies.note.PresetColor
import com.kjflatts.stickies.note.Shade

/** Display name for a note color, for the picker and the share-sheet note list. */
fun Context.colorName(color: NoteColor): String = getString(
    when (color) {
        is NoteColor.Custom -> R.string.color_custom
        is NoteColor.Preset -> when (color.preset) {
            PresetColor.Yellow -> R.string.color_yellow
            PresetColor.Pink -> R.string.color_pink
            PresetColor.Blue -> R.string.color_blue
            PresetColor.Green -> R.string.color_green
            PresetColor.Orange -> R.string.color_orange
            PresetColor.Purple -> R.string.color_purple
        }
    },
)

val Context.isNightMode: Boolean
    get() = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

/** The light- or dark-mode value of [shade], whichever the phone is using now. */
fun Context.current(shade: Shade): Int = if (isNightMode) shade.night else shade.day

/** Gives a dialog activity the paper and ink of the note it belongs to. */
fun Activity.paintDialog(palette: NotePalette, texts: List<TextView>) {
    val density = resources.displayMetrics.density
    val paper = GradientDrawable().apply {
        setColor(current(palette.paper))
        cornerRadius = 8 * density
    }
    window.setBackgroundDrawable(InsetDrawable(paper, (16 * density).toInt()))
    val ink = current(palette.ink)
    val faint = current(palette.inkFaint)
    for (view in texts) {
        when (view) {
            is EditText -> {
                view.setTextColor(ink)
                view.setHintTextColor(faint)
                view.backgroundTintList = ColorStateList.valueOf(ink)
            }
            is Button -> view.setTextColor(
                ColorStateList(arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()), intArrayOf(faint, ink)),
            )
            else -> view.setTextColor(if (view.tag == "faint") faint else ink)
        }
    }
}
