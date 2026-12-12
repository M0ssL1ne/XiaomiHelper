<div align="center">

<img src="img/header.png" width="100%" alt="Hyper Helper"/>

<br>

# Hyper Helper · zhuangtailan 定制版

基于 [HowieHChen/XiaomiHelper](https://github.com/HowieHChen/XiaomiHelper) 的个人定制分支，
针对 HyperOS 4（Android 17）精简了功能，并重做了状态栏图标层。

[![License](https://img.shields.io/badge/license-GPL--3.0-blue?style=flat-square)](LICENSE)

</div>

## 这是什么

一个 LSPosed 模块，界面只保留三块：**模块设置 / 系统界面 / 关于模块**。
包名 `com.zhuangtailan.helper`，版本 26.05（26050）。

## 主要改动

- **iOS 27 电池样式**：用主题长图替换系统 `res/raw` 电池长图，提供「仅图标」与「内部百分比」两套
  - 强制打开 legacy 长图路径（`battery_meter_use_legacy_drawable`），系统自带百分比数字不再与图标叠加
  - 状态栏与控制中心按各自位置独立取样式
  - 深浅色切换复用系统的 `getDarkIntensity`，与其它状态栏图标同帧过渡，不硬切
- **状态栏**：堆叠信号、隐藏原生双卡图标、5G 图标独立槽位、图标顺序重排、锁屏三信号图标修复
- **手势**：区域采样与单击/双击空白区域逻辑重写
- 移除通知中心与超级岛相关功能

## 安装

1. 设备已 root，并安装 LSPosed
2. 安装 Release 里的 APK
3. LSPosed 中勾选作用域「系统界面」，然后重启系统界面或重启设备

系统要求：HyperOS 4 / Android 17。电池长图帧高按屏幕 density 自动换算，已验证 density 480 机型。

## 说明

- 电池长图取自主题商店主题，随安装包一并分发；如涉版权问题请联系仓库删除
- 仅适配 HyperOS 4 的 `MiuiSystemUI`，其它版本可能不生效
- 出问题先看 LSPosed 日志：模块会输出 `IosBattery:` 前缀的记录

## 致谢与引用

##### GNU General Public License v3.0

- [「XiaomiHelper」by HowieHChen](https://github.com/HowieHChen/XiaomiHelper)（上游项目）
- [「MaxFreeForm」by YifePlayte](https://github.com/YifePlayte/MaxFreeForm)
- [「MaxMiPad」by YifePlayte](https://github.com/YifePlayte/MaxMiPad)
- [「WOMMO」by YifePlayte](https://github.com/YifePlayte/WOMMO)
- [「HorizontalContentextension」by zerorooot](https://github.com/zerorooot/HorizontalContentextension)
- [「DexKit」by LuckyPray](https://github.com/LuckyPray/DexKit)
- [「WooboxForMIUI」by Simplicity-Team](https://github.com/Simplicity-Team/WooBoxForMIUI)
- [「WooboxForMIUI」by HowieHChen](https://github.com/HowieHChen/WooBoxForMIUI)
- [「WooboxForMIUI」by hosizoraru](https://github.com/hosizoraru/WooBoxForMIUI)
- [「StarVoyager」by hosizoraru](https://github.com/hosizoraru/StarVoyager)

##### GNU Affero General Public License v3

- [「HyperCeiler」by ReChronoRain](https://github.com/ReChronoRain/HyperCeiler)

##### Apache-2.0

- [「hyperx-compose」by HowieHChen](https://github.com/HowieHChen/hyperx-compose)
- [「miuix」by miuix-kotlin-multiplatform](https://github.com/miuix-kotlin-multiplatform/miuix)
- [「KavaRef」by HighCapable](https://github.com/HighCapable/KavaRef)
- [「TinyPinyin」by hellokaton](https://github.com/hellokaton/TinyPinyin)

#### Unknown

- [「fcmfix」by kooritea](https://github.com/kooritea/fcmfix)

本项目同样以 GPL-3.0 发布，修改与再分发请遵守同一许可证。
