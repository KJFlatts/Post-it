package com.kjflatts.stickies.widget

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Looper
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.util.DisplayMetrics
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.FrameLayout
import android.widget.ListView
import android.widget.RemoteViews
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.provideContent

import com.kjflatts.stickies.AddLineActivity
import com.kjflatts.stickies.ColorPickerActivity
import com.kjflatts.stickies.MainActivity
import com.kjflatts.stickies.R
import com.kjflatts.stickies.note.NoteColor
import com.kjflatts.stickies.note.NoteStore
import com.kjflatts.stickies.note.PresetColor
import com.kjflatts.stickies.note.Note
import com.kjflatts.stickies.note.NoteEditor
import com.kjflatts.stickies.note.Line
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Not a pass/fail test: renders the real widget RemoteViews to PNGs in docs/screenshots
 * so the look can be checked without a phone. Run with -Psnapshots.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class WidgetSnapshotTest {

    private val labels = WidgetLabels("Blank note", "Add a line", "Remove line", "Undo", "Change color", "Edit line", "Add title", "Edit title")

    private val sample = listOf(
        "Pick up dry cleaning",
        "Call Sam back about Saturday",
        "Buy oat milk",
        "Book dentist for the week after next, mornings only if possible",
    ).fold(Note.BLANK) { note, line -> NoteEditor.add(note, line) }.copy(title = "To do")

    @Test fun lightBlank() = snap("light_blank", Note.BLANK)
    @Test fun lightLines() = snap("light_lines", NoteEditor.remove(sample, 3))
    @Test fun untitled() = snap("light_untitled", short.copy(title = ""))
    @Test fun sizes() = snap("light_sizes", mixed)
    @Test fun longTitle() = snap("light_long_title", mixed.copy(title = "Things to pack for the long weekend at the lake", titleSize = 26))

    @Test @Config(qualifiers = "+night")
    fun sizesDark() = snap("dark_sizes", mixed)

    private val mixed = Note(
        lines = listOf(Line("Buy oat milk", 26), Line("Call Sam back"), Line("Water the plants", 11)),
        title = "Groceries",
        titleSize = 32,
    )

    @Test fun lightWide() = snap("light_wide", sample, DpSize(300.dp, 150.dp))

    @Test @Config(qualifiers = "+night")
    fun darkLines() = snap("dark_lines", NoteEditor.remove(sample, 3))

    @Test @Config(qualifiers = "+night")
    fun darkBlank() = snap("dark_blank", Note.BLANK)

    private val short = NoteEditor.add(NoteEditor.add(Note.BLANK, "Buy oat milk"), "Call Sam back").copy(title = "To do")

    @Test fun colorsLight() = PresetColor.entries.forEach {
        snap("color_${it.id}", short.copy(color = NoteColor.Preset(it)), DpSize(150.dp, 170.dp))
    }

    @Test @Config(qualifiers = "+night")
    fun colorsDark() = PresetColor.entries.forEach {
        snap("color_${it.id}_dark", short.copy(color = NoteColor.Preset(it)), DpSize(150.dp, 170.dp))
    }

    @Test fun customLight() = snap("custom_teal", short.copy(color = NoteColor.Custom(0xFF7FD1C7.toInt())), DpSize(150.dp, 170.dp))

    @Test @Config(qualifiers = "+night")
    fun customDark() = snap("custom_teal_dark", short.copy(color = NoteColor.Custom(0xFF7FD1C7.toInt())), DpSize(150.dp, 170.dp))

    @Test fun customMidGrey() = snap("custom_grey", short.copy(color = NoteColor.Custom(0xFF808080.toInt())), DpSize(150.dp, 170.dp))

    @Test fun editDialog() = dialog("edit_dialog") {
        AddLineActivity.editIntent(it, 9, NoteColor.Preset(PresetColor.Pink), 0, Line("Call Sam back about Saturday", 22))
    }

    @Test fun titleDialog() = dialog("title_dialog") { AddLineActivity.titleIntent(it, 9, mixed) }

    /** Longest text at the largest size on a short screen: the buttons must stay visible. */
    @Test fun crowdedDialog() = dialog("crowded_dialog", maxHeight = 380) {
        AddLineActivity.editIntent(it, 9, NoteColor.Default, 0, Line("Long words here ".repeat(30).trim(), 40))
    }

    @Test fun sizeButtonsStepAndPreview() {
        val app = RuntimeEnvironment.getApplication()
        val activity = Robolectric.buildActivity(AddLineActivity::class.java, AddLineActivity.titleIntent(app, 9, Note.BLANK)).setup().get()
        val input = activity.findViewById<EditText>(R.id.input)
        val larger = activity.findViewById<Button>(R.id.larger)
        val before = input.textSize
        assertFalse(activity.findViewById<View>(R.id.add).isEnabled)
        repeat(9) { larger.performClick() }
        assertTrue(input.textSize > before)
        assertEquals("40", activity.findViewById<TextView>(R.id.size).text.toString())
        assertFalse(larger.isEnabled)
        input.setText("Groceries")
        assertTrue(activity.findViewById<View>(R.id.add).isEnabled)
    }

    @Test fun dialogSavesTitleAndLineSize() {
        val app = RuntimeEnvironment.getApplication()
        val store = NoteStore.get(app)
        fun saveFrom(intent: Intent, text: String, until: (Note) -> Boolean): Note {
            val activity = Robolectric.buildActivity(AddLineActivity::class.java, intent).setup().get()
            activity.findViewById<EditText>(R.id.input).setText(text)
            activity.findViewById<Button>(R.id.larger).performClick()
            activity.findViewById<Button>(R.id.add).performClick()
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline) {
                shadowOf(Looper.getMainLooper()).idle()
                runBlocking { store.current(21) }.let { if (until(it)) return it }
                Thread.sleep(20)
            }
            return runBlocking { store.current(21) }
        }
        var note = saveFrom(AddLineActivity.titleIntent(app, 21, Note.BLANK), "Groceries") { it.hasTitle }
        assertEquals("Groceries" to 26, note.title to note.titleSize)
        note = saveFrom(AddLineActivity.intent(app, 21, note.color), "milk") { !it.isBlank }
        assertEquals(listOf(Line("milk", 18)), note.lines)
        note = saveFrom(AddLineActivity.editIntent(app, 21, note.color, 0, note.lines[0]), "milk") { it.lines[0].size != 18 }
        assertEquals(listOf(Line("milk", 22)), note.lines)
        note = saveFrom(AddLineActivity.titleIntent(app, 21, note), "") { !it.hasTitle }
        assertFalse(note.hasTitle)
    }

    private fun dialog(name: String, maxHeight: Int? = null, intent: (Context) -> Intent) {
        val app = RuntimeEnvironment.getApplication()
        val activity = Robolectric.buildActivity(AddLineActivity::class.java, intent(app)).setup().get()
        shadowOf(Looper.getMainLooper()).idle()
        saveWindow(activity.window.decorView, name, maxHeight)
    }

    private fun saveWindow(root: View, name: String, maxHeight: Int? = null) {
        val app = RuntimeEnvironment.getApplication()
        val density = app.resources.displayMetrics.density
        val w = (360 * density).toInt()
        val heightSpec = maxHeight?.let { View.MeasureSpec.makeMeasureSpec((it * density).toInt(), View.MeasureSpec.AT_MOST) }
            ?: View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), heightSpec)
        root.layout(0, 0, w, root.measuredHeight)
        val bitmap = Bitmap.createBitmap(w, root.measuredHeight, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply { drawColor(Color.rgb(60, 60, 60)); root.draw(this) }
        val dir = File(System.getProperty("snapshotDir") ?: "build/snapshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun picker() = runTest {
        val app = RuntimeEnvironment.getApplication()
        NoteStore.get(app).setColor(7, NoteColor.Custom(0xFF7FD1C7.toInt()))
        val controller = Robolectric.buildActivity(ColorPickerActivity::class.java, ColorPickerActivity.intent(app, 7)).setup()
        val activity = controller.get()
        // The current color loads in the background; wait for the custom panel to open.
        val deadline = System.currentTimeMillis() + 5_000
        while (activity.findViewById<View>(R.id.custom_panel).visibility != View.VISIBLE && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        val root = activity.window.decorView
        val w = (360 * app.resources.displayMetrics.density).toInt()
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        root.layout(0, 0, w, root.measuredHeight)
        val bitmap = Bitmap.createBitmap(w, root.measuredHeight, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply { drawColor(Color.rgb(60, 60, 60)); root.draw(this) }
        val dir = File(System.getProperty("snapshotDir") ?: "build/snapshots").apply { mkdirs() }
        File(dir, "picker.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /**
     * Robolectric applies RemoteViews without attaching list adapters, which a real
     * launcher does. Find each list's items in the RemoteViews and attach them the same way.
     */
    private fun attachCollections(root: RemoteViews, host: View) {
        val seen = HashSet<Any>()
        fun visit(obj: Any?, depth: Int) {
            if (obj == null || depth > 12 || !seen.add(obj)) return
            if (obj.javaClass.simpleName == "SetRemoteCollectionItemListAdapterAction") {
                val items = field(obj, "mItems") as? RemoteViews.RemoteCollectionItems ?: return
                val viewId = field(obj, "mViewId") as Int
                (host.findViewById<View>(viewId) as? ListView)?.adapter = ItemsAdapter(items)
                return
            }
            if (obj is RemoteViews) {
                listOf("mActions", "mLandscape", "mPortrait", "mSizedRemoteViews").forEach { name ->
                    when (val value = runCatching { field(obj, name) }.getOrNull()) {
                        is List<*> -> value.forEach { visit(it, depth + 1) }
                        else -> visit(value, depth + 1)
                    }
                }
            } else {
                obj.javaClass.declaredFields
                    .filter { RemoteViews::class.java.isAssignableFrom(it.type) || List::class.java.isAssignableFrom(it.type) }
                    .forEach { f ->
                        f.isAccessible = true
                        when (val value = f.get(obj)) {
                            is List<*> -> value.forEach { visit(it, depth + 1) }
                            else -> visit(value, depth + 1)
                        }
                    }
            }
        }
        visit(root, 0)
    }

    private fun field(obj: Any, name: String): Any? {
        var c: Class<*>? = obj.javaClass
        while (c != null) {
            runCatching { return c.getDeclaredField(name).apply { isAccessible = true }.get(obj) }
            c = c.superclass
        }
        throw NoSuchFieldException(name)
    }

    private class ItemsAdapter(private val items: RemoteViews.RemoteCollectionItems) : BaseAdapter() {
        override fun getCount() = items.itemCount
        override fun getItem(position: Int) = position
        override fun getItemId(position: Int) = items.getItemId(position)
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View =
            items.getItemView(position).apply(parent.context, parent)
    }

    private fun snap(name: String, note: Note, size: DpSize = DpSize(180.dp, 200.dp)) = runTest {
        val context = RuntimeEnvironment.getApplication()
        val widget = object : GlanceAppWidget() {
            override suspend fun provideGlance(context: Context, id: GlanceId) = provideContent {
                StickyNoteContent(note, actionStartActivity<MainActivity>(), actionStartActivity<MainActivity>(), actionStartActivity<MainActivity>(), labels) { _, _ -> actionStartActivity<MainActivity>() }
            }
        }
        val remoteViews = widget.compose(context, size = size)

        val metrics: DisplayMetrics = context.resources.displayMetrics
        val w = (size.width.value * metrics.density).toInt()
        val h = (size.height.value * metrics.density).toInt()
        val pad = (16 * metrics.density).toInt()
        val host = FrameLayout(context)
        val view = remoteViews.apply(context, host)
        host.addView(view, FrameLayout.LayoutParams(w, h))
        attachCollections(remoteViews, host)
        // Collections fill in asynchronously: lay out, let the main looper run, lay out again.
        repeat(3) {
            host.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            host.layout(0, 0, w, h)
            shadowOf(Looper.getMainLooper()).idle()
        }

        val night = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val bitmap = Bitmap.createBitmap(w + 2 * pad, h + 2 * pad, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(if (night) Color.rgb(32, 40, 48) else Color.rgb(96, 140, 180)) // "wallpaper"
        canvas.translate(pad.toFloat(), pad.toFloat())
        host.draw(canvas)

        val dir = File(System.getProperty("snapshotDir") ?: "build/snapshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
