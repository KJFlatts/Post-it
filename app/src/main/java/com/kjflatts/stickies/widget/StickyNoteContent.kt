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
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontStyle
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.color.ColorProvider
import com.kjflatts.stickies.R
import com.kjflatts.stickies.note.Line
import com.kjflatts.stickies.note.Note
import com.kjflatts.stickies.note.NotePalette
import com.kjflatts.stickies.note.NotePalettes
import com.kjflatts.stickies.note.Shade

/** Index and text of the line a "×" tap refers to. */
val LineIndexKey = ActionParameters.Key<Int>("line_index")
val LineTextKey = ActionParameters.Key<String>("line_text")

/** User-visible words, passed in so the layout can be tested without Android resources. */
data class WidgetLabels(
    val blankNote: String,
    val add: String,
    val remove: String,
    val undo: String,
    val changeColor: String,
    val edit: String,
    val addTitle: String,
    val editTitle: String,
) {
    companion object {
        fun from(context: Context) = WidgetLabels(
            blankNote = context.getString(R.string.blank_note),
            add = context.getString(R.string.add_line),
            remove = context.getString(R.string.remove_line),
            undo = context.getString(R.string.undo_remove),
            changeColor = context.getString(R.string.change_color),
            edit = context.getString(R.string.edit_line),
            addTitle = context.getString(R.string.add_title),
            editTitle = context.getString(R.string.edit_title),
        )
    }
}

private val FoldSize = 20.dp

private fun Shade.provider() = ColorProvider(day = Color(day), night = Color(night))

/** The note's colors as Glance providers; each follows the phone's light/dark setting. */
private class Colors(palette: NotePalette) {
    val paper = palette.paper.provider()
    val ink = palette.ink.provider()
    val inkFaint = palette.inkFaint.provider()
    val rule = palette.rule.provider()
    val fold = palette.fold.provider()
}

/**
 * The note: tape on top, paper with a folded bottom-right corner, "+" and palette buttons
 * (and, after a removal or edit, an undo button), the title, then a scrollable list of
 * lines, newest first. Tapping the title or a line's words edits it; × removes a line.
 */
@Composable
fun StickyNoteContent(
    note: Note,
    addAction: Action,
    colorAction: Action,
    titleAction: Action,
    labels: WidgetLabels,
    editAction: (index: Int, line: Line) -> Action,
) {
    val colors = Colors(NotePalettes.of(note.color, note.appearance))
    Box(
        modifier = GlanceModifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        // Paper starts a little below the top so the tape can straddle its edge.
        // The rounded corner radius clips everything inside it.
        Box(modifier = GlanceModifier.fillMaxSize().padding(top = 9.dp)) {
            Box(modifier = GlanceModifier.fillMaxSize().cornerRadius(3.dp)) {
                Paper(colors)
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        // Bottom padding keeps the list clear of the folded corner.
                        .padding(start = 14.dp, top = 6.dp, end = 4.dp, bottom = 20.dp),
                ) {
                    Toolbar(note, addAction, colorAction, labels, colors)
                    Title(note, titleAction, labels, colors)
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
                                    color = colors.inkFaint,
                                    fontSize = 16.sp,
                                    fontStyle = FontStyle.Italic,
                                ),
                            )
                        }
                    } else {
                        LazyColumn(modifier = GlanceModifier.defaultWeight().fillMaxWidth()) {
                            itemsIndexed(note.lines) { index, line ->
                                NoteLine(index, line, labels, colors, editAction(index, line))
                            }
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

/**
 * Paper with the bottom-right corner folded over. Built from plain colored pieces so it
 * can take any color, and the fold keeps its size however the widget is resized.
 */
@Composable
private fun Paper(colors: Colors) {
    Row(modifier = GlanceModifier.fillMaxSize()) {
        Box(modifier = GlanceModifier.defaultWeight().fillMaxHeight().background(colors.paper)) {}
        Column(modifier = GlanceModifier.width(FoldSize).fillMaxHeight()) {
            Box(modifier = GlanceModifier.defaultWeight().fillMaxWidth().background(colors.paper)) {}
            Box(modifier = GlanceModifier.size(FoldSize)) {
                Image(
                    provider = ImageProvider(R.drawable.fold_flap),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(colors.fold),
                    modifier = GlanceModifier.size(FoldSize),
                )
                Image(
                    provider = ImageProvider(R.drawable.fold_crease),
                    contentDescription = null,
                    modifier = GlanceModifier.size(FoldSize),
                )
            }
        }
    }
}

@Composable
private fun Toolbar(
    note: Note,
    addAction: Action,
    colorAction: Action,
    labels: WidgetLabels,
    colors: Colors,
) {
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (note.canUndo) {
            IconButton(R.drawable.ic_undo, labels.undo, actionRunCallback<UndoAction>(), colors)
        }
        Spacer(modifier = GlanceModifier.defaultWeight())
        IconButton(R.drawable.ic_palette, labels.changeColor, colorAction, colors, iconSize = 20)
        IconButton(R.drawable.ic_add, labels.add, addAction, colors)
    }
}

/** The note's heading, or a faint "Add title" when it has none. Stays put while lines scroll. */
@Composable
private fun Title(note: Note, titleAction: Action, labels: WidgetLabels, colors: Colors) {
    Column(modifier = GlanceModifier.fillMaxWidth()) {
        Text(
            text = if (note.hasTitle) note.title else labels.addTitle,
            style = if (note.hasTitle) {
                TextStyle(color = colors.ink, fontSize = note.titleSize.sp, fontWeight = FontWeight.Bold)
            } else {
                TextStyle(color = colors.inkFaint, fontSize = 16.sp)
            },
            // Two lines at most, so a long or large title leaves room for the note itself.
            maxLines = 2,
            modifier = GlanceModifier
                .fillMaxWidth()
                .clickable(titleAction)
                .semantics {
                    contentDescription =
                        if (note.hasTitle) "${labels.editTitle}: ${note.title}" else labels.addTitle
                }
                .padding(top = 2.dp, end = 10.dp, bottom = 6.dp),
        )
        if (note.hasTitle) Rule(colors)
    }
}

@Composable
private fun NoteLine(index: Int, line: Line, labels: WidgetLabels, colors: Colors, editAction: Action) {
    Column(modifier = GlanceModifier.fillMaxWidth()) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = line.text,
                style = TextStyle(color = colors.ink, fontSize = line.size.sp),
                // Tapping the words opens them for editing.
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(editAction)
                    .semantics { contentDescription = "${labels.edit}: ${line.text}" }
                    .padding(vertical = 6.dp),
            )
            Spacer(modifier = GlanceModifier.width(4.dp))
            IconButton(
                icon = R.drawable.ic_close,
                description = labels.remove,
                onClick = actionRunCallback<RemoveLineAction>(
                    actionParametersOf(LineIndexKey to index, LineTextKey to line.text),
                ),
                colors = colors,
                buttonSize = 32,
                iconSize = 16,
            )
        }
        Rule(colors)
    }
}

@Composable
private fun Rule(colors: Colors) {
    Spacer(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(end = 10.dp)
            .height(1.dp)
            .background(colors.rule),
    )
}

@Composable
private fun IconButton(
    icon: Int,
    description: String,
    onClick: Action,
    colors: Colors,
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
            colorFilter = ColorFilter.tint(colors.ink),
            modifier = GlanceModifier.size(iconSize.dp),
        )
    }
}
