<p align="center">
  <img src="src/main/resources/assets/ezmodopt/textures/splash_logo.png" width="420" alt="YLNPF Studio">
</p>

# 模组轻而易举啊 (ModEasy)

给 GTNH 2.9.x 做的纯客户端小模组，服务端不用装。

## 做了什么

- 磁盘图集缓存：首次启动后把解码好的贴图存到 `.cache/ezmodopt/`，下次启动跳过重复解码，换 Mod 或资源包会自动重建
- 异步与懒加载：把 OmniOcular 的初始化丢到后台，MCEF2 改成用到网页屏幕时再拉起，不挡启动也不白占内存
- 优先进主页：加载完直接进主菜单并在右上角报个耗时，后台没跑完的会提权收尾，进服前自动等完
- 启动片头：加载进度条前播一段淡入淡出 LOGO，放 `config/ezmodopt_logo.png` 可以换成自己的图
- 启动日志播 Bad Apple：默认开着，进主菜单自动停，不想看可以在配置里关

## 配置与命令

在游戏内 `Mods -> 模组轻而易举啊 -> Config` 可以直接改配置，或者编辑 `config/ezmodopt.cfg`

可用客户端命令（`/ezopt` 或 `/ct`）：

- `/ezopt status` 查看帧率、内存和 MCEF2 状态
- `/ezopt gc` 查看 JVM GC 统计与启动参数建议
- `/ezopt boot` 查看进主页耗时和图集缓存命中
- `/ezopt mcef check` 检测 MCEF2 激活与闲置状态
- `/ezopt clearcache` 下次启动重建图集缓存
- `/ezopt reload` 重载配置

## 环境要求

- Minecraft 1.7.10 / GTNH 2.9.x
- lwjgl3ify + UniMixins + Angelica
