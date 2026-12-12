package com.zhuangtailan.helper.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation3.runtime.NavEntry
import dev.lackluster.hyperx.core.HyperXActivity
import dev.lackluster.hyperx.ui.layout.HyperXAppLayout
import com.zhuangtailan.helper.data.Route
import com.zhuangtailan.helper.app.screen.MainPage
import com.zhuangtailan.helper.app.screen.AboutPage
import com.zhuangtailan.helper.app.screen.EmptyPage
import com.zhuangtailan.helper.app.screen.settings.ModuleSettingsPage
import com.zhuangtailan.helper.app.state.GlobalUIViewModel
import dev.lackluster.hyperx.ui.preference.core.LocalPreferenceActions
import com.zhuangtailan.helper.app.provider.AppPreferenceActions
import com.zhuangtailan.helper.app.screen.MenuPage
import com.zhuangtailan.helper.app.screen.systemui.SystemUIPage
import com.zhuangtailan.helper.app.screen.systemui.icon.IconTunerPage
import com.zhuangtailan.helper.app.screen.systemui.icon.detail.IconDetailPage
import com.zhuangtailan.helper.app.screen.systemui.icon.position.IconPositionPage
import com.zhuangtailan.helper.app.screen.systemui.statusbar.StatusBarClockPage
import com.zhuangtailan.helper.app.screen.systemui.statusbar.StatusBarFontPage
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

class MainActivity : HyperXActivity() {

    @Composable
    override fun AppContent() {
        val globalUiVm: GlobalUIViewModel = koinViewModel()
        val uiConfig by globalUiVm.configFlow.collectAsState()

        val appPreferenceActions: AppPreferenceActions = koinInject()

        CompositionLocalProvider(
            LocalPreferenceActions provides appPreferenceActions
        ) {
            HyperXAppLayout(
                config = uiConfig,
                primaryContent = { MainPage() },
                emptyContent = { EmptyPage() },
                customEntryProvider = { key ->
                    NavEntry(key) {
                        when (key) {
                            is Route.ModuleSettings -> ModuleSettingsPage()
                            is Route.SystemUI -> SystemUIPage()
                            is Route.About -> AboutPage()
                            is Route.Menu -> MenuPage()
                            is Route.StatusBarFont -> StatusBarFontPage()
                            is Route.StatusBarClock -> StatusBarClockPage()
                            is Route.IconTuner -> IconTunerPage()
                            is Route.StatusBarIconPosition -> IconPositionPage()
                            is Route.IconDetail -> IconDetailPage()
                            else -> {}
                        }
                    }
                }
            )
        }
    }
}
