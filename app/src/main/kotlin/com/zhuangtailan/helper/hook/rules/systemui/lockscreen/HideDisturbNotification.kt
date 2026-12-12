/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of XiaomiHelper project
 * Copyright (C) 2023 HowieHChen, howie.dev@outlook.com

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
import com.zhuangtailan.helper.hook.utils.RemotePreferences.get
import com.zhuangtailan.helper.hook.utils.toTyped
import android.view.View

object HideDisturbNotification : StaticHooker() {
    override fun onInit() {
        updateSelfState(Preferences.SystemUI.LockScreen.HIDE_DISTURB_NOTIF.get())
    }

    override fun onHook() {
        // HyperOS 3：勿扰提示由 ZenModeViewController 控制显隐。
        // OS4 这个类已经被删掉，原来的非空 toClass() 会在打开开关时直接抛异常把 SystemUI 带走，
        // 所以这里一律用 toClassOrNull()，找不到就当这条规则不存在。
        "com.android.systemui.statusbar.notification.zen.ZenModeViewController".toClassOrNull()?.apply {
            val manuallyDismissed = resolve().firstFieldOrNull {
                name = "manuallyDismissed"
            }?.toTyped<Boolean>()
            resolve().firstMethodOrNull {
                name {
                    it.startsWith("updateVisibility")
                }
            }?.hook {
                manuallyDismissed?.set(thisObject, true)
                result(proceed())
            }
        }
        // HyperOS 4：勿扰行搬到了 tinypanel 的 ZenModeFlipRowHolder，绑定时把整行藏掉。
        "com.android.notification.tinypanel.ZenModeFlipRowHolder".toClassOrNull()?.apply {
            val fldItemView = resolve().firstFieldOrNull {
                name = "mItemView"
            }?.toTyped<View>()
            resolve().firstMethodOrNull {
                name = "onBind"
            }?.hook {
                val ori = proceed()
                runCatching {
                    fldItemView?.get(thisObject)?.visibility = View.GONE
                }
                result(ori)
            }
        }
    }
}