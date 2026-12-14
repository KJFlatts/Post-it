package com.kjflatts.stickies

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.GridLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import com.kjflatts.stickies.note.NoteColor
import com.kjflatts.stickies.note.NotePalettes
import com.kjflatts.stickies.note.NoteStore
import com.kjflatts.stickies.note.PresetColor
import com.kjflatts.stickies.picker.HueView
import com.kjflatts.stickies.picker.SatValView
import com.kjflatts.stickies.picker.SwatchView
import com.kjflatts.stickies.widget.StickyWidget
import kotlinx.coroutines.launch

/**
 * Opened by a note's palette button. Tapping a preset recolors the note at once;
 * "Custom" opens a color square, hue bar and hex field with light and dark previews.
 */
class ColorPickerActivity : ComponentActivity() {

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private val swatches = mutableListOf<SwatchView>()
    private lateinit var customPanel: View
    private lateinit var satVal: SatValView
    private lateinit var hueBar: HueView
    private lateinit var hexField: EditText
    private var customRgb = PresetColor.Yellow.paperDay
    private var editingHex = false
    private var saving = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        setContentView(R.layout.activity_color_picker)
        setFinishOnTouchOutside(true)

        customPanel = findViewById(R.id.custom_panel)
        satVal = findViewById(R.id.sat_val)
        hueBar = findViewById(R.id.hue)
        hexField = findViewById(R.id.hex)

        satVal.onChange = { s, v -> setCustom(hsv(hueBar.hue, s, v), fromHex = false) }
        hueBar.onChange = { h ->
            satVal.hue = h
            setCustom(hsv(h, satVal.saturation, satVal.value), fromHex = false)
        }
        hexField.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (editingHex) return
                NoteColor.parseHex(s.toString())?.let { setCustom(it, fromHex = true) }
            }
        })
        findViewById<Button>(R.id.cancel).setOnClickListener { finish() }
        findViewById<Button>(R.id.use_custom).setOnClickListener { save(NoteColor.Custom(customRgb)) }

        lifecycleScope.launch {
            val current = NoteStore.get(applicationContext).current(widgetId).color
            buildSwatches(current)
            if (current is NoteColor.Custom) showCustom(current.rgb)
        }
    }

    private fun buildSwatches(current: NoteColor) {
        val grid = findViewById<GridLayout>(R.id.swatches)
        val ink = current(NotePalettes.of(NoteColor.Default).ink)
        val size = (52 * resources.displayMetrics.density).toInt()
        val options: List<NoteColor?> = PresetColor.entries.map { NoteColor.Preset(it) } + null
        for (option in options) {
            val preview = (option as? NoteColor.Preset)?.let { current(NotePalettes.of(it).paper) }
            val swatch = SwatchView(this, preview, ink).apply {
                picked = if (option == null) current is NoteColor.Custom else option == current
                contentDescription = if (option == null) getString(R.string.color_custom_pick) else colorName(option)
                setOnClickListener {
                    if (option == null) showCustom(customStart(current)) else save(option)
                }
            }
            swatches += swatch
            grid.addView(swatch, GridLayout.LayoutParams().apply { width = size; height = size })
        }
    }

    private fun customStart(current: NoteColor) = when (current) {
        is NoteColor.Custom -> current.rgb
        is NoteColor.Preset -> current.preset.paperDay
    }

    private fun showCustom(rgb: Int) {
        swatches.forEach { it.picked = it.color == null }
        customPanel.visibility = View.VISIBLE
        findViewById<View>(R.id.use_custom).visibility = View.VISIBLE
        val hsv = FloatArray(3).also { Color.colorToHSV(rgb, it) }
        hueBar.hue = hsv[0]
        satVal.hue = hsv[0]
        satVal.set(hsv[1], hsv[2])
        setCustom(rgb, fromHex = false)
    }

    private fun setCustom(rgb: Int, fromHex: Boolean) {
        customRgb = rgb or 0xFF000000.toInt()
        if (fromHex) {
            val hsv = FloatArray(3).also { Color.colorToHSV(customRgb, it) }
            hueBar.hue = hsv[0]
            satVal.hue = hsv[0]
            satVal.set(hsv[1], hsv[2])
        } else {
            editingHex = true
            hexField.setText(NoteColor.toHex(customRgb))
            hexField.setSelection(hexField.text.length)
            editingHex = false
        }
        val palette = NotePalettes.custom(customRgb)
        paintPreview(R.id.preview_light, palette.paper.day, palette.ink.day)
        paintPreview(R.id.preview_dark, palette.paper.night, palette.ink.night)
    }

    private fun paintPreview(id: Int, paper: Int, ink: Int) {
        val view = findViewById<TextView>(id)
        view.background = GradientDrawable().apply {
            setColor(paper)
            cornerRadius = 4 * resources.displayMetrics.density
        }
        view.setTextColor(ink)
    }

    private fun save(color: NoteColor) {
        if (saving) return
        saving = true
        lifecycleScope.launch {
            NoteStore.get(applicationContext).setColor(widgetId, color)
            StickyWidget.refresh(applicationContext, widgetId)
            finish()
        }
    }

    private fun hsv(h: Float, s: Float, v: Float) = Color.HSVToColor(floatArrayOf(h, s, v))

    companion object {
        fun intent(context: Context, widgetId: Int): Intent =
            Intent(context, ColorPickerActivity::class.java)
                .setData("stickies://color/$widgetId".toUri())
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
    }
}
