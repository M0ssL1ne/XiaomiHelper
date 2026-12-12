/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of XiaomiHelper project
 * Copyright (C) 2026 HowieHChen, howie.dev@outlook.com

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

package com.zhuangtailan.helper.hook.rules.systemui.lockscreen

import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.zhuangtailan.helper.data.preference.Preferences
import com.zhuangtailan.helper.hook.base.StaticHooker
import com.zhuangtailan.helper.hook.rules.systemui.compat.CommonClassUtils.clzMiuiKeyguardStatusBarView
import com.zhuangtailan.helper.hook.utils.RemotePreferences.lazyGet
import com.zhuangtailan.helper.hook.utils.toTyped

object ForceColorScheme : StaticHooker() {
    private val forceColorScheme by Preferences.SystemUI.LockScreen.FORCE_COLOR_STATUS_BAR.lazyGet()

    override fun onInit() {
        updateSelfState(forceColorScheme != 0)
    }

    override fun onHook() {
        clzMiuiKeyguardStatusBarView?.apply {
            val fldLightLockScreenWallpaper = resolve().firstFieldOrNull {
                name = "mLightLockScreenWallpaper"
            }?.toTyped<Boolean>()
            resolve().firstMethodOrNull {
                name = "updateIconsAndTextColors"
            }?.hook {
                fldLightLockScreenWallpaper?.set(thisObject, forceColorScheme == 2)
                result(proceed())
            }
        }
    }
}