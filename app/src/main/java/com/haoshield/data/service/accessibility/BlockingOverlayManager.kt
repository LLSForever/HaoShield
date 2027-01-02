package com.haoshield.data.service.accessibility

import android.content.Context
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.Button
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.haoshield.R
import com.haoshield.data.local.SettingsPreferencesDataStore
import com.haoshield.domain.Hao
import com.haoshield.domain.di.ApplicationScope
import com.haoshield.domain.model.ThemePreference
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BlockingOverlayManager @Inject constructor(
    @ApplicationContext private val context: Context,
    settingsPreferencesDataStore: SettingsPreferencesDataStore,
    @ApplicationScope applicationScope: CoroutineScope,
) {
    private val windowManager: WindowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private val mainHandler = Handler(Looper.getMainLooper())
    private var revealUnblock: Runnable? = null
    private var settleBreath: Runnable? = null
    private var pendingStepAway: (() -> Unit)? = null
    private var melting = false

    // Whether the cached view is currently attached to the window manager.
    private var attached: Boolean = false

    // The overlay is inflated once and reused — re-inflating on every block added latency to the
    // moment the boundary appears, widening the flash of the app underneath. It is only rebuilt
    // when the resolved light/dark ground changes.
    private var overlayView: View? = null
    private var overlayIsDark: Boolean? = null

    // The user's appearance choice, mirrored here so show() stays synchronous.
    @Volatile private var themePreference: ThemePreference = ThemePreference.SYSTEM

    init {
        applicationScope.launch {
            settingsPreferencesDataStore.observeThemePreference().collect { preference ->
                themePreference = preference
            }
        }
    }

    private val overlayParams: WindowManager.LayoutParams by lazy {
        WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            // Focusable (no FLAG_NOT_FOCUSABLE) so the buttons are tappable and the back key can't
            // slip past the boundary into the resting app. NO_LIMITS lets the paper run under the
            // status and navigation bars on older Android, where the bars would otherwise frame a
            // strip of the resting page.
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.CENTER
            // From Android 11 an overlay window is fitted inside the system bars by default, which
            // left the page showing under the gesture bar. Cover edge to edge, cutout included;
            // the boundary's content is centred, so it stays clear of the bars on its own.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                fitInsetsTypes = 0
                fitInsetsSides = 0
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    /** Whether the boundary is currently attached and covering the screen. */
    val isShowing: Boolean
        get() = attached

    fun canDrawOverlay(): Boolean = Settings.canDrawOverlays(context)

    /**
     * Show the calm protected screen over a blocked app. It stays until the user makes a conscious
     * choice — [onUnblock] to write an intention and let the app through, or [onStepAway] to leave.
     */
    fun show(
        onUnblock: () -> Unit,
        onStepAway: () -> Unit,
        onOpenSession: () -> Unit,
        isRelock: Boolean = false,
        messageRes: Int? = null,
        showOpenSession: Boolean = true,
        pauseBeforeUnblock: Boolean = false,
    ) {
        if (!canDrawOverlay() || attached) return

        val view = viewFor(dark = resolveDark())

        // A re-lock (a temporary unblock that expired) reads differently from a first block — it
        // acknowledges the time that passed and invites renewal rather than just "resting".
        // A site brings its own words: what rests is a site, and not always for a session.
        view.findViewById<TextView>(R.id.overlay_message).setText(
            messageRes ?: if (isRelock) R.string.overlay_relock_message else R.string.overlay_resting_now,
        )

        // Rewire the actions each time — the callbacks close over the current blocked package.
        val unblock = view.findViewById<TextView>(R.id.overlay_unblock_action)
        unblock.setOnClickListener { onUnblock() }
        cancelUnblockPause()
        if (pauseBeforeUnblock) {
            // One breath before the way through appears, so the impulse has a moment to settle.
            beginBreath(view, unblock)
        } else {
            // Hard block and a session block have no pause: the question is already settled.
            showSettled(view, unblock, animate = false)
        }
        val step = view.findViewById<TextView>(R.id.overlay_step_away_action)
        step.animate().cancel()
        step.alpha = 1f
        step.translationY = 0f
        step.scaleY = 1f
        melting = false
        pendingStepAway = null
        view.findViewById<LakeSceneView>(R.id.overlay_lake).resetMelt()
        step.setOnClickListener { tap ->
            beginMelt(view, tap, onStepAway)
        }
        // Outside a session (a site resting for set hours or a spent allowance) there is no
        // session to return to. The view is reused, so its visibility is set every time.
        view.findViewById<TextView>(R.id.overlay_open_session_action).apply {
            visibility = if (showOpenSession) View.VISIBLE else View.GONE
            setOnClickListener { onOpenSession() }
        }

        runCatching { windowManager.addView(view, overlayParams) }
            .onSuccess { attached = true }
    }

    fun hide() {
        cancelUnblockPause()
        // A dismiss in the middle of the melt still has to leave, or the boundary would
        // vanish and the blocked app would stay in front.
        finishStepAway()
        overlayView?.findViewById<LakeSceneView>(R.id.overlay_lake)?.pauseMotion()
        if (!attached) return
        overlayView?.let { view -> runCatching { windowManager.removeView(view) } }
        attached = false
    }

    private fun beginMelt(view: View, step: View, onStepAway: () -> Unit) {
        if (melting) return
        melting = true
        pendingStepAway = onStepAway
        step.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        val lake = view.findViewById<LakeSceneView>(R.id.overlay_lake)
        val reduce = reduceMotion()
        val x = step.x + step.width / 2f
        val y = step.y + step.height / 2f
        if (!reduce) {
            step.animate()
                .alpha(0f)
                .scaleY(0.72f)
                .translationY(10f * view.resources.displayMetrics.density)
                .setDuration(LakeSceneView.MELT_MS)
                .setInterpolator(AccelerateDecelerateInterpolator())
                .start()
        } else {
            step.animate().alpha(0f).setDuration(180L).start()
        }
        lake.playMelt(x, y, reduce) {
            if (reduce) {
                mainHandler.postDelayed({ finishStepAway() }, 180L)
            } else {
                finishStepAway()
            }
        }
    }

    private fun finishStepAway() {
        val action = pendingStepAway ?: return
        pendingStepAway = null
        melting = false
        action()
    }

    private fun beginBreath(view: View, unblock: TextView) {
        val breathLabel = view.findViewById<TextView>(R.id.overlay_breath_label)
        val settled = view.findViewById<View>(R.id.overlay_settled)
        val lake = view.findViewById<LakeSceneView>(R.id.overlay_lake)
        val reduceMotion = reduceMotion()

        settled.animate().cancel()
        breathLabel.animate().cancel()
        settled.visibility = View.GONE
        settled.alpha = 0f
        breathLabel.visibility = View.VISIBLE
        breathLabel.alpha = 1f
        unblock.visibility = View.INVISIBLE
        unblock.isClickable = false
        lake.beginBreath(Hao.BREATH_MILLIS.toLong(), reduceMotion)

        val settle = Runnable { showSettled(view, unblock, animate = true) }
        settleBreath = settle
        revealUnblock = settle
        mainHandler.postDelayed(settle, Hao.BREATH_MILLIS.toLong())
    }

    private fun showSettled(view: View, unblock: TextView, animate: Boolean) {
        val breathLabel = view.findViewById<TextView>(R.id.overlay_breath_label)
        val settled = view.findViewById<View>(R.id.overlay_settled)
        val lake = view.findViewById<LakeSceneView>(R.id.overlay_lake)
        if (animate) lake.settle(reduceMotion()) else lake.showSettledStill(reduceMotion())
        unblock.visibility = View.VISIBLE
        unblock.isClickable = true

        if (!animate || reduceMotion()) {
            breathLabel.animate().cancel()
            settled.animate().cancel()
            breathLabel.visibility = View.GONE
            breathLabel.alpha = 1f
            settled.visibility = View.VISIBLE
            settled.alpha = 1f
            return
        }

        breathLabel.animate()
            .alpha(0f)
            .setDuration(SETTLE_FADE_MS)
            .setInterpolator(AccelerateDecelerateInterpolator())
            .withEndAction {
                breathLabel.visibility = View.GONE
                breathLabel.alpha = 1f
                settled.visibility = View.VISIBLE
                settled.alpha = 0f
                settled.animate()
                    .alpha(1f)
                    .setDuration(SETTLE_FADE_MS)
                    .setInterpolator(AccelerateDecelerateInterpolator())
                    .start()
            }
            .start()
    }

    private fun cancelUnblockPause() {
        revealUnblock?.let { mainHandler.removeCallbacks(it) }
        revealUnblock = null
        settleBreath?.let { mainHandler.removeCallbacks(it) }
        settleBreath = null
        overlayView?.let { view ->
            view.findViewById<LakeSceneView>(R.id.overlay_lake)?.pauseMotion()
            view.findViewById<View>(R.id.overlay_breath_label)?.animate()?.cancel()
            view.findViewById<View>(R.id.overlay_settled)?.animate()?.cancel()
        }
    }

    private fun reduceMotion(): Boolean =
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f

    private companion object {
        const val SETTLE_FADE_MS = 280L
    }

    /**
     * The overlay lives in its own window, so it does not inherit the app's in-process theme
     * choice — it would otherwise always follow the system. Inflating from a configuration-
     * overridden context makes values-night resolve to what the user actually picked.
     */
    private fun viewFor(dark: Boolean): View {
        overlayView?.let { cached ->
            if (overlayIsDark == dark) return cached
        }

        val configuration = Configuration(context.resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        }
        val themedContext = context.createConfigurationContext(configuration)
        val view = LayoutInflater.from(themedContext)
            .inflate(R.layout.view_blocking_overlay, null)
        dressOverlay(view, themedContext)

        overlayView = view
        overlayIsDark = dark
        return view
    }

    private fun dressOverlay(view: View, themedContext: Context) {
        val ink = ContextCompat.getColor(themedContext, R.color.hao_ink)
        val paper = ContextCompat.getColor(themedContext, R.color.hao_paper)
        view.findViewById<TextView>(R.id.overlay_step_away_action).apply {
            background = StepAwayWashDrawable(ink)
            accessibilityDelegate = object : View.AccessibilityDelegate() {
                override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    info.className = Button::class.java.name
                }
            }
        }
        view.findViewById<TextView>(R.id.overlay_unblock_action).background = WaterClearingDrawable(paper)
        view.findViewById<TextView>(R.id.overlay_breath_label).background = WaterClearingDrawable(paper)
    }

    private fun resolveDark(): Boolean = when (themePreference) {
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
        ThemePreference.SYSTEM ->
            (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
    }
}
