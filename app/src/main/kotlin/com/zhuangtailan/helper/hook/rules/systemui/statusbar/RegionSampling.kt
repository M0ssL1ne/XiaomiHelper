/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of XiaomiHelper project
 * Copyright (C) 2025 HowieHChen, howie.dev@outlook.com
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */

package com.zhuangtailan.helper.hook.rules.systemui.statusbar

import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.zhuangtailan.helper.data.preference.Preferences
import com.zhuangtailan.helper.hook.base.StaticHooker
import com.zhuangtailan.helper.hook.rules.systemui.compat.CommonClassUtils.readonlyStateFlowFalse
import com.zhuangtailan.helper.hook.rules.systemui.compat.CommonClassUtils.readonlyStateFlowTrue
import com.zhuangtailan.helper.hook.utils.RemotePreferences.lazyGet
import com.zhuangtailan.helper.hook.utils.toTyped
import com.zhuangtailan.helper.utils.MLog

/**
 * 区域采样（状态栏图标颜色跟随背景）。
 *
 * HyperOS 4 适配说明：
 *  - 旧实现挂的两个目标在 OS4 上都已经失效：
 *      · `MiuiConfigurationRepositoryImpl` 没有 `<init>`（R8 把构造器内联了），构造器 hook 装不上；
 *      · `LightBarControllerImplInjector` 已经没有 `useRegionSampling` 字段，构造器 hook 装上了也无处可写。
 *  - OS4 的开关在 `StatusBarRegionSamplingInteractorImpl.isRegionSamplingEnabled`（一个 Flow），
 *    `StatusBarRegionSamplingViewModel` 构造时会读它再包一层 `onStart`。所以在 ViewModel 的构造器里
 *    把 interactor 的这个字段换成恒定 true / false 的 StateFlow 即可，开关就是真的生效。
 */
object RegionSampling : StaticHooker() {
    private val mode by Preferences.SystemUI.StatusBar.REGION_SAMPLING.lazyGet()

    override fun onInit() {
        updateSelfState(mode != 0)
    }

    override fun onHook() {
        val clzInteractor = "com.android.systemui.statusbar.domain.interactor.StatusBarRegionSamplingInteractorImpl".toClassOrNull()
        val clzViewModel = "com.android.systemui.statusbar.ui.viewmodel.StatusBarRegionSamplingViewModel".toClassOrNull()
        val fldEnabled = clzInteractor?.resolve()?.firstFieldOrNull {
            name = "isRegionSamplingEnabled"
        }?.toTyped<Any>()
        val forcedFlow = if (mode == 1) readonlyStateFlowTrue else readonlyStateFlowFalse
        val ctor = clzViewModel?.declaredConstructors?.firstOrNull { !it.isSynthetic }
        val hooked = ctor?.hook {
            runCatching {
                val interactor = args.firstOrNull { clzInteractor?.isInstance(it) == true }
                if (interactor != null) {
                    fldEnabled?.set(interactor, forcedFlow)
                }
            }
            result(proceed())
        } != null
        MLog.i {
            "diag RegionSampling: mode=$mode hooked=$hooked vmCtor=${ctor != null} " +
                "interactor=${clzInteractor != null} field=${fldEnabled != null}"
        }
    }
}
