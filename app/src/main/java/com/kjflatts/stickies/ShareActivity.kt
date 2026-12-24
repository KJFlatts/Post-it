package com.kjflatts.stickies

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.kjflatts.stickies.note.NoteEditor
import com.kjflatts.stickies.note.NoteStore
import com.kjflatts.stickies.widget.StickyWidget
import kotlinx.coroutines.launch

/**
 * Receives text from the Android share sheet and adds it as a new line.
 * With several notes on the home screen it asks which one; with one it adds directly.
 */
class ShareActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return // picker is being restored; nothing to redo

        val shared = sharedText(intent)
        if (shared == null || NoteEditor.cleanLine(shared) == null) {
            toast(R.string.share_nothing)
            finish()
            return
        }

        lifecycleScope.launch {
            val widgetIds = StickyWidget.placedWidgetIds(applicationContext)
            when (widgetIds.size) {
                0 -> {
                    toast(R.string.share_no_widget)
                    finish()
                }
                1 -> addTo(widgetIds.single(), shared)
                else -> pickNote(widgetIds, shared)
            }
        }
    }

    private suspend fun pickNote(widgetIds: List<Int>, shared: String) {
        val store = NoteStore.get(applicationContext)
        val labels = widgetIds.mapIndexed { i, id ->
            val note = store.current(id)
            val summary = (note.title.ifEmpty { null } ?: note.lines.firstOrNull()?.text)
                ?.let { if (it.length > 40) it.take(40).trimEnd() + "…" else it }
                ?: getString(R.string.blank_note)
            getString(R.string.share_note_choice, i + 1, colorName(note.color), summary)
        }
        AlertDialog.Builder(this, R.style.Theme_Stickies_Alert)
            .setTitle(R.string.share_pick_title)
            .setItems(labels.toTypedArray()) { _, which ->
                lifecycleScope.launch { addTo(widgetIds[which], shared) }
            }
            .setOnCancelListener { finish() }
            .show()
    }

    private suspend fun addTo(widgetId: Int, shared: String) {
        NoteStore.get(applicationContext).add(widgetId, shared)
        StickyWidget.refresh(applicationContext, widgetId)
        val trimmed = shared.trim().length > NoteEditor.MAX_LINE_LENGTH
        toast(if (trimmed) R.string.share_added_trimmed else R.string.share_added)
        finish()
    }

    private fun toast(message: Int) =
        Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()

    private fun sharedText(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_SEND) return null
        return intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
            ?: intent.getStringExtra(Intent.EXTRA_SUBJECT)
    }
}
