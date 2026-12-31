package posidon.launcher.applock

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import posidon.android.conveniencelib.dp
import posidon.launcher.Global
import posidon.launcher.R
import posidon.launcher.tools.vibrate

/**
 * Number pad with the entered digits shown as dots
 */
class PinView(context: Context, private val onEntered: (String) -> Unit) : LinearLayout(context) {

    private var pin = ""

    private val dots = TextView(context).apply {
        textSize = 28f
        gravity = Gravity.CENTER
        letterSpacing = 0.3f
        setTextColor(0xffffffff.toInt())
    }

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        addView(dots, LayoutParams(LayoutParams.MATCH_PARENT, dp(56).toInt()))
        for (row in arrayOf("123", "456", "789")) addRow(row.map { digitKey(it) })
        addRow(listOf(
            iconKey(R.drawable.ic_arrow_left, R.string.app_lock_delete) {
                pin = pin.dropLast(1)
                updateDots()
            },
            digitKey('0'),
            iconKey(R.drawable.ic_tick, R.string.done) {
                if (pin.isNotEmpty()) onEntered(pin)
            }
        ))
    }

    fun clear() {
        pin = ""
        updateDots()
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        alpha = if (enabled) 1f else 0.4f
    }

    private fun updateDots() { dots.text = "•".repeat(pin.length) }

    private fun addRow(keys: List<View>) = addView(LinearLayout(context).apply {
        gravity = Gravity.CENTER
        for (key in keys) addView(key, LayoutParams(dp(72).toInt(), dp(72).toInt()).apply {
            val m = dp(8).toInt()
            setMargins(m, m, m, m)
        })
    })

    private fun keyBackground() = RippleDrawable(
        ColorStateList.valueOf(0x44ffffff),
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Global.accentColor and 0x00ffffff or 0x33000000)
        }, null)

    private inline fun View.onPress(crossinline action: () -> Unit) = setOnClickListener {
        if (this@PinView.isEnabled) {
            context.vibrate()
            action()
        }
    }

    private fun digitKey(digit: Char) = TextView(context).apply {
        text = digit.toString()
        textSize = 26f
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        background = keyBackground()
        onPress {
            if (pin.length < AppLock.MAX_PIN_LENGTH) {
                pin += digit
                updateDots()
            }
        }
    }

    private fun iconKey(icon: Int, description: Int, action: () -> Unit) = ImageView(context).apply {
        setImageResource(icon)
        contentDescription = context.getString(description)
        imageTintList = ColorStateList.valueOf(Color.WHITE)
        val p = dp(22).toInt()
        setPadding(p, p, p, p)
        background = keyBackground()
        onPress(action)
    }
}
