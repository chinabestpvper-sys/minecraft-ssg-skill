# 我的世界速通Skill · 自动控制器

**作者：抖音「轩痕」**  
本项目蒸馏自抖音「夏末ys」的速通视频。控制器适用 Minecraft Java 1.16.1 单人固定种子 `-6405782700478242821`。它会创建新世界，只能执行这一条路线。

## 1　开始之前

- 在玩家本机安装并正常运行一次未修改的 Java 版 1.16.1。启动器应已下载客户端、依赖、原生库和游戏资源。下载本仓库完整目录，保留 `scripts/controller` 文件夹。
- 准备 Python 3.9+ 和完整的 JDK 17+，确保能运行 `python`、`java` 和 `javac`。脚本只用 Python 标准库。已在 Windows x64、JDK 25 实测。其他平台未做通关验证。
- AI 需要能在该电脑的交互式桌面会话运行本地命令和读取文件。模型可以没有截图工具。仅能在云端执行 Python 的会话接触不到玩家的游戏目录。
- 下面的命令全部从包含 `SKILL.md` 的 `minecraft-ssg` 目录执行。从仓库根目录先运行 `cd skills/minecraft-ssg`。Windows 上也可以用 `py -3` 替换 `python`。

## 2　启动及停止

先检查环境。这里不会启动游戏。

```sh
python scripts/ssg.py doctor
python scripts/ssg.py status
```

首次运行看到 `not_built` 很正常。下面的启动方式只选一种。首次启动自动构建，后续复用已经构建的实例。

| 命令 | 运行方式 |
| --- | --- |
| `python scripts/ssg.py start` | 默认自然模式，保留自然掉落、交易和龙航线，尝试一局。 |
| `python scripts/ssg.py start --mode demo --realtime --attempts 3` | 在演示设置下按实时位置和实体状态决策，最多三局。也支持 `arm`。 |
| `python scripts/ssg.py start --mode demo --attempts 3` | 复现实跑设置，珍珠和线交易权重各 200/783，预设末影龙的初始航向和航点，最多三局。 |

所有模式都有自动输入和瞄准，均为辅助练习，不可作为手动速通成绩。

使用 `--realtime` 时，模组在游戏更新时读取实时位置、速度、背包、方块和实体，复用固定路线的导航、合成、投珠和搭建逻辑。它通过客户端按键、准星、物品栏点击和原版使用物品接口操作。高桥阶段把实测龙身位置和朝向与飞行预测匹配，用剩余材料和血量选择过桥方向。龙身距离、弓的蓄力、是否在船上及是否落地共同决定输入。松弦必须观测到龙身与预定碰撞点重合。失去跟踪时放弃该次射击。仍有操作冷却、超时和物理预测，没有按绝对游戏刻回放的按键表。

当前实时模式只支持固定种子与预设演示航线，必须显式传入 `--mode demo`。不加 `--realtime` 会沿用原控制器。`status` 输出的 `realtime` 表明本局使用了哪种控制方式。

演示局保留伤害判定和随机交易，不保证每局都有足够物资或合适的射击窗口。自然模式更依赖运气。单次请求最多 100 局，成功就停。每次重试都会新建世界。

**失败存档默认自动清理。** 死亡或路线失败后，控制器退出该局，核对世界目录、本次请求与局号，再用游戏自带的存档锁和删除功能清理，最后一局也适用。已观察到击杀、已通关、玩家接管、主动停止、意外异常或归属不明的世界会保留。不扫描以前的存档。需要保留失败局复盘时，在 `start` 或 `arm` 后加 `--keep-failed`。例如 `python scripts/ssg.py start --keep-failed`。

游戏窗口打开后保持前台。Esc 暂停，回到游戏后继续。**F8 结束自动操作并交还玩家**。AI 随时可以通过下列命令观察或停止，`stop` 不会强制结束 Java 进程。

```sh
python scripts/ssg.py status
python scripts/ssg.py stop
```

在生成地形等游戏线程忙碌期间，停止指令可能要等到下一次客户端更新才会生效。检查 `stopped`、`cancelled` 或进程退出，再确认已经停止。通关后会停在主世界并交还控制。再次下达新请求前，请正常保存并关闭这个专用实例。F8 接手后的世界不能从中途继续托管。

## 3　指定安装位置或用自己的启动器

默认在系统的 `.minecraft` 下找 `versions/1.16.1/1.16.1.jar` 和同名 JSON。Windows 默认根目录为 `%APPDATA%\.minecraft`。如果启动器用了别的目录，将 `--game` 指向含 `versions`、`assets`、`libraries` 的根目录。`--jdk` 指向含 `bin` 的 JDK 目录。

```powershell
python scripts/ssg.py doctor --game "E:\Games\.minecraft" --jdk "E:\Java\jdk-21"
python scripts/ssg.py start --game "E:\Games\.minecraft" --jdk "E:\Java\jdk-21" --mode demo
python scripts/ssg.py status --game "E:\Games\.minecraft"
python scripts/ssg.py stop --game "E:\Games\.minecraft"
```

`--instances` 可指定独立实例的父目录。无论使用何种模式，**所有命令保持同一组 `--game` 和 `--instances` 参数**。默认专用实例为 `.minecraft/versions/1.16.1-SSG`。已有同名目录但缺少专用标记时会拒绝写入。不要给现有个人目录手动补标记。

**使用已登录的启动器**

`start` 使用固定的本地测试身份 `SSGRunner`，不读取玩家账号。想使用自己的身份时，可以按下面的顺序走启动器流程。

1. 关闭专用窗口，运行 `python scripts/ssg.py build`。重新下载代码后也使用这一命令重建。
2. 在已有启动器中刷新版本列表，选择 `1.16.1-SSG`，启用版本隔离，检查游戏目录确实以 `1.16.1-SSG` 结尾，并选择 JDK 17+。构建脚本会为 PCL 新建隔离配置。请保留已构建的专用 JAR。
3. 运行 `python scripts/ssg.py arm --mode demo --attempts 1`，十分钟内用自己的启动器打开该专用版本。若要保持自然规则，去掉 `--mode demo`。脚本不处理登录、令牌或密码。
4. 用 `status` 核实请求已消费，游戏已从标题画面进入本次新世界。未开局可用 `stop` 取消。此流程要求启动器支持本地自定义版本。这里只对直接启动方式做了完整通关验证。

## 4　AI 如何判断进度

使用启动命令返回的 `session` 匹配状态。同一个请求重试时 `attempt` 和 `world` 变化，`tick` 从头开始。下面是精简的状态示例。

```json
{"state":"running","connected":true,"mode":"demo","attempt":1,"limit":3,"world":"Run-1","stage":"nether","tick":1207,"hp":20.0}
```

| 状态 | 如何处理 |
| --- | --- |
| `not_built` / `idle` | 尚未构建或暂无任务。 |
| `armed` / `launching` / `pending` | 请求已写入或进程已启动。等游戏进入标题画面，不能据此声称已开跑。 |
| `countdown` / `loading` | 正在倒计时或生成世界。首次启动会更久。 |
| `running` | 每隔约 3 秒查看 `tick`、`elapsed`、`stage`、`hp` 和坐标。前期是 `opening`、`nether`、`stronghold`。末地阶段可对照下表。 |
| `paused` | 失焦或暂停。等玩家回到窗口，不要代替玩家强制抢回焦点。 |
| `retrying` | 当前局因死亡、路线偏差、交易或进度超时而失败。控制器会按上限处理后续尝试。 |
| `finished` | 已进入字幕，随后存活回到主世界，控制已交还。 |
| `failed` / `stopped` | 查看 `reason`。达到上限、出现异常或玩家接手时，不再开新世界。 |
| `expired` / `disconnected` / `no_heartbeat` | 请求已过期、实例已退出或超过 15 秒无更新。核实日志和实际进程，避免重复启动。 |

| 末地阶段 | 动作 |
| --- | --- |
| `end-0` 至 `end-4` | 上岛、投珠上柱、校准站位 |
| `end-5` 至 `end-7` | 规划碰撞时间、垫高、后退搭桥 |
| `end-40`、`end-41`、`end-8` | 桥尖投回程珠、放船、离船、出箭 |
| `end-9` 至 `end-11` | 等待珍珠落点、进祭坛、搭火箭、等出口开启 |

`deleted_failed` 是本次请求累计删除的失败局数。`cleanup` 显示当前局的清理结果，`none` 表示未执行，`deleted` 表示已删除，`kept` 表示跳过，`error` 表示清理出错，详见 `speedrun.log`。新一局会重置 `cleanup`。

`connected` 表示独立客户端仍持有运行锁。任务结束后专用窗口可以继续开着。`elapsed` 使用控制器的计时口径，会扣除暂停。`dragon_death_observed` 是对龙血量和死亡阶段的判断。终点以 `finished` 为准。

## 5　复盘与排错

- 实例目录里的 `speedrun.log` 记录出手和路线事件，`status.json` 是最近一次状态，直接启动的客户端输出在 `launcher.log`。日志和存档都只留在本地。
- 复盘保留的存档时，在 `saves` 下找到本次 `world` 对应的目录。保存退出后可运行 `python scripts/verify_run.py "该世界文件夹" --json`。结合日志里的 `FIRE after boat`、`FOUNTAIN`、`ROCKET complete`、`FINISHED: WinScreen`、`HOME alive` 判断全流程。
- 报缺少依赖时，先通过自己的启动器补齐 Java 1.16.1。构建时会校验本机原版客户端，优先复用本机文件，按需下载 Mojang 的 1.16.1 映射、Fabric Loader 0.16.14、ASM 9.8 和 Log4j 2.22.1，并校验固定摘要。映射与构建缓存放入专用实例的 `.build`，缺少的 Log4j 组件会补到游戏根目录的 `libraries`。
- 卡在 `pending` 时，检查是否进入了错误的版本目录、启动器是否替换了专用 JAR。`doctor` 仅检查本机原版、资源和 JDK，不验证网络或显卡。
- `pace: no cooked food` 表示开局未及时拿到熟肉。`Fort fallback` 表示上层交易不足，后续 `Lower WEST` 和 `Lower PASSAGE` 分别记录西侧和南侧通道的交易，`Lower rejoin` 表示已带够珍珠返回路线。交易等待从到达对应位置开始计算。想多试时在下一次已授权的请求中增加 `--attempts`。`no natural approach` 表示预测不到可用的自然航线。切换演示设置前要先得到玩家允许。

## 6　源码入口

[ssg.py](../scripts/ssg.py) 处理启动和状态查询。[构建脚本](../scripts/controller/build_profile.py) 用本地客户端生成独立版本。[Hooks.java](../scripts/controller/build/Hooks.java) 接入客户端更新、渲染和演示航线。[Live.java](../scripts/controller/src/tas/Live.java) 管理暂停、接管和重试。[T.java](../scripts/controller/src/tas/T.java) 执行按键、准星检测和物品栏交互。[Driver.java](../scripts/controller/src/tas/Driver.java) 调度开局、堡垒、赶路和传送门。[Fort.java](../scripts/controller/src/tas/Fort.java) 与 [LowerTrade.java](../scripts/controller/src/tas/LowerTrade.java) 处理堡垒交易和换位。[FailedSave.java](../scripts/controller/src/tas/FailedSave.java) 核验并清理本局失败存档。[End.java](../scripts/controller/src/tas/End.java) 执行高桥坐船一箭与火箭搭建。[RealtimeFlight.java](../scripts/controller/src/tas/RealtimeFlight.java) 追踪龙身位置，[RealtimeShot.java](../scripts/controller/src/tas/RealtimeShot.java) 决定实时出手。

请分享本仓库源码或公开的源码 ZIP。不要把本地构建出的客户端、映射、游戏资源、账号目录或存档一起打包。
