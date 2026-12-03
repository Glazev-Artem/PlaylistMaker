package com.glazev.playlistmaker.presentation.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import com.glazev.playlistmaker.R
import kotlin.math.min
import kotlin.math.roundToInt

class PlaybackButtonView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val imageBounds = RectF()
    private var playbackIsActive = false
    private val playDrawable: Drawable?
    private val pauseDrawable: Drawable?

    init {
        val attributes = context.obtainStyledAttributes(
            attrs, R.styleable.PlaybackButtonView, defStyleAttr, 0
        )
        try {
            isEnabled = attributes.getBoolean(R.styleable.PlaybackButtonView_android_enabled, isEnabled)
            playDrawable = attributes.getDrawable(R.styleable.PlaybackButtonView_playIcon)
            pauseDrawable = attributes.getDrawable(R.styleable.PlaybackButtonView_pauseIcon)
        } finally {
            attributes.recycle()
        }
        isClickable = true
        isFocusable = true
        contentDescription = context.getString(R.string.playback_play)
    }

    fun setPlaying(isPlaying: Boolean) {
        if (playbackIsActive == isPlaying) return
        playbackIsActive = isPlaying
        contentDescription = context.getString(
            if (isPlaying) R.string.playback_pause else R.string.playback_play
        )
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val contentWidth = (w - paddingLeft - paddingRight).coerceAtLeast(0)
        val contentHeight = (h - paddingTop - paddingBottom).coerceAtLeast(0)
        val size = min(contentWidth, contentHeight).toFloat()
        val left = paddingLeft + (contentWidth - size) / 2f
        val top = paddingTop + (contentHeight - size) / 2f
        imageBounds.set(left, top, left + size, top + size)
        val drawableLeft = imageBounds.left.roundToInt()
        val drawableTop = imageBounds.top.roundToInt()
        val drawableRight = imageBounds.right.roundToInt()
        val drawableBottom = imageBounds.bottom.roundToInt()
        playDrawable?.setBounds(drawableLeft, drawableTop, drawableRight, drawableBottom)
        pauseDrawable?.setBounds(drawableLeft, drawableTop, drawableRight, drawableBottom)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val drawable = if (playbackIsActive) pauseDrawable else playDrawable
        drawable?.draw(canvas)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled || !isClickable) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                isPressed = true
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (event.x < 0 || event.x >= width || event.y < 0 || event.y >= height) {
                    isPressed = false
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                val shouldClick = isPressed && event.x >= 0 && event.x < width &&
                    event.y >= 0 && event.y < height
                isPressed = false
                if (shouldClick) performClick()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                isPressed = false
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        if (!isEnabled || !isClickable) return false
        setPlaying(!playbackIsActive)
        super.performClick()
        return true
    }

    override fun getAccessibilityClassName(): CharSequence = Button::class.java.name
}
