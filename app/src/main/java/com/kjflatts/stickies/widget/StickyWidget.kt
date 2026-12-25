package com.kjflatts.stickies.widget

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import com.kjflatts.stickies.AddLineActivity
import com.kjflatts.stickies.ColorPickerActivity
import com.kjflatts.stickies.note.NoteStore

/** One sticky note on the home screen. Each placed widget has its own note. */
class StickyWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val store = NoteStore.get(context)
        val initial = store.current(widgetId)
        val labels = WidgetLabels.from(context)
        val colorAction = actionStartActivity(ColorPickerActivity.intent(context, widgetId))

        provideContent {
            val note by store.note(widgetId).collectAsState(initial)
            val addAction = actionStartActivity(AddLineActivity.intent(context, widgetId, note.color, note.appearance))
            val titleAction = actionStartActivity(AddLineActivity.titleIntent(context, widgetId, note))
            StickyNoteContent(note, addAction, colorAction, titleAction, labels) { index, line ->
                actionStartActivity(AddLineActivity.editIntent(context, widgetId, note.color, index, line, note.appearance))
            }
        }
    }

    companion object {
        /** App-widget ids of every Stickies note on the home screen, oldest first. */
        suspend fun placedWidgetIds(context: Context): List<Int> {
            val manager = GlanceAppWidgetManager(context)
            return manager.getGlanceIds(StickyWidget::class.java)
                .map { manager.getAppWidgetId(it) }
                .sorted()
        }

        /** Redraws one widget after its note changed outside the widget itself. */
        suspend fun refresh(context: Context, widgetId: Int) {
            val glanceId = runCatching {
                GlanceAppWidgetManager(context).getGlanceIdBy(widgetId)
            }.getOrNull() ?: return
            StickyWidget().update(context, glanceId)
        }
    }
}
