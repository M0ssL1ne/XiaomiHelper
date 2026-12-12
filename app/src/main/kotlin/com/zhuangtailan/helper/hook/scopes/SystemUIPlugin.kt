package com.zhuangtailan.helper.hook.scopes

import com.zhuangtailan.helper.hook.base.BaseHooker
import com.zhuangtailan.helper.hook.rules.systemui.plugin.AutoFlashlightOn

object SystemUIPlugin : BaseHooker() {
    override val supportsHotReload: Boolean = true
    override val supportsRuntimeToggle: Boolean = true

    override fun onInit() {
        attach(AutoFlashlightOn)
    }
}