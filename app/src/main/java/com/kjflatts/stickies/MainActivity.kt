package com.kjflatts.stickies

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Bundle
import android.view.View
import android.widget.Button
import androidx.activity.ComponentActivity
import com.kjflatts.stickies.widget.StickyWidgetReceiver

/** What you see when opening the app: how to use it, plus a shortcut to place a note. */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val widgets = getSystemService(AppWidgetManager::class.java)
        val pinButton = findViewById<Button>(R.id.pin_widget)
        if (widgets?.isRequestPinAppWidgetSupported == true) {
            pinButton.setOnClickListener {
                widgets.requestPinAppWidget(
                    ComponentName(this, StickyWidgetReceiver::class.java),
                    null,
                    null,
                )
            }
        } else {
            pinButton.visibility = View.GONE
        }
    }
}
