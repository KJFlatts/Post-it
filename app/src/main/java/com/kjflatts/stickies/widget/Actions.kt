package com.kjflatts.stickies.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import com.kjflatts.stickies.note.NoteStore

/** "×" on a line. */
class RemoveLineAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val index = parameters[LineIndexKey] ?: return
        val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        NoteStore.get(context).remove(widgetId, index, parameters[LineTextKey])
        StickyWidget().update(context, glanceId)
    }
}

/** Undo button: brings back the most recently removed line. */
class UndoAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        NoteStore.get(context).undo(widgetId)
        StickyWidget().update(context, glanceId)
    }
}
