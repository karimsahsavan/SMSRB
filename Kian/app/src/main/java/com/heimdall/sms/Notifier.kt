package com.heimdall.sms

import android.animation.ObjectAnimator
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.os.VibrationEffect
import android.os.Vibrator
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.provider.Telephony
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.TextView
import android.view.MotionEvent
import android.graphics.drawable.GradientDrawable
import android.widget.LinearLayout
import androidx.core.app.NotificationCompat

/**
 * One notification slot for incoming SMS:
 *  - a new message replaces the previous one immediately;
 *  - it stays in the status bar until the user touches it (read);
 *  - 30 seconds after it was read it is removed.
 */
object Notifier {
    const val ID = 4100
    const val ACT_READ = "com.heimdall.sms.ACT_READ"
    const val ACT_CANCEL = "com.heimdall.sms.ACT_CANCEL"
    const val ACT_POPUP_OFF = "com.heimdall.sms.ACT_POPUP_OFF"
    const val CANCEL_DELAY = 30_000L
    const val POPUP_MS = 120_000L
    private const val REQ_OPEN = 11
    private const val REQ_READ = 12
    private const val REQ_CANCEL = 13
    private const val REQ_OTP = 14

    /** Vibration for a new message: three pulses, easy to feel in a pocket. */
    val VIBE = longArrayOf(0, 220, 110, 220, 110, 380)

    private val h = Handler(Looper.getMainLooper())
    private var ring: Ringtone? = null
    private var appCtx: Context? = null
    private val cancelRun = Runnable { appCtx?.let { cancelNow(it) } }

    private fun actionPi(c: Context, action: String, req: Int): PendingIntent =
        PendingIntent.getBroadcast(c, req, Intent(c, NotifActionReceiver::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    fun show(c: Context, addr: String, body: String, date: Long, otp: String?) {
        val app = c.applicationContext; appCtx = app
        Fonts.load(app)
        val prefs = Prefs(app)
        C.use(prefs.theme, prefs.dark)
        cancelPending(app)                       // a new SMS replaces the old one right away
        prefs.notifAddr = addr
        val name = Names.get(app, addr)
        val time = fmtTime(date)
        val nm = app.getSystemService(NotificationManager::class.java)

        val pref = prefs.notificationSound
        val soundUri: Uri? = when (pref) {
            "silent" -> null
            "" -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            else -> try { Uri.parse(pref) } catch (_: Exception) { RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) }
        }
        // The on-screen card plays sound + vibration itself; a silent notification is still posted so the
        // launcher shows the notification dot on the app icon until the message is read.
        val popupShown = prefs.showPopup && OverlayPopup.canDraw(app) && OverlayPopup.show(app, addr, name, body, date, otp)
        if (popupShown) playAlert(app, soundUri)

        val channelId = if (popupShown) "msg_quiet_v1" else "msg_v3_${(pref.ifEmpty { "default" }).hashCode()}"
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = if (popupShown) {
                NotificationChannel(channelId, "نشان پیام جدید", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "نقطه‌ی پیام جدید روی آیکن برنامه"
                    enableVibration(false); setSound(null, null)
                    enableLights(true); lightColor = C.GREEN
                    setShowBadge(true)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
            } else {
                NotificationChannel(channelId, "پیامک دریافتی", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "اعلان پیامک‌های جدید کیان"
                    enableVibration(true); vibrationPattern = VIBE
                    enableLights(true); lightColor = C.GREEN       // blinking green LED on phones that have one
                    setShowBadge(true)                             // green/colored dot on the app icon
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                    setSound(soundUri, AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                }
            }
            nm.createNotificationChannel(ch)
        }

        val open = PendingIntent.getActivity(app, REQ_OPEN,
            Intent(app, ConversationActivity::class.java).putExtra("addr", addr).putExtra("from_notif", true),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        val b = NotificationCompat.Builder(app, channelId)
            .setSmallIcon(R.drawable.ic_notif)
            .setLargeIcon(avatarBitmap(name))
            .setColor(C.AMBER)
            .setContentTitle(name)
            .setContentText(body)
            .setSubText("پیام جدید  •  $time")
            .setStyle(NotificationCompat.BigTextStyle().bigText(body).setBigContentTitle(name))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(if (popupShown) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_HIGH)
            .setLights(C.GREEN, 500, 700)
            .setBadgeIconType(NotificationCompat.BADGE_ICON_SMALL)
            .setWhen(date).setShowWhen(true)
            .setOnlyAlertOnce(false)
            .setAutoCancel(false)
            .setOngoing(true)                    // stays until the user touches it
            .setContentIntent(open)
            .addAction(0, "✓ خوانده شد", actionPi(app, ACT_READ, REQ_READ))
        if (Build.VERSION.SDK_INT < 26 && !popupShown) { b.setSound(soundUri); b.setVibrate(VIBE) }
        if (!otp.isNullOrBlank()) {
            val copy = PendingIntent.getBroadcast(app, REQ_OTP,
                Intent(app, CopyOtpReceiver::class.java).putExtra("otp_code", otp),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            b.addAction(0, "کپی رمز  $otp", copy)
        }
        try { nm.notify(ID, b.build()) } catch (_: SecurityException) {}

    }

    private fun playAlert(c: Context, uri: Uri?) {
        try {
            val mode = c.getSystemService(AudioManager::class.java).ringerMode
            if (mode == AudioManager.RINGER_MODE_NORMAL && uri != null) {
                ring?.stop()
                ring = RingtoneManager.getRingtone(c, uri)
                ring?.play()
            }
            if (mode != AudioManager.RINGER_MODE_SILENT) {
                val v = c.getSystemService(Vibrator::class.java)
                if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createWaveform(VIBE, -1))
                else v.vibrate(VIBE, -1)
            }
        } catch (_: Exception) {}
    }

    /** The user touched the notification / opened the chat / pressed "read". */
    fun userRead(c: Context, addr: String, force: Boolean = false) {
        val app = c.applicationContext; appCtx = app
        val p = Prefs(app)
        val cur = p.notifAddr
        if (cur.isEmpty()) return
        if (!force && (addr.isEmpty() || !sameAddr(addr, cur))) return
        try {
            app.contentResolver.update(Telephony.Sms.Inbox.CONTENT_URI,
                ContentValues().apply { put("read", 1); put("seen", 1) },
                "address=? AND read=0", arrayOf(cur))
        } catch (_: Exception) {}
        OverlayPopup.dismiss(true)
        scheduleCancel(app)
    }

    private fun scheduleCancel(c: Context) {
        h.removeCallbacks(cancelRun); h.postDelayed(cancelRun, CANCEL_DELAY)
        try {   // backup in case the process is frozen
            val am = c.getSystemService(AlarmManager::class.java)
            val pi = actionPi(c, ACT_CANCEL, REQ_CANCEL)
            val at = System.currentTimeMillis() + CANCEL_DELAY
            if (Build.VERSION.SDK_INT >= 23) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.set(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (_: Exception) {}
    }

    private fun cancelPending(c: Context) {
        h.removeCallbacks(cancelRun)
        try { c.getSystemService(AlarmManager::class.java).cancel(actionPi(c, ACT_CANCEL, REQ_CANCEL)) } catch (_: Exception) {}
    }

    fun cancelNow(c: Context) {
        val app = c.applicationContext
        cancelPending(app)
        Prefs(app).notifAddr = ""
        try { app.getSystemService(NotificationManager::class.java).cancel(ID) } catch (_: Exception) {}
    }

    private fun avatarBitmap(name: String): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = C.AMBER
        cv.drawCircle(s / 2f, s / 2f, s / 2f, p)
        val first = name.trim().firstOrNull { it.isLetter() }?.uppercaseChar()?.toString() ?: "✉"
        p.color = C.ON; p.textSize = 64f; p.textAlign = Paint.Align.CENTER; p.typeface = Fonts.bold
        cv.drawText(first, s / 2f, s / 2f - (p.descent() + p.ascent()) / 2f, p)
        return bmp
    }
}

/** Floating card with the full message; fades out after 2 minutes. */
object OverlayPopup {
    private var view: View? = null
    private var wm: WindowManager? = null
    private var timer: ObjectAnimator? = null
    private val h = Handler(Looper.getMainLooper())
    private val fadeRun = Runnable { dismiss(true) }

    fun canDraw(c: Context) = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(c)

    fun show(c: Context, addr: String, name: String, body: String, date: Long, otp: String?): Boolean {
        if (!canDraw(c)) return false
        dismiss(false)
        try {
            val manager = c.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            wm = manager
            fun openChat() {
                try {
                    c.startActivity(Intent(c, ConversationActivity::class.java).putExtra("addr", addr)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (_: Exception) {}
                dismiss(true)
            }
            val root = FrameLayout(c).apply {
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                setPadding(dp(10), 0, dp(10), 0)
            }
            val card = LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL
                background = bg(C.SURF, 22, C.AMBER)
                elevation = dp(10).toFloat(); setPadding(dp(16), dp(14), dp(16), dp(10))
                setOnClickListener { openChat() }      // tap the message to open the chat
            }
            val head = LinearLayout(c).apply { gravity = Gravity.CENTER_VERTICAL }
            head.addView(Avatar(c).apply { set(addr, false); layoutParams = LinearLayout.LayoutParams(dp(58), dp(58)) })
            val col = LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(12); marginEnd = dp(10) }
            }
            col.addView(tv(c, name, 17f, C.TEXT, true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
            val sub = if (name != addr) "${ltr(addr)}  •  پیام جدید  •  ${fmtTime(date)}" else "پیام جدید  •  ${fmtTime(date)}"
            col.addView(tv(c, sub, 11.5f, C.SUB).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
            head.addView(col)
            head.addView(tv(c, "✕", 20f, C.SUB, true).apply {
                setPadding(dp(10), dp(4), dp(6), dp(4)); contentDescription = "بستن"
                setOnClickListener { dismiss(true) }
            })
            card.addView(head)
            val summary = if (Prefs(c).smartSummary) summarizeSms(body) else null
            val bodyView = tv(c, summary ?: body, 14.5f, C.TEXT).apply {
                maxLines = 4; ellipsize = TextUtils.TruncateAt.END; setLineSpacing(0f, 1.2f)
                setPadding(0, dp(12), 0, dp(6))
            }
            card.addView(bodyView)
            if (otp != null) {
                card.addView(tv(c, "رمز یکبارمصرف:  $otp   (لمس برای کپی)", 14f, C.AMBER, true).apply {
                    background = bg(tint(C.AMBER, 30), 12, tint(C.AMBER, 110))
                    setPadding(dp(12), dp(9), dp(12), dp(9)); gravity = Gravity.CENTER
                    textAlignment = View.TEXT_ALIGNMENT_CENTER
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4); bottomMargin = dp(4) }
                    setOnClickListener { copyToClipboard(c, otp); toast(c, "رمز یکبارمصرف کپی شد") }
                })
            }
            // The only button: switch between the short version and the full original message.
            if (summary != null || body.length > 90 || body.count { it == '\n' } >= 3) {
                var expanded = false
                lateinit var moreBtn: android.widget.TextView
                val closedLabel = if (summary != null) "نمایش پیام اصلی  ▾" else "نمایش کامل پیام  ▾"
                val openLabel = if (summary != null) "نمایش خلاصه  ▴" else "بستن پیام کامل  ▴"
                moreBtn = btn(c, closedLabel, true) {
                    expanded = !expanded
                    bodyView.text = if (expanded) body else (summary ?: body)
                    bodyView.maxLines = if (expanded) 16 else 4
                    moreBtn.text = if (expanded) openLabel else closedLabel
                }.apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8); bottomMargin = dp(8) } }
                card.addView(moreBtn)
            }
            // Countdown line showing how long the card stays.
            val bar = View(c).apply {
                setBackgroundColor(C.AMBER)
                layoutParams = LinearLayout.LayoutParams(-1, dp(3)).apply { topMargin = dp(6) }
                addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ -> v.pivotX = v.width.toFloat() }
            }
            card.addView(bar)
            root.addView(card, FrameLayout.LayoutParams(-1, -2))

            val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                else WindowManager.LayoutParams.TYPE_PHONE
            val lp = WindowManager.LayoutParams(-1, -2, type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP; y = dp(30) }
            root.alpha = 0f; root.translationY = -dp(24).toFloat()
            manager.addView(root, lp)
            view = root
            root.animate().alpha(1f).translationY(0f).setDuration(300).start()
            timer = ObjectAnimator.ofFloat(bar, View.SCALE_X, 1f, 0f).apply {
                duration = Notifier.POPUP_MS; interpolator = LinearInterpolator(); start()
            }
            h.removeCallbacks(fadeRun); h.postDelayed(fadeRun, Notifier.POPUP_MS)
            try {   // backup in case the process is frozen
                val am = c.getSystemService(AlarmManager::class.java)
                val pi = PendingIntent.getBroadcast(c, 15,
                    Intent(c, NotifActionReceiver::class.java).setAction(Notifier.ACT_POPUP_OFF),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                val at = System.currentTimeMillis() + Notifier.POPUP_MS
                if (Build.VERSION.SDK_INT >= 23) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                else am.set(AlarmManager.RTC_WAKEUP, at, pi)
            } catch (_: Exception) {}
            return true
        } catch (_: Exception) { view = null; return false }
    }

    fun dismiss(animate: Boolean) {
        h.removeCallbacks(fadeRun)
        timer?.cancel(); timer = null
        val v = view ?: return
        view = null
        val remove = { try { wm?.removeView(v) } catch (_: Exception) {} }
        if (animate) v.animate().alpha(0f).translationY(-dp(16).toFloat()).setDuration(700).withEndAction { remove() }.start()
        else remove()
    }
}
