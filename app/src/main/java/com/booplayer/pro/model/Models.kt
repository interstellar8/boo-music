package com.booplayer.pro.model

import android.net.Uri
import androidx.compose.ui.graphics.Color

data class AudioTrack(
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val folderPath: String,
    val folderName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val mimeType: String,
    val bitrateKbps: Int = 320,
    val sampleRateHz: Int = 44100,
    val channels: String = "Stereo"
) {
    fun formattedTechSpec(): String {
        val ext = when {
            mimeType.contains("flac", true) -> "FLAC"
            mimeType.contains("wav", true) -> "WAV"
            mimeType.contains("aac", true) || mimeType.contains("mp4", true) -> "AAC/M4A"
            mimeType.contains("ogg", true) -> "OGG"
            else -> "MP3"
        }
        val khz = String.format("%.1f", sampleRateHz / 1000.0)
        val mb = String.format("%.2f", sizeBytes / (1024.0 * 1024.0))
        return "$ext :: ${khz} kHz :: ${bitrateKbps} kbps :: $channels :: ${mb} MB"
    }
}

data class OledTheme(
    val id: String,
    val name: String,
    val accent: Color,
    val accentSoft: Color
)

data class TrackBookmark(
    val trackId: Long,
    val positionMs: Long,
    val label: String
)

data class PlayLog(
    val trackId: Long,
    val timestampMs: Long,
    val listenedMs: Long
)

val OLED_THEMES = listOf(
    OledTheme("amber", "Pure OLED Amber", Color(0xFFFF8C00), Color(0x29FF8C00)),
    OledTheme("glass", "Liquid Glass Dark", Color(0xFF38BDF8), Color(0x2938BDF8)),
    OledTheme("liverpool", "Liverpool Crimson OLED", Color(0xFFEF4444), Color(0x2BEF4444)),
    OledTheme("cyber", "Cyberpunk Neon Cyan", Color(0xFF06B6D4), Color(0x2906B6D4)),
    OledTheme("emerald", "Emerald Matrix", Color(0xFF10B981), Color(0x2910B981)),
    OledTheme("gold", "Royal Gold & Obsidian", Color(0xFFEAB308), Color(0x29EAB308)),
    OledTheme("mono", "Minimal Monochrome", Color(0xFFFFFFFF), Color(0x24FFFFFF)),
    OledTheme("synth", "Synthwave Sunset", Color(0xFFEC4899), Color(0x29EC4899)),
    OledTheme("cobalt", "Deep Cobalt", Color(0xFF3B82F6), Color(0x293B82F6)),
    OledTheme("violet", "Amethyst Pulse", Color(0xFFA855F7), Color(0x29A855F7))
)

val FEATURE_CATEGORIES: List<Pair<String, List<String>>> = listOf(
    "۱. صدا و اکولایزر (۲۰ قابلیت)" to listOf(
        "اکولایزر ۵ و ۱۰ بانده سخت‌افزاری", "تقویت باس (Bass Boost)", "صدای فراگیر (Virtualizer)",
        "تنظیم سرعت پخش (0.5x تا 2.0x)", "تغییر گام صدا (Pitch Shift)", "نرمال‌سازی صدا (ReplayGain)",
        "Crossfade نرم بین ترک‌ها", "حذف سکوت ابتدا و انتها", "پروفایل هدفون و هندزفری",
        "پروفایل سیستم صوتی خودرو", "پروفایل رپ و بیس سنگین", "پروفایل وکال و پادکست",
        "محدودکننده پیک صدا (Limiter)", "توازن کانال چپ و راست", "پخش با کیفیت اصلی FLAC/WAV",
        "پیش‌تنظیم‌های سفارشی کاربر", "حفظ تنظیمات صدا برای هر هدفون", "تقویت جزئیات فرکانس بالا",
        "اکولایزر پویا در پس‌زمینه", "ریست سریع اکولایزر"
    ),
    "۲. فایل‌منیجر و مدیریت کتابخانه (۲۵ قابلیت)" to listOf(
        "اسکن کامل حافظه داخلی و SD", "انتخاب مستقیم پوشه از فایل‌منیجر", "بروزرسانی فوری آهنگ‌های جدید (Quick Rescan)",
        "تب اختصاصی آخرین اضافه‌شده‌ها", "فیلتر پوشه دانلودهای تلگرام", "فیلتر فایل‌های Hi-Res و FLAC",
        "نمایش مشخصات فنی AIMP (kbps/kHz/MB)", "جستجوی آنی در نام، آرتیست و پوشه", "مرتب‌سازی بر اساس تاریخ دانلود",
        "مرتب‌سازی بر اساس حجم و مدت‌زمان", "مرتب‌سازی بر اساس بیت‌ریت", "مدیریت پوشه‌های مجاز اسکن",
        "حذف فایل‌های کوتاه‌تر از ۳۰ ثانیه", "تشخیص خودکار فایل‌های تازه‌دانلودشده", "نمایش مسیر دقیق پوشه هر ترک",
        "ساخت پلی‌لیست‌های نامحدود", "لیست علاقه‌مندی‌ها با یک لمس", "پلی‌لیست هوشمند پربازدیدترین‌ها",
        "پلی‌لیست آهنگ‌های هرگز پخش‌نشده", "پلی‌لیست میکس‌های طولانی (+۱۰ دقیقه)", "اشتراک‌گذاری مستقیم فایل صوتی",
        "حذف فیزیکی فایل با تایید کاربر", "پشتیبانی از MP3, FLAC, WAV, M4A, OGG", "کش سریع متادیتا برای مصرف کم رم",
        "همگام‌سازی خودکار با MediaStore اندروید"
    ),
    "۳. کنترل پخش، A-B و اتوماسیون (۲۵ قابلیت)" to listOf(
        "تکرار دقیق بازه A-B Loop", "تنظیم نقطه A و نقطه B روی ویوفرم", "پاک‌سازی سریع بازه A-B",
        "نشانک‌گذاری لحظه‌ای روی ثانیه خاص", "پرش سریع به نشانک‌های ذخیره‌شده", "ویوفرم تعاملی لمسی",
        "تایمر خواب هوشمند (Sleep Timer)", "کاهش تدریجی صدا قبل از خواب", "پخش خودکار با اتصال بلوتوث",
        "توقف فوری هنگام جدا شدن هندزفری", "کنترل پخش با دکمه‌های هدست", "پرش ۱۰ ثانیه‌ای به جلو و عقب",
        "حفظ آخرین موقعیت پخش هر ترک", "حالت تکرار تک‌آهنگ / کل لیست", "پخش تصادفی هوشمند (Shuffle)",
        "صف پخش پویا (Play Next)", "مینی‌پلیر شناور در تمام صفحات", "تغییر سرعت بدون تغییر زیر و بمی صدا",
        "نشانگر وضعیت A-B در نوار بالا", "پخش بدون وقفه (Gapless Playback)", "پشتیبانی از باز کردن فایل از تلگرام و فایل‌منیجر",
        "قفل لمسی صفحه در حالت جیب", "بازگشت به آخرین ترک پس از بسته شدن اپ", "نمایش زمان باقی‌مانده ترک",
        "کنترل روان بدون لگ روی Galaxy A54"
    ),
    "۴. ۱۰ تم OLED، آمار و بهینه‌سازی (۳۰ قابلیت)" to listOf(
        "پس‌زمینه مشکی مطلق True OLED (#000000)", "۱۰ تم گرافیکی نئونی و شیشه‌ای", "تم اختصاصی Liquid Glass Dark",
        "تم اختصاصی Liverpool Crimson", "تم Pure OLED Amber الهام از AIMP", "تم Cyberpunk Neon Cyan",
        "تم Emerald Matrix", "تم Royal Gold & Obsidian", "تم Minimal Monochrome",
        "تم Synthwave Sunset و Deep Cobalt", "آمار دقیق پخش روزانه (امروز)", "آمار دقیق پخش هفتگی (این هفته)",
        "آمار دقیق پخش ماهانه (این ماه)", "رتبه‌بندی پربازدیدترین آهنگ‌ها", "محاسبه مجموع دقایق گوش دادن",
        "نمودار میله‌ای مقایسه محبوبیت ترک‌ها", "ذخیره دائمی آمار در حافظه دستگاه", "پشتیبانی کامل از زبان فارسی و راست‌به‌چپ",
        "طراحی سبک بدون مصرف اضافی باتری", "بهینه‌سازی مصرف RAM در پس‌زمینه", "نوار وضعیت تمام‌مشکی هماهنگ با One UI",
        "حالت نمایش فشرده و خوانا", "نشانگر جدید (NEW) برای دانلودهای اخیر", "سوییچ سریع بین تب‌ها بدون رفرش",
        "پشتیبانی از صفحه‌نمایش ۱۲۰ هرتز", "رابط کاربری بدون تبلیغات", "ذخیره خودکار تم انتخابی کاربر",
        "معماری مدرن Jetpack Compose", "سازگار با اندروید ۸ تا ۱۵", "خروجی APK مستقیم از GitHub Actions"
    )
)
