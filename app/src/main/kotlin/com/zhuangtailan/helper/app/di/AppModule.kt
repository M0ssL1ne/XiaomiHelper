package com.zhuangtailan.helper.app.di

import com.zhuangtailan.helper.app.manager.AppEnvironmentManager
import com.zhuangtailan.helper.app.provider.AppPreferenceActions
import com.zhuangtailan.helper.app.repository.FontRepository
import com.zhuangtailan.helper.app.repository.GlobalPreferencesRepository
import com.zhuangtailan.helper.app.repository.StackedMobileRepository
import com.zhuangtailan.helper.app.repository.WifiSignalRepository
import com.zhuangtailan.helper.app.screen.settings.ModuleSettingsViewModel
import com.zhuangtailan.helper.app.screen.systemui.icon.detail.IconDetailViewModel
import com.zhuangtailan.helper.app.screen.systemui.icon.detail.CustomWifiViewModel
import com.zhuangtailan.helper.app.screen.systemui.icon.detail.StackedMobileViewModel
import com.zhuangtailan.helper.app.screen.systemui.icon.position.IconPositionViewModel
import com.zhuangtailan.helper.app.screen.systemui.statusbar.StatusBarFontViewModel
import com.zhuangtailan.helper.app.manager.XposedServiceManager
import com.zhuangtailan.helper.app.repository.AppInfoRepository
import com.zhuangtailan.helper.app.state.AppEnvViewModel
import com.zhuangtailan.helper.app.state.GlobalUIViewModel
import com.zhuangtailan.helper.app.utils.RemoteFileStore
import com.zhuangtailan.helper.app.utils.RemotePreferenceStore
import org.koin.core.module.dsl.createdAtStart
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val appModule = module {
    singleOf(::XposedServiceManager) { createdAtStart() }
    singleOf(::AppEnvironmentManager) { createdAtStart() }

    singleOf(::RemotePreferenceStore)
    singleOf(::RemoteFileStore)

    singleOf(::GlobalPreferencesRepository) { createdAtStart() }
    singleOf(::FontRepository)
    singleOf(::StackedMobileRepository) { createdAtStart() }
    singleOf(::WifiSignalRepository) { createdAtStart() }
    singleOf(::AppInfoRepository)
    singleOf(::AppPreferenceActions)

    viewModelOf(::GlobalUIViewModel)
    viewModelOf(::AppEnvViewModel)

    viewModelOf(::ModuleSettingsViewModel)
    viewModelOf(::StatusBarFontViewModel)
    viewModelOf(::IconDetailViewModel)
    viewModelOf(::CustomWifiViewModel)
    viewModelOf(::StackedMobileViewModel)
    viewModelOf(::IconPositionViewModel)
}
