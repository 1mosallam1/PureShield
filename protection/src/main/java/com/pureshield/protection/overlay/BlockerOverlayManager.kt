package com.pureshield.protection.overlay

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale

/**
 * Displays a calm full-screen SYSTEM_ALERT_WINDOW recovery overlay whenever
 * adult content, a blocked app, or a protected Settings screen is triggered.
 */
object BlockerOverlayManager {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeOverlay: View? = null

    fun show(
        context: Context,
        titleText: String? = null,
        messageText: String? = null
    ) {
        val appContext = context.applicationContext
        if (!Settings.canDrawOverlays(appContext)) return

        mainHandler.post {
            if (activeOverlay != null) return@post

            val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return@post
            val isArabic = Locale.getDefault().language.startsWith("ar")

            val title = titleText ?: if (isArabic) {
                "تم الحجب لحمايتك"
            } else {
                "Blocked to Protect Your Progress"
            }

            val message = messageText ?: if (isArabic) {
                "خذ نفسًا عميقًا لمدة 10 ثوانٍ.\nرغبة اللحظة عابرة، لكن ثباتك يستمر."
            } else {
                "Take a calm breath for 10 seconds.\nThe urge is temporary — your progress lasts."
            }

            val buttonLabel = if (isArabic) "العودة بأمان" else "Return Safely"

            val root = LinearLayout(appContext).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundColor(Color.parseColor("#F50A0F1A"))
                setPadding(64, 96, 64, 96)
            }

            val card = LinearLayout(appContext).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(56, 72, 56, 64)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#111827"))
                    cornerRadius = 42f
                    setStroke(2, Color.parseColor("#10B981"))
                }
            }

            val shieldBadge = TextView(appContext).apply {
                text = if (isArabic) "درع الحماية" else "PureShield"
                textSize = 14f
                setTextColor(Color.parseColor("#10B981"))
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, 24)
            }

            val titleView = TextView(appContext).apply {
                text = title
                textSize = 24f
                setTextColor(Color.parseColor("#F1F5F9"))
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, 24)
            }

            val messageView = TextView(appContext).apply {
                text = message
                textSize = 16f
                setTextColor(Color.parseColor("#CBD5E1"))
                gravity = Gravity.CENTER
                setLineSpacing(8f, 1.15f)
                setPadding(0, 0, 0, 48)
            }

            val actionButton = Button(appContext).apply {
                text = buttonLabel
                textSize = 16f
                setTextColor(Color.parseColor("#022C22"))
                setTypeface(null, Typeface.BOLD)
                setPadding(64, 28, 64, 28)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#10B981"))
                    cornerRadius = 28f
                }
                setOnClickListener {
                    dismiss(appContext)
                    val launchIntent = appContext.packageManager.getLaunchIntentForPackage(appContext.packageName)
                    if (launchIntent != null) {
                        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        runCatching { appContext.startActivity(launchIntent) }
                    }
                }
            }

            card.addView(shieldBadge)
            card.addView(titleView)
            card.addView(messageView)
            card.addView(actionButton)
            root.addView(
                card,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )

            val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                layoutType,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.CENTER
            }

            runCatching {
                wm.addView(root, params)
                activeOverlay = root
            }
        }
    }

    fun dismiss(context: Context) {
        val appContext = context.applicationContext
        mainHandler.post {
            val view = activeOverlay ?: return@post
            val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            runCatching { wm?.removeView(view) }
            activeOverlay = null
        }
    }
}
