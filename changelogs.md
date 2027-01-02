Changelogs
===

### Modern UI 3.14.9.6
Changes from
* 3.14.9.5 → 3.14.9.6 for Minecraft 26.4
#### All Extensions 26.4
* Text inputs now support system IME for smoother Chinese and other IME composition 文本框支持系统输入法，中文等组合输入更顺畅
* Popup windows, context menus and tooltips now use the new window manager and compositor for more reliable layering, positioning and dismissal 弹窗、右键菜单与提示框改用新窗口管理与合成器，层级、定位和关闭更可靠
* Fixed scrollbars not fading out properly 修复滚动条无法正常渐隐的问题
* Images without a density are no longer scaled unexpectedly 未标注密度的图片不再被错误缩放
* Color picker now follows theme attributes and remaining colors are exposed as theme attributes 颜色选择器改用主题属性，其余颜色也纳入主题属性
* Improved locale fallback and default typeface selection 改进多语言回退与默认字体选择
* Refined key modifier and key repeat handling 改进修饰键与按键重复处理
* Resources can now vary by configuration, with faster and more stable resource and theme loading 资源支持按配置切换，资源与主题加载更快更稳定

### Modern UI 3.14.9.5
Changes from
* 3.14.9.4-fix → 3.14.9.5 for Minecraft 26.4
#### All Extensions 26.4
* Fix the client crashing when MiniHUD's villager trade preview is enabled: the font atlas handle is now a vanilla TextureResources and is refreshed when the atlas grows, so MaLiLib's text plates no longer throw and leak the model-view matrix stack 修复开启 MiniHUD 村民交易预览时客户端崩溃的问题：字体图集句柄现在使用原版 TextureResources，并在图集扩容时刷新，MaLiLib 的文本牌不再抛异常并泄漏模型视图矩阵栈
* Fix MiniHUD's villager trade text being blurry: glyphs prepared for third-party Font#prepareText visitors now come from a plain coverage atlas baked at world-text density instead of the distance-field atlas 修复 MiniHUD 村民交易文字发糊的问题：提供给第三方 Font#prepareText 访问器的字形现在来自按世界文字密度烘焙的普通覆盖率图集，不再复用距离场图集
* Fix sign text disappearing when Iris shaders are enabled: fallback world text now uses the plain coverage atlas and vanilla text pipelines while ModernUI's native SDF rendering is preserved 修复开启 Iris 光影时告示牌文字消失的问题：回退路径的世界文字改用普通覆盖率图集和原版文字管线，同时保留 Modern UI 原生 SDF 渲染

### Modern UI 3.14.9.4-fix
Changes from
* 3.14.9.4 → 3.14.9.4-fix for Minecraft 26.4
#### NeoForge Extension 26.4
* Fix the client crashing at startup on newer NeoForge 26.4 builds 修复客户端在较新的 NeoForge 26.4 构建上启动崩溃的问题

### Modern UI 3.14.9.4.X
Changes from
* 3.14.9.3 → 3.14.9.4.X for Minecraft 26.4
#### All Extensions 26.4
* Fix 3D world text (signs, name tags, text displays) being drawn as solid blocks: 26.4 replaced texture registration with a provider API, so the font atlas identifiers resolved to the missing texture 修复 3D 世界文本（告示牌、命名牌、文本展示）整格变成实心色块的问题：26.4 用 provider 接口取代了贴图登记，字体图集按标识符解析成了缺失贴图
* Fix the doubled, blurry look of 3D world text (signs, name tags, text displays): a drop shadow is no longer drawn under world text, matching the original Modern UI 修复 3D 世界文字（告示牌、命名牌、文本展示）重影发糊的问题：世界内文字不再绘制投影阴影，与原版 Modern UI 一致

### Modern UI 3.14.9.3.X
Changes from
* 3.14.9.2 → 3.14.9.3.X for Minecraft 26.2 / 26.3 / 26.4
#### All Extensions
* The in-game footer now states this build's licence and how it is distributed: licensed under LGPLv3, unofficial distribution by Huziyang520, authorized by BloCamLimb 界面底部版权栏改为声明本非官方版的许可证与分发信息（LGPLv3，由 Huziyang520 非官方分发，经 BloCamLimb 授权）
* The tooltip border style preview now matches the original's rounded four-corner block 提示框边框样式的预览色块恢复为原模组的圆角外观
* Fix the client crashing on Linux when clicking "Browse" for the font file: the native dialog is replaced by a zenity/kdialog call on Linux (26.2) 修复 Linux 下点击字体设置“浏览文件”导致客户端崩溃的问题：Linux 改用 zenity/kdialog 打开文件对话框（26.2）
* Support Minecraft 26.4 适配 Minecraft 26.4
* Fix the 26.4 client failing to start: outdated mixin targets, and text shaders still using the removed IS_GUI/IS_SEE_THROUGH defines 修复 26.4 客户端启动失败：Mixin 目标过期、文本着色器仍使用已移除的 IS_GUI/IS_SEE_THROUGH 宏
* Fix the 26.4 settings screen crashing when the preferences page is built: the common config was registered as a server-synced config, so it stayed unloaded outside a world 修复 26.4 设置界面在构建“偏好设置”页时崩溃的问题：公共配置被注册成服务器同步配置，离开世界后始终处于未加载状态
* Fix the 26.4 background blur failing on every session and flooding the log: the post chain referenced a full-screen quad shader that 26.4 removed, and the vanilla blur pass is used again 修复 26.4 背景模糊每次会话都失败并刷日志的问题：后处理链引用了 26.4 已移除的全屏四边形着色器，改回使用原版模糊
* Fix the 26.4 screens not reacting to the mouse: 26.4 reports the cursor in GUI-scaled units, while the UI works in framebuffer pixels 修复 26.4 界面鼠标点击无反应的问题：26.4 的光标坐标是 GUI 缩放单位，而界面按帧缓冲像素工作

### Modern UI 3.14.9.2.263
Changes from
* 3.14.9.1 → 3.14.9.2.263 for Minecraft 26.3
#### All Extensions 26.3
* Fix 3D world text (signs, name tags, text displays) blurring at low GUI scales: it now uses the Modern Text Engine at a GUI-independent SDF pixel density 修复 3D 世界文本（告示牌、命名牌、文本展示）在低 GUI 缩放下变糊的问题：改用现代文本引擎，SDF 像素密度不再随 GUI 缩放变化
* Fix glowing sign text: one continuous SDF outline replaces the eight offset copies, removing the blurred halo and the seams 修复发光告示牌文字：以单次连续 SDF 描边替代八份偏移副本，消除糊团与细缝
* Full edition: fix the "Browse File" button in the font settings page (wrong reflection argument count) 完整版：修复字体设置页“浏览文件”按钮（反射实参个数错误）
* Fix the adaptive tooltip border turning common items grey-white: only the hover name line is used now, so common items keep the configured border colour 修复动态提示框边框把普通物品染成灰白的问题：现在只取物品名所在行，普通物品保持配置的边框颜色

### Modern UI 3.14.9.2.262
Changes from
* 3.14.9.1 → 3.14.9.2.262 for Minecraft 26.2
#### All Extensions 26.2
* Fix 3D world text (signs, name tags, text displays) blurring at low GUI scales: it now uses the Modern Text Engine at a GUI-independent SDF pixel density 修复 3D 世界文本（告示牌、命名牌、文本展示）在低 GUI 缩放下变糊的问题：改用现代文本引擎，SDF 像素密度不再随 GUI 缩放变化
* Fix glowing sign text: one continuous SDF outline replaces the eight offset copies, removing the blurred halo and the seams 修复发光告示牌文字：以单次连续 SDF 描边替代八份偏移副本，消除糊团与细缝
* Full edition: fix the "Browse File" button in the font settings page and restore the native font file dialog on 26.2 完整版：修复字体设置页“浏览文件”按钮，并补回 26.2 的原生字体文件对话框
* Fix the adaptive tooltip border turning common items grey-white: only the hover name line is used now, so common items keep the configured border colour 修复动态提示框边框把普通物品染成灰白的问题：现在只取物品名所在行，普通物品保持配置的边框颜色

### Modern UI 3.14.9
Changes from
* 3.14.8.3 → 3.14.9 for Minecraft 26.3
#### All Extensions 26.3
* Move the mui-i18n-compat licence out of `assets/modernui/font` so the resource pack no longer logs an invalid-path error on every reload 把 mui-i18n-compat 的许可证移出 `assets/modernui/font`，资源包不再在每次重载时报路径无效

### Modern UI 3.14.8.3
Changes from
* 3.14.8.2 → 3.14.8.3 for Minecraft 26.3
#### All Extensions 26.3
* Fix the tooltip border not following the item rarity: the border adapts to the item's rarity colors again 修复提示框边框不随物品稀有度变色的问题：边框重新按物品稀有度配色
* Add a "Preview Builds" section to the dashboard (GitHub pre-releases), show MC百科 before Discord and rename it to Discord(BloCamLimb) 操作中心新增"预览版获取"（GitHub 预发布），MC百科 移到 Discord 之前，Discord 改名为 Discord(BloCamLimb)

### Modern UI 3.14.8.2
Changes from
* 3.14.8.1 → 3.14.8.2 for Minecraft 26.3
#### All Extensions 26.3
* Fix the client crashing with a NullPointerException after switching the game language while the settings screen was used: cached images were closed on a resource reload while the settings UI still held them 修复切换游戏语言后使用设置界面时客户端因 NullPointerException 崩溃的问题：资源重载时缓存的图片被关闭，而设置界面仍在使用它们
* Fix a chance of a corrupted first frame when the settings screen is opened: the UI render target is now cleared when it is (re)allocated and when a screen is opened 修复打开设置界面时首帧可能花屏的问题：界面渲染目标在重新分配与切换界面时会先清空
* Fix "Play A Music" and the font file browser not opening a file dialog: the game runs with java.awt.headless=true, so the Swing dialog never appeared; the native SDL3 dialog is used now 修复"Play A Music"与字体文件浏览无法打开文件选择框的问题：游戏以 java.awt.headless=true 运行，Swing 对话框从不显示，现改用 SDL3 原生对话框
* Log how long the settings screen takes to appear 记录设置界面从打开到首帧耗时，便于定位启动速度问题

### Modern UI 3.14.8.1
Changes from
* 3.14.8 → 3.14.8.1 for Minecraft 26.3
#### All Extensions 26.3
* Fix the client crashing when text drawn with a custom bitmap font (for example the fonts a server resource pack provides for CustomFishing, Oraxen or ItemsAdder) appears in a title or subtitle: the GPU texture of that font could still be missing while the HUD was being built 修复自定义位图字体（例如服务端资源包为 CustomFishing、Oraxen、ItemsAdder 提供的字体）的文字出现在标题或副标题中时客户端崩溃的问题：构建 HUD 时该字体的 GPU 纹理可能尚未创建
* Text using a custom bitmap font is no longer dropped when its texture is still being initialized, it is drawn on the next frame instead 自定义位图字体的纹理仍在初始化时不再丢失这段文字，改为在下一帧绘制

### Modern UI 3.14.8
Changes from
* 3.14.7 → 3.14.8 for Minecraft 26.3
#### NeoForge Extension 26.3
* Fix the mod failing to load on the latest NeoForge 26.3 builds (26.3.0.77 and later) 修复本模组在最新 NeoForge 26.3 构建（26.3.0.77 及更高版本）上加载失败的问题
#### Fabric Extension 26.3
* No functional change, the version is only kept in sync with the NeoForge build 无功能改动，仅与 NeoForge 端同步版本号

### Modern UI 3.14.7
Changes from
* 3.14.6 → 3.14.7 for Minecraft 26.3
#### All Extensions 26.3
* Fix "§" formatting codes not working in chat, the player list and item custom names: every lower-case code (§a-§f, §k-§o, §r) was not recognized, so the "§" prefix was drawn as a visible character instead 修复聊天框、Tab 栏、物品自定义名称中 § 格式化代码不生效的问题：所有小写代码（§a-§f、§k-§o、§r）都无法被识别，§ 前缀被当成可见字符绘制出来
* Fix icons from icon resource packs (e.g. Icons) not showing while this mod is installed 修复安装本模组后图标类资源包（如 Icons）的图标不显示的问题
* Fix text being drawn as stretched white quads across the screen when a resource pack replaces Minecraft's core text shader (e.g. Recolourful Containers) 修复资源包替换原版文本核心着色器时（如 Recolourful Containers）文字被画成横跨屏幕的拉伸白色四边形的问题

### Modern UI 3.14.6
Changes from
* 3.14.5fix → 3.14.6 for Minecraft 26.3
#### All Extensions 26.3
* Fix color emoji used as icons by other mods (e.g. the quick backup / world switcher buttons of backup mods) not being drawn at all 修复其他模组用作图标的彩色 emoji（例如备份类模组的快捷备份、世界切换按钮）完全不显示的问题
* Fix icons drawn as emoji with thin strokes (star, tree, gear, trash) still not showing: the emoji atlas no longer uses mipmaps and the full resolution image is sampled now 修复细线条的 emoji 图标（星形、树木、齿轮、垃圾桶等）仍不显示的问题：emoji 图集不再使用 mipmap，改为采样全分辨率图像
* Log a warning when an emoji image cannot be produced and keep deferring to the next frame instead of silently drawing nothing 无法生成 emoji 图像时输出警告日志并继续延迟重试，不再静默地什么都不画
* Fix color emoji still missing in the 3D world: signs, entity name tags and text displays now draw emoji from the emoji atlas as well 修复 3D 世界内的彩色 emoji 仍不显示的问题：告示牌、实体命名牌、文本展示实体现在同样使用 emoji 图集绘制
* Color emoji in the world are no longer tinted by the text color, so they look exactly the same as in the GUI 世界内的彩色 emoji 不再被文字颜色染色，与界面内显示一致
* Fix the joiners and variation selectors inside multi-part emoji showing up as empty squares in the world text 修复世界内文本中多部件 emoji 的连接符与变体选择符被画成空白方块的问题

### Modern UI 3.14.5fix
Changes from
* 3.14.5 → 3.14.5fix for Minecraft 26.3
#### All Extensions 26.3
* Fix sign text rendering introduced by the previous version: the text no longer disappears when close and is properly occluded by blocks and entities 修复上一版引入的告示牌文字显示异常（不再近处消失，且会被方块与实体正确遮挡）

### Modern UI 3.14.5
Changes from
* 3.14.4 → 3.14.5 for Minecraft 26.3
#### All Extensions 26.3
* Fix missing anti-aliasing for in-world text (entity name tags, signs, text displays, maps, ...), the Modern UI text pipeline is now used again as before 修复世界内文本（实体命名牌、告示牌、文本展示实体、地图等）缺失抗锯齿的问题，现已恢复使用 Modern UI 文本管线

### Modern UI 3.14.4
Changes from
* 3.14.3 → 3.14.4 for Minecraft 26.3
#### Fabric Extension 26.3
* Add the "C" key zoom (4x), plus a "Zoom" option in the settings screen, exactly the same as the NeoForge version 新增 C 键 4 倍缩放（按住不放），设置界面新增"缩放"开关，与 NeoForge 端完全一致
#### NeoForge Extension 26.3
* Zoom now shares one implementation with the Fabric version, behavior unchanged 缩放改为与 Fabric 端共用同一实现，行为不变

### Modern UI 3.14.3
Changes from
* 3.14.2 → 3.14.3 for Minecraft 26.3
#### All Extensions 26.3
* Fix the published jar missing its bundled libraries (arc3d-compiler, commonmark), which crashed the game at startup on the default OpenGL renderer 修复发布包缺失内嵌依赖库（arc3d-compiler、commonmark），导致默认 OpenGL 渲染器下启动崩溃

### Modern UI 3.14.2
Changes from
* 3.14.1 → 3.14.2 for Minecraft 26.3
#### NeoForge Extension 26.3
* Fix a startup crash when the game runs on its built-in Vulkan renderer 修复游戏以内置 Vulkan 渲染器运行时的启动崩溃
* Fix a crash when exiting the game on the built-in Vulkan renderer 修复使用内置 Vulkan 渲染器时退出游戏崩溃
* Fix the square icon not showing in the mod list 修复模组列表中不显示方形图标
* Show a hand cursor when hovering buttons in the settings screen 配置界面中鼠标悬停按钮时显示手形光标
* Add the backup issue tracker and replace the mod list background image 新增备用反馈入口，更换模组列表背景图
#### Fabric Extension 26.3
* Fix a crash when exiting the game on the built-in Vulkan renderer 修复使用内置 Vulkan 渲染器时退出游戏崩溃
* Show a hand cursor when hovering buttons in the settings screen 配置界面中鼠标悬停按钮时显示手形光标
* Add the backup issue tracker as a clickable link in the mod list links section, and replace the mod list background image 新增备用反馈入口（在模组列表链接区提供可点击链接），更换模组列表背景图

### Modern UI 3.14.1
Changes from
* 3.14.0 → 3.14.1 for Minecraft 26.3
#### All Extensions 26.3
* Support Minecraft's built-in Vulkan renderer, no more crash at startup when the game runs on Vulkan 支持 Minecraft 内置 Vulkan 渲染器，游戏以 Vulkan 运行时不再启动崩溃

### Modern UI 3.14.0
Changes from
* 3.13.0.10 → 3.14.0 for Minecraft 26.3
#### All Extensions 26.3
* Fix mod icon not showing in mod lists 修复模组图标在模组列表中不显示（改为 128×128 正方形图标）
* Fix the "Full Changelog" link in the dashboard 修复操作中心"完整日志"链接指向错误

### Modern UI 3.13.0.10
Changes from
* 3.13.0.5 → 3.13.0.10 for Minecraft 26.2-26.3
#### NeoForge Extension 26.3
* Fix modern tooltip background not rendering (GPU uniform block layout) 修复现代提示框背景不显示
* Fix post-processing shaders (menu blur, grayscale, radial blur) failing to load 修复菜单模糊等后处理着色器加载失败导致的资源重载提示与花屏
* Fix keyboard input in Modern UI screens (ESC to close, etc.) 修复界面内键盘输入失效（如 ESC 无法退出）
* Fix mouse clicks and slider dragging not working in config screen 修复配置界面鼠标点击与滑块拖动失效
* Fix possible crash when closing screens during game shutdown 修复退出游戏时关闭界面可能导致的崩溃
#### Fabric Extension 26.3
* Same as NeoForge version, plus fix modern tooltip not taking effect (mixin method signature) 同 NeoForge 版本，另修复现代提示框在 Fabric 端不生效（Mixin 方法签名漂移）
