<p align="center">
  <img src="src/main/resources/assets/ezmodopt/textures/splash_logo.png" width="420" alt="YLNPF Studio">
</p>

# 模组轻而易举啊 (ModEasy)

GTNH 2.9.x 用的客户端模组。纯客户端，装在服务端会直接阻断启动。

## 内容

- 图集磁盘缓存：首次启动后把解码好的贴图存到 `.cache/ezmodopt/`，下次启动跳过重复解码。递归校验 `mods/` 与 `resourcepacks/`，有变动自动重建。
- 启动后置与懒加载：OmniOcular 异步初始化，MCEF2 改成用到网页屏幕时再启动。进主菜单后后台任务提权收尾，进服前自动等完。
- 内存与提示优化：主线程合并重复语言字符串；给 OmniOcular 的 JS 提示加短周期缓存；切维度自动清缓存。
- 启动日志播 Bad Apple：默认开启，进主菜单自动停，可在配置里换比例或关闭。

## 配置与命令

在游戏内 `Mods -> 模组轻而易举啊 -> Config` 修改，或直接改 `config/ezmodopt.cfg`。

客户端命令（`/ezopt` 或 `/ct`）：

- `/ezopt status` 查看帧率、内存、后台补全与 MCEF2 状态
- `/ezopt gc` 查看 GC 统计与当前 JVM 参数检查
- `/ezopt boot` 查看进主页耗时和图集缓存情况
- `/ezopt mcef check` 检测 MCEF2 激活与闲置状态
- `/ezopt clearcache` 下次启动重建图集缓存
- `/ezopt reload` 重载配置

## 环境

- Minecraft 1.7.10 / GTNH 2.9.x
- lwjgl3ify + UniMixins + Angelica
