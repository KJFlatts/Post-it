package com.kjflatts.stickies.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.itemsIndexed
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontStyle
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.color.ColorProvider
import com.kjflatts.stickies.R
import com.kjflatts.stickies.note.Note

/** Index and text of the line a "×" tap refers to. */
val LineIndexKey = ActionParameters.Key<Int>("line_index")
val LineTextKey = ActionParameters.Key<String>("line_text")

/** User-visible words, passed in so the layout can be tested without Android resources. */
data class WidgetLabels(
    val blankNote: String,
    val add: String,
    val remove: String,
    val undo: String,
) {
    companion object {
        fun from(context: Context) = WidgetLabels(
            blankNote = context.getString(R.string.blank_note),
            add = context.getString(R.string.add_line),
            remove = context.getString(R.string.remove_line),
            undo = context.getString(R.string.undo_remove),
        )
    }
}

// Ink follows the phone's light/dark setting, matching the paper drawable's colors
// (res/values/colors.xml and res/values-night/colors.xml).
private val Ink = ColorProvider(day = Color(0xFF2B2A1F), night = Color(0xFFFFF3B0))
private val InkFaint = ColorProvider(day = Color(0x8C2B2A1F), night = Color(0x99FFF3B0))
private val Rule = ColorProvider(day = Color(0x262B2A1F), night = Color(0x33FFF3B0))

/**
 * The note: tape on top, paper with a folded bottom-right corner, a "+" (and, after a
 * removal, an undo) button, then a scrollable list of lines, newest first.
 */
@Composable
fun StickyNoteContent(note: Note, addAction: Action, labels: WidgetLabels) {
    Box(
        modifier = GlanceModifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        // Paper starts a little below the top so the tape can straddle its edge.
        Box(modifier = GlanceModifier.fillMaxSize().padding(top = 9.dp)) {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ImageProvider(R.drawable.note_paper))
                    // Bottom padding keeps the list clear of the folded corner.
                    .padding(start = 14.dp, top = 6.dp, end = 4.dp, bottom = 20.dp),
            ) {
                Toolbar(note, addAction, labels)
                if (note.isBlank) {
                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .fillMaxWidth()
                            .clickable(addAction),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = labels.blankNote,
                            style = TextStyle(
                                color = InkFaint,
                                fontSize = 16.sp,
                                fontStyle = FontStyle.Italic,
                            ),
                        )
                    }
                } else {
                    LazyColumn(modifier = GlanceModifier.defaultWeight().fillMaxWidth()) {
                        itemsIndexed(note.lines) { index, line ->
                            NoteLine(index, line, labels)
                        }
                    }
                }
            }
        }
        Image(
            provider = ImageProvider(R.drawable.tape),
            contentDescription = null,
            modifier = GlanceModifier.size(width = 72.dp, height = 20.dp),
        )
    }
}

@Composable
private fun Toolbar(note: Note, addAction: Action, labels: WidgetLabels) {
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (note.canUndo) {
            IconButton(R.drawable.ic_undo, labels.undo, actionRunCallback<UndoAction>())
        }
        Spacer(modifier = GlanceModifier.defaultWeight())
        IconButton(R.drawable.ic_add, labels.add, addAction)
    }
}

@Composable
private fun NoteLine(index: Int, line: String, labels: WidgetLabels) {
    Column(modifier = GlanceModifier.fillMaxWidth()) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = line,
                style = TextStyle(color = Ink, fontSize = 15.sp),
                modifier = GlanceModifier.defaultWeight().padding(vertical = 6.dp),
            )
            Spacer(modifier = GlanceModifier.width(4.dp))
            IconButton(
                icon = R.drawable.ic_close,
                description = labels.remove,
                onClick = actionRunCallback<RemoveLineAction>(
                    actionParametersOf(LineIndexKey to index, LineTextKey to line),
                ),
                buttonSize = 32,
                iconSize = 16,
            )
        }
        Spacer(
            modifier = GlanceModifier
                .fillMaxWidth()
                .padding(end = 10.dp)
                .height(1.dp)
                .background(Rule),
        )
    }
}

@Composable
private fun IconButton(
    icon: Int,
    description: String,
    onClick: Action,
    buttonSize: Int = 36,
    iconSize: Int = 22,
) {
    Box(
        modifier = GlanceModifier
            .size(buttonSize.dp)
            .cornerRadius((buttonSize / 2).dp)
            .clickable(onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(icon),
            contentDescription = null, // the button itself carries the label
            colorFilter = ColorFilter.tint(Ink),
            modifier = GlanceModifier.size(iconSize.dp),
        )
    }
}
