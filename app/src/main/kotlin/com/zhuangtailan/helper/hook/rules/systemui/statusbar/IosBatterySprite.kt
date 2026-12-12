package com.zhuangtailan.helper.hook.rules.systemui.statusbar

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import com.zhuangtailan.helper.BuildConfig
import com.zhuangtailan.helper.data.Constants.BatteryIndicator.STYLE_IOS_ICON_ONLY
import com.zhuangtailan.helper.data.Constants.BatteryIndicator.STYLE_IOS_TEXT_IN
import com.zhuangtailan.helper.data.Constants.BatteryIndicator.TAG_POSITION_CONTROL_CENTER
import com.zhuangtailan.helper.data.Scope
import com.zhuangtailan.helper.data.preference.Preferences
import com.zhuangtailan.helper.hook.base.ContextAwareHooker
import com.zhuangtailan.helper.hook.base.ContextScope
import com.zhuangtailan.helper.hook.utils.RemotePreferences.lazyGet
import com.zhuangtailan.helper.utils.MLog
import java.io.ByteArrayInputStream
import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/**
 * iOS 27 风格电池图标。
 *
 * 系统读取电池长图的路径是 `res/raw-<dpi>/stat_sys_battery*.webp`：
 *   MiuiBatteryMeterView.updateAll()
 *     → MiuiBatteryMeterIconView.setUseLegacyDrawable(true)
 *       → BatteryIcon → Resources.openRawResource(rawId)
 *
 * OS4 默认把 `battery_meter_use_legacy_drawable` 关掉，走纯色 tint drawable，
 * 所以必须先把 legacy 打开，系统才会去读长图；长图字节再由本模块按样式替换。
 *
 * 主题长图规格：宽 = 单帧宽，纵向 N 帧对应 0–100%，帧高由 density 决定
 * （240→38 / 320→50 / 640→72 / 其它→60）。
 *
 * 「仅图标」用不含数字的长图，「内部百分比」用数字已经画进图里的 digital 长图。
 * 两种样式都把系统自己的百分比文字、充电图标隐藏掉，否则会和图里的内容叠在一起。
 */
object IosBatterySprite : ContextAwareHooker() {
    override val targetPackage: String
        get() = Scope.SYSTEM_UI
    override val supportsHotReload: Boolean = true
    override val supportsRuntimeToggle: Boolean = true

    private val styleBar by Preferences.SystemUI.StatusBar.IconDetail.BATTERY_STYLE_BAR.lazyGet()
    private val styleCC by Preferences.SystemUI.StatusBar.IconDetail.BATTERY_STYLE_CC.lazyGet()

    /** raw 资源名 → 仅图标长图资源名 */
    private val iconOf = mapOf(
        "stat_sys_battery" to "stat_sys_battery",
        "stat_sys_battery_darkmode" to "stat_sys_battery_darkmode",
        "stat_sys_battery_digital" to "stat_sys_battery",
        "stat_sys_battery_digital_darkmode" to "stat_sys_battery_darkmode",
        "stat_sys_battery_charge" to "stat_sys_battery_charge",
        "stat_sys_battery_charge_darkmode" to "stat_sys_battery_charge_darkmode",
        "stat_sys_battery_charge_digit" to "stat_sys_battery_charge",
        "stat_sys_battery_charge_digit_darkmode" to "stat_sys_battery_charge_darkmode",
        "stat_sys_battery_power_save" to "stat_sys_battery_power_save",
        "stat_sys_battery_power_save_darkmode" to "stat_sys_battery_power_save_darkmode",
        "stat_sys_battery_power_save_digit" to "stat_sys_battery_power_save",
        "stat_sys_battery_power_save_digit_darkmode" to "stat_sys_battery_power_save_darkmode",
        "stat_sys_battery_power_save_charge" to "stat_sys_battery_power_save_charge",
        "stat_sys_battery_power_save_charge_darkmode" to "stat_sys_battery_power_save_charge_darkmode",
        "stat_sys_battery_power_save_charge_digit" to "stat_sys_battery_power_save_charge",
        "stat_sys_battery_power_save_charge_digit_darkmode" to "stat_sys_battery_power_save_charge_darkmode",
        "stat_sys_battery_performance_mode" to "stat_sys_battery_performance_mode",
        "stat_sys_battery_performance_mode_darkmode" to "stat_sys_battery_performance_mode_darkmode",
        "stat_sys_battery_performance_mode_digit" to "stat_sys_battery_performance_mode",
        "stat_sys_battery_performance_mode_digit_darkmode" to "stat_sys_battery_performance_mode_darkmode"
    )

    /** raw 资源名 → 带数字长图资源名 */
    private val digitOf = mapOf(
        "stat_sys_battery" to "stat_sys_battery_digital",
        "stat_sys_battery_darkmode" to "stat_sys_battery_digital_darkmode",
        "stat_sys_battery_digital" to "stat_sys_battery_digital",
        "stat_sys_battery_digital_darkmode" to "stat_sys_battery_digital_darkmode",
        "stat_sys_battery_charge" to "stat_sys_battery_charge_digit",
        "stat_sys_battery_charge_darkmode" to "stat_sys_battery_charge_digit_darkmode",
        "stat_sys_battery_charge_digit" to "stat_sys_battery_charge_digit",
        "stat_sys_battery_charge_digit_darkmode" to "stat_sys_battery_charge_digit_darkmode",
        "stat_sys_battery_power_save" to "stat_sys_battery_power_save_digit",
        "stat_sys_battery_power_save_darkmode" to "stat_sys_battery_power_save_digit_darkmode",
        "stat_sys_battery_power_save_digit" to "stat_sys_battery_power_save_digit",
        "stat_sys_battery_power_save_digit_darkmode" to "stat_sys_battery_power_save_digit_darkmode",
        "stat_sys_battery_power_save_charge" to "stat_sys_battery_power_save_charge_digit",
        "stat_sys_battery_power_save_charge_darkmode" to "stat_sys_battery_power_save_charge_digit_darkmode",
        "stat_sys_battery_power_save_charge_digit" to "stat_sys_battery_power_save_charge_digit",
        "stat_sys_battery_power_save_charge_digit_darkmode" to "stat_sys_battery_power_save_charge_digit_darkmode",
        "stat_sys_battery_performance_mode" to "stat_sys_battery_performance_mode_digit",
        "stat_sys_battery_performance_mode_darkmode" to "stat_sys_battery_performance_mode_digit_darkmode",
        "stat_sys_battery_performance_mode_digit" to "stat_sys_battery_performance_mode_digit",
        "stat_sys_battery_performance_mode_digit_darkmode" to "stat_sys_battery_performance_mode_digit_darkmode"
    )

    private val iconPayloads = HashMap<Int, ByteArray>()
    private val digitPayloads = HashMap<Int, ByteArray>()
    private val assetCache = HashMap<String, ByteArray>()
    private val loggedHits = ConcurrentHashMap.newKeySet<String>()

    /** 当前正在解码长图的图标控件所属样式；解码若跨线程会退回 fallbackStyle()。 */
    private val currentStyle = ThreadLocal<Int>()

    private var installed = false
    private var spriteDensity = 480

    /** bool/battery_meter_use_legacy_drawable，决定系统走不走长图路径。 */
    private var legacyBoolId = 0

    private val iconViewMethods = setOf(
        "updateResources$10",
        "onBatteryLevelChanged",
        "onChargeStateChanged",
        "onDarkChangeInternal",
        "onMiuiThemeChanged",
        "onPowerSaveChanged",
        "onPerformanceModeChanged",
        "onAttachedToWindow",
        "onFinishInflate",
        "onDensityOrFontScaleChanged",
        "setImageDrawable",
        "setImageBitmap"
    )

    private val meterViewMethods = setOf(
        "updateAll",
        "updateChargeAndText",
        "onBatteryLevelChanged",
        "onChargeStateChanged",
        "onBatteryStyleChanged",
        "setLayoutFromTag",
        "onMiuiThemeChanged",
        "onDarkChangedInternal",
        "onFinishInflate",
        "onAttachedToWindow"
    )

    private val hiddenFields = listOf(
        "mBatteryPercentContainer",
        "mBatteryPercentView",
        "mBatteryPercentMarkView",
        "mBatteryChargingView",
        "mBatteryDigitalView",
        "mHollowBatteryIconView"
    )

    override fun ContextScope.onReady() {
        spriteDensity = res.displayMetrics.densityDpi

        val moduleContext = try {
            context.createPackageContext(BuildConfig.APPLICATION_ID, Context.CONTEXT_IGNORE_SECURITY)
        } catch (failure: Throwable) {
            MLog.e(t = failure) { "IosBattery: module context unavailable" }
            return
        }

        var mapped = 0
        legacyBoolId = res.getIdentifier("battery_meter_use_legacy_drawable", "bool", pkgName)
        iconOf.forEach { (rawName, assetName) ->
            val id = res.getIdentifier(rawName, "raw", pkgName)
            if (id == 0) return@forEach
            val bytes = readAsset(moduleContext, assetName) ?: return@forEach
            iconPayloads[id] = bytes
            mapped++
        }
        digitOf.forEach { (rawName, assetName) ->
            val id = res.getIdentifier(rawName, "raw", pkgName)
            if (id == 0) return@forEach
            val bytes = readAsset(moduleContext, assetName) ?: return@forEach
            digitPayloads[id] = bytes
        }

        MLog.i {
            "IosBattery: ready mapped=$mapped icon=${iconPayloads.size} digit=${digitPayloads.size} " +
                "density=$spriteDensity bar=$styleBar cc=$styleCC legacy=0x${legacyBoolId.toString(16)}"
        }

        install()
        warm()
    }

    private fun readAsset(moduleContext: Context, name: String): ByteArray? {
        assetCache[name]?.let { return it }
        return try {
            moduleContext.assets.open("battery/$name.png").use { it.readBytes() }.also {
                assetCache[name] = it
            }
        } catch (failure: Throwable) {
            MLog.e(t = failure) { "IosBattery: asset missing, $name" }
            null
        }
    }

    private fun ContextScope.install() {
        if (installed) return
        installed = true

        var count = 0
        val runtimeResources = res.javaClass
        if (runtimeResources != android.content.res.Resources::class.java) {
            count += hookRawResource(runtimeResources)
            count += hookLegacyBoolean(runtimeResources)
        }
        count += hookRawResource(android.content.res.Resources::class.java)
        count += hookLegacyBoolean(android.content.res.Resources::class.java)
        count += hookIconView()
        count += hookMeterView()
        count += hookImageViewSetters()
        MLog.i { "IosBattery: installed hooks = $count" }
    }

    /**
     * setImageDrawable 声明在 ImageView 上，电池控件自己没声明，
     * 不补这一刀的话系统异步解码完会把我们的图盖掉。
     */
    private fun hookImageViewSetters(): Int {
        var count = 0
        ImageView::class.java.declaredMethods
            .filter {
                (it.name == "setImageDrawable" || it.name == "setImageBitmap") &&
                    it.parameterCount == 1
            }
            .forEach { method ->
                method.hook {
                    val out = result(proceed())
                    applyFastIcon(thisObject)
                    out
                }
                count++
            }
        return count
    }

    /**
     * 只有 legacy 开关为 true 时系统才建 BatteryIcon 并去读长图。
     * 这个 bool 在控件构造阶段就被读掉，所以必须按当前样式在构造期间放行。
     */
    private fun hookLegacyBoolean(clz: Class<*>): Int {
        if (legacyBoolId == 0) return 0
        var count = 0
        clz.declaredMethods
            .filter {
                it.name == "getBoolean" &&
                    it.parameterCount == 1 &&
                    it.parameterTypes[0] == Int::class.javaPrimitiveType
            }
            .forEach { method ->
                method.hook {
                    val id = (getArg(0) as? Int) ?: 0
                    val style = currentStyle.get()
                    if (id == legacyBoolId && isIos(style)) {
                        if (loggedHits.add("bool:$style")) {
                            MLog.i { "IosBattery: legacy bool -> true (style=$style)" }
                        }
                        result(true)
                    } else {
                        if (id == legacyBoolId && loggedHits.add("bool-miss:$style")) {
                            MLog.i { "IosBattery: legacy bool asked, style=$style" }
                        }
                        result(proceed())
                    }
                }
                count++
            }
        return count
    }

    private fun hookRawResource(clz: Class<*>): Int {
        var count = 0
        clz.declaredMethods
            .filter {
                it.name == "openRawResource" &&
                    it.parameterCount in 1..2 &&
                    it.parameterTypes[0] == Int::class.javaPrimitiveType
            }
            .forEach { method ->
                method.hook {
                    val id = (getArg(0) as? Int) ?: 0
                    val style = currentStyle.get() ?: fallbackStyle()
                    val payload = when (style) {
                        STYLE_IOS_TEXT_IN -> digitPayloads[id]
                        STYLE_IOS_ICON_ONLY -> iconPayloads[id]
                        else -> null
                    }
                    if (payload == null) {
                        if (iconPayloads.containsKey(id) && loggedHits.add("miss:0x${id.toString(16)}")) {
                            MLog.i { "IosBattery: raw asked 0x${id.toString(16)} style=$style (not served)" }
                        }
                        result(proceed())
                    } else {
                        if (method.parameterCount == 2) {
                            (getArg(1) as? TypedValue)?.density = spriteDensity
                        }
                        if (loggedHits.add("0x${id.toString(16)}:$style")) {
                            MLog.i {
                                "IosBattery: served 0x${id.toString(16)} style=$style " +
                                    "thread=${Thread.currentThread().name}"
                            }
                        }
                        result(ByteArrayInputStream(payload))
                    }
                }
                count++
            }
        return count
    }

    /** 图标控件：解码期间标记样式，并按样式强制打开 legacy 长图路径。 */
    private fun hookIconView(): Int {
        val iconView = "com.android.systemui.statusbar.views.MiuiBatteryMeterIconView".toClassOrNull()
            ?: return 0
        var count = 0

        // 构造阶段父级还没挂上，只能按状态栏样式放行 legacy bool。
        iconView.declaredConstructors.filter { !it.isSynthetic }.forEach { constructor ->
            constructor.hook {
                val previous = currentStyle.get()
                currentStyle.set(fallbackStyle())
                val out = try {
                    result(proceed())
                } finally {
                    if (previous == null) currentStyle.remove() else currentStyle.set(previous)
                }
                out
            }
            count++
        }

        iconView.declaredMethods.forEach { method ->
            when {
                method.name == "setUseLegacyDrawable" &&
                    method.parameterCount == 1 &&
                    method.parameterTypes[0] == Boolean::class.javaPrimitiveType -> {
                    method.hook {
                        val view = thisObject
                        val style = styleOf(view)
                        if (isIos(style)) {
                            if (loggedHits.add("legacy-on:$style")) {
                                MLog.i {
                                    "IosBattery: setUseLegacyDrawable ${getArg(0)} -> true " +
                                        "style=$style meter=${findMeterView(view) != null}"
                                }
                            }
                            args[0] = true
                        }
                        val out = result(proceed())
                        applyFastIcon(view)
                        out
                    }
                    count++
                }

                method.name in iconViewMethods -> {
                    method.hook {
                        val view = thisObject
                        val previous = currentStyle.get()
                        currentStyle.set(styleOf(view))
                        val out = try {
                            result(proceed())
                        } finally {
                            if (previous == null) currentStyle.remove() else currentStyle.set(previous)
                        }
                        applyFastIcon(view)
                        out
                    }
                    count++
                }
            }
        }
        return count
    }

    /** 电池控件：长图里已经有数字和闪电，系统自己的文字与充电图标必须隐藏。 */
    private fun hookMeterView(): Int {
        val meterView = "com.android.systemui.statusbar.views.MiuiBatteryMeterView".toClassOrNull()
            ?: return 0
        var count = 0
        meterView.declaredMethods
            .filter { it.name in meterViewMethods && it.parameterCount <= 1 }
            .forEach { method ->
                method.hook {
                    val target = thisObject
                    val previous = currentStyle.get()
                    currentStyle.set(styleOf(target))
                    val ori = try {
                        proceed()
                    } finally {
                        if (previous == null) currentStyle.remove() else currentStyle.set(previous)
                    }
                    applyHide(target)
                    result(ori)
                }
                count++
            }
        return count
    }

    private fun applyHide(target: Any?) {
        val root = target as? ViewGroup ?: return
        if (!isIos(styleOf(target))) return

        val icon = readView(target, "mBatteryIconView") ?: return
        val keep = HashSet<View>()
        keep.add(icon)
        var parent = icon.parent
        while (parent is View) {
            keep.add(parent)
            if (parent === root) break
            parent = parent.parent
        }

        for (index in 0 until root.childCount) {
            val child = root.getChildAt(index)
            if (child !== icon && !keep.contains(child)) {
                child.visibility = View.GONE
            }
        }
        hiddenFields.forEach { name ->
            val view = readView(target, name) ?: return@forEach
            if (!keep.contains(view)) view.visibility = View.GONE
        }
        icon.visibility = View.VISIBLE
    }

    // ---------------------------------------------------------------------
    // 快路径：系统自己的长图解码跑在后台线程，深浅色切换会慢半拍；
    // 这里把帧提前解好，切换时直接贴图，状态栏和控制中心各按自己的样式取。
    // ---------------------------------------------------------------------

    private val spriteBitmaps = ConcurrentHashMap<String, Bitmap>()
    private val frameBitmaps = ConcurrentHashMap<String, Bitmap>()

    /** 每个电池控件当前贴的变体和 drawable，换变体时用来做淡入淡出。 */
    private val fadeStates = Collections.synchronizedMap(WeakHashMap<View, FadeState>())

    /** 贴图时自己会再触发 setImageBitmap，用它挡住递归。 */
    private val applying = ThreadLocal<Boolean>()

    /** 系统规则：max(density,240) 精确命中 240/320/640 才是 38/50/72，其余一律 60。 */
    private fun frameHeight(): Int = when (maxOf(spriteDensity, 240)) {
        240 -> 38
        320 -> 50
        640 -> 72
        else -> 60
    }

    private fun fullBitmap(assetName: String): Bitmap? {
        spriteBitmaps[assetName]?.let { return it }
        val bytes = assetCache[assetName] ?: return null
        return try {
            val options = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.also {
                it.density = spriteDensity
                if (spriteBitmaps.size >= 8) {
                    spriteBitmaps.clear()
                    frameBitmaps.clear()
                }
                spriteBitmaps[assetName] = it
            }
        } catch (failure: Throwable) {
            MLog.e(t = failure) { "IosBattery: decode failed, $assetName" }
            null
        }
    }

    /** 和 BatteryIcon.generateIcon 一样按区间取帧：区间 [0.4+i*step, 0.4+(i+1)*step)。 */
    private fun frameIndex(frames: Int, level: Int): Int {
        if (frames <= 0) return 0
        val step = 100f / frames
        var cursor = 0.4f
        for (index in 0 until frames) {
            val start = cursor.toInt()
            cursor += step
            val end = cursor.toInt()
            if (level in start..end) return index
        }
        return frames - 1
    }

    private fun frameBitmap(assetName: String, index: Int): Bitmap? {
        val key = "$assetName#$index"
        frameBitmaps[key]?.let { return it }
        val full = fullBitmap(assetName) ?: return null
        val height = frameHeight()
        val frames = full.height / height
        if (frames <= 0) return null
        val safe = index.coerceIn(0, frames - 1)
        return try {
            Bitmap.createBitmap(full, 0, safe * height, full.width, height).also {
                it.density = spriteDensity
                if (frameBitmaps.size >= 400) frameBitmaps.clear()
                frameBitmaps[key] = it
            }
        } catch (failure: Throwable) {
            null
        }
    }

    /** 变体优先级跟系统一致：充电 > 性能模式 > 省电 > 普通（不含深浅后缀）。 */
    private fun baseVariant(charging: Boolean, powerSave: Boolean, performance: Boolean): String =
        when {
            charging -> "stat_sys_battery_charge"
            performance -> "stat_sys_battery_performance_mode"
            powerSave -> "stat_sys_battery_power_save"
            else -> "stat_sys_battery"
        }

    private fun frameFor(assetName: String, level: Int): Bitmap? {
        val full = fullBitmap(assetName) ?: return null
        val frames = full.height / frameHeight()
        if (frames <= 0) return null
        return frameBitmap(assetName, frameIndex(frames, level))
    }

    private fun applyFastIcon(target: Any?) {
        val view = target as? ImageView ?: return
        // 只认电池图标控件，别把系统里其它 ImageView 也贴上电池图。
        if (findMeterView(view) == null) return
        val style = styleOf(view)
        if (!isIos(style)) return
        if (applying.get() == true) return
        applying.set(true)
        try {
            val level = readInt(view, "mLevel") ?: return
            val charging = readBool(view, "mCharging")
            val powerSave = readBool(view, "mPowerSave")
            val performance = readBool(view, "mPerformanceMode")
            val base = baseVariant(charging, powerSave, performance)
            val map = if (style == STYLE_IOS_TEXT_IN) digitOf else iconOf
            val lightAsset = map[base] ?: return
            val darkAsset = map["${base}_darkmode"] ?: lightAsset
            val light = frameFor(lightAsset, level) ?: return
            val dark = frameFor(darkAsset, level)
            val intensity = effectiveIntensity(view)

            val state = fadeStates[view]
            if (state != null && state.base == base) {
                val drawable = state.drawable
                // 只换帧，不重置过渡进度：系统逐帧推进时不能把渐变打断。
                drawable.updateFrames(light, dark)
                drawable.applyBlend(intensity)
                // 系统后台解码完会贴它自己的图，贴回我们的。
                if (view.drawable !== drawable) view.setImageDrawable(drawable)
            } else {
                val previous = state?.drawable
                val drawable = BlendBatteryDrawable(light, dark, previous?.light, previous?.dark)
                drawable.blend = intensity
                fadeStates[view] = FadeState(base, drawable)
                view.setImageDrawable(drawable)
                if (previous != null) drawable.startVariantFade()
            }
            if (loggedHits.add("fast:$style:$base")) {
                MLog.i { "IosBattery: fast icon style=$style base=$base level=$level blend=$intensity" }
            }
        } catch (failure: Throwable) {
            MLog.e(t = failure) { "IosBattery: fast icon failed" }
        } finally {
            applying.remove()
        }
    }

    /**
     * 系统在 onDarkChangeInternal 里就是这么算的：
     * DarkIconDispatcherExt.getDarkIntensity(mTintAreas, view, mDarkIntensity)，
     * > 0 才把 mDark 置成 2。直接复用这个值做混合比例，
     * 深浅色切换就能和其它图标同一帧、同一进度地渐变。
     */
    private var darkIntensityMethod: java.lang.reflect.Method? = null

    private fun effectiveIntensity(view: View): Float {
        val meter = findMeterView(view)
        val raw = readFloat(view, "mDarkIntensity")
            ?: (meter?.let { readFloat(it, "mDarkIntensity") })
        if (raw == null) return if ((readInt(view, "mDark") ?: 1) == 2) 1f else 0f

        val areas = try {
            field(view, "mTintAreas")?.get(view)
        } catch (failure: Throwable) {
            null
        }
        if (areas is ArrayList<*>) {
            val method = darkIntensityMethod ?: try {
                Class.forName("com.android.systemui.statusbar.DarkIconDispatcherExt")
                    .getDeclaredMethod(
                        "getDarkIntensity",
                        ArrayList::class.java,
                        View::class.java,
                        Float::class.javaPrimitiveType
                    )
                    .apply { isAccessible = true }
            } catch (failure: Throwable) {
                null
            }?.also { darkIntensityMethod = it }
            if (method != null) {
                try {
                    val value = method.invoke(null, areas, view, raw) as? Float
                    if (value != null) return value.coerceIn(0f, 1f)
                } catch (failure: Throwable) {
                    MLog.e(t = failure) { "IosBattery: getDarkIntensity failed" }
                }
            }
        }
        return raw.coerceIn(0f, 1f)
    }

    private class FadeState(val base: String, val drawable: BlendBatteryDrawable)

    /**
     * 一次画两套帧：浅色那套铺底，深色那套按 blend 叠上去。
     * blend 跟着系统的 darkIntensity 走，所以深浅色切换和其它图标同帧同进度；
     * 系统要是直接给 0/1 跳变，就自己补一个 180ms 的过渡。
     * 变体（充电/性能/省电）切换用 progress 做交叉淡入淡出。
     */
    private class BlendBatteryDrawable(
        var light: Bitmap?,
        var dark: Bitmap?,
        private val prevLight: Bitmap?,
        private val prevDark: Bitmap?,
    ) : Drawable() {
        private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        private var alphaMul = 255
        private var blendAnimator: ValueAnimator? = null

        /** 0 = 浅色那套，1 = 深色那套。 */
        var blend: Float = 0f
            set(value) {
                field = value.coerceIn(0f, 1f)
                invalidateSelf()
            }

        /** 变体切换的过渡进度，1 表示已经稳定。 */
        var progress: Float = 1f
            set(value) {
                field = value.coerceIn(0f, 1f)
                invalidateSelf()
            }

        fun updateFrames(light: Bitmap?, dark: Bitmap?) {
            this.light = light
            this.dark = dark
            invalidateSelf()
        }

        fun applyBlend(value: Float) {
            val target = value.coerceIn(0f, 1f)
            if (blendAnimator?.isRunning == true) {
                // 系统正在逐帧推进，跟它走，别再套一层动画。
                blendAnimator?.cancel()
                blendAnimator = null
                blend = target
                return
            }
            if (abs(target - blend) > 0.5f) {
                // 系统给了个 0/1 跳变，自己补一段过渡。
                blendAnimator = ValueAnimator.ofFloat(blend, target).apply {
                    duration = 180L
                    addUpdateListener { blend = it.animatedValue as Float }
                    addListener(object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            blendAnimator = null
                        }

                        override fun onAnimationCancel(animation: Animator) {
                            blendAnimator = null
                        }
                    })
                    start()
                }
            } else {
                blend = target
            }
        }

        fun startVariantFade() {
            if (prevLight == null && prevDark == null) return
            try {
                progress = 0f
                ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 180L
                    addUpdateListener { progress = it.animatedValue as Float }
                    start()
                }
            } catch (failure: Throwable) {
                progress = 1f
            }
        }

        override fun getIntrinsicWidth(): Int = (light ?: dark)?.width ?: -1

        override fun getIntrinsicHeight(): Int = (light ?: dark)?.height ?: -1

        override fun setAlpha(alpha: Int) {
            alphaMul = alpha
            invalidateSelf()
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            paint.colorFilter = colorFilter
        }

        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

        private fun drawPair(canvas: Canvas, rect: Rect, l: Bitmap?, d: Bitmap?, alpha: Float) {
            if (l != null) {
                paint.alpha = (alpha * alphaMul).toInt().coerceIn(0, 255)
                canvas.drawBitmap(l, null, rect, paint)
            }
            if (d != null) {
                paint.alpha = (alpha * blend * alphaMul).toInt().coerceIn(0, 255)
                canvas.drawBitmap(d, null, rect, paint)
            }
        }

        override fun draw(canvas: Canvas) {
            val rect = bounds
            if (progress < 1f && (prevLight != null || prevDark != null)) {
                drawPair(canvas, rect, prevLight, prevDark, 1f - progress)
            }
            drawPair(canvas, rect, light, dark, progress)
        }
    }

    /** 后台预热常用变体，避免第一次切换时现解。 */
    private fun warm() {
        Thread {
            try {
                listOf(
                    "stat_sys_battery",
                    "stat_sys_battery_darkmode",
                    "stat_sys_battery_charge",
                    "stat_sys_battery_charge_darkmode"
                ).forEach { name ->
                    iconOf[name]?.let { fullBitmap(it) }
                    digitOf[name]?.let { fullBitmap(it) }
                }
            } catch (_: Throwable) {
            }
        }.apply {
            isDaemon = true
            name = "IosBatteryWarm"
        }.start()
    }

    private fun isIos(style: Int): Boolean =
        style == STYLE_IOS_ICON_ONLY || style == STYLE_IOS_TEXT_IN

    private fun fallbackStyle(): Int = when {
        isIos(styleBar) -> styleBar
        isIos(styleCC) -> styleCC
        else -> 0
    }

    /** 沿父级找到 MiuiBatteryMeterView，按它的位置决定用状态栏样式还是控制中心样式。 */
    private fun styleOf(target: Any?): Int {
        val meter = findMeterView(target) ?: return fallbackStyle()
        val position = readInt(meter, "mLayoutFromTag") ?: return styleBar
        return if (position == TAG_POSITION_CONTROL_CENTER) styleCC else styleBar
    }

    private fun findMeterView(target: Any?): Any? {
        var current = target as? View ?: return null
        var guard = 0
        while (guard++ < 8) {
            if (current.javaClass.name == "com.android.systemui.statusbar.views.MiuiBatteryMeterView") {
                return current
            }
            current = current.parent as? View ?: return null
        }
        return null
    }

    private fun readInt(target: Any, name: String): Int? = try {
        field(target, name)?.getInt(target)
    } catch (failure: Throwable) {
        null
    }

    private fun readBool(target: Any, name: String): Boolean = try {
        field(target, name)?.getBoolean(target) ?: false
    } catch (failure: Throwable) {
        false
    }

    private fun readFloat(target: Any, name: String): Float? = try {
        field(target, name)?.getFloat(target)
    } catch (failure: Throwable) {
        null
    }

    private fun readView(target: Any, name: String): View? = try {
        field(target, name)?.get(target) as? View
    } catch (failure: Throwable) {
        null
    }

    private fun field(target: Any, name: String): java.lang.reflect.Field? {
        var type: Class<*>? = target.javaClass
        while (type != null) {
            try {
                return type.getDeclaredField(name).apply { isAccessible = true }
            } catch (_: NoSuchFieldException) {
                type = type.superclass
            }
        }
        return null
    }
}
