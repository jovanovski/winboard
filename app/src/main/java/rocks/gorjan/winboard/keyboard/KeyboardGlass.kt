package rocks.gorjan.winboard.keyboard

import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Window

/**
 * The iPhone theme's frosted ground: the app behind the keyboard, blurred, under a tint.
 *
 * An input method's window is translucent - it is how a floating keyboard shows the app
 * around it - so a keyboard that paints nothing behind its keys shows whatever is under the
 * window. On its own that is a mess of somebody else's text between the keys. With the
 * window's background blurred it is the glass the iPhone draws: Android 12 can blur what is
 * behind a window's background, and the background here is the theme's tint with the top
 * corners rounded.
 *
 * Only where the device can do it. Cross-window blur is off on lower-end hardware, and it
 * goes off while battery saver is on or when the person has turned it off in the developer
 * options. Without it the keyboard keeps its opaque ground: a translucent keyboard without
 * the blur would be legible over a blank page and nowhere else.
 *
 * Every view that paints the keyboard's ground asks [showing] and paints nothing while it is
 * true. Popups and panels in windows of their own stay opaque, because there is no blur
 * under them.
 */
internal object KeyboardGlass {

    /** Whether the window currently has the blurred background. See [showing]. */
    @Volatile
    var active = false
        private set

    /** Whether [theme] is up with its ground drawn as glass, so the views must leave it clear. */
    fun showing(theme: KeyboardTheme): Boolean = active && theme.chrome?.glass != null

    /** What the window had for a background before the glass went on, to put back. */
    private var original: Drawable? = null
    private var originalSaved = false

    /** The window and tint the glass was last put on, so a repeat call can do nothing. */
    private var appliedTo: Window? = null
    private var appliedTint: Int? = null

    /**
     * Puts the glass on [window] or takes it off, for [theme].
     *
     * Returns whether that changed [active], which is when the views have to repaint.
     */
    fun apply(window: Window, theme: KeyboardTheme, density: Float): Boolean {
        val tint = theme.chrome?.glass
        // A window as tall as the screen would blur the whole screen. An input method's window
        // is as tall as its contents, but this is a promise of the platform's rather than of
        // this app's, so it is checked rather than assumed.
        // TEMPORARY: off while testing whether the blur is what makes the app behind flicker.
        val can = GLASS_ENABLED && tint != null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            window.attributes.height != android.view.ViewGroup.LayoutParams.MATCH_PARENT &&
            window.windowManager.isCrossWindowBlurEnabled
        val was = active
        if (can && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Only when something is actually different. This runs on every
            // `onStartInputView`, and some fields restart input on every keystroke - a new
            // background drawable and a blur radius set again are window attribute changes,
            // and each one relaid the window out, which made the text being typed flicker.
            if (active && appliedTo === window && appliedTint == tint) return false
            if (!originalSaved || appliedTo !== window) {
                original = window.decorView.background
                originalSaved = true
            }
            val radius = CORNER_DP * density
            window.setBackgroundDrawable(GradientDrawable().apply {
                setColor(tint!!)
                cornerRadii = floatArrayOf(radius, radius, radius, radius, 0f, 0f, 0f, 0f)
            })
            window.setBackgroundBlurRadius((BLUR_DP * density).toInt())
            appliedTo = window
            appliedTint = tint
            active = true
        } else {
            if (active && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                window.setBackgroundBlurRadius(0)
                window.setBackgroundDrawable(original)
            }
            appliedTo = null
            appliedTint = null
            active = false
        }
        return was != active
    }

    /** TEMPORARY switch for the flicker test. */
    private const val GLASS_ENABLED = false

    /** How round the glass's top corners are: the iPhone keyboard's sheet. */
    private const val CORNER_DP = 26f

    /** How far the app behind is blurred. Enough that no word behind the keys is legible. */
    private const val BLUR_DP = 30f
}
