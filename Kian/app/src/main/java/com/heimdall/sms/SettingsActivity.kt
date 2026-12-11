package com.heimdall.sms

import androidx.appcompat.app.AppCompatDelegate
import android.app.AlertDialog
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.provider.Settings
import android.text.InputType
import android.os.Build
import android.content.res.ColorStateList
import android.os.Bundle
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.materialswitch.MaterialSwitch

class SettingsActivity : AppCompatActivity() {
    lateinit var prefs: Prefs
    lateinit var db: SpamDb
    lateinit var purge: TextView
    lateinit var soundLabel: TextView
    lateinit var overlayStatus: TextView
    lateinit var overlayBtn: TextView
    private val ringtoneRequest = 73

    override fun onCreate(b: Bundle?) {
        super.onCreate(b); themed()
        prefs = Prefs(this); db = SpamDb(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(16), dp(16), dp(32)) }
        setContentView(ScrollView(this).apply { setBackgroundColor(C.BG); layoutDirection = View.LAYOUT_DIRECTION_RTL; addView(col) })
        col.addView(tv(this, "←  تنظیمات", 22f, C.TEXT, true).apply {
            setPadding(0, dp(8), 0, dp(16)); setOnClickListener { finish() }
        })

        // Three nearest Iranian occasions (joyful and mourning) from the shared Occasions calendar.
        val todayEpoch = Occasions.todayEpoch()
        val upcoming = Occasions.upcoming(todayEpoch, 3)
        col.addView(card(this).apply {
            addView(tv(this@SettingsActivity, "سه مناسبت پیشِ‌رو", 16f, C.TEXT, true))
            addView(tv(this@SettingsActivity, "تاریخ دقیق آذین‌بندی و ایام عزاداری", 12f, C.SUB).apply {
                setPadding(0, dp(3), 0, dp(8))
            })
            if (upcoming.isEmpty()) {
                addView(tv(this@SettingsActivity, "مناسبتی در فهرست ثبت نشده است", 13f, C.SUB))
            } else upcoming.forEachIndexed { index, event ->
                val mourning = event.kind == Occasions.Kind.MOURN
                val days = (event.start - todayEpoch).toInt()
                val ongoing = event.start <= todayEpoch && event.end >= todayEpoch
                val row = LinearLayout(this@SettingsActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(10), dp(10), dp(10), dp(10))
                    background = bg(if (mourning) 0x14D94A4A else 0x14D6A33A, 14, C.LINE)
                }
                row.addView(tv(this@SettingsActivity, if (mourning) "🏴" else "🌸", 21f, C.TEXT, true))
                val details = LinearLayout(this@SettingsActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, W, 1f).apply { marginStart = dp(10) }
                }
                details.addView(tv(this@SettingsActivity, event.title, 13f, C.TEXT, true))
                val dateText = if (event.days > 1)
                    fmtJalaliLong(Occasions.toMillis(event.start)) + " تا " + fmtJalaliLong(Occasions.toMillis(event.end))
                else fmtJalaliLong(Occasions.toMillis(event.start))
                val whenText = when {
                    ongoing -> "امروز"
                    days == 1 -> "فردا"
                    else -> faDigits("$days") + " روز دیگر"
                }
                details.addView(tv(this@SettingsActivity, dateText + "  •  " + whenText +
                    "  •  " + (if (mourning) "عزاداری" else "جشن"), 11f, C.SUB).apply {
                    setPadding(0, dp(3), 0, 0)
                })
                row.addView(details)
                addView(row)
                if (index != upcoming.lastIndex) addView(View(this@SettingsActivity).apply {
                    layoutParams = LinearLayout.LayoutParams(M, dp(7))
                })
            }
        })

        col.addView(card(this).apply {
            addView(tv(this@SettingsActivity, "تشخیص هوشمند رمز بانکی", 16f, C.TEXT, true))
            addView(tv(this@SettingsActivity, "رمزهای ۴ تا ۸ رقمی را کنار واژه‌هایی مثل رمز، کد و OTP تشخیص می‌دهد و دکمه کپی به اعلان و صفحه گفتگو اضافه می‌کند.", 12f, C.SUB))
            addView(View(this@SettingsActivity).apply { layoutParams = LinearLayout.LayoutParams(M, dp(1)).apply { topMargin = dp(12); bottomMargin = dp(12) }; setBackgroundColor(C.LINE) })
            addView(switchRow(this@SettingsActivity, "کپی خودکار رمز به حافظه", "با فعال‌سازی، رمز تشخیص‌داده‌شده هنگام دریافت پیامک در کلیپ‌بورد قرار می‌گیرد. در اندروید ممکن است محدودیت اجرای پس‌زمینه وجود داشته باشد.", prefs.autoCopyOtp) { prefs.autoCopyOtp = it })
        })
        col.addView(card(this).apply {
            addView(tv(this@SettingsActivity, "پیامک‌های مزاحم", 16f, C.TEXT, true))
            addView(tv(this@SettingsActivity, "پیام‌های شماره‌های قرنطینه‌شده را ببین، همه‌ی یک شماره را مسدود کن یا به ورودی برگردان. (${SpamDb(this@SettingsActivity).count()} پیام در قرنطینه)", 12f, C.SUB).apply { setPadding(0, dp(4), 0, dp(10)) })
            addView(btn(this@SettingsActivity, "مشاهده‌ی مزاحم‌ها", true) {
                startActivity(Intent(this@SettingsActivity, SpamActivity::class.java))
            }.apply { layoutParams = LinearLayout.LayoutParams(M, W) })
        })
        val blockedInput = EditText(this).apply {
            hint = "شماره‌ی جدید را وارد کنید"
            inputType = InputType.TYPE_CLASS_PHONE
            typeface = Fonts.reg; setTextColor(C.TEXT); setHintTextColor(C.SUB); textSize = 14f
            isSingleLine = true; setText("")
            background = bg(C.BG, 12, C.LINE); setPadding(dp(14), dp(10), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, W, 1f).apply { marginEnd = dp(8) }
        }
        val blockedList = ChipGroup(this).apply {
            isSingleLine = false
            chipSpacingHorizontal = dp(6); chipSpacingVertical = dp(6)
        }
        val blockedEmpty = tv(this, "هنوز شماره‌ای مسدود نشده است", 12f, C.SUB)
        val blockedCountLabel = tv(this, "", 14f, C.TEXT, true)
        fun renderBlockedNumbers() {
            blockedList.removeAllViews()
            val numbers = prefs.blockedNumbers.sorted()
            blockedCountLabel.text = "فهرست شماره‌های مسدود (${numbers.size})"
            blockedEmpty.visibility = if (numbers.isEmpty()) View.VISIBLE else View.GONE
            numbers.forEach { number ->
                blockedList.addView(Chip(this).apply {
                    text = ltr(number)
                    typeface = Fonts.reg
                    setTextColor(C.TEXT)
                    chipBackgroundColor = ColorStateList.valueOf(C.BG)
                    chipStrokeColor = ColorStateList.valueOf(C.LINE)
                    chipStrokeWidth = dp(1).toFloat()
                    isCloseIconVisible = true
                    closeIconTint = ColorStateList.valueOf(C.RED)
                    setOnCloseIconClickListener {
                        prefs.blockedNumbers = prefs.blockedNumbers - number
                        renderBlockedNumbers()
                        toast(this@SettingsActivity, "شماره از فهرست مسدودها برداشته شد")
                    }
                })
            }
        }
        fun addBlocked() {
            val tokens = blockedInput.text.toString().split(",", "،", "\n", ";", "؛")
                .map { it.trim() }.filter { it.isNotEmpty() }
            val numbers = tokens.map { t ->
                val digits = normNum(t)
                if (t.any { it.isLetter() }) t else if (t.startsWith("+")) "+$digits" else digits
            }.filter { it.length >= 3 }.distinct()
            if (numbers.isEmpty()) { toast(this, "یک شماره‌ی معتبر وارد کنید"); return }
            var removed = 0
            numbers.forEach { removed += blockEverywhere(this, it) }
            blockedInput.setText("")
            renderBlockedNumbers()
            toast(this, if (removed > 0) "مسدود شد؛ $removed پیام حذف شد" else "شماره مسدود شد")
        }
        val addBlockedRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(4), 0, dp(4)) }
        addBlockedRow.addView(blockedInput)
        addBlockedRow.addView(btn(this, "مسدود کن", true) { addBlocked() })
        col.addView(card(this).apply {
            addView(tv(this@SettingsActivity, "شماره‌های مسدودشده", 16f, C.TEXT, true))
            addView(tv(this@SettingsActivity, "پیامک این شماره‌ها بلافاصله حذف می‌شود و اعلان و ردی از آن‌ها نمی‌ماند.", 12f, C.SUB).apply { setPadding(0, dp(4), 0, dp(8)) })
            addView(addBlockedRow)
            addView(View(this@SettingsActivity).apply { layoutParams = LinearLayout.LayoutParams(M, dp(1)).apply { topMargin = dp(12); bottomMargin = dp(10) }; setBackgroundColor(C.LINE) })
            addView(blockedCountLabel)
            addView(blockedEmpty)
            addView(blockedList)
        })
        renderBlockedNumbers()

        soundLabel = tv(this, currentSoundLabel(), 13f, C.SUB)
        col.addView(card(this).apply {
            addView(tv(this@SettingsActivity, "صدای اعلان پیامک", 16f, C.TEXT, true))
            addView(tv(this@SettingsActivity, "صدای دلخواه اعلان پیام‌های دریافتی را از آهنگ‌های گوشی انتخاب کن.", 12f, C.SUB).apply { setPadding(0, dp(4), 0, dp(8)) })
            addView(soundLabel)
            addView(btn(this@SettingsActivity, "انتخاب صدای اعلان", true) { chooseNotificationSound() }.apply {
                layoutParams = LinearLayout.LayoutParams(M, W).apply { topMargin = dp(10) }
            })
        })

        overlayStatus = tv(this, "", 12f, C.SUB).apply { setPadding(0, dp(8), 0, 0) }
        overlayBtn = btn(this, "اعطای مجوز نمایش روی صفحه", true) { requestOverlay() }
            .apply { layoutParams = LinearLayout.LayoutParams(M, W).apply { topMargin = dp(8) } }
        col.addView(card(this).apply {
            addView(switchRow(this@SettingsActivity, "نمایش پیام روی صفحه",
                "پیامک جدید به‌صورت کارت کامل روی صفحه نشان داده می‌شود و پس از ۲ دقیقه محو می‌شود.", prefs.showPopup) {
                prefs.showPopup = it
                if (it && !OverlayPopup.canDraw(this@SettingsActivity)) requestOverlay()
                updateOverlayUi()
            })
            addView(overlayStatus); addView(overlayBtn)
            addView(View(this@SettingsActivity).apply { layoutParams = LinearLayout.LayoutParams(M, dp(1)).apply { topMargin = dp(12); bottomMargin = dp(12) }; setBackgroundColor(C.LINE) })
            addView(switchRow(this@SettingsActivity, "خلاصه‌سازی هوشمند روی کارت",
                "پیامک‌های بانکی و طولانی روی کارت کوتاه می‌شوند؛ پیام اصلی با یک دکمه دیده می‌شود.", prefs.smartSummary) { prefs.smartSummary = it })
        })
        updateOverlayUi()

        col.addView(card(this).apply {
            addView(switchRow(this@SettingsActivity, "یادآوری پیام‌های خوانده‌نشده",
                "هر ۱۰ دقیقه اگر پیامی را ندیده باشی، گوشی ویبره می‌رود و یک دایره کوچک روی صفحه نشان داده می‌شود.", prefs.remindUnread) {
                prefs.remindUnread = it
                if (it) Reminder.schedule(this@SettingsActivity) else Reminder.cancel(this@SettingsActivity)
                if (it && !OverlayPopup.canDraw(this@SettingsActivity)) requestOverlay()
            })
        })

        col.addView(card(this).apply {
            addView(switchRow(this@SettingsActivity, "نمایش مناسبت‌های روز",
                "نمایش یا پنهان‌کردن اعلان کوچک مناسبت‌های تقویمی در بالای فهرست پیام‌ها.", prefs.showWelcome) { prefs.showWelcome = it })
            addView(View(this@SettingsActivity).apply { layoutParams = LinearLayout.LayoutParams(M, dp(1)).apply { topMargin = dp(12); bottomMargin = dp(12) }; setBackgroundColor(C.LINE) })
            addView(switchRow(this@SettingsActivity, "تأکید آرام روی پیام جدید",
                "نشان خوانده‌نشده با یک حرکت بسیار ظریف مشخص می‌شود؛ بدون چشمک‌زدن ردیف پیام.", prefs.blinkNew) { prefs.blinkNew = it })
        })

        val wallpaperRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        // The first tile restores the plain app background.
        val defaultPreview = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(5), dp(4), dp(5), dp(4))
            setOnClickListener { prefs.chatWallpaper = -1; recreate() }
        }
        val defaultTile = View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(C.BG, C.SURF, C.LINE)).apply { cornerRadius = dp(14).toFloat() }
            foreground = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat(); setColor(Color.TRANSPARENT)
                setStroke(dp(if (prefs.chatWallpaper == -1) 3 else 1),
                    if (prefs.chatWallpaper == -1) C.AMBER else C.LINE)
            }
            layoutParams = LinearLayout.LayoutParams(dp(68), dp(82))
        }
        defaultPreview.addView(defaultTile)
        defaultPreview.addView(tv(this, "پیش‌فرض", 10f, if (prefs.chatWallpaper == -1) C.TEXT else C.SUB, prefs.chatWallpaper == -1).apply {
            gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER
        })
        wallpaperRow.addView(defaultPreview)

        ChatWallpapers.list.forEachIndexed { i, wallpaper ->
            val preview = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(5), dp(4), dp(5), dp(4))
                setOnClickListener { prefs.chatWallpaper = i; recreate() }
            }
            val tile = View(this).apply {
                background = ChatBgDrawable(wallpaper.kind, C.DARK, C.AMBER, true)
                outlineProvider = object : android.view.ViewOutlineProvider() {
                    override fun getOutline(v: View, o: android.graphics.Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(14).toFloat()) }
                }
                clipToOutline = true
                foreground = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.TRANSPARENT)
                    setStroke(dp(if (i == prefs.chatWallpaper) 3 else 1), if (i == prefs.chatWallpaper) C.AMBER else C.LINE)
                }
                layoutParams = LinearLayout.LayoutParams(dp(68), dp(82))
            }
            preview.addView(tile)
            preview.addView(tv(this, wallpaper.name, 10f, if (i == prefs.chatWallpaper) C.TEXT else C.SUB, i == prefs.chatWallpaper).apply {
                gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER
            })
            wallpaperRow.addView(preview)
        }
        col.addView(card(this).apply {
            addView(tv(this@SettingsActivity, "تصویر زمینه گفتگو", 16f, C.TEXT, true).apply { setPadding(0, 0, 0, dp(4)) })
            addView(tv(this@SettingsActivity, "پس‌زمینه دلخواهت را برای صفحه چت انتخاب کن.", 12f, C.SUB).apply { setPadding(0, 0, 0, dp(8)) })
            addView(HorizontalScrollView(this@SettingsActivity).apply {
                isHorizontalScrollBarEnabled = false
                addView(wallpaperRow)
            })
        })

        col.addView(card(this).apply {
            addView(switchRow(this@SettingsActivity, "حالت تاریک",
                "ظاهر برنامه شب‌پسند و کم‌نور می‌شود. روی صفحه‌ی اصلی هم می‌توانی از آدمک بخواهی کلید برق را بزند 😉", prefs.dark) { v ->
                prefs.dark = v
                AppCompatDelegate.setDefaultNightMode(if (v) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO)
            })
        })

        val sw = LinearLayout(this)
        Themes.list.forEachIndexed { i, th ->
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(8), dp(4), dp(8), dp(4))
                setOnClickListener { prefs.theme = i; recreate() }
            }
            val dot = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL; setColor(Color.parseColor(th.accent))
                    if (i == prefs.theme) setStroke(dp(3), C.TEXT) else setStroke(dp(2), Color.parseColor(th.line))
                }
                layoutParams = LinearLayout.LayoutParams(dp(46), dp(46))
            }
            item.addView(dot); item.addView(tv(this, th.name, 11f, if (i == prefs.theme) C.TEXT else C.SUB).apply { textAlignment = View.TEXT_ALIGNMENT_CENTER })
            sw.addView(item)
        }
        col.addView(card(this).apply {
            addView(tv(this@SettingsActivity, "تم برنامه", 16f, C.TEXT, true).apply { setPadding(0, 0, 0, dp(10)) })
            addView(HorizontalScrollView(this@SettingsActivity).apply { isHorizontalScrollBarEnabled = false; addView(sw) })
        })

        col.addView(card(this).apply {
            addView(switchRow(this@SettingsActivity, "نمایش مزاحم‌ها در صندوق ورودی",
                "به‌صورت پیش‌فرض مزاحم‌ها از ورودی مخفی هستند", prefs.showSpam) { prefs.showSpam = it })
        })

        purge = tv(this, "", 15f, C.AMBER, true).apply {
            gravity = android.view.Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER; background = bg(tint(C.AMBER, 40), 14, C.AMBER)
            setPadding(dp(16), dp(16), dp(16), dp(16)); layoutParams = LinearLayout.LayoutParams(M, W).apply { bottomMargin = dp(12) }
            setOnClickListener {
                AlertDialog.Builder(this@SettingsActivity).setTitle("حذف همه پیام‌های مزاحم؟")
                    .setPositiveButton("حذف") { _, _ -> db.clear(); updatePurge() }
                    .setNegativeButton("لغو", null).show()
            }
        }
        col.addView(purge)
        updatePurge()
    }

    private fun chooseNotificationSound() {
        val current = prefs.notificationSound
        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "صدای اعلان پیامک")
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
            if (current.isNotEmpty() && current != "silent") putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(current))
        }
        startActivityForResult(intent, ringtoneRequest)
    }

    @Suppress("DEPRECATION")
    private fun getPickedRingtone(data: Intent?): Uri? = if (Build.VERSION.SDK_INT >= 33)
        data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
    else data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)

    private fun currentSoundLabel(): String {
        val value = prefs.notificationSound
        if (value == "silent") return "صدای فعلی: بی‌صدا"
        val uri = if (value.isEmpty()) RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) else Uri.parse(value)
        return try { "صدای فعلی: ${RingtoneManager.getRingtone(this, uri)?.getTitle(this) ?: "پیش‌فرض گوشی"}" }
        catch (e: Exception) { "صدای فعلی: پیش‌فرض گوشی" }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == ringtoneRequest && resultCode == RESULT_OK) {
            val picked = getPickedRingtone(data)
            prefs.notificationSound = if (picked == null) "silent" else picked.toString()
            soundLabel.text = currentSoundLabel()
        }
        if (requestCode == 2) {
            if (isDefault(this)) { toast(this, "کیان پیام‌رسان پیش‌فرض شد"); finish() }
            else toast(this, "کیان به‌عنوان پیام‌رسان پیش‌فرض انتخاب نشد")
        }
    }

    fun updatePurge() { purge.text = "حذف همه مزاحم‌ها (${db.count()})" }

    override fun onResume() { super.onResume(); updateOverlayUi() }

    private fun requestOverlay() {
        try {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        } catch (e: Exception) { toast(this, "باز کردن تنظیمات مجوز ممکن نشد") }
    }

    private fun updateOverlayUi() {
        if (!::overlayStatus.isInitialized) return
        val ok = OverlayPopup.canDraw(this)
        overlayStatus.text = if (ok) "مجوز نمایش روی صفحه: فعال ✓" else "مجوز نمایش روی صفحه هنوز داده نشده است"
        overlayBtn.visibility = if (!ok && prefs.showPopup) View.VISIBLE else View.GONE
    }
}
