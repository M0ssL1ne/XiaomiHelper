package com.zhuangtailan.helper.hook.scopes

import com.zhuangtailan.helper.hook.base.BaseHooker
import com.zhuangtailan.helper.hook.rules.systemui.MonetOverlay
import com.zhuangtailan.helper.hook.rules.systemui.ResourcesUtils
import com.zhuangtailan.helper.hook.rules.systemui.StatusBarActions
import com.zhuangtailan.helper.hook.rules.systemui.StatusBarIconTint
import com.zhuangtailan.helper.hook.rules.systemui.compat.CommonClassUtils
import com.zhuangtailan.helper.hook.rules.systemui.lockscreen.CarrierLabelFontWeight
import com.zhuangtailan.helper.hook.rules.systemui.lockscreen.ForceColorScheme
import com.zhuangtailan.helper.hook.rules.systemui.lockscreen.HideDisturbNotification
import com.zhuangtailan.helper.hook.rules.systemui.lockscreen.KeepNotification
import com.zhuangtailan.helper.hook.rules.systemui.lockscreen.LockscreenDoubleTapToSleep
import com.zhuangtailan.helper.hook.rules.systemui.lockscreen.StatusBarClockContainer
import com.zhuangtailan.helper.hook.rules.systemui.media.CustomBackground
import com.zhuangtailan.helper.hook.rules.systemui.media.CustomElement
import com.zhuangtailan.helper.hook.rules.systemui.media.CustomLayout
import com.zhuangtailan.helper.hook.rules.systemui.media.CustomProgressBar
import com.zhuangtailan.helper.hook.rules.systemui.media.UnlockCustomAction
import com.zhuangtailan.helper.hook.rules.systemui.mobile.StackedMobileIcon
import com.zhuangtailan.helper.hook.rules.systemui.plugin.PluginFactory
import com.zhuangtailan.helper.hook.rules.systemui.statusbar.BatteryIndicator
import com.zhuangtailan.helper.hook.rules.systemui.statusbar.BatteryIndicatorStyle
import com.zhuangtailan.helper.hook.rules.systemui.statusbar.IosBatterySprite
import com.zhuangtailan.helper.hook.rules.systemui.statusbar.CellularIcon
import com.zhuangtailan.helper.hook.rules.systemui.statusbar.CellularTypeIcon
import com.zhuangtailan.helper.hook.rules.systemui.statusbar.CompoundIcon
import com.zhuangtailan.helper.hook.rules.systemui.statusbar.HideCarrierLabel
import com.zhuangtailan.helper.hook.rules.systemui.statusbar.HideCellularIcon
import com.zhuangtailan.helper.hook.rules.systemui.statusbar.IconManager
import com.zhuangtailan.helper.hook.rules.systemui.statusbar.IgnoreSysIconSettings
import com.zhuangtailan.helper.hook.rules.systemui.statusbar.MiuiClock
import com.zhuangtailan.helper.hook.rules.systemui.statusbar.MiuiClockFontWeight
import com.zhuangtailan.helper.hook.rules.systemui.statusbar.NetworkSpeed
import com.zhuangtailan.helper.hook.rules.systemui.statusbar.RegionSampling
import com.zhuangtailan.helper.hook.rules.systemui.statusbar.StatusBarTapGesture
import com.zhuangtailan.helper.hook.rules.systemui.statusbar.WifiIcon
import com.zhuangtailan.helper.hook.rules.systemui.wifi.CustomWifiSignalIcon
import com.zhuangtailan.helper.utils.MLog

object SystemUI : BaseHooker() {
    override val supportsHotReload: Boolean = true
    override val supportsRuntimeToggle: Boolean = true

    override fun onInit() {
        // HyperOS 4 重写状态栏后，部分规则的目标类被移除或搬走；逐条隔离挂载，
        // 让没适配上的一条只失效自己，不要把后面的规则一起挡住。
        attachSafely(ResourcesUtils)
        attachSafely(CommonClassUtils)
        attachSafely(MonetOverlay)
        attachSafely(StatusBarActions)
        attachSafely(PluginFactory)
        attachSafely(StatusBarIconTint)

        attachSafely(LockscreenDoubleTapToSleep)
        attachSafely(HideDisturbNotification)
        attachSafely(KeepNotification)
        attachSafely(StatusBarClockContainer)
        attachSafely(CarrierLabelFontWeight)
        attachSafely(ForceColorScheme)

        attachSafely(CustomBackground)
        attachSafely(CustomLayout)
        attachSafely(CustomElement)
        attachSafely(CustomProgressBar)
        attachSafely(UnlockCustomAction)

        attachSafely(BatteryIndicator)
        attachSafely(BatteryIndicatorStyle)
        attachSafely(IosBatterySprite)
        attachSafely(CellularIcon)
        attachSafely(CellularTypeIcon)
        attachSafely(HideCarrierLabel)
        attachSafely(HideCellularIcon)
        attachSafely(IconManager)
        attachSafely(IgnoreSysIconSettings)
        attachSafely(CompoundIcon)
        attachSafely(MiuiClock)
        attachSafely(MiuiClockFontWeight)
        attachSafely(NetworkSpeed)
        attachSafely(StackedMobileIcon)
        attachSafely(RegionSampling)
        attachSafely(StatusBarTapGesture)
        attachSafely(WifiIcon)
        attachSafely(CustomWifiSignalIcon)
//        attachSafely(UnlockMultipleTask)
//        attachSafely(HideTopBar)
//        attachSafely(PadClockAnim)
        MLog.i { "SystemUI rule tree ready" }
    }
}
