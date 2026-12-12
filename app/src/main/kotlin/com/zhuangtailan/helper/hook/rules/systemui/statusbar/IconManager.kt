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

package com.zhuangtailan.helper.hook.rules.systemui.statusbar

import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.kavaref.condition.type.Modifiers
import dev.lackluster.hyperx.ui.preference.core.PreferenceKey
import com.zhuangtailan.helper.data.Constants
import com.zhuangtailan.helper.data.Constants.COMPOUND_ICON_REAL_SLOTS
import com.zhuangtailan.helper.data.Constants.IconSlots
import com.zhuangtailan.helper.data.preference.Preferences
import com.zhuangtailan.helper.hook.base.StaticHooker
import com.zhuangtailan.helper.utils.MLog
import com.zhuangtailan.helper.hook.utils.RemotePreferences.get
import com.zhuangtailan.helper.hook.utils.RemotePreferences.lazyGet
import com.zhuangtailan.helper.hook.utils.toTyped
import kotlin.collections.listOf

object IconManager : StaticHooker() {
    private val iconPositionMode by Preferences.SystemUI.StatusBar.IconTuner.ICON_POSITION.lazyGet()
    private val iconPositionAutoReorder by Preferences.SystemUI.StatusBar.IconTuner.ICON_POSITION_REORDER.lazyGet()
    private val addStackedMobile by Preferences.SystemUI.StatusBar.StackedMobile.ENABLED.lazyGet()
    private val addCustomWifiSignal by Preferences.SystemUI.StatusBar.CustomWifi.ENABLED.lazyGet()
    private val addCompoundIcon by lazy {
        Preferences.SystemUI.StatusBar.IconTuner.COMPOUND_ICON.get() in 1..3
    }
    private val leftContainer by lazy {
        Preferences.SystemUI.StatusBar.IconTuner.LEFT_CONTAINER.get() != 0
    }
    private val leftCompoundIcon by Preferences.SystemUI.StatusBar.IconTuner.LEFT_COMPOUND_ICON.lazyGet()
    private val leftLocation by Preferences.SystemUI.StatusBar.IconTuner.LEFT_LOCATION.lazyGet()
    private val leftAlarmClock by Preferences.SystemUI.StatusBar.IconTuner.LEFT_ALARM_CLOCK.lazyGet()
    private val leftZen by Preferences.SystemUI.StatusBar.IconTuner.LEFT_ZEN.lazyGet()
    private val leftVolume by Preferences.SystemUI.StatusBar.IconTuner.LEFT_VOLUME.lazyGet()
    private val leftExtraBlockedSlots by Preferences.SystemUI.StatusBar.IconTuner.LEFT_EXT_BLOCK_LIST.lazyGet()

    private val slotsCustom by lazy {
        Preferences.SystemUI.StatusBar.IconTuner.ICON_POSITION_VAL.get().mapNotNull { str ->
            str.split(":").takeIf { it.size == 2 }
        }.sortedBy {
            it[0].toInt()
        }.map {
            it[1]
        }.takeIf {
            it.isNotEmpty()
        } ?: Constants.STATUS_BAR_ICONS_DEFAULT
    }
    private val finalSlots by lazy {
        when (iconPositionMode) {
            1 -> Constants.STATUS_BAR_ICONS_SWAP
            2 -> slotsCustom
            else -> Constants.STATUS_BAR_ICONS_DEFAULT
        }.let { array ->
            val slotsList = array.toMutableList()
            if (addCompoundIcon && !slotsList.contains(IconSlots.COMPOUND_ICON_STUB)) {
                slotsList.add(
                    slotsList.indexOf(IconSlots.ZEN),
                    IconSlots.COMPOUND_ICON_STUB
                )
            }
            if (addStackedMobile) {
                val mobileIndex = slotsList.indexOf("mobile").takeIf { it >= 0 } ?: slotsList.size
                if (!slotsList.contains(IconSlots.STACKED_MOBILE_ICON)) {
                    slotsList.addAll(
                        mobileIndex,
                        listOf(
                            IconSlots.STACKED_MOBILE_TYPE,
                            IconSlots.STACKED_MOBILE_ICON,
                            IconSlots.SINGLE_MOBILE_SIM1,
                            IconSlots.SINGLE_MOBILE_SIM2,
                        )
                    )
                }
                // 原生的单卡槽位不再进入 StatusBarIconList，视图层就不会再建那两张卡。
                slotsList.removeAll(listOf("mobile", "demo_mobile", "mobile_1", "mobile_2"))
            }
            if (addCustomWifiSignal && !slotsList.contains(IconSlots.CUSTOM_WIFI_SIGNAL)) {
                val wifiIndex = slotsList.indexOf("wifi")
                if (wifiIndex >= 0) {
                    slotsList.add(wifiIndex + 1, IconSlots.CUSTOM_WIFI_SIGNAL)
                }
            }
            if (leftContainer) {
                slotsList.sortByDescending { it in leftSlots }
            }
            if (addCompoundIcon) {
                slotsList.addAll(
                    slotsList.indexOf(IconSlots.COMPOUND_ICON_STUB),
                    COMPOUND_ICON_REAL_SLOTS
                )
                slotsList.remove(IconSlots.COMPOUND_ICON_STUB)
            }
            slotsList.toTypedArray()
        }
    }
    private val leftSlots by lazy {
        mutableListOf<String>().apply {
            if (leftCompoundIcon) addAll(COMPOUND_ICON_REAL_SLOTS)
            if (leftLocation) add(IconSlots.LOCATION)
            if (leftAlarmClock) add(IconSlots.ALARM_CLOCK)
            if (leftZen) add(IconSlots.ZEN)
            if (leftVolume) add(IconSlots.VOLUME)
        }.toList()
    }
    val leftBlockList by lazy {
        getLeftBlockList(finalSlots.toList())
    }

    // HyperOS 4 多了一份 MINI_RIGHT_BLOCK_LIST（小屏/紧凑状态栏），每图标的显示/隐藏必须三份一起改
    private var miniBlockList: MutableList<String>? = null

    override fun onInit() {
        updateSelfState(true)
        if (leftContainer) {
            attach(LeftContainer)
        }
    }

    override fun onHook() {
        val clzMiuiIconManagerUtils = "com.android.systemui.statusbar.phone.MiuiIconManagerUtils".toClassOrNull()
        val fldRightBlockList = clzMiuiIconManagerUtils?.resolve()?.firstFieldOrNull {
            name = "RIGHT_BLOCK_LIST"
            modifiers(Modifiers.STATIC)
        }?.toTyped<List<String>>()
        val fldControlCenterBlockList = clzMiuiIconManagerUtils?.resolve()?.firstFieldOrNull {
            name = "CONTROL_CENTER_BLOCK_LIST"
            modifiers(Modifiers.STATIC)
        }?.toTyped<List<String>>()
        // 注意：HyperOS 4 的 HomeStatusBarIconBlockListInteractor 在构造时就把
        // RIGHT_BLOCK_LIST 这个 ArrayList 的「引用」存进 defaultBlockedIcons，
        // 之后每次 map 都读它。如果这里 toMutableList() 再造一个新 list 回写，
        // interactor 手里还是旧的空对象，我们塞进去的 slot 永远不会被看到。
        // 所以必须原地改原对象。
        val statusBarBlockList = fldRightBlockList?.get(null)?.let { it as MutableList<String> } ?: return
        val controlCenterBlockList = fldControlCenterBlockList?.get(null)?.let { it as MutableList<String> } ?: return
        val miniRightBlockList = clzMiuiIconManagerUtils?.resolve()?.firstFieldOrNull {
            name = "MINI_RIGHT_BLOCK_LIST"
            modifiers(Modifiers.STATIC)
        }?.toTyped<List<String>>()?.get(null) as? MutableList<String>
        miniBlockList = miniRightBlockList
        mapOf(
//            "mobile" to IconTuner.MOBILE,
//            "demo_mobile" to IconTuner.MOBILE,
            "no_sim" to Preferences.SystemUI.StatusBar.IconTuner.NO_SIM,
            "airplane" to Preferences.SystemUI.StatusBar.IconTuner.AIRPLANE,
            "wifi" to Preferences.SystemUI.StatusBar.IconTuner.WIFI,
            "demo_wifi" to Preferences.SystemUI.StatusBar.IconTuner.WIFI,
            "hotspot" to Preferences.SystemUI.StatusBar.IconTuner.HOTSPOT,
            "vpn" to Preferences.SystemUI.StatusBar.IconTuner.VPN,
            "network_speed" to Preferences.SystemUI.StatusBar.IconTuner.NET_SPEED,
            "bluetooth" to Preferences.SystemUI.StatusBar.IconTuner.BLUETOOTH,
            "bluetooth_handsfree_battery" to Preferences.SystemUI.StatusBar.IconTuner.BLUETOOTH_BATTERY,
            "handle_battery" to Preferences.SystemUI.StatusBar.IconTuner.HANDLE_BATTERY,
            "nfc" to Preferences.SystemUI.StatusBar.IconTuner.NFC,
            "gps" to Preferences.SystemUI.StatusBar.IconTuner.LOCATION,
            IconSlots.LOCATION to Preferences.SystemUI.StatusBar.IconTuner.LOCATION,
            "wireless_headset" to Preferences.SystemUI.StatusBar.IconTuner.WIRELESS_HEADSET,
            "phone" to Preferences.SystemUI.StatusBar.IconTuner.PHONE,
            "pad" to Preferences.SystemUI.StatusBar.IconTuner.PAD,
            "pc" to Preferences.SystemUI.StatusBar.IconTuner.PC,
            "sound_box_group" to Preferences.SystemUI.StatusBar.IconTuner.SOUND_BOX_GROUP,
            "stereo" to Preferences.SystemUI.StatusBar.IconTuner.STEREO,
            "sound_box_screen" to Preferences.SystemUI.StatusBar.IconTuner.SOUND_BOX_SCREEN,
            "sound_box" to Preferences.SystemUI.StatusBar.IconTuner.SOUND_BOX,
            "tv" to Preferences.SystemUI.StatusBar.IconTuner.TV,
            "glasses" to Preferences.SystemUI.StatusBar.IconTuner.GLASSES,
            "car" to Preferences.SystemUI.StatusBar.IconTuner.CAR,
            "camera" to Preferences.SystemUI.StatusBar.IconTuner.CAMERA,
            "dist_compute" to Preferences.SystemUI.StatusBar.IconTuner.DIST_COMPUTE,
            "headset" to Preferences.SystemUI.StatusBar.IconTuner.HEADSET,
            IconSlots.ALARM_CLOCK to Preferences.SystemUI.StatusBar.IconTuner.ALARM_CLOCK,
            IconSlots.ZEN to Preferences.SystemUI.StatusBar.IconTuner.ZEN,
            IconSlots.VOLUME to Preferences.SystemUI.StatusBar.IconTuner.VOLUME,
            "second_space" to Preferences.SystemUI.StatusBar.IconTuner.SECOND_SPACE,
        ).forEach { (slot, key) ->
            handleIcon(
                key,
                slot,
                statusBarBlockList,
                controlCenterBlockList
            )
        }
        if (addCompoundIcon) {
            mapOf(
                IconSlots.COMPOUND_ICON_REAL_LOCATION to Preferences.SystemUI.StatusBar.IconTuner.COMPOUND_ICON,
                IconSlots.COMPOUND_ICON_REAL_ALARM_CLOCK to Preferences.SystemUI.StatusBar.IconTuner.COMPOUND_ICON,
                IconSlots.COMPOUND_ICON_REAL_ZEN to Preferences.SystemUI.StatusBar.IconTuner.COMPOUND_ICON,
                IconSlots.COMPOUND_ICON_REAL_VIBRATE to Preferences.SystemUI.StatusBar.IconTuner.COMPOUND_ICON,
                IconSlots.COMPOUND_ICON_REAL_MUTE to Preferences.SystemUI.StatusBar.IconTuner.COMPOUND_ICON,
            ).forEach { (slot, key) ->
                handleIcon(
                    key,
                    slot,
                    statusBarBlockList,
                    controlCenterBlockList
                )
            }
        }
        if (addStackedMobile) {
            mapOf(
                IconSlots.STACKED_MOBILE_ICON to Preferences.SystemUI.StatusBar.StackedMobile.STACKED_MOBILE_ICON,
                IconSlots.STACKED_MOBILE_TYPE to Preferences.SystemUI.StatusBar.StackedMobile.STACKED_MOBILE_TYPE,
                IconSlots.SINGLE_MOBILE_SIM1 to Preferences.SystemUI.StatusBar.StackedMobile.SINGLE_MOBILE_SIM1,
                IconSlots.SINGLE_MOBILE_SIM2 to Preferences.SystemUI.StatusBar.StackedMobile.SINGLE_MOBILE_SIM2,
            ).forEach { (slot, key) ->
                handleIcon(
                    key,
                    slot,
                    statusBarBlockList,
                    controlCenterBlockList
                )
            }
            // 堆叠图标接管移动信号后，系统原生的单卡必须被屏蔽，
            // 三个 block list 一起改：右块、控制中心、以及「mini（首页紧凑）」那份。
            listOf("mobile", "demo_mobile", "mobile_1", "mobile_2").forEach { slot ->
                if (!statusBarBlockList.contains(slot)) statusBarBlockList.add(slot)
                if (!controlCenterBlockList.contains(slot)) controlCenterBlockList.add(slot)
                miniRightBlockList?.let { if (!it.contains(slot)) it.add(slot) }
            }
        }
        if (addCustomWifiSignal) {
            handleIcon(
                Preferences.SystemUI.StatusBar.CustomWifi.CUSTOM_WIFI_ICON,
                IconSlots.CUSTOM_WIFI_SIGNAL,
                statusBarBlockList,
                controlCenterBlockList
            )
        }
        if (leftContainer) {
            leftSlots.forEach {
                if (!statusBarBlockList.contains(it)) {
                    statusBarBlockList.add(it)
                }
            }
        }
        fldRightBlockList.set(null, statusBarBlockList)
        fldControlCenterBlockList.set(null, controlCenterBlockList)
        MLog.i { "diag blockList stacked=$addStackedMobile right=${statusBarBlockList} cc=${controlCenterBlockList} mini=$miniRightBlockList" }
        run {
            // HyperOS 4：StatusBarIconList 自己的 <init> 被 R8 内联掉了（dex 里没有构造器），
            // 实例是在 Dagger 工厂里 new 出来再手动塞 mSlots 的。所以构造器 hook 永远不触发，
            // 必须改成 hook 工厂方法，拿到实例后原地重排 mSlots（视图顺序由 getViewIndex 按 mSlots 顺序算）。
            val clzIconList = "com.android.systemui.statusbar.phone.ui.StatusBarIconList".toClassOrNull()
            val clzSlot = $$"com.android.systemui.statusbar.phone.ui.StatusBarIconList$Slot".toClassOrNull()
            val fldSlots = clzIconList?.resolve()?.firstFieldOrNull {
                name = "mSlots"
            }?.toTyped<Any>()
            val fldSlotName = clzSlot?.resolve()?.firstFieldOrNull {
                name = "mName"
            }?.toTyped<String>()
            val ctorSlot = clzSlot?.declaredConstructors?.firstOrNull {
                it.parameterTypes.size == 1 && it.parameterTypes[0] == String::class.java
            }
            val metProvide = "com.android.systemui.statusbar.dagger.CentralSurfacesDependenciesModule_ProvideStatusBarIconListFactory"
                .toClassOrNull()?.resolve()?.firstMethodOrNull {
                    name = "provideStatusBarIconList"
                }
            val stackedMobileSlots = listOf(
                IconSlots.STACKED_MOBILE_TYPE,
                IconSlots.STACKED_MOBILE_ICON,
                IconSlots.SINGLE_MOBILE_SIM1,
                IconSlots.SINGLE_MOBILE_SIM2,
            )
            val hooked = metProvide?.hook {
                val ori = proceed()
                val iconList = ori ?: return@hook result(ori)
                val slots = runCatching { fldSlots?.get(iconList) as? MutableList<Any> }.getOrNull()
                    ?: return@hook result(ori)
                val target = if (iconPositionAutoReorder) {
                    finalSlots.sortedBy { (it !in statusBarBlockList) || (it in stackedMobileSlots) }
                } else {
                    finalSlots.toList()
                }
                val targetSet = target.toHashSet()
                val existing = LinkedHashMap<String, Any>()
                slots.forEach { slot ->
                    runCatching { fldSlotName?.get(slot) }.getOrNull()?.let { existing[it] = slot }
                }
                // 模块不认识的系统槽位（OS4 新增的，比如 battery）不能丢。
                // 这里统一追加到末尾并保持它们原有的相对顺序：电池在原生数组里本来就在最后，
                // 这样重排后依然是「信号 → 5G → Wi-Fi → 电池」。
                val ordered = ArrayList<Any>(slots.size + 8)
                val used = HashSet<String>()
                target.forEach { name ->
                    if (!used.add(name)) return@forEach
                    val slot = existing[name] ?: runCatching {
                        ctorSlot?.apply { isAccessible = true }?.newInstance(name)
                    }.getOrNull()
                    if (slot != null) ordered.add(slot)
                }
                slots.forEach { slot ->
                    val name = runCatching { fldSlotName?.get(slot) }.getOrNull()
                    if (name == null || used.add(name)) ordered.add(slot)
                }
                slots.clear()
                slots.addAll(ordered)
                MLog.i { "diag iconOrder mode=$iconPositionMode auto=$iconPositionAutoReorder slots=${slots.size} order=${slots.mapNotNull { runCatching { fldSlotName?.get(it) }.getOrNull() }}" }
                result(ori)
            } != null
            MLog.i { "diag iconOrder hooked=$hooked list=${clzIconList != null} slot=${clzSlot != null} ctor=${ctorSlot != null}" }
        }
        // 诊断：interactor 构造时抓到的 defaultBlockedIcons 是否已含 mobile（验证引用共享）
        val clzInteractor = "com.android.systemui.statusbar.pipeline.shared.domain.interactor.HomeStatusBarIconBlockListInteractor".toClassOrNull()
        if (clzInteractor != null) {
            val fld = clzInteractor.resolve().firstFieldOrNull { name = "defaultBlockedIcons" }?.toTyped<Any>()
            val hooked = clzInteractor.declaredConstructors.firstOrNull { !it.isSynthetic }?.hook {
                val r = proceed()
                val got = runCatching { fld?.get(thisObject)?.toString() }.getOrNull()
                MLog.i { "diag interactor ctor blocked=$got" }
                result(r)
            } != null
            MLog.i { "diag interactor hooked=$hooked field=${fld != null}" }
        }
    }

    private fun handleIcon(
        key: PreferenceKey<Int>,
        name: String,
        statusBarList: MutableList<String>,
        controlList: MutableList<String>,
        miniList: MutableList<String>? = miniBlockList,
    ) {
        val overrideValue = when (key) {
            Preferences.SystemUI.StatusBar.StackedMobile.SINGLE_MOBILE_SIM1,
            Preferences.SystemUI.StatusBar.StackedMobile.SINGLE_MOBILE_SIM2 -> {
                val real = key.get()
                if (real == 0) 4 else real
            }

            Preferences.SystemUI.StatusBar.CustomWifi.CUSTOM_WIFI_ICON -> {
                val real = key.get()
                if (real == 0) 1 else real
            }
            else -> key.get()
        }
        when (overrideValue) {
            1 -> {
                if (statusBarList.contains(name)) statusBarList.remove(name)
                if (controlList.contains(name)) controlList.remove(name)
                miniList?.let { if (it.contains(name)) it.remove(name) }
            }
            2 -> {
                if (statusBarList.contains(name)) statusBarList.remove(name)
                if (!controlList.contains(name)) controlList.add(name)
                miniList?.let { if (it.contains(name)) it.remove(name) }
            }
            3 -> {
                if (!statusBarList.contains(name)) statusBarList.add(name)
                if (controlList.contains(name)) controlList.remove(name)
                miniList?.let { if (!it.contains(name)) it.add(name) }
            }
            4 -> {
                if (!statusBarList.contains(name)) statusBarList.add(name)
                if (!controlList.contains(name)) controlList.add(name)
                miniList?.let { if (!it.contains(name)) it.add(name) }
            }
            else -> return
        }
    }

    fun getLeftBlockList(allIcons: List<String>): List<String> {
        return allIcons.toMutableList().apply {
            removeAll(leftSlots)
            leftExtraBlockedSlots.split(',', ' ', '，').forEach {
                if (!contains(it)) {
                    add(it)
                }
            }
        }.toList()
    }
}
