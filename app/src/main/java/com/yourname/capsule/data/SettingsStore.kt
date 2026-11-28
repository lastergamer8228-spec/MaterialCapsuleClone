package com.yourname.capsule.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.store by preferencesDataStore("capsule_settings")

data class CapsuleSettings(
    // Portrait Profile (tuned for center punch-hole displays like Nothing Phone 2a)
    val capsuleX: Float = 0.5f,
    val capsuleY: Float = 0.0072f,
    val widthDp: Float = 210f,
    val heightDp: Float = 34f,
    val cornerRadius: Float = 24f,
    val useCustomRadius: Boolean = true,
    val cameraSizeDp: Float = 24f,
    val scale: Float = 1.0f,
    val scaleAlignment: String = "CENTER", // TOP, CENTER, BOTTOM

    // Landscape Profile
    val landCapsuleX: Float = 0.5f,
    val landCapsuleY: Float = 0.02f,
    val landWidthDp: Float = 220f,
    val landHeightDp: Float = 38f,
    val landCornerRadius: Float = 30f,
    val landCameraSizeDp: Float = 26f,
    val landScale: Float = 1.0f,

    val hasCompletedCalibration: Boolean = false,
    val smallerMode: Boolean = false,
    val alwaysOnOpacity: Int = 100,
    val bounce: String = "NORMAL",      // NONE, NORMAL, HIGH, HIGHEST
    val animSpeed: Float = 1f,
    val entryAnimStyle: String = "FRUIT", // FRUIT (iOS morph), ROBOT (Android slide)
    val reduceAnimations: Boolean = false,
    val contentAnim: String = "FADE",     // NONE, FADE, SLIDE, SCALE
    val entryAnimColorSource: String = "ACCENT", // ACCENT, WHITE, DYNAMIC
    val cardDesign: String = "EXPRESSIVE", // EXPRESSIVE, CLASSIC
    val lottieEffect: String = "NONE",  // NONE, GLYPH, HALFTONE, HALO, PIXELS, RADAR, SPRINKLES, VICE, WAVY
    val multiCardEnabled: Boolean = true,
    val multiCardTapAction: String = "OPEN", // OPEN, MAKE_MAIN
    val capsuleCompact: Boolean = false,
    val glassEffect: String = "GLASS",  // GLASS, SOFT_GLASS, GLOW, HOLOGRAM, DITHER, COLOR_SHIFT, PIXELATE, PARTICLES, MATTE, CUTOUT_GRADIENT, SOFT_LIGHT, WAVES, RAIN
    val rippleStyle: String = "RING",   // NONE, RING, PRISM, SPARKLES, GRADIENT, DISTORTION
    val blurWholeScreen: Boolean = false,
    val outlineWidthDp: Float = 1f,
    val outlineAlpha: Float = 0.16f,
    val outlineColor: Long = 0xFFFFFFFF,
    val shadowEnabled: Boolean = true,
    val appTheme: String = "SYSTEM",    // SYSTEM, LIGHT, DARK, OLED
    val appFont: String = "DEFAULT",    // DEFAULT, INTER, NUNITO, RUBIK, OPEN_SANS, DM_SANS, PRODUCT, GEIST, GOLOS
    val capsuleMode: String = "PART_OF_CAMERA", // PART_OF_CAMERA, INDEPENDENT, ALWAYS_ON

    // Day / Night Colors (opaque pitch-black so status bar icons never bleed through)
    val dayBgColor: Long = 0xFF000000,
    val nightBgColor: Long = 0xFF000000,

    // Player & Charging & Notifications
    val playerRotatingCover: Boolean = true,
    val playerUseCoverColors: Boolean = true,
    val playerShowEqualizer: Boolean = true,
    val playerHideWhenPaused: Boolean = false,
    val playerHideOnMediaApp: Boolean = false,
    val playerMiniMode: Boolean = false,
    val playerFlipCover: Boolean = false,
    val playerSeekbarLayout: String = "BELOW", // INLINE, BELOW
    val playerTimePosition: String = "SIDES",  // SIDES, BELOW, NONE
    val playerShowAppIcon: Boolean = true,
    val playerCoverShape: String = "CIRCLE",   // CIRCLE, SQUIRCLE, ROUNDED
    val playerCoverBorder: Boolean = true,
    val playerCoverEffect: String = "NONE",    // NONE, FADE, RADIAL, GLOW, WAVES
    val playerAutoCollapseSec: Int = 0,        // 0=Never, 15, 30, 60, 120
    val playerShowSlider: Boolean = true,
    val chargeShowFahrenheit: Boolean = false,
    val shortcutsLayout: String = "GRID",      // GRID, LIST, CAROUSEL
    val shortcutsCollapseOnClick: Boolean = true,
    val shortcutsIconScale: Float = 1.0f,
    val shortcutsIconShape: String = "CIRCLE", // CIRCLE, ROUNDED, SQUIRCLE
    val sliderStyle: String = "ANDROID_16",    // ANDROID_15, ANDROID_16, SAMSUNG
    val sliderQuickToggle: String = "WIFI",    // NONE, WIFI, INTERNET, LOCK, SCREENSHOT
    val sliderAutoHideSec: Int = 0,
    val barcodeFlip: Boolean = false,
    val barcodeBoostBrightness: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val launcherIcon: String = "DEFAULT",      // DEFAULT, CLASSIC, NEW_YEAR
    val notifOpenInstantly: Boolean = false,
    val notifAutoHideSec: Int = 5,
    val notifAutoRemove: Boolean = false,
    val notifGlowEffect: Boolean = true,
    val notifShowOnLockScreen: Boolean = true,
    val notifHideSystemPopups: Boolean = true,
    val notifShowBigText: Boolean = true,
    val notifShowAvatar: Boolean = true,
    val notifShowImage: Boolean = true,
    val notifUseCustomColors: Boolean = false,
    val notifBgColor: Long = 0xFF000000,
    val notifAccentColor: Long = 0xFFD0BCFF,
    val notifMiniLeft: String = "ICON",      // ICON, SENDER, NONE
    val notifMiniRight: String = "MESSAGE",  // MESSAGE, SENDER, COUNT, TIME, NONE

    // Normal Gestures
    val gestureTap: String = "OPEN_SEARCH",
    val gestureDoubleTap: String = "MEDIA_PLAY_PAUSE",
    val gestureLongPress: String = "LOCK_SCREEN",
    val gestureSwipeLeft: String = "MEDIA_NEXT",
    val gestureSwipeRight: String = "MEDIA_PREV",

    // "If Active" Dynamic Card Gestures
    val gestureActiveTap: String = "OPEN_NOTIFICATIONS",
    val gestureActiveDoubleTap: String = "SWITCH_MAIN_CARD",
    val gestureActiveLongPress: String = "TOGGLE_COMPACT",
    val gestureActiveSwipeLeft: String = "MEDIA_NEXT",
    val gestureActiveSwipeRight: String = "MEDIA_PREV",
    val gestureThresholdPx: Float = 80f,

    // Disabled events & cards & excluded media apps
    val disabledEvents: Set<String> = emptySet(),
    val disabledCards: Set<String> = emptySet(),
    val excludedMediaApps: Set<String> = emptySet()
) {
    fun exportProfileJson(): String = JSONObject().apply {
        put("cx", capsuleX.toDouble()); put("cy", capsuleY.toDouble())
        put("w", widthDp.toDouble()); put("h", heightDp.toDouble())
        put("r", cornerRadius.toDouble()); put("customR", useCustomRadius)
        put("cam", cameraSizeDp.toDouble()); put("scale", scale.toDouble())
        put("align", scaleAlignment); put("mode", capsuleMode)
        put("lcx", landCapsuleX.toDouble()); put("lcy", landCapsuleY.toDouble())
        put("lw", landWidthDp.toDouble()); put("lh", landHeightDp.toDouble())
    }.toString()

    fun importProfileJson(json: String): CapsuleSettings = runCatching {
        val o = JSONObject(json)
        copy(
            capsuleX = o.optDouble("cx", capsuleX.toDouble()).toFloat(),
            capsuleY = o.optDouble("cy", capsuleY.toDouble()).toFloat(),
            widthDp = o.optDouble("w", widthDp.toDouble()).toFloat(),
            heightDp = o.optDouble("h", heightDp.toDouble()).toFloat(),
            cornerRadius = o.optDouble("r", cornerRadius.toDouble()).toFloat(),
            useCustomRadius = o.optBoolean("customR", useCustomRadius),
            cameraSizeDp = o.optDouble("cam", cameraSizeDp.toDouble()).toFloat(),
            scale = o.optDouble("scale", scale.toDouble()).toFloat(),
            scaleAlignment = o.optString("align", scaleAlignment),
            capsuleMode = o.optString("mode", capsuleMode),
            landCapsuleX = o.optDouble("lcx", landCapsuleX.toDouble()).toFloat(),
            landCapsuleY = o.optDouble("lcy", landCapsuleY.toDouble()).toFloat(),
            landWidthDp = o.optDouble("lw", landWidthDp.toDouble()).toFloat(),
            landHeightDp = o.optDouble("lh", landHeightDp.toDouble()).toFloat()
        )
    }.getOrDefault(this)
}

class SettingsStore(private val ctx: Context) {
    private val kCx = floatPreferencesKey("cx")
    private val kCy = floatPreferencesKey("cy")
    private val kW = floatPreferencesKey("w")
    private val kH = floatPreferencesKey("h")
    private val kR = floatPreferencesKey("r")
    private val kCustomR = booleanPreferencesKey("custom_r")
    private val kCamSize = floatPreferencesKey("cam_size")
    private val kScale = floatPreferencesKey("scale")
    private val kScaleAlign = stringPreferencesKey("scale_align")
    private val kLCx = floatPreferencesKey("lcx")
    private val kLCy = floatPreferencesKey("lcy")
    private val kLW = floatPreferencesKey("lw")
    private val kLH = floatPreferencesKey("lh")
    private val kLR = floatPreferencesKey("lr")
    private val kLCamSize = floatPreferencesKey("lcam_size")
    private val kLScale = floatPreferencesKey("lscale")
    private val kCalibDone = booleanPreferencesKey("calib_done")
    private val kSmallerMode = booleanPreferencesKey("smaller_mode")
    private val kOp = intPreferencesKey("op")
    private val kBounce = stringPreferencesKey("bounce")
    private val kSpeed = floatPreferencesKey("speed")
    private val kEntryAnim = stringPreferencesKey("entry_anim")
    private val kReduceAnim = booleanPreferencesKey("reduce_anim")
    private val kContentAnim = stringPreferencesKey("content_anim")
    private val kEntryColorSrc = stringPreferencesKey("entry_color_src")
    private val kCardDesign = stringPreferencesKey("card_design")
    private val kLottie = stringPreferencesKey("lottie_fx")
    private val kMulti = booleanPreferencesKey("multi")
    private val kMultiTap = stringPreferencesKey("multi_tap")
    private val kCompact = booleanPreferencesKey("compact")
    private val kFx = stringPreferencesKey("fx")
    private val kRipple = stringPreferencesKey("ripple")
    private val kBlurWhole = booleanPreferencesKey("blur_whole")
    private val kOutW = floatPreferencesKey("out_w")
    private val kOutA = floatPreferencesKey("out_a")
    private val kOutC = longPreferencesKey("out_c")
    private val kShadow = booleanPreferencesKey("shadow_on")
    private val kTheme = stringPreferencesKey("app_theme")
    private val kFont = stringPreferencesKey("app_font")
    private val kMode = stringPreferencesKey("capsule_mode")
    private val kDayBg = longPreferencesKey("day_bg")
    private val kNightBg = longPreferencesKey("night_bg")
    private val kRotCover = booleanPreferencesKey("rot_cover")
    private val kCoverColors = booleanPreferencesKey("cover_colors")
    private val kEq = booleanPreferencesKey("show_eq")
    private val kHidePaused = booleanPreferencesKey("hide_paused")
    private val kHideOnMedia = booleanPreferencesKey("hide_on_media")
    private val kMiniPlayer = booleanPreferencesKey("mini_player")
    private val kFlipCover = booleanPreferencesKey("flip_cover")
    private val kSeekLayout = stringPreferencesKey("seek_layout")
    private val kTimePos = stringPreferencesKey("time_pos")
    private val kShowAppIcon = booleanPreferencesKey("show_app_icon")
    private val kCoverShape = stringPreferencesKey("cover_shape")
    private val kCoverBorder = booleanPreferencesKey("cover_border")
    private val kCoverFx = stringPreferencesKey("cover_fx")
    private val kPlayerCollapse = intPreferencesKey("player_collapse")
    private val kPlayerSlider = booleanPreferencesKey("player_slider")
    private val kFahr = booleanPreferencesKey("show_fahr")
    private val kShortLayout = stringPreferencesKey("short_layout")
    private val kShortCollapse = booleanPreferencesKey("short_collapse")
    private val kShortIconScale = floatPreferencesKey("short_icon_scale")
    private val kShortIconShape = stringPreferencesKey("short_icon_shape")
    private val kSliderStyle = stringPreferencesKey("slider_style")
    private val kSliderToggle = stringPreferencesKey("slider_toggle")
    private val kSliderAutoHide = intPreferencesKey("slider_auto_hide")
    private val kBarcodeFlip = booleanPreferencesKey("barcode_flip")
    private val kBarcodeBright = booleanPreferencesKey("barcode_bright")
    private val kHaptics = booleanPreferencesKey("haptics")
    private val kLauncherIcon = stringPreferencesKey("launcher_icon")
    private val kNotifInstant = booleanPreferencesKey("notif_instant")
    private val kNotifHide = intPreferencesKey("notif_hide_sec")
    private val kNotifRemove = booleanPreferencesKey("notif_auto_remove")
    private val kNotifGlow = booleanPreferencesKey("notif_glow")
    private val kNotifLock = booleanPreferencesKey("notif_lock")
    private val kNotifHideSys = booleanPreferencesKey("notif_hide_sys")
    private val kNotifBigText = booleanPreferencesKey("notif_big_text")
    private val kNotifAvatar = booleanPreferencesKey("notif_avatar")
    private val kNotifImage = booleanPreferencesKey("notif_image")
    private val kNotifCustomCol = booleanPreferencesKey("notif_custom_col")
    private val kNotifBg = longPreferencesKey("notif_bg")
    private val kNotifAccent = longPreferencesKey("notif_accent")
    private val kNotifMiniL = stringPreferencesKey("notif_mini_l")
    private val kNotifMiniR = stringPreferencesKey("notif_mini_r")
    private val kGTap = stringPreferencesKey("g_tap")
    private val kGDouble = stringPreferencesKey("g_double")
    private val kGLong = stringPreferencesKey("g_long")
    private val kGLeft = stringPreferencesKey("g_left")
    private val kGRight = stringPreferencesKey("g_right")
    private val kGATap = stringPreferencesKey("ga_tap")
    private val kGADouble = stringPreferencesKey("ga_double")
    private val kGALong = stringPreferencesKey("ga_long")
    private val kGALeft = stringPreferencesKey("ga_left")
    private val kGARight = stringPreferencesKey("ga_right")
    private val kGThresh = floatPreferencesKey("g_thresh")
    private val kDisabledEvents = stringSetPreferencesKey("disabled_events")
    private val kDisabledCards = stringSetPreferencesKey("disabled_cards")
    private val kExcludedMedia = stringSetPreferencesKey("excluded_media")

    val settings: Flow<CapsuleSettings> = ctx.store.data.map { p ->
        CapsuleSettings(
            capsuleX = p[kCx] ?: 0.5f,
            capsuleY = p[kCy] ?: 0.02f,
            widthDp = p[kW] ?: 200f,
            heightDp = p[kH] ?: 40f,
            cornerRadius = p[kR] ?: 30f,
            useCustomRadius = p[kCustomR] ?: true,
            cameraSizeDp = p[kCamSize] ?: 28f,
            scale = p[kScale] ?: 1.0f,
            scaleAlignment = p[kScaleAlign] ?: "CENTER",
            landCapsuleX = p[kLCx] ?: 0.5f,
            landCapsuleY = p[kLCy] ?: 0.02f,
            landWidthDp = p[kLW] ?: 220f,
            landHeightDp = p[kLH] ?: 38f,
            landCornerRadius = p[kLR] ?: 30f,
            landCameraSizeDp = p[kLCamSize] ?: 26f,
            landScale = p[kLScale] ?: 1.0f,
            hasCompletedCalibration = p[kCalibDone] ?: false,
            smallerMode = p[kSmallerMode] ?: false,
            alwaysOnOpacity = p[kOp] ?: 100,
            bounce = p[kBounce] ?: "NORMAL",
            animSpeed = p[kSpeed] ?: 1f,
            entryAnimStyle = p[kEntryAnim] ?: "FRUIT",
            reduceAnimations = p[kReduceAnim] ?: false,
            contentAnim = p[kContentAnim] ?: "FADE",
            entryAnimColorSource = p[kEntryColorSrc] ?: "ACCENT",
            cardDesign = p[kCardDesign] ?: "EXPRESSIVE",
            lottieEffect = p[kLottie] ?: "NONE",
            multiCardEnabled = p[kMulti] ?: true,
            multiCardTapAction = p[kMultiTap] ?: "OPEN",
            capsuleCompact = p[kCompact] ?: false,
            glassEffect = p[kFx] ?: "GLASS",
            rippleStyle = p[kRipple] ?: "RING",
            blurWholeScreen = p[kBlurWhole] ?: false,
            outlineWidthDp = p[kOutW] ?: 1f,
            outlineAlpha = p[kOutA] ?: 0.16f,
            outlineColor = p[kOutC] ?: 0xFFFFFFFF,
            shadowEnabled = p[kShadow] ?: true,
            appTheme = p[kTheme] ?: "SYSTEM",
            appFont = p[kFont] ?: "DEFAULT",
            capsuleMode = p[kMode] ?: "PART_OF_CAMERA",
            dayBgColor = p[kDayBg] ?: 0xFF000000,
            nightBgColor = p[kNightBg] ?: 0xFF000000,
            playerRotatingCover = p[kRotCover] ?: true,
            playerUseCoverColors = p[kCoverColors] ?: true,
            playerShowEqualizer = p[kEq] ?: true,
            playerHideWhenPaused = p[kHidePaused] ?: false,
            playerHideOnMediaApp = p[kHideOnMedia] ?: false,
            playerMiniMode = p[kMiniPlayer] ?: false,
            playerFlipCover = p[kFlipCover] ?: false,
            playerSeekbarLayout = p[kSeekLayout] ?: "BELOW",
            playerTimePosition = p[kTimePos] ?: "SIDES",
            playerShowAppIcon = p[kShowAppIcon] ?: true,
            playerCoverShape = p[kCoverShape] ?: "CIRCLE",
            playerCoverBorder = p[kCoverBorder] ?: true,
            playerCoverEffect = p[kCoverFx] ?: "NONE",
            playerAutoCollapseSec = p[kPlayerCollapse] ?: 0,
            playerShowSlider = p[kPlayerSlider] ?: true,
            chargeShowFahrenheit = p[kFahr] ?: false,
            shortcutsLayout = p[kShortLayout] ?: "GRID",
            shortcutsCollapseOnClick = p[kShortCollapse] ?: true,
            shortcutsIconScale = p[kShortIconScale] ?: 1.0f,
            shortcutsIconShape = p[kShortIconShape] ?: "CIRCLE",
            sliderStyle = p[kSliderStyle] ?: "ANDROID_16",
            sliderQuickToggle = p[kSliderToggle] ?: "WIFI",
            sliderAutoHideSec = p[kSliderAutoHide] ?: 0,
            barcodeFlip = p[kBarcodeFlip] ?: false,
            barcodeBoostBrightness = p[kBarcodeBright] ?: true,
            hapticsEnabled = p[kHaptics] ?: true,
            launcherIcon = p[kLauncherIcon] ?: "DEFAULT",
            notifOpenInstantly = p[kNotifInstant] ?: false,
            notifAutoHideSec = p[kNotifHide] ?: 5,
            notifAutoRemove = p[kNotifRemove] ?: false,
            notifGlowEffect = p[kNotifGlow] ?: true,
            notifShowOnLockScreen = p[kNotifLock] ?: true,
            notifHideSystemPopups = p[kNotifHideSys] ?: true,
            notifShowBigText = p[kNotifBigText] ?: true,
            notifShowAvatar = p[kNotifAvatar] ?: true,
            notifShowImage = p[kNotifImage] ?: true,
            notifUseCustomColors = p[kNotifCustomCol] ?: false,
            notifBgColor = p[kNotifBg] ?: 0xFF000000,
            notifAccentColor = p[kNotifAccent] ?: 0xFFD0BCFF,
            notifMiniLeft = p[kNotifMiniL] ?: "ICON",
            notifMiniRight = p[kNotifMiniR] ?: "MESSAGE",
            gestureTap = p[kGTap] ?: "OPEN_SEARCH",
            gestureDoubleTap = p[kGDouble] ?: "MEDIA_PLAY_PAUSE",
            gestureLongPress = p[kGLong] ?: "LOCK_SCREEN",
            gestureSwipeLeft = p[kGLeft] ?: "MEDIA_NEXT",
            gestureSwipeRight = p[kGRight] ?: "MEDIA_PREV",
            gestureActiveTap = p[kGATap] ?: "OPEN_NOTIFICATIONS",
            gestureActiveDoubleTap = p[kGADouble] ?: "SWITCH_MAIN_CARD",
            gestureActiveLongPress = p[kGALong] ?: "TOGGLE_COMPACT",
            gestureActiveSwipeLeft = p[kGALeft] ?: "MEDIA_NEXT",
            gestureActiveSwipeRight = p[kGARight] ?: "MEDIA_PREV",
            gestureThresholdPx = p[kGThresh] ?: 80f,
            disabledEvents = p[kDisabledEvents] ?: emptySet(),
            disabledCards = p[kDisabledCards] ?: emptySet(),
            excludedMediaApps = p[kExcludedMedia] ?: emptySet()
        )
    }

    suspend fun save(s: CapsuleSettings) = ctx.store.edit {
        it[kCx] = s.capsuleX; it[kCy] = s.capsuleY
        it[kW] = s.widthDp; it[kH] = s.heightDp
        it[kR] = s.cornerRadius; it[kCustomR] = s.useCustomRadius
        it[kCamSize] = s.cameraSizeDp; it[kScale] = s.scale
        it[kScaleAlign] = s.scaleAlignment
        it[kLCx] = s.landCapsuleX; it[kLCy] = s.landCapsuleY
        it[kLW] = s.landWidthDp; it[kLH] = s.landHeightDp
        it[kLR] = s.landCornerRadius; it[kLCamSize] = s.landCameraSizeDp
        it[kLScale] = s.landScale
        it[kCalibDone] = s.hasCompletedCalibration
        it[kSmallerMode] = s.smallerMode
        it[kOp] = s.alwaysOnOpacity
        it[kBounce] = s.bounce; it[kSpeed] = s.animSpeed
        it[kEntryAnim] = s.entryAnimStyle; it[kReduceAnim] = s.reduceAnimations; it[kContentAnim] = s.contentAnim; it[kEntryColorSrc] = s.entryAnimColorSource
        it[kCardDesign] = s.cardDesign; it[kLottie] = s.lottieEffect
        it[kMulti] = s.multiCardEnabled; it[kMultiTap] = s.multiCardTapAction; it[kCompact] = s.capsuleCompact
        it[kFx] = s.glassEffect; it[kRipple] = s.rippleStyle; it[kBlurWhole] = s.blurWholeScreen
        it[kOutW] = s.outlineWidthDp; it[kOutA] = s.outlineAlpha; it[kOutC] = s.outlineColor; it[kShadow] = s.shadowEnabled
        it[kTheme] = s.appTheme; it[kFont] = s.appFont; it[kMode] = s.capsuleMode
        it[kDayBg] = s.dayBgColor; it[kNightBg] = s.nightBgColor
        it[kRotCover] = s.playerRotatingCover; it[kCoverColors] = s.playerUseCoverColors
        it[kEq] = s.playerShowEqualizer; it[kHidePaused] = s.playerHideWhenPaused; it[kHideOnMedia] = s.playerHideOnMediaApp
        it[kMiniPlayer] = s.playerMiniMode; it[kFlipCover] = s.playerFlipCover
        it[kSeekLayout] = s.playerSeekbarLayout; it[kTimePos] = s.playerTimePosition; it[kShowAppIcon] = s.playerShowAppIcon
        it[kCoverShape] = s.playerCoverShape; it[kCoverBorder] = s.playerCoverBorder; it[kCoverFx] = s.playerCoverEffect
        it[kPlayerCollapse] = s.playerAutoCollapseSec; it[kPlayerSlider] = s.playerShowSlider
        it[kFahr] = s.chargeShowFahrenheit
        it[kShortLayout] = s.shortcutsLayout; it[kShortCollapse] = s.shortcutsCollapseOnClick
        it[kShortIconScale] = s.shortcutsIconScale; it[kShortIconShape] = s.shortcutsIconShape
        it[kSliderStyle] = s.sliderStyle; it[kSliderToggle] = s.sliderQuickToggle; it[kSliderAutoHide] = s.sliderAutoHideSec
        it[kBarcodeFlip] = s.barcodeFlip; it[kBarcodeBright] = s.barcodeBoostBrightness
        it[kHaptics] = s.hapticsEnabled; it[kLauncherIcon] = s.launcherIcon
        it[kNotifInstant] = s.notifOpenInstantly; it[kNotifHide] = s.notifAutoHideSec
        it[kNotifRemove] = s.notifAutoRemove; it[kNotifGlow] = s.notifGlowEffect
        it[kNotifLock] = s.notifShowOnLockScreen; it[kNotifHideSys] = s.notifHideSystemPopups
        it[kNotifBigText] = s.notifShowBigText; it[kNotifAvatar] = s.notifShowAvatar; it[kNotifImage] = s.notifShowImage
        it[kNotifCustomCol] = s.notifUseCustomColors; it[kNotifBg] = s.notifBgColor; it[kNotifAccent] = s.notifAccentColor
        it[kNotifMiniL] = s.notifMiniLeft; it[kNotifMiniR] = s.notifMiniRight
        it[kGTap] = s.gestureTap; it[kGDouble] = s.gestureDoubleTap; it[kGLong] = s.gestureLongPress
        it[kGLeft] = s.gestureSwipeLeft; it[kGRight] = s.gestureSwipeRight
        it[kGATap] = s.gestureActiveTap; it[kGADouble] = s.gestureActiveDoubleTap; it[kGALong] = s.gestureActiveLongPress
        it[kGALeft] = s.gestureActiveSwipeLeft; it[kGARight] = s.gestureActiveSwipeRight; it[kGThresh] = s.gestureThresholdPx
        it[kDisabledEvents] = s.disabledEvents; it[kDisabledCards] = s.disabledCards; it[kExcludedMedia] = s.excludedMediaApps
    }
}
