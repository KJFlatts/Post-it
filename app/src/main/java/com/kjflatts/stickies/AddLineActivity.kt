package com.kjflatts.stickies

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import com.kjflatts.stickies.note.FontSize
import com.kjflatts.stickies.note.Line
import com.kjflatts.stickies.note.Note
import com.kjflatts.stickies.note.NoteColor
import com.kjflatts.stickies.note.NoteAppearance
import com.kjflatts.stickies.note.NoteEditor
import com.kjflatts.stickies.note.NotePalettes
import com.kjflatts.stickies.note.NoteStore
import com.kjflatts.stickies.widget.StickyWidget
import kotlinx.coroutines.launch

/**
 * Small one-line dialog. Opened by a widget's "+" button to add a line, or by tapping a
 * line or the title to edit it in place. A− and A+ set the font size, previewed as you type.
 */
class AddLineActivity : ComponentActivity() {

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    /** Index and original text of the line being edited, or -1 / null when adding. */
    private var editIndex = -1
    private var editText: String? = null
    /** True when the dialog is for the note's title instead of a line. */
    private var titleMode = false
    private var originalSize = FontSize.DEFAULT_LINE
    private var size = FontSize.DEFAULT_LINE
    private val maxLength get() = if (titleMode) NoteEditor.MAX_TITLE_LENGTH else NoteEditor.MAX_LINE_LENGTH
    private lateinit var input: EditText
    private lateinit var counter: TextView
    private lateinit var addButton: Button
    private lateinit var smallerButton: Button
    private lateinit var largerButton: Button
    private lateinit var sizeLabel: TextView
    private var saving = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetId = widgetIdFrom(intent)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        setContentView(R.layout.activity_add_line)
        setFinishOnTouchOutside(true)

        input = findViewById(R.id.input)
        counter = findViewById(R.id.counter)
        addButton = findViewById(R.id.add)

        smallerButton = findViewById(R.id.smaller)
        largerButton = findViewById(R.id.larger)
        sizeLabel = findViewById(R.id.size)

        // Wraps long text visually but keeps it one line: Enter means "Add".
        input.setRawInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
        input.setHorizontallyScrolling(false)
        input.maxLines = 6
        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                save()
                true
            } else {
                false
            }
        }
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) = updateState()
        })

        smallerButton.setOnClickListener { showSize(FontSize.smaller(size)) }
        largerButton.setOnClickListener { showSize(FontSize.larger(size)) }
        addButton.setOnClickListener { save() }
        findViewById<Button>(R.id.cancel).setOnClickListener { finish() }
        bind(intent)
        savedInstanceState?.let { showSize(it.getInt(STATE_SIZE, size)) }
        input.requestFocus()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_SIZE, size)
    }

    /** Sets the dialog up for the widget, color and mode (add line, edit line or title) in [intent]. */
    private fun bind(intent: Intent) {
        widgetId = widgetIdFrom(intent)
        editIndex = intent.getIntExtra(EXTRA_EDIT_INDEX, -1)
        editText = intent.getStringExtra(EXTRA_EDIT_TEXT)?.takeIf { editIndex >= 0 }
        titleMode = intent.hasExtra(EXTRA_TITLE)
        if (titleMode) editText = intent.getStringExtra(EXTRA_TITLE)
        originalSize = intent.getIntExtra(
            EXTRA_SIZE,
            if (titleMode) FontSize.DEFAULT_TITLE else FontSize.DEFAULT_LINE,
        )

        findViewById<TextView>(R.id.title).setText(
            when {
                titleMode -> R.string.title_dialog_title
                editText != null -> R.string.edit_line_title
                else -> R.string.add_line_title
            },
        )
        input.setHint(if (titleMode) R.string.title_hint else R.string.add_line_hint)
        input.typeface = if (titleMode) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        input.filters = arrayOf(InputFilter.LengthFilter(maxLength))
        addButton.setText(if (editText != null) R.string.save else R.string.add)
        input.setText(editText.orEmpty())
        input.setSelection(input.text.length)
        paintDialog(
            NotePalettes.of(
                NoteColor.decode(intent.getStringExtra(EXTRA_COLOR)),
                NoteAppearance.decode(intent.getStringExtra(EXTRA_APPEARANCE)),
            ),
            listOf(
                findViewById(R.id.title), input, counter, addButton, findViewById(R.id.cancel),
                smallerButton, largerButton, sizeLabel,
            ),
        )
        showSize(originalSize)
        updateState()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (widgetIdFrom(intent) != AppWidgetManager.INVALID_APPWIDGET_ID) bind(intent)
    }

    /** Switches to [newSize]; the text box itself is the preview. */
    private fun showSize(newSize: Int) {
        size = newSize
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, newSize.toFloat())
        sizeLabel.text = "%d".format(newSize)
        sizeLabel.contentDescription = getString(R.string.font_size, newSize)
        smallerButton.isEnabled = FontSize.smaller(newSize) != newSize
        largerButton.isEnabled = FontSize.larger(newSize) != newSize
    }

    /** Blank text can only be saved to clear a title the note already has. */
    private fun canSave(): Boolean =
        NoteEditor.cleanLine(input.text.toString()) != null || (titleMode && !editText.isNullOrEmpty())

    private fun updateState() {
        val length = input.text.length
        counter.text = getString(R.string.char_counter, length, maxLength)
        addButton.isEnabled = canSave()
    }

    private fun save() {
        val text = input.text.toString()
        if (saving || !canSave()) return
        saving = true
        val id = widgetId
        val index = editIndex
        val original = editText
        val newSize = size
        val forTitle = titleMode
        if (original != null && NoteEditor.cleanLine(text) == original && newSize == originalSize) {
            finish() // nothing changed
            return
        }
        lifecycleScope.launch {
            val store = NoteStore.get(applicationContext)
            when {
                forTitle -> store.setTitle(id, text, newSize)
                original != null -> store.edit(id, index, text, expectedText = original, size = newSize)
                else -> store.add(id, text, newSize)
            }
            StickyWidget.refresh(applicationContext, id)
            finish()
        }
    }

    companion object {
        private const val EXTRA_COLOR = "note_color"
        private const val EXTRA_APPEARANCE = "note_appearance"
        private const val EXTRA_EDIT_INDEX = "edit_index"
        private const val EXTRA_EDIT_TEXT = "edit_text"
        private const val EXTRA_TITLE = "edit_title"
        private const val EXTRA_SIZE = "font_size"
        private const val STATE_SIZE = "font_size"

        /** [color] only styles the dialog; the line is saved to [widgetId]'s note. */
        fun intent(
            context: Context,
            widgetId: Int,
            color: NoteColor,
            appearance: NoteAppearance = NoteAppearance.System,
        ): Intent =
            Intent(context, AddLineActivity::class.java)
                .putExtra(EXTRA_COLOR, NoteColor.encode(color))
                .putExtra(EXTRA_APPEARANCE, appearance.storedValue)
                // Unique data per widget so each widget's "+" gets its own PendingIntent.
                .setData("stickies://widget/$widgetId".toUri())
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)

        /** Opens the dialog filled with [line], the [index]-th line of [widgetId]'s note. */
        fun editIntent(
            context: Context,
            widgetId: Int,
            color: NoteColor,
            index: Int,
            line: Line,
            appearance: NoteAppearance = NoteAppearance.System,
        ): Intent =
            intent(context, widgetId, color, appearance)
                // Unique data per line so each line gets its own PendingIntent.
                .setData("stickies://widget/$widgetId/edit/$index".toUri())
                .putExtra(EXTRA_EDIT_INDEX, index)
                .putExtra(EXTRA_EDIT_TEXT, line.text)
                .putExtra(EXTRA_SIZE, line.size)

        /** Opens the dialog on the title of [note], which belongs to [widgetId]. */
        fun titleIntent(context: Context, widgetId: Int, note: Note): Intent =
            intent(context, widgetId, note.color, note.appearance)
                .setData("stickies://widget/$widgetId/title".toUri())
                .putExtra(EXTRA_TITLE, note.title)
                .putExtra(EXTRA_SIZE, note.titleSize)

        private fun widgetIdFrom(intent: Intent?): Int =
            intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                ?: AppWidgetManager.INVALID_APPWIDGET_ID
    }
}
