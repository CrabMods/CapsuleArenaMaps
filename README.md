# Capsule Arena Maps

Maps and co-op missions for Minecraft Java 1.21.1 and NeoForge 21.1. Requires matching versions of [Capsule Arena Combat Port](https://github.com/CrabMods/CapsuleArenaCombatPort) and [Capsule Arena](https://github.com/CrabMods/CapsuleArena) on the server and on every client. The mod ID is `capsulearena_maps`.

Seven block-built maps live in their own dimensions. Two of them are co-op missions for one or more pilots. The four built-in mechs are enough to play everything. Map authors can add missions with a data pack or the Java API.

适用 Minecraft Java 1.21.1、NeoForge 21.1、Java 21。服务器和所有客户端都要安装同版本的框架、竞技场和本模组。

## 开始

1. 首次使用请备份存档或新建世界。进入创造模式，在安全的地面离机并退出房间，按 **B** 打开窗口，在「地图」页选择地图。首次进入会生成独立维度，请等待区块加载。
2. 联机时每位玩家各自选择同一张图。对战图内再按 **B** 建房、选机、准备、出击。同一张图建议同时只开一间房。
3. 任务图直接进入合作战斗并自动登机。主手持有机体出击物品时使用该机体，空手使用默认机体。中途可以加入队友。
4. W、A、S、D 移动，数字键 1 至 4 切换武器和必杀，左键攻击，右键辅助瞄准。
5. 输入 `/arenamap leave` 返回入图前的位置。任务结束后可在结算页选择「再次出击」或「返回原地」。停用本模组前，请让所有玩家回到主世界。

## 地图

| 地图 | 命令 | 玩法 |
| --- | --- | --- |
| 霓虹都心 | `/arenamap tokyo` | 对战。双层道路、楼顶和街边店面。橱窗被击中后打开，约 20 秒后修复 |
| 大峡谷 | `/arenamap canyon` | 对战。谷底、石桥和两翼岩台 |
| 燃城防线 | `/arenamap burn` | 合作任务。五分钟内击破三台攻城机 |
| 峡谷母舰 | `/arenamap sky` | 合作任务。突破两道封锁，击破空中母舰 |
| 琥珀环场 | `/arenamap ring` | 对战。环形看台与坡道 |
| 潮汐货港 | `/arenamap port` | 对战。升降机与货桥 |
| 双峡关 | `/arenamap pass` | 机关演示。两侧格栅各停留 2 秒后开门 |

两个任务每人共 7 次出击，限时 300 秒。击破全部指定目标即胜利，时间耗尽或全队出击次数用尽即失败。队友不能互相攻击。当前没有持久化掉落和经验，每张图同时进行一场任务。

场景由真实方块组成，普通改动会保存在存档中。请保留升降机、任务区和闸门所用的空间。

## 任务敌机

敌机使用框架中完整的已注册机体，武器、弹药、动画和特效都来自机体本身。任务只覆盖生命值，并负责选目标、移动和胜败判定。

默认由四台内置机体扮演全部角色。数据包可以通过 `data/<命名空间>/capsulearena_maps/casting/<名称>.json` 为角色指定其他已注册机体，缺少的机体仍由内置机体代替。格式见 [地图作者接口](examples/README.md)。

进入世界时会核对机体总数、ID 和定义摘要。机体集合不同的安装不能联机。

## 方块

创造模式「功能方块」中提供招牌、高架部件、可破坏外墙、街道设施和峡谷地貌等方块，命名空间为 `capsulearena_maps`。引导光柱空手右键开关。

纹理由 [BlockArt](tools/BlockArt.java) 生成。

## 构建

使用 Java 21，把 `gradle.properties` 中对应版本的 `capsulearena-<版本>.jar` 和 `capsulearena_matches-<版本>.jar` 放进 `libs/`，或用 `-Pcapsulearena_jar=<路径>`、`-Pcapsulearena_matches_jar=<路径>` 指定，然后运行 `./gradlew build`。同级目录里的框架和竞技场构建产物也会被找到。

GameTest 需要和框架源码放在同级目录，在框架根目录运行，`maps-test-1` 每次换用新的序号：

```powershell
.\gradlew.bat :runGameTestServer '-PmapsTest=true' '-PminecraftModTestingRuntimeDirectory=../CapsuleArenaMaps/build/maps-test-1' --init-script=../CapsuleArenaMaps/include.gradle --no-configuration-cache
```

## 许可

本仓库的代码和资源目前保留所有权利。可以下载发布的 JAR 游玩，也可以通过数据包和公开接口制作自己的任务。
