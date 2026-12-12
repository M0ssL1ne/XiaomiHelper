/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of XiaomiHelper project
 * Copyright (C) 2025 HowieHChen, howie.dev@outlook.com

 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * any later version.

 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.

 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */

package com.zhuangtailan.helper.hook.rules.systemui.statusbar

import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.zhuangtailan.helper.data.preference.Preferences
import com.zhuangtailan.helper.hook.base.StaticHooker
import com.zhuangtailan.helper.hook.rules.systemui.compat.CommonClassUtils.readonlyStateFlowFalse
import com.zhuangtailan.helper.hook.rules.systemui.compat.CommonClassUtils.readonlyStateFlowTrue
import com.zhuangtailan.helper.hook.rules.systemui.compat.MutableStateFlowCompat
import com.zhuangtailan.helper.hook.rules.systemui.compat.PairCompat
import com.zhuangtailan.helper.hook.utils.RemotePreferences.lazyGet
import com.zhuangtailan.helper.hook.utils.toTyped
import com.zhuangtailan.helper.utils.Device
import com.zhuangtailan.helper.utils.MLog

object CellularIcon : StaticHooker() {
    private val ignoreSysSettings by Preferences.SystemUI.StatusBar.IconTuner.IGNORE_SYS_SETTINGS.lazyGet()

    private val hideActivity by Preferences.SystemUI.StatusBar.IconDetail.HIDE_CELLULAR_ACTIVITY.lazyGet()
    private val hideType by Preferences.SystemUI.StatusBar.IconDetail.HIDE_CELLULAR_TYPE.lazyGet()
    private val hideVoWifi by Preferences.SystemUI.StatusBar.IconDetail.HIDE_CELLULAR_VO_WIFI.lazyGet()
    private val hideVolte by Preferences.SystemUI.StatusBar.IconDetail.HIDE_CELLULAR_VOLTE.lazyGet()
    private val hideVolteNoService by Preferences.SystemUI.StatusBar.IconDetail.HIDE_CELLULAR_VOLTE_NO_SERVICE.lazyGet()
    private val hideSpeechHD by Preferences.SystemUI.StatusBar.IconDetail.HIDE_CELLULAR_SPEECH_HD.lazyGet()

    private val hideRoamGlobal by Preferences.SystemUI.StatusBar.IconDetail.HIDE_CELLULAR_ROAM_GLOBAL.lazyGet()
    private val hideLargeRoam by Preferences.SystemUI.StatusBar.IconDetail.HIDE_CELLULAR_LARGE_ROAM.lazyGet()
    private val hideSmallRoam by Preferences.SystemUI.StatusBar.IconDetail.HIDE_CELLULAR_SMALL_ROAM.lazyGet()

    override fun onInit() {
        updateSelfState(true)
    }

    override fun onHook() {
        "com.android.systemui.statusbar.pipeline.mobile.ui.viewmodel.MiuiCellularIconVM".toClassOrNull()?.apply {
            // HyperOS 4：这个 VM 的 <init> 被 R8 内联掉了（dex 里查不到构造器），
            // 所以「构造器里替换 flow 字段」的老写法整条落空。改成直接 hook 对应的 getter，
            // 返回一个恒定 false 的 ReadonlyStateFlow，效果等价且不碰数据链路。
            if (
                hideActivity || hideType || hideVoWifi || hideVolte || hideVolteNoService || hideSpeechHD
            ) {
                val volteFlow: Any? by lazy {
                    if (Device.isInternationalBuild) {
                        MutableStateFlowCompat(PairCompat.create(obj1 = false, obj2 = false)).toReadonlyStateFlow()
                    } else {
                        readonlyStateFlowFalse
                    }
                }
                fun hookFlow(name: String, flow: Any? = readonlyStateFlowFalse) {
                    resolve().firstMethodOrNull {
                        this.name = name
                    }?.hook {
                        result(flow)
                    }
                }
                if (hideActivity) hookFlow("getInOutVisible")
                if (hideType) {
                    hookFlow("getMobileTypeVisible")
                    hookFlow("getMobileTypeImageVisible")
                }
                if (hideVoWifi) hookFlow("getVowifiVisible")
                if (hideVolte) hookFlow("getVolteVisibleGlobal", volteFlow)
                if (hideVolteNoService) hookFlow("getVolteNoService")
                if (hideSpeechHD) hookFlow("getSpeechHd")
                MLog.i { "diag cellular hooks: activity=$hideActivity type=$hideType vowifi=$hideVoWifi volte=$hideVolte noService=$hideVolteNoService speechHd=$hideSpeechHD" }
            }
            if (!hideRoamGlobal && hideLargeRoam) {
                resolve().firstMethodOrNull {
                    name = "getMobileRoamVisible"
                }?.hook {
                    result(readonlyStateFlowFalse)
                }
            }
            if (!hideRoamGlobal && hideSmallRoam) {
                resolve().firstMethodOrNull {
                    name = "getSmallRoamVisible"
                }?.hook {
                    result(readonlyStateFlowFalse)
                }
            }
        }
        if (hideRoamGlobal || ignoreSysSettings) {
            "com.android.systemui.statusbar.policy.StatusBarIconObserver".toClassOrNull()?.apply {
                val roamSettingBlock = resolve().firstFieldOrNull {
                    name = "roamSettingBlock"
                }?.toTyped<Any>()
                declaredConstructors.firstOrNull { !it.isSynthetic }?.hook {
                    val ori = proceed()
                    roamSettingBlock?.set(
                        thisObject,
                        if (hideRoamGlobal) readonlyStateFlowTrue else readonlyStateFlowFalse
                    )
                    result(ori)
                }
            }
        }
    }
}