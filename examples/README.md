# Capsule Arena Maps · 地图作者接口 v1

适用 Minecraft Java 1.21.1、NeoForge 21.1.262、Java 21 和地图模组 0.5.0。服务器和所有玩家使用同版模组及相同的完整机体集合。示例没有独立外观包。

## 给自己的地图添加任务

1. 把示例的 data-pack 文件夹放进独立测试世界的 datapacks 目录。创建新世界时也可以直接加入这个数据包。示例用一张独立的平坦维度 shipyard:range。
2. 启动世界，进入创造模式，离机并退出对战房间。用 /arenamap list 列出第三方任务，点任务名或输入 /arenamap play shipyard:intercept。两名玩家选择同一项就能一起挑战。
3. 示例在第 10 和 35 tick 分别调度两台敌机。首领最早在第 130 tick 出场，还需先击破这两台前锋。只有首领计入胜利目标。结算时可选择再次出击或返回原地，中途可用 /arenamap leave。
4. 制作新任务时，将 data-pack/data/shipyard/capsulearena_maps/missions/intercept.json 另存为 data/<命名空间>/capsulearena_maps/missions/<名称>.json。改成自己已经加载的维度 ID、坐标和敌机清单。插件不复制或改建第三方地图，不需自带示例平坦维度。
5. 修改任务文件后执行 /reload，新的场次使用新定义。新增维度需要重启世界。同一维度同时共用一场合作战斗。请在测试存档检查出生空间、射界、区块加载和通路。

## 完整机体选择

服务器逐个查找 unit 所指定的完整机体。找不到时按 role 选择一台完整内置机体。内置机体也缺失时会阻止开局并列出缺项。即使只导入了部分机体，所有客户端仍须和服务器使用同一份机体集合。外观包没有独立的选机入口。

| 行为角色 | 内置机体 |
| --- | --- |
| blade、vanguard、sentinel、sniper | 90001 |
| gun、artillery、scout、flank、carrier | 90002 |
| siege、mortar、guard | 90003 |
| rifle、veteran、dash、lancer、repair | 90004 |

role 用于选择任务中的行动方式和缺机时的内置机体。服务器不复制别的机体的武器。遇到不具备维修武器的替补时，它会使用自己的战斗武器。角色不同可能导致作战节奏不同。需要固定机体时，给所有参与端安装相同内容包，并在服务器日志中核对 requested 和 unit 两个值。

### 为内置任务指定机体

`data/<命名空间>/capsulearena_maps/casting/<名称>.json` 可以替换燃城防线和峡谷母舰中各角色使用的机体。没有列出的角色，或机体未注册时，使用上表的内置机体。多个文件按资源 ID 顺序合并，后读取的文件覆盖同名角色。修改后执行 /reload，新的场次生效。

```json
{
  "version": 1,
  "roles": {
    "siege": { "unit": "90003", "weapon": 2 },
    "repair": { "unit": "90004", "weapon": 2, "repairs": true }
  }
}
```

| 字段 | 含义 |
| --- | --- |
| unit | 注册表中的数字机体 ID，写成字符串 |
| weapon | 可选，0 至 2。该机体担任此角色时优先使用的武器槽。近战角色固定使用 0 |
| repairs | 可选。true 表示该武器用于修复母舰，只对 repair 角色有效 |

## 任务定义

| 字段 | 含义 |
| --- | --- |
| version | 固定 1。ID 从文件路径产生，不能覆盖同名 Java 定义 |
| title | 结算页标题，1 至 64 个字符 |
| dimension | 世界中真实存在的维度 ID。可以是自定义地图的维度或 minecraft:overworld。七张内置图各保留自己的入口 |
| entry | x、y、z 绝对方块坐标，玩家脚下需要有实心地面。为其他玩家沿 X 轴预留净空 |
| durationTicks、readyTicks | 战斗时限和准备时间。每秒 20 tick，准备时间不计入限时 |
| lives、maxActive | 每名玩家的总出击次数、同屏敌机上限。范围分别是 1 至 99、1 至 64 |
| spawns | 刷怪指令数组，每条一台，最多 512 台。需要至少一台必杀目标 |

### 每条刷怪指令

| 字段 | 含义 |
| --- | --- |
| key | 本关内唯一，可含小写英文、数字、下划线、点、连字符 |
| atTick | 开战后最早调度时刻，区块未加载、位置受阻或在场数量达上限时顺延 |
| position | 机体底面中心的绝对 x、y、z 坐标，空中机体填写悬停高度 |
| unit | 注册表中的数字机体 ID，写成字符串 |
| role | 上表所列行为之一 |
| hp | 可选的原始任务生命值。省略或填 0 保留机体本身的生命值 |
| required | true 的敌人全部被击破后立即胜利 |
| after | 可选。列出本数组中已经定义的前置敌人 key，必须全部击破。不能引用自己或后面的条目 |

只有 hp 可以覆盖机体属性。基础攻防、伤害、射程、弹药、装填、动作、特效与音效由所选机体提供。不得在刷怪条目中加入 appearance、stats 或模型地址。玩家和敌机都使用框架机体实体与战斗流程。任务控制器选择移动方向、攻击对象和何时请求使用武器，武器系统决定能否出招。

## Java 集成

把地图 JAR 和框架作为模组的编译、运行依赖。示例见 java/ExampleContract.java，接口在 dev.capsulearena.maps.api 包中。

- 初始化时调用 MissionApi.register(spec)。同一 ID 只注册一次。MissionSpec 及嵌套记录为不可变定义。
- MissionApi.missions(server) 返回第三方任务的只读快照。
- 在服务器主线程调用 MissionApi.start(player,id) 或 MissionApi.leave(player)。返回值表示是否成功。
- 任务文件错误会带来源写入服务端日志。联机不一致时，同步机体集合并重启，勿只替换客户端模型。
