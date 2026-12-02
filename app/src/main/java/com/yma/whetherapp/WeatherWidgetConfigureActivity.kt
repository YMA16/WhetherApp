package com.yma.whetherapp

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView

class WeatherWidgetConfigureActivity : Activity() {

    private var widgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        widgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        setResult(RESULT_CANCELED, result)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val preferences = getSharedPreferences("whether_preferences", MODE_PRIVATE)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(22), dp(18), dp(22), dp(22))
            setBackgroundColor(Color.rgb(12, 15, 31))
        }

        val title = TextView(this).apply {
            text = "עריכת ווידג׳ט מזג האוויר"
            textSize = 21f
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, dp(5))
        }
        root.addView(title, matchWidthWrap())

        val subtitle = TextView(this).apply {
            text = "ההגדרות האלה משפיעות רק על הווידג׳ט הזה."
            textSize = 13f
            setTextColor(Color.LTGRAY)
            setPadding(0, 0, 0, dp(18))
        }
        root.addView(subtitle, matchWidthWrap())

        val themeLabels = listOf("התאמה אוטומטית", "שחור AMOLED", "כחול עמוק", "בהיר")
        val themeKeys = listOf("auto", "black", "ocean", "light")
        val themeSpinner = addSpinner(root, "ערכת צבעים", themeLabels)
        val currentTheme = preferences.getString("widget_${widgetId}_theme", "auto")
        themeSpinner.setSelection(themeKeys.indexOf(currentTheme).coerceAtLeast(0))

        val unitLabels = listOf("לפי האפליקציה", "צלזיוס °C", "פרנהייט °F")
        val unitKeys = listOf("app", "C", "F")
        val unitSpinner = addSpinner(root, "יחידות טמפרטורה", unitLabels)
        val currentUnit = preferences.getString("widget_${widgetId}_unit", "app")
        unitSpinner.setSelection(unitKeys.indexOf(currentUnit).coerceAtLeast(0))

        val showCity = CheckBox(this).apply {
            text = "הצגת שם העיר"
            textSize = 14f
            setTextColor(Color.WHITE)
            isChecked = preferences.getBoolean("widget_${widgetId}_show_city", true)
            buttonTintList = android.content.res.ColorStateList.valueOf(Color.rgb(160, 135, 255))
        }
        root.addView(showCity, matchWidthWrap())

        val showUpdated = CheckBox(this).apply {
            text = "הצגת שעת העדכון"
            textSize = 14f
            setTextColor(Color.WHITE)
            isChecked = preferences.getBoolean("widget_${widgetId}_show_updated", true)
            buttonTintList = android.content.res.ColorStateList.valueOf(Color.rgb(160, 135, 255))
        }
        root.addView(showUpdated, matchWidthWrap())

        val resizeHint = TextView(this).apply {
            text = "כדי לשנות את הגודל: חזור למסך הבית, לחץ לחיצה ארוכה על הווידג׳ט וגרור את ידיות הגודל."
            textSize = 12f
            setTextColor(Color.LTGRAY)
            setPadding(0, dp(12), 0, dp(18))
        }
        root.addView(resizeHint, matchWidthWrap())

        val save = Button(this).apply {
            text = "שמור שינויים"
            setOnClickListener {
                preferences.edit()
                    .putString("widget_${widgetId}_theme", themeKeys[themeSpinner.selectedItemPosition])
                    .putString("widget_${widgetId}_unit", unitKeys[unitSpinner.selectedItemPosition])
                    .putBoolean("widget_${widgetId}_show_city", showCity.isChecked)
                    .putBoolean("widget_${widgetId}_show_updated", showUpdated.isChecked)
                    .apply()

                WeatherWidgetProvider.updateWidget(this@WeatherWidgetConfigureActivity, widgetId)
                setResult(
                    RESULT_OK,
                    Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                )
                finish()
            }
        }
        root.addView(save, matchWidthWrap())
        setContentView(root)
    }

    private fun addSpinner(root: LinearLayout, label: String, values: List<String>): Spinner {
        val text = TextView(this).apply {
            this.text = label
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(0, dp(12), 0, dp(5))
        }
        root.addView(text, matchWidthWrap())

        val spinner = Spinner(this)
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, values).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spinner.adapter = adapter
        root.addView(spinner, matchWidthWrap())
        return spinner
    }

    private fun matchWidthWrap() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
