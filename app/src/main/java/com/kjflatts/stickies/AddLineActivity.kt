package com.kjflatts.stickies

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import com.kjflatts.stickies.note.NoteColor
import com.kjflatts.stickies.note.NoteEditor
import com.kjflatts.stickies.note.NotePalettes
import com.kjflatts.stickies.note.NoteStore
import com.kjflatts.stickies.widget.StickyWidget
import kotlinx.coroutines.launch

/** Small dialog opened by a widget's "+" button: type one line, tap Add. */
class AddLineActivity : ComponentActivity() {

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private lateinit var input: EditText
    private lateinit var counter: TextView
    private lateinit var addButton: Button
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
        paintDialog(
            NotePalettes.of(NoteColor.decode(intent.getStringExtra(EXTRA_COLOR))),
            listOf(findViewById(R.id.title), input, counter, addButton, findViewById(R.id.cancel)),
        )

        input.filters = arrayOf(InputFilter.LengthFilter(NoteEditor.MAX_LINE_LENGTH))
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

        addButton.setOnClickListener { save() }
        findViewById<Button>(R.id.cancel).setOnClickListener { finish() }
        updateState()
        input.requestFocus()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val newId = widgetIdFrom(intent)
        if (newId != AppWidgetManager.INVALID_APPWIDGET_ID && newId != widgetId) {
            widgetId = newId
            input.text = null
        }
        paintDialog(
            NotePalettes.of(NoteColor.decode(intent.getStringExtra(EXTRA_COLOR))),
            listOf(findViewById(R.id.title), input, counter, addButton, findViewById(R.id.cancel)),
        )
    }

    private fun updateState() {
        val length = input.text.length
        counter.text = getString(R.string.char_counter, length, NoteEditor.MAX_LINE_LENGTH)
        addButton.isEnabled = NoteEditor.cleanLine(input.text.toString()) != null
    }

    private fun save() {
        val text = input.text.toString()
        if (saving || NoteEditor.cleanLine(text) == null) return
        saving = true
        val id = widgetId
        lifecycleScope.launch {
            NoteStore.get(applicationContext).add(id, text)
            StickyWidget.refresh(applicationContext, id)
            finish()
        }
    }

    companion object {
        private const val EXTRA_COLOR = "note_color"

        /** [color] only styles the dialog; the line is saved to [widgetId]'s note. */
        fun intent(context: Context, widgetId: Int, color: NoteColor): Intent =
            Intent(context, AddLineActivity::class.java)
                .putExtra(EXTRA_COLOR, NoteColor.encode(color))
                // Unique data per widget so each widget's "+" gets its own PendingIntent.
                .setData("stickies://widget/$widgetId".toUri())
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)

        private fun widgetIdFrom(intent: Intent?): Int =
            intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                ?: AppWidgetManager.INVALID_APPWIDGET_ID
    }
}
