package com.zhuangtailan.helper.app.screen.systemui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.toColorInt
import dev.lackluster.hyperx.navigation.LocalNavigator
import dev.lackluster.hyperx.ui.layout.HyperXPage
import dev.lackluster.hyperx.ui.preference.ItemPosition
import dev.lackluster.hyperx.ui.preference.SeekBarPreference
import dev.lackluster.hyperx.ui.preference.SwitchPreference
import dev.lackluster.hyperx.ui.preference.TextPreference
import dev.lackluster.hyperx.ui.preference.core.rememberPreferenceState
import dev.lackluster.hyperx.ui.preference.itemPreferenceGroup
import com.zhuangtailan.helper.R
import com.zhuangtailan.helper.app.component.RebootActionItem
import com.zhuangtailan.helper.app.widget.preference.DropDownOption
import com.zhuangtailan.helper.app.widget.preference.DropDownPreference
import com.zhuangtailan.helper.data.Route
import com.zhuangtailan.helper.data.Scope
import com.zhuangtailan.helper.data.preference.Preferences
import top.yukonga.miuix.kmp.theme.MiuixTheme

private sealed interface SystemUIAction {
    data class NavigateTo(val route: Route) : SystemUIAction
}

private val autoExpandNotifOptions = listOf(
    DropDownOption(0, R.string.systemui_notif_expand_notif_def, summaryRes = R.string.systemui_notif_expand_notif_def_tips),
    DropDownOption(1, R.string.systemui_notif_expand_notif_first, summaryRes = R.string.systemui_notif_expand_notif_first_tips),
    DropDownOption(2, R.string.systemui_notif_expand_notif_ungrouped, summaryRes = R.string.systemui_notif_expand_notif_ungrouped_tips),
)

private val regionSamplingOptions = listOf(
    DropDownOption(0, R.string.systemui_statusbar_region_sampling_def, summaryRes = R.string.systemui_statusbar_region_sampling_def_tips),
    DropDownOption(1, R.string.systemui_statusbar_region_sampling_enable, summaryRes = R.string.systemui_statusbar_region_sampling_enable_tips),
    DropDownOption(2, R.string.systemui_statusbar_region_sampling_disable, summaryRes = R.string.systemui_statusbar_region_sampling_disable_tips),
)

private val forceColorSchemeOptions = listOf(
    DropDownOption(0, R.string.weather_card_color_default),
    DropDownOption(1, R.string.weather_card_color_light),
    DropDownOption(2, R.string.weather_card_color_dark),
)

@Composable
fun SystemUIPage() {
    val navigator = LocalNavigator.current

    val onAction: (SystemUIAction) -> Unit = { action ->
        when (action) {
            is SystemUIAction.NavigateTo -> navigator.push(action.route)
        }
    }

    SystemUIPageContent(
        onAction = onAction
    )
}

@Composable
private fun SystemUIPageContent(
    onAction: (SystemUIAction) -> Unit
) {
    val tintColor = MiuixTheme.colorScheme.onSurfaceSecondary

    val statusBarGestureActionOptions = remember(tintColor) {
        listOf(
            DropDownOption(0, R.string.common_default, iconRes = R.drawable.ic_quick_switch_default, iconTint = tintColor),
            DropDownOption(11, R.string.common_disabled, iconRes = R.drawable.ic_quick_switch_disabled, iconTint = tintColor),
            DropDownOption(1, R.string.action_notifications, iconRes = R.drawable.ic_quick_switch_notifications, iconTint = tintColor),
            DropDownOption(2, R.string.action_quick_settings, iconRes = R.drawable.ic_quick_switch_quick_settings, iconTint = tintColor),
            DropDownOption(3, R.string.action_lock_screen, iconRes = R.drawable.ic_quick_switch_lock_screen, iconTint = tintColor),
            DropDownOption(4, R.string.action_screenshot, iconRes = R.drawable.ic_quick_switch_screenshot, iconTint = tintColor),
            DropDownOption(12, R.string.action_back, iconRes = R.drawable.ic_quick_switch_back, iconTint = tintColor),
            DropDownOption(5, R.string.action_home, iconRes = R.drawable.ic_quick_switch_home, iconTint = tintColor),
            DropDownOption(6, R.string.action_recents, iconRes = R.drawable.ic_quick_switch_recents, iconTint = tintColor),
            DropDownOption(7, R.string.action_recognize_screen, iconRes = R.drawable.ic_quick_switch_recognize_screen, iconTint = tintColor),
            DropDownOption(8, R.string.action_xiaoai, iconRes = R.drawable.ic_quick_switch_xiaoai, iconTint = tintColor),
            DropDownOption(9, R.string.action_floating_window, iconRes = R.drawable.ic_quick_switch_floating_window, iconTint = tintColor),
            DropDownOption(10, R.string.action_scroll_to_top, iconRes = R.drawable.ic_quick_switch_scroll_top, iconTint = tintColor),
        )
    }

    HyperXPage(
        title = stringResource(R.string.page_systemui),
        actions = {
            RebootActionItem(
                appName = stringResource(R.string.scope_systemui),
                appPkg = arrayOf(Scope.SYSTEM_UI, Scope.SYSTEM_UI_PLUGIN),
            )
        }
    ) {
        itemPreferenceGroup(
            titleRes = R.string.ui_title_systemui_statusbar,
            position = ItemPosition.First
        ) {
            TextPreference(
                title = stringResource(R.string.systemui_statusbar_font),
                onClick = { onAction(SystemUIAction.NavigateTo(Route.StatusBarFont)) },
            )
            TextPreference(
                title = stringResource(R.string.systemui_statusbar_clock),
                onClick = { onAction(SystemUIAction.NavigateTo(Route.StatusBarClock)) }
            )
            TextPreference(
                title = stringResource(R.string.systemui_statusbar_icon_tuner),
                onClick = { onAction(SystemUIAction.NavigateTo(Route.IconTuner)) },
            )
            TextPreference(
                title = stringResource(R.string.systemui_statusbar_icon_detail),
                onClick = { onAction(SystemUIAction.NavigateTo(Route.IconDetail)) }
            )
            DropDownPreference(
                key = Preferences.SystemUI.StatusBar.SINGLE_TAP_GESTURE,
                title = stringResource(R.string.systemui_statusbar_gesture_single_tap),
                summary = stringResource(R.string.systemui_statusbar_gesture_single_tap_tips),
                options = statusBarGestureActionOptions,
            )
            DropDownPreference(
                key = Preferences.SystemUI.StatusBar.DOUBLE_TAP_GESTURE,
                title = stringResource(R.string.systemui_statusbar_gesture_double_tap),
                summary = stringResource(R.string.systemui_statusbar_gesture_double_tap_tips),
                options = statusBarGestureActionOptions,
            )
//            SwitchPreference(
//                key = Preferences.SystemUI.StatusBar.DOUBLE_TAP_TO_SLEEP,
//                title = stringResource(R.string.systemui_statusbar_tap_to_sleep),
//            )
            DropDownPreference(
                key = Preferences.SystemUI.StatusBar.REGION_SAMPLING,
                title = stringResource(R.string.systemui_statusbar_region_sampling),
                summary = stringResource(R.string.systemui_statusbar_region_sampling_tips),
                options = regionSamplingOptions,
            )
        }
        itemPreferenceGroup(
            titleRes = R.string.ui_title_systemui_lock_screen,
        ) {
            SwitchPreference(
                key = Preferences.SystemUI.LockScreen.HIDE_DISTURB_NOTIF,
                title = stringResource(R.string.systemui_lock_hide_disturb),
            )
            SwitchPreference(
                key = Preferences.SystemUI.LockScreen.KEEP_NOTIFICATION,
                title = stringResource(R.string.systemui_lock_keep_notif),
                summary = stringResource(R.string.systemui_lock_keep_notif_tips),
            )
            SwitchPreference(
                key = Preferences.SystemUI.LockScreen.DOUBLE_TAP_TO_SLEEP,
                title = stringResource(R.string.systemui_lock_double_tap),
            )
            SwitchPreference(
                key = Preferences.SystemUI.LockScreen.KEEP_START_CONTAINER,
                title = stringResource(R.string.systemui_lock_keep_clock_container),
                summary = stringResource(R.string.systemui_lock_keep_clock_container_tips),
            )
//            SwitchPreference(
//                key = Preferences.SystemUI.LockScreen.HIDE_NEXT_ALARM,
//                title = stringResource(R.string.systemui_lock_hide_next_alarm),
//                summary = stringResource(R.string.systemui_lock_hide_next_alarm_tips),
//            )
            SwitchPreference(
                key = Preferences.SystemUI.LockScreen.HIDE_CARRIER_ONE,
                title = stringResource(R.string.systemui_lock_hide_carrier_one),
            )
            SwitchPreference(
                key = Preferences.SystemUI.LockScreen.HIDE_CARRIER_TWO,
                title = stringResource(R.string.systemui_lock_hide_carrier_two),
            )
            DropDownPreference(
                key = Preferences.SystemUI.LockScreen.FORCE_COLOR_STATUS_BAR,
                title = stringResource(R.string.systemui_lock_force_color_scheme_statusbar),
                options = forceColorSchemeOptions,
            )
            SwitchPreference(
                key = Preferences.SystemUI.Plugin.LOCKSCREEN_AUTO_FLASH_ON,
                title = stringResource(R.string.systemui_lock_flashlight_on),
                summary = stringResource(R.string.systemui_lock_flashlight_on_tips),
            )
        }
        itemPreferenceGroup(
            titleRes = R.string.ui_title_systemui_control_center,
        ) {
            SwitchPreference(
                key = Preferences.SystemUI.ControlCenter.HIDE_CARRIER_ONE,
                title = stringResource(R.string.systemui_control_hide_carrier_one),
            )
            SwitchPreference(
                key = Preferences.SystemUI.ControlCenter.HIDE_CARRIER_TWO,
                title = stringResource(R.string.systemui_control_hide_carrier_two),
            )
            SwitchPreference(
                key = Preferences.SystemUI.ControlCenter.HIDE_CARRIER_HD,
                title = stringResource(R.string.systemui_control_hide_carrier_hd),
                summary = stringResource(R.string.systemui_control_hide_carrier_hd_tips),
            )
            SwitchPreference(
                key = Preferences.SystemUI.Plugin.CONTROL_CENTER_HIDE_EDIT,
                title = stringResource(R.string.systemui_control_hide_edit),
            )
        }
        itemPreferenceGroup(
            titleRes = R.string.ui_title_systemui_others,
            position = ItemPosition.Last
        ) {
            val enableMonetOverlay = rememberPreferenceState(Preferences.SystemUI.NotifCenter.ENABLE_MONET_OVERLAY)
            SwitchPreference(
                title = stringResource(R.string.systemui_others_monet_overlay),
                summary = stringResource(R.string.systemui_others_monet_overlay_tips),
                checked = enableMonetOverlay.value,
                onCheckedChange = { enableMonetOverlay.value = it },
            )
            AnimatedVisibility(enableMonetOverlay.value) {
                MonetColorPreferenceItem()
            }
        }
    }
}

@Composable
private fun MonetColorPreferenceItem() {
    val showDialog = remember { mutableStateOf(false) }
    val holdDown = remember { mutableStateOf(false) }

    val monetColorState = rememberPreferenceState(Preferences.SystemUI.NotifCenter.MONET_OVERLAY_COLOR)

    TextPreference(
        title = stringResource(R.string.systemui_others_monet_color),
        summary = stringResource(R.string.systemui_others_monet_color_tips),
        holdDownState = holdDown.value,
        value = monetColorState.value,
        onClick = {
            holdDown.value = true
            showDialog.value = true
        }
    )

    ColorPickerDialog(
        visible = showDialog.value,
        title = stringResource(R.string.systemui_others_monet_color),
        initialColor = Color(monetColorState.value.toColorInt()),
        onConfirm = { finalColor ->
            val finalHexString = String.format("#%08X", finalColor.toArgb())
            monetColorState.value = finalHexString
        },
        onDismissRequest = { showDialog.value = false },
        onDismissFinished = { holdDown.value = false },
        supportAlpha = false,
        message = stringResource(R.string.systemui_others_monet_color_tips),
    )
}
