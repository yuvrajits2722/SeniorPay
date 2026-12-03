package com.app.oldageupi.ui

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.app.oldageupi.data.UpiRepository

open class BaseActivity : AppCompatActivity() {

    protected lateinit var repo: UpiRepository
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        // SeniorPay is Light Theme Only
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        repo = UpiRepository.getInstance(this)
        super.onCreate(savedInstanceState)
    }

    protected fun applySafeInsets(targetView: View, includeIme: Boolean = false) {
        ViewCompat.setOnApplyWindowInsetsListener(targetView) { v, insets ->
            val typeMask = if (includeIme) {
                WindowInsetsCompat.Type.systemBars() or
                    WindowInsetsCompat.Type.displayCutout() or
                    WindowInsetsCompat.Type.ime()
            } else {
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            }
            val bars = insets.getInsets(typeMask)
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    protected fun attachPressScale(vararg views: View) {
        views.forEach { view ->
            view.setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        if (v.isEnabled) {
                            v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90).start()
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(110).start()
                    }
                }
                false
            }
        }
    }
}
