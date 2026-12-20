package dev.quiet.tv

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce

fun Context.dp(value: Int) = (value * resources.displayMetrics.density + .5f).toInt()

class Views(val context: Context, val home: Home, val font: Typeface) {
    private val light = home.wallpaper == 2
    val ink = Color.parseColor(if (light) "#19262D" else "#F4F7FA")
    val accent = Color.parseColor(if (light) "#106A62" else "#97E5D3")
    private val panel = Color.parseColor(if (light) "#D7DFE5" else "#242C36")
    val width = context.dp((context.resources.configuration.screenWidthDp - 90) / 5)
    val height = width * 9 / 16
    val animate = !home.performance && home.motion != 2 && ValueAnimator.areAnimatorsEnabled()

    fun background() = when (home.wallpaper) {
        1 -> GradientDrawable(GradientDrawable.Orientation.TL_BR,
            intArrayOf(0xff203e49.toInt(), 0xff191d31.toInt(), 0xff101318.toInt()))
        2 -> GradientDrawable().apply { setColor(0xffeef2f5.toInt()) }
        else -> GradientDrawable().apply { setColor(0xff101318.toInt()) }
    }

    fun line(vertical: Boolean = false) = LinearLayout(context).apply {
        orientation = if (vertical) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        clipChildren = false
        clipToPadding = false
        gravity = if (vertical) Gravity.START else Gravity.CENTER_VERTICAL
    }

    fun text(value: String, size: Int = 16) = TextView(context).apply {
        text = value
        typeface = font
        textSize = size.toFloat()
        setTextColor(ink)
        isSingleLine = true
        ellipsize = TextUtils.TruncateAt.END
        includeFontPadding = false
    }

    private fun shape(fill: Int, stroke: Int = 0) = GradientDrawable().apply {
        cornerRadius = context.dp(17).toFloat()
        setColor(fill)
        if (stroke != 0) setStroke(context.dp(3), stroke)
    }

    fun button(label: String, key: String = label, action: () -> Unit) =
        text(label, 15).apply {
            tag = key
            isFocusable = true
            gravity = Gravity.CENTER
            setPadding(context.dp(16), 0, context.dp(16), 0)
            minHeight = context.dp(44)
            background = shape(panel)
            if (key == "Search") {
                text = ""
                contentDescription = label
                val icon = context.getDrawable(R.drawable.search)!!.mutate()
                icon.setTint(ink)
                setCompoundDrawablesWithIntrinsicBounds(icon, null, null, null)
            }
            setOnFocusChangeListener { _, focused ->
                background = shape(if (focused) accent else panel)
                val color = if (focused) (if (light) Color.WHITE else Color.BLACK) else ink
                setTextColor(color)
                compoundDrawables[0]?.setTint(color)
            }
            setOnClickListener { action() }
        }

    fun tile(app: App, key: String, hidden: Boolean, bind: (ImageView) -> Unit): LinearLayout {
        val frame = line(true)
        val image = ImageView(context).apply {
            background = shape(panel)
            clipToOutline = true
            scaleType = ImageView.ScaleType.FIT_XY
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        bind(image)
        val title = text(app.name, 17).apply {
            gravity = Gravity.CENTER
            alpha = 0f
        }
        frame.addView(image, width - context.dp(16), height - context.dp(9))
        frame.addView(title, width - context.dp(16), context.dp(40))
        frame.setPadding(context.dp(8), context.dp(10), context.dp(8), 0)
        frame.tag = key
        frame.isFocusable = true
        frame.contentDescription = app.name + if (hidden) ", hidden" else ""
        if (hidden) image.alpha = .55f
        val zoomSpring = if (animate && home.motion == 0 && home.scale > 0)
            SpringAnimation(image, DynamicAnimation.SCALE_X).apply {
                spring = SpringForce(1f).setDampingRatio(.78f).setStiffness(510f)
                addUpdateListener { _, value, _ -> image.scaleY = value }
            } else null
        frame.setOnFocusChangeListener { _, focused ->
            image.foreground = if (focused) shape(Color.TRANSPARENT, accent) else null
            image.elevation = if (focused && !home.performance) context.dp(7).toFloat() else 0f
            val zoom = if (focused) 1f + home.scale / 100f else 1f
            if (zoomSpring != null) zoomSpring.animateToFinalPosition(zoom)
            else { image.scaleX = zoom; image.scaleY = zoom }
            val opacity = if (focused) 1f else 0f
            if (animate) title.animate().alpha(opacity).setDuration(if (home.motion == 0) 150L else 70L)
            else title.alpha = opacity
        }
        return frame
    }
}
