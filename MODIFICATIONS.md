# 修改说明 / Modifications

本仓库是 [HowieHChen/XiaomiHelper](https://github.com/HowieHChen/XiaomiHelper) 的二次修改版本，
按 GNU GPL v3 §5(a) 的要求在此注明：**改动内容、改动日期，以及本版本并非上游官方发行版**。

- 上游项目：XiaomiHelper（HowieHChen）
- 基线版本：26.05（versionCode 26050）
- 修改者：zhuangtailan
- 修改日期：2026-12-13
- 授权协议：GPL-3.0（与上游一致，见 `LICENSE`）

## 1. 构建与身份

- `applicationId` / `namespace` 由 `io.github.howiehchen.xiaomihelper` 改为 `com.zhuangtailan.helper`
- Kotlin 包路径整体迁移到 `com.zhuangtailan.helper`
- 使用独立 keystore 签名（keystore 不随仓库分发）
- 界面精简为「模块设置 / 系统界面 / 关于模块」三个入口，其余入口与页面删除

## 2. 新增：iOS 27 电池图标样式

实现在 `app/src/main/kotlin/com/zhuangtailan/helper/hook/rules/systemui/statusbar/IosBatterySprite.kt`。

- 新增两个样式常量：`STYLE_IOS_ICON_ONLY = 7`、`STYLE_IOS_TEXT_IN = 8`
- 通过 hook `Resources.getBoolean()`，在 iOS 样式下强制 `battery_meter_use_legacy_drawable`（`0x7f05000c`）为 true，
  使 `MiuiBatteryMeterIconView` 走 legacy 长图路径（该布尔在控件构造阶段即被读取，故在构造器调用期间设置 ThreadLocal 样式标记）
- hook `Resources.openRawResource()`，按当前样式返回 `assets/battery/` 下的长图字节；覆盖 20 个 `stat_sys_battery*` 资源名
- 长图帧高按 `max(density, 240)` 精确匹配 240→38 / 320→50 / 640→72，其余 60（本机 density 480 → 60px，共 100 帧）
- 状态栏与控制中心按 `MiuiBatteryMeterView.mLayoutFromTag` 分别取 `BATTERY_STYLE_BAR` / `BATTERY_STYLE_CC`
- 隐藏系统自带的百分比文字、充电图标、hollow 图标视图，避免与长图内容叠加
- 深浅色切换：复制系统 `MiuiBatteryMeterIconView.onDarkChangeInternal` 的判定，调用
  `DarkIconDispatcherExt.getDarkIntensity(mTintAreas, view, mDarkIntensity)` 取连续强度值，
  以双帧 alpha 叠画（浅色帧铺底 + 深色帧按强度叠加），使过渡与其它状态栏图标同帧同步；
  读取 `mDark` 字段时按 int 语义（`2` 为深色）
- 变体切换（充电 / 性能模式 / 省电）使用 180ms 交叉淡入淡出；同一变体内仅换电量帧，不重置过渡进度
- 补 hook `android.widget.ImageView.setImageDrawable` / `setImageBitmap`，防止系统异步解码后覆盖贴图
- 模块内「图标定制 - 电池」页新增两个样式项，预览框与菜单图标改用 100% 电量帧生成的两套资源
  （亮色 `drawable-xxhdpi`、深色 `drawable-night-xxhdpi`）

## 3. 状态栏相关修复

- 堆叠信号样式修正（原先只有灰色占位，且与原生双卡图标并存）
- 隐藏原生双卡信号图标；5G 图标独立槽位
- 图标排列顺序重排（信号 → 5G → WiFi → 电池）
- 锁屏界面出现三个信号图标（一个堆叠 + 两个原生）的问题
- 锁屏「隐藏卡一卡二文字」导致 SystemUI 崩溃、无法进入桌面的问题（原实现在本版本上必崩，已重写）

## 4. 手势

- 重写「区域采样」与「单击 / 双击空白区域」的命中判断逻辑

## 5. 删除的功能

- 通知中心相关功能
- 超级岛相关功能
- 「自定义电池图标」开关
- 电池样式菜单中的「顶部线条」「仅图标」「内部百分比」三项
- 图标调整页面一度删除后又按需求恢复（最终保留）
- 删除 `DONATE.md`、`img/donate.png` 与多语言 README（含上游捐赠流水与上游社群链接）

## 6. 说明

- 以上改动仅在一台 HyperOS 4 / Android 17 / density 480 的设备上验证
- 不保证其它机型、系统版本或 density 下的效果；需要时请自行修改
- 本仓库与上游作者无关，不是官方发行版
- `app/src/main/assets/battery/` 下的长图取自主题商店主题，版权归原主题作者，随包分发如涉侵权请联系删除
