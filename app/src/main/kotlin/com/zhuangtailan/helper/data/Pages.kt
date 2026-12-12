package com.zhuangtailan.helper.data

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
sealed interface Route : NavKey {
    @Serializable data object ModuleSettings : Route
    @Serializable data object SystemUI : Route
    @Serializable data object About : Route

    @Serializable data object Menu : Route
    @Serializable data object StatusBarClock : Route
    @Serializable data object StatusBarFont : Route
    @Serializable data object IconTuner : Route
    @Serializable data object StatusBarIconPosition : Route
    @Serializable data object IconDetail : Route
}
