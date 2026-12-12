<div align="center">

<img src="img/header.png" width="100%" alt="Hyper Helper"/>

<br>

# Hyper Helper · zhuangtailan 二改版

**这不是原项目，是个人二改版本。**

基于 [HowieHChen/XiaomiHelper](https://github.com/HowieHChen/XiaomiHelper)（GPL-3.0）二次修改，
借助 **MiniMax M4** 针对 **HyperOS 4** 做了一轮适配与优化，主要新增了 **iOS 27 风格电池图标**，
同时删掉了不少自己用不上的功能。

[![License](https://img.shields.io/badge/license-GPL--3.0-blue?style=flat-square)](LICENSE)

</div>

## 先说清楚：这份东西只在我自己的手机上验证过

- **只在 1 台设备上测过**：HyperOS 4（Android 17）、density 480 的小米机型
- **不保证其它设备效果**：机型、系统版本、density 不同，可能不生效、显示错位，甚至导致系统界面崩溃
- 需要的话请自己按机型改，源码都在这儿，没有做任何加密或限制
- 刷模块有风险，**刷之前请自行备份 / 确认能救砖**，出问题我不负责

## 这是什么

一个 LSPosed 模块，界面精简到只剩三块：**模块设置 / 系统界面 / 关于模块**。
包名 `com.zhuangtailan.helper`，版本 26.05（26050）。

## 二改内容

- 新增 iOS 27 电池图标样式

逐条改动（GPL-3.0 §5(a) 要求的修改说明）见 [MODIFICATIONS.md](MODIFICATIONS.md)。

## 安装

1. 设备已 root，装了 LSPosed
2. 安装 Release 里的 APK
3. LSPosed 里勾选作用域「系统界面」
4. 重启系统界面，或者直接重启手机

## 出问题怎么办

- 先看 LSPosed 日志，模块的日志都带 `IosBattery:` 前缀
- 电池显示错位一般是 density 不匹配：帧高规则是 `max(density,240)` 命中 240→38 / 320→50 / 640→72，其余 60
- 装之前建议先记住怎么进安全模式 / 怎么禁用模块

## 版权与致谢

- 上游项目：[HowieHChen/XiaomiHelper](https://github.com/HowieHChen/XiaomiHelper)，GPL-3.0，本项目同样是 GPL-3.0
- 电池长图取自主题商店主题，随安装包一起分发；如涉及版权问题请联系删除
- 本仓库与上游作者无关，不是官方版本，请不要拿这里的问题去骚扰原作者

##### 引用（GNU General Public License v3.0）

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
