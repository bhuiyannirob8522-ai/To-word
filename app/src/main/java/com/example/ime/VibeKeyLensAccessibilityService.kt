package com.example.ime

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.R
import com.example.data.VibeKeyRepository
import com.example.ensureFirebaseInitialized
import com.example.ensureReleaseAppCheckInstalled
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

private const val TAG = "VibeKeyLens"
private const val LENS_IDLE_COLLAPSE_MS = 5_000L
private const val LENS_ACTIVE_DP = 44
private const val LENS_DOCKED_WIDTH_DP = 24
private const val LENS_DOCKED_HEIGHT_DP = 38

class VibeKeyLensAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var repository: VibeKeyRepository

    private var lensView: View? = null
    private var lensIconView: ImageView? = null
    private var lensParams: WindowManager.LayoutParams? = null
    private var popupView: View? = null
    private var popupParams: WindowManager.LayoutParams? = null
    private var explainJob: Job? = null
    private var idleCollapseJob: Job? = null
    private var lastScannedText: String? = null
    private var isCollapsed: Boolean = false
    private var dockedRight: Boolean = true
    private var expandedX: Int = 0
    private var expandedY: Int = 0

    private var popupOriginalText: TextView? = null
    private var popupTranslationText: TextView? = null
    private var popupExplanationText: TextView? = null
    private var popupStatusText: TextView? = null
    private var popupCopyBtn: Button? = null
    private var latestTranslationForCopy: String = ""

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        ensureFirebaseInitialized(this)
        ensureReleaseAppCheckInstalled(this)
        repository = VibeKeyRepository.getInstance(this)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isServiceConnected.value = true
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        hideOverlay()
        instance = null
        _isServiceConnected.value = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        hideOverlay()
        instance = null
        _isServiceConnected.value = false
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Only inspect window content when the user actively drags & releases the magnifying glass.
    }

    override fun onInterrupt() {
        hidePopup()
    }

    fun showOverlay() {
        if (lensView != null) {
            expandLens()
            scheduleIdleCollapse()
            return
        }
        val metrics = resources.displayMetrics
        val lensSizePx = dp(LENS_ACTIVE_DP)
        expandedX = (metrics.widthPixels - lensSizePx - dp(12)).coerceAtLeast(0)
        expandedY = (metrics.heightPixels * 0.42f).toInt()
        dockedRight = true
        isCollapsed = false

        val params = WindowManager.LayoutParams(
            lensSizePx,
            lensSizePx,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = expandedX
            y = expandedY
        }

        val bubble = createLensBubbleView()
        lensParams = params
        lensView = bubble
        try {
            windowManager.addView(bubble, params)
            _isOverlayVisible.value = true
            scheduleIdleCollapse()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to add lens overlay", e)
            lensView = null
            lensIconView = null
            lensParams = null
            _isOverlayVisible.value = false
        }
    }

    fun hideOverlay() {
        idleCollapseJob?.cancel()
        explainJob?.cancel()
        hidePopup()
        lensView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        lensView = null
        lensIconView = null
        lensParams = null
        isCollapsed = false
        _isOverlayVisible.value = false
    }

    private fun scheduleIdleCollapse() {
        idleCollapseJob?.cancel()
        if (lensView == null || popupView != null) return
        idleCollapseJob = serviceScope.launch {
            kotlinx.coroutines.delay(LENS_IDLE_COLLAPSE_MS)
            if (lensView != null && popupView == null && !isCollapsed) {
                collapseLensToEdge()
            }
        }
    }

    private fun collapseLensToEdge() {
        val view = lensView ?: return
        val params = lensParams ?: return
        val metrics = resources.displayMetrics
        expandedX = params.x
        expandedY = params.y
        val centerX = params.x + params.width / 2
        dockedRight = centerX >= metrics.widthPixels / 2
        isCollapsed = true

        val dockedW = dp(LENS_DOCKED_WIDTH_DP)
        val dockedH = dp(LENS_DOCKED_HEIGHT_DP)
        view.background = ImeUiDrawables.liquidGlassEdgePill(this, dockedRight)
        lensIconView?.apply {
            setColorFilter(ImeUiDrawables.COLOR_DARK_TEXT)
            setPadding(
                dp(if (dockedRight) 5 else 3),
                dp(9),
                dp(if (dockedRight) 3 else 5),
                dp(9)
            )
        }
        view.animate().alpha(0.55f).scaleX(0.95f).scaleY(0.95f).setDuration(200).start()

        params.width = dockedW
        params.height = dockedH
        params.x = if (dockedRight) (metrics.widthPixels - dockedW).coerceAtLeast(0) else 0
        params.y = expandedY.coerceIn(dp(48), (metrics.heightPixels - dockedH - dp(24)).coerceAtLeast(dp(48)))
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: Exception) {
        }
    }

    private fun expandLens() {
        val view = lensView ?: return
        val params = lensParams ?: return
        if (!isCollapsed) {
            view.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(140).start()
            return
        }
        val metrics = resources.displayMetrics
        val sizePx = dp(LENS_ACTIVE_DP)
        isCollapsed = false

        view.background = ImeUiDrawables.liquidGlassLensBubble(this)
        lensIconView?.apply {
            setColorFilter(ImeUiDrawables.COLOR_LIME)
            setPadding(dp(11), dp(11), dp(11), dp(11))
        }
        view.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(180).start()

        params.width = sizePx
        params.height = sizePx
        params.x = if (dockedRight) {
            (metrics.widthPixels - sizePx - dp(12)).coerceAtLeast(0)
        } else {
            dp(12)
        }
        params.y = params.y.coerceIn(dp(28), (metrics.heightPixels - sizePx - dp(24)).coerceAtLeast(dp(28)))
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: Exception) {
        }
    }

    fun toggleOverlay() {
        if (lensView != null) hideOverlay() else showOverlay()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createLensBubbleView(): View {
        val container = FrameLayout(this).apply {
            background = ImeUiDrawables.liquidGlassLensBubble(this@VibeKeyLensAccessibilityService)
            elevation = dp(10).toFloat()
        }

        val icon = ImageView(this).apply {
            setImageResource(R.drawable.ic_kb_lens)
            setColorFilter(ImeUiDrawables.COLOR_LIME)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            contentDescription = "TransKey Screen Lens"
            setPadding(dp(11), dp(11), dp(11), dp(11))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        lensIconView = icon
        container.addView(icon)

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false
        var wokeFromCollapsed = false

        container.setOnTouchListener { v, event ->
            val params = lensParams ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    idleCollapseJob?.cancel()
                    wokeFromCollapsed = isCollapsed
                    if (isCollapsed) {
                        expandLens()
                    }
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    v.animate().alpha(1f).scaleX(1.12f).scaleY(1.12f).setDuration(90).start()
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > dp(4) || abs(dy) > dp(4)) {
                        moved = true
                    }
                    val metrics = resources.displayMetrics
                    params.x = (initialX + dx).coerceIn(0, (metrics.widthPixels - params.width).coerceAtLeast(0))
                    params.y = (initialY + dy).coerceIn(dp(24), (metrics.heightPixels - params.height).coerceAtLeast(dp(24)))
                    try {
                        windowManager.updateViewLayout(v, params)
                    } catch (_: Exception) {
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(110).start()
                    v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    val centerX = params.x + params.width / 2
                    val centerY = params.y + params.height / 2
                    if (moved) {
                        inspectAndTranslateAt(centerX, centerY)
                    } else if (!wokeFromCollapsed) {
                        // Quick tap toggles popup visibility or rescans current area
                        if (popupView != null) {
                            hidePopup()
                        } else {
                            inspectAndTranslateAt(centerX, centerY)
                        }
                    }
                    scheduleIdleCollapse()
                    true
                }

                else -> false
            }
        }
        return container
    }

    private fun inspectAndTranslateAt(screenX: Int, screenY: Int) {
        val detected = findBestTextAtPoint(screenX, screenY)
        if (detected.isNullOrBlank()) {
            showPopupAt(
                anchorX = screenX,
                anchorY = screenY,
                original = "No message found",
                status = "Drag the lens directly over a chat message",
                translation = "",
                explanation = "",
                showCopy = false
            )
            return
        }

        if (detected == lastScannedText && popupView != null && latestTranslationForCopy.isNotEmpty()) {
            return
        }
        lastScannedText = detected

        showPopupAt(
            anchorX = screenX,
            anchorY = screenY,
            original = detected,
            status = "Translating to বাংলা…",
            translation = "",
            explanation = "",
            showCopy = false
        )

        explainJob?.cancel()
        explainJob = serviceScope.launch {
            try {
                val res = repository.explainInBangla(detected)
                latestTranslationForCopy = res.translationBn
                popupStatusText?.text = "বাংলা অনুবাদ • ${res.latencyMs} ms"
                popupStatusText?.setTextColor(COLOR_LIME)
                popupTranslationText?.visibility = View.VISIBLE
                popupTranslationText?.text = res.translationBn
                popupExplanationText?.visibility = if (res.explanationBn.isNotBlank()) View.VISIBLE else View.GONE
                popupExplanationText?.text = "সহজ অর্থ: ${res.explanationBn}"
                popupCopyBtn?.visibility = View.VISIBLE
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Lens translation timed out", e)
                popupStatusText?.text = "Timed out — drag again"
                popupStatusText?.setTextColor(COLOR_MAGENTA)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Lens translation failed", e)
                popupStatusText?.text = e.localizedMessage ?: "Translation failed"
                popupStatusText?.setTextColor(COLOR_MAGENTA)
            }
        }
    }

    private fun findBestTextAtPoint(screenX: Int, screenY: Int): String? {
        val candidates = mutableListOf<Pair<String, Int>>() // (text, area)
        val selfPkg = packageName

        val windowList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            windows
        } else {
            emptyList()
        }

        if (windowList.isNotEmpty()) {
            for (win in windowList) {
                val root = try {
                    win.root
                } catch (_: Exception) {
                    null
                } ?: continue
                if (root.packageName?.toString() == selfPkg && lensView != null) {
                    continue
                }
                collectTextNodesAt(root, screenX, screenY, candidates)
            }
        }

        if (candidates.isEmpty()) {
            rootInActiveWindow?.let { root ->
                collectTextNodesAt(root, screenX, screenY, candidates)
            }
        }

        // Prefer the tightest readable node under the finger, prioritizing actual message text over 1-char glyphs.
        val filtered = candidates.filter { (text, _) -> text.length >= 2 }
        return (if (filtered.isNotEmpty()) filtered else candidates)
            .minByOrNull { (_, area) -> area }
            ?.first
    }

    private fun collectTextNodesAt(
        node: AccessibilityNodeInfo?,
        screenX: Int,
        screenY: Int,
        out: MutableList<Pair<String, Int>>
    ) {
        if (node == null) return
        try {
            val rect = Rect()
            node.getBoundsInScreen(rect)
            if (!rect.isEmpty && rect.contains(screenX, screenY)) {
                val rawText = node.text?.toString()?.trim()
                val desc = node.contentDescription?.toString()?.trim()
                val best = when {
                    !rawText.isNullOrEmpty() -> rawText
                    !desc.isNullOrEmpty() && desc.length >= 4 -> desc
                    else -> null
                }
                if (!best.isNullOrEmpty() && node.isVisibleToUser) {
                    val area = (rect.width().coerceAtLeast(1) * rect.height().coerceAtLeast(1))
                    val screenArea = resources.displayMetrics.widthPixels * resources.displayMetrics.heightPixels
                    if (area < screenArea * 0.65f) {
                        out.add(best to area)
                    }
                }
                for (i in 0 until node.childCount) {
                    collectTextNodesAt(node.getChild(i), screenX, screenY, out)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Skipped stale accessibility node", e)
        }
    }

    private fun showPopupAt(
        anchorX: Int,
        anchorY: Int,
        original: String,
        status: String,
        translation: String,
        explanation: String,
        showCopy: Boolean
    ) {
        if (popupView == null) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = ImeUiDrawables.glassTray(
                    this@VibeKeyLensAccessibilityService,
                    cornerDp = 22,
                    fillColor = Color.parseColor("#F0181C24"),
                    borderColor = Color.parseColor("#33FFFFFF")
                )
                elevation = dp(12).toFloat()
                setPadding(dp(16), dp(12), dp(16), dp(14))
            }

            // Minimal subtle handle bar
            card.addView(
                View(this).apply {
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#44FFFFFF"))
                        cornerRadius = dp(999).toFloat()
                    }
                    layoutParams = LinearLayout.LayoutParams(
                        dp(36),
                        dp(3)
                    ).apply {
                        gravity = Gravity.CENTER_HORIZONTAL
                        bottomMargin = dp(8)
                    }
                }
            )

            // Header row
            val header = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }

            val statusTv = TextView(this).apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(COLOR_CYAN)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            popupStatusText = statusTv
            header.addView(statusTv)

            val closeBtn = ImageButton(this).apply {
                setImageResource(R.drawable.ic_kb_close)
                setColorFilter(COLOR_MUTED)
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                contentDescription = "Close translation"
                background = ImeUiDrawables.glassTray(
                    this@VibeKeyLensAccessibilityService,
                    cornerDp = 999,
                    fillColor = Color.parseColor("#661A2033")
                )
                setPadding(dp(7), dp(7), dp(7), dp(7))
                layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
                setOnClickListener { hidePopup() }
            }
            header.addView(closeBtn)
            card.addView(header)

            val originalTv = TextView(this).apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setTextColor(COLOR_MUTED)
                maxLines = 2
                setPadding(0, dp(6), 0, dp(4))
            }
            popupOriginalText = originalTv
            card.addView(originalTv)

            val translationTv = TextView(this).apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(COLOR_INK)
                setPadding(0, dp(2), 0, dp(4))
            }
            popupTranslationText = translationTv
            card.addView(translationTv)

            val explainTv = TextView(this).apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setTextColor(COLOR_CYAN)
                setPadding(0, dp(2), 0, dp(6))
            }
            popupExplanationText = explainTv
            card.addView(explainTv)

            val actionRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.END
            }
            val copyBtn = Button(this).apply {
                text = "Copy বাংলা"
                isAllCaps = false
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(COLOR_DARK_TEXT)
                background = ImeUiDrawables.clayPill(
                    this@VibeKeyLensAccessibilityService,
                    ImeUiDrawables.COLOR_LIME,
                    ImeUiDrawables.COLOR_LIME_PRESS
                )
                setPadding(dp(14), dp(4), dp(14), dp(4))
                minHeight = dp(36)
                minimumHeight = dp(36)
                stateListAnimator = null
                setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    if (latestTranslationForCopy.isNotEmpty()) {
                        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("TransKey Bangla", latestTranslationForCopy))
                        text = "Copied!"
                    }
                }
            }
            popupCopyBtn = copyBtn
            actionRow.addView(copyBtn)

            val hideLensBtn = Button(this).apply {
                text = "Hide Lens"
                isAllCaps = false
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                setTextColor(COLOR_MUTED)
                background = null
                minHeight = dp(34)
                minimumHeight = dp(34)
                setOnClickListener { hideOverlay() }
            }
            actionRow.addView(hideLensBtn)
            card.addView(actionRow)

            val metrics = resources.displayMetrics
            val popupWidth = (metrics.widthPixels - dp(32)).coerceAtMost(dp(340))
            val params = WindowManager.LayoutParams(
                popupWidth,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = ((metrics.widthPixels - popupWidth) / 2).coerceAtLeast(dp(12))
                y = (anchorY - dp(195)).coerceIn(dp(48), (metrics.heightPixels - dp(240)).coerceAtLeast(dp(48)))
            }

            popupView = card
            popupParams = params
            try {
                windowManager.addView(card, params)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to add lens popup", e)
                popupView = null
                popupParams = null
            }
        } else {
            val metrics = resources.displayMetrics
            popupParams?.let { params ->
                params.y = if (anchorY > metrics.heightPixels / 2) {
                    (anchorY - dp(200)).coerceAtLeast(dp(48))
                } else {
                    (anchorY + dp(46)).coerceAtMost((metrics.heightPixels - dp(220)).coerceAtLeast(dp(48)))
                }
                try {
                    windowManager.updateViewLayout(popupView, params)
                } catch (_: Exception) {
                }
            }
        }

        popupStatusText?.text = status
        popupStatusText?.setTextColor(COLOR_CYAN)
        popupOriginalText?.text = "\"$original\""
        popupTranslationText?.text = translation
        popupTranslationText?.visibility = if (translation.isNotEmpty()) View.VISIBLE else View.GONE
        popupExplanationText?.text = explanation
        popupExplanationText?.visibility = if (explanation.isNotEmpty()) View.VISIBLE else View.GONE
        popupCopyBtn?.text = "Copy বাংলা"
        popupCopyBtn?.visibility = if (showCopy) View.VISIBLE else View.GONE
    }

    private fun hidePopup() {
        explainJob?.cancel()
        popupView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        popupView = null
        popupParams = null
        lastScannedText = null
        latestTranslationForCopy = ""
        scheduleIdleCollapse()
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()

    companion object {
        @Volatile
        private var instance: VibeKeyLensAccessibilityService? = null

        private val _isServiceConnected = MutableStateFlow(false)
        val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()

        private val _isOverlayVisible = MutableStateFlow(false)
        val isOverlayVisible: StateFlow<Boolean> = _isOverlayVisible.asStateFlow()

        fun toggleOverlayIfConnected(): Boolean {
            val svc = instance ?: return false
            svc.toggleOverlay()
            return true
        }

        fun showOverlayIfConnected(): Boolean {
            val svc = instance ?: return false
            svc.showOverlay()
            return true
        }

        fun hideOverlayIfConnected() {
            instance?.hideOverlay()
        }

        private val COLOR_LENS_BG = Color.parseColor("#EE101219")
        private val COLOR_CARD_BG = Color.parseColor("#F50C0E14")
        private val COLOR_BORDER = Color.parseColor("#2E3448")
        private val COLOR_LIME = Color.parseColor("#60A5FA")
        private val COLOR_CYAN = Color.parseColor("#94A3B8")
        private val COLOR_MAGENTA = Color.parseColor("#EF6C6C")
        private val COLOR_INK = Color.parseColor("#F3F5F8")
        private val COLOR_MUTED = Color.parseColor("#9BA3B4")
        private val COLOR_DARK_TEXT = Color.parseColor("#0A192F")
    }
}
