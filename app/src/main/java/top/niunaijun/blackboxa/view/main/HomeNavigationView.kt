package top.niunaijun.blackboxa.view.main

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import top.niunaijun.blackboxa.R

/** Separate vertical icon/label slots: no translated labels or legacy M2 baselines. */
class HomeNavigationView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {
    private var selectionListener: ((Int) -> Boolean)? = null
    private val sections = listOf(R.id.nav_apps, R.id.nav_modules, R.id.nav_settings)

    var selectedItemId: Int = R.id.nav_apps
        set(value) {
            if (value !in sections || selectionListener?.invoke(value) == false) return
            field = value
            updateSelection()
        }

    init {
        orientation = VERTICAL
        LayoutInflater.from(context).inflate(R.layout.view_home_bottom_navigation, this, true)
        for (id in sections) findViewById<View>(id).setOnClickListener { selectedItemId = id }
        updateSelection()
    }

    fun setOnItemSelectedListener(listener: (Int) -> Boolean) {
        selectionListener = listener
    }

    private fun updateSelection() {
        for (id in sections) {
            val tab = findViewById<LinearLayout>(id)
            val selected = id == selectedItemId
            tab.isSelected = selected
            val indicator = tab.getChildAt(0)
            indicator.isSelected = selected
            val icon = (indicator as android.widget.FrameLayout).getChildAt(0) as ImageView
            val label = tab.getChildAt(1) as TextView
            val color = ContextCompat.getColor(context, if (selected) R.color.ui_on_surface else R.color.ui_muted)
            icon.imageTintList = ColorStateList.valueOf(color)
            label.setTextColor(color)
            label.setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
            tab.contentDescription = label.text
        }
    }
}
