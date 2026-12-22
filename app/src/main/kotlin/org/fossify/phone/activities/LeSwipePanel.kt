package org.fossify.phone.activities

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import org.fossify.phone.R
import kotlin.math.max

/** Incoming call screen: drag the blue panel up to answer, down to reject. */
@SuppressLint("ViewConstructor", "SetTextI18n")
class LeSwipePanel(
    context: Context,
    private val onAnswer: () -> Unit,
    private val onReject: () -> Unit,
) : FrameLayout(context) {
    private val restFraction = 0.43f    // where the panel's top edge sits while ringing
    private val triggerFraction = 0.18f // drag distance needed, as part of screen height

    private val panel = LinearLayout(context)
    private val hint = label("Swipe up to answer and down to reject", 14f, 0xB3FFFFFF.toInt())
    private val avatar = ImageView(context)
    private val nameView = label("", 28f, Color.WHITE)
    private val numberView = label("", 16f, 0xCCFFFFFF.toInt())
    private var startY = 0f
    private var startTranslation = 0f
    private var done = false

    private val restY get() = height * restFraction

    init {
        setBackgroundColor(0xFF101216.toInt())
        isClickable = true
        elevation = dp(30).toFloat()

        addView(hint, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        panel.orientation = LinearLayout.VERTICAL
        panel.gravity = Gravity.CENTER_HORIZONTAL
        panel.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xFF2A78D6.toInt(), 0xFF0C538E.toInt())
        )
        panel.setPadding(dp(24), dp(72), dp(24), 0)

        avatar.background = GradientDrawable().apply {
            setColor(0x40FFFFFF)
            cornerRadius = dp(18).toFloat()
        }
        showDefaultAvatar()
        panel.addView(avatar, LinearLayout.LayoutParams(dp(88), dp(88)))
        panel.addView(nameView, textParams(20))
        panel.addView(numberView, textParams(6))
        addView(panel, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        // tap buttons as a backup to the gesture
        addView(button("Decline") { finishSwipe(false) }, buttonParams(Gravity.BOTTOM or Gravity.START))
        addView(button("Answer") { finishSwipe(true) }, buttonParams(Gravity.BOTTOM or Gravity.END))

        handleDrag()
    }

    fun show() {
        if (visibility == View.VISIBLE) return
        done = false
        visibility = View.VISIBLE
        alpha = 1f
        if (height > 0) reset()
    }

    fun hide() {
        visibility = View.GONE
    }

    fun setCaller(name: String, number: String, photoUri: String?) {
        nameView.text = name.ifEmpty { number.ifEmpty { "Unknown caller" } }
        numberView.text = if (number == name || name.isEmpty()) "" else number
        if (photoUri.isNullOrEmpty()) {
            showDefaultAvatar()
        } else {
            avatar.clearColorFilter()
            avatar.setPadding(0, 0, 0, 0)
            Glide.with(context).load(photoUri).transform(CenterCrop(), RoundedCorners(dp(18))).into(avatar)
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        post { reset() }
    }

    private fun reset() {
        panel.animate().cancel()
        panel.translationY = restY
        hint.translationY = restY - dp(48)
        hint.alpha = 1f
    }

    private fun showDefaultAvatar() {
        avatar.setImageResource(R.drawable.ic_person_vector)
        avatar.setColorFilter(Color.WHITE)
        avatar.setPadding(dp(18), dp(18), dp(18), dp(18))
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun handleDrag() {
        panel.setOnTouchListener { _, event ->
            if (done) return@setOnTouchListener true
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    panel.animate().cancel()
                    startY = event.rawY
                    startTranslation = panel.translationY
                }

                MotionEvent.ACTION_MOVE -> {
                    panel.translationY = max(0f, startTranslation + event.rawY - startY)
                    hint.translationY = panel.translationY - dp(48)
                    val moved = kotlin.math.abs(panel.translationY - restY)
                    hint.alpha = max(0f, 1f - moved / (height * triggerFraction))
                }

                MotionEvent.ACTION_UP -> {
                    val moved = panel.translationY - restY
                    val trigger = height * triggerFraction
                    when {
                        moved < -trigger -> finishSwipe(true)
                        moved > trigger -> finishSwipe(false)
                        else -> springBack()
                    }
                }

                MotionEvent.ACTION_CANCEL -> springBack()
            }
            true
        }
    }

    private fun springBack() {
        panel.animate().translationY(restY).setDuration(220).start()
        hint.animate().translationY(restY - dp(48)).alpha(1f).setDuration(220).start()
    }

    private fun finishSwipe(answer: Boolean) {
        if (done) return
        done = true
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        hint.alpha = 0f
        panel.animate()
            .translationY(if (answer) 0f else height.toFloat())
            .setDuration(200)
            .withEndAction { if (answer) onAnswer() else onReject() }
            .start()
    }

    private fun label(value: String, size: Float, color: Int) = TextView(context).apply {
        text = value
        textSize = size
        setTextColor(color)
        gravity = Gravity.CENTER
    }

    private fun button(value: String, action: () -> Unit) = label(value, 16f, Color.WHITE).apply {
        setPadding(dp(24), dp(16), dp(24), dp(16))
        setOnClickListener { action() }
    }

    private fun buttonParams(place: Int) =
        LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, place).apply {
            setMargins(dp(16), 0, dp(16), dp(48))
        }

    private fun textParams(top: Int) =
        LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(top)
        }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
