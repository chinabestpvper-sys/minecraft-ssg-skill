# 我的世界速通Skill

**作者：抖音「轩痕」**  
**视频来源**　本项目蒸馏自抖音「夏末ys」的速通视频。

在 Minecraft Java 版 1.16.1 里练习一条固定种子路线。这个skill能够像抖音主播夏末ys一样进行速通，而且还有隐藏福利（火箭模型），采用的固定种子，如果你觉得这个项目有意思记得给我星标哦.

[自动控制器使用说明](skills/minecraft-ssg/references/controller.md) · [直接复制提示词](PROMPT.md) · [查看分段路线和火箭图](skills/minecraft-ssg/references/route.md) · [阅读 Skill](skills/minecraft-ssg/SKILL.md) · [下载 ZIP](https://github.com/chinabestpvper-sys/minecraft-ssg-skill/archive/refs/heads/main.zip)

## 让 AI 自动跑一局

**已包含实跑控制器和构建脚本。** 能在游戏电脑上执行命令的 AI 可以直接启动、看进度和停止。每个游戏刻的走位、瞄准、挖放、合成和放箭都由游戏内的 Java 控制器执行。纯聊天或只在云端沙箱里运行代码的 AI 无法接管这台电脑。

1. 用自己的启动器安装并运行一次原版 Minecraft Java 1.16.1，准备 Python 3.9+ 和完整的 JDK 17+。
2. [下载整个仓库](https://github.com/chinabestpvper-sys/minecraft-ssg-skill/archive/refs/heads/main.zip)并解压。想让 AI 代跑，直接把 [PROMPT.md 第一段](PROMPT.md) 发给能在这台电脑上执行命令的 AI。
3. 也可在解压后的仓库根目录自己运行。下面选择实跑演示模式和最多三次尝试。

```sh
cd skills/minecraft-ssg
python scripts/ssg.py doctor
python scripts/ssg.py start --mode demo --attempts 3
```

首次启动从本机安装的游戏构建独立实例 `1.16.1-SSG`，需要联网补齐缺失的构建依赖。打开新窗口后保持前台。**Esc 暂停，F8 交还玩家**。从同一目录运行 `python scripts/ssg.py status` 看进度，`python scripts/ssg.py stop` 停止。成功即停，每次重试新建世界。

- **实时决策模式**　运行 `python scripts/ssg.py start --mode demo --realtime --attempts 3`。控制器读位置、物品、龙身和骑乘状态，按当前距离蓄力、下船和起跳，碰撞位置吻合才松弦。这个选项沿用演示模式的交易加权和预设龙航线，属于模组辅助练习。没有逐刻按键回放。原有启动方式继续可用。
- **失败局自动清理**　只清理本次新建且确认失败的存档，保留通关、已观察到击杀、玩家接管和已有的世界。复盘时可在 `start` 或 `arm` 后加 `--keep-failed`。已有旧版实例的用户更新后先运行 `python scripts/ssg.py build`。
- **堡垒交易**　上层猪灵死亡或不接金时，用预留金锭沿现成通道找下方的成年猪灵，不挖地板。拿够五颗珍珠就继续赶路。

- `demo` 使用珍珠和线的随机交易加权、预设龙航线。默认 `python scripts/ssg.py start` 保留自然交易和龙航线，尝试一局。两者都用 TAS 辅助操作，成功率和用时随实际情况变化。
- `start` 使用本地测试身份。要通过自己已登录的启动器玩，或者游戏安装在其他目录，见[完整操作说明](skills/minecraft-ssg/references/controller.md)。
- **实时模式实测**　Windows 单人演示，第六局成功。控制器计时 1:28.415 进入末地，1:49.461 在桥头离船后出箭，1:50.015 落到祭坛，1:52.911 搭好四格火箭，2:09.013 进入字幕，2:12.165 存活回到主世界。存档核验用弓一次、击杀龙一次、零死亡。前五局失败存档自动清理。此局在上层换到珍珠，走下界三珠路线。另在补救测试中成功从 Y=69 的西侧和 Y=70 的通道换到珍珠并返回原路线。
- **原控制器实测**　Windows、JDK 25、独立新世界、演示模式。控制器计时 1:49.744 放箭，1:50.304 确认落在祭坛内，2:04.597 完成四格火箭，2:09.290 进入字幕，2:12.452 确认存活回到主世界。此计时扣除了暂停。存档显示用弓一次、击杀一条龙、零死亡。

## 其他用法

| 你想做什么 | 怎么开始 |
| --- | --- |
| 让 AI 当教练 | 把 [PROMPT.md](PROMPT.md) 的文字指导部分复制给 AI，附上当前坐标和背包物资。 |
| 跟着路线自己跑 | 新建默认地形的单人生存世界，种子 `-6405782700478242821`，简单难度，关闭作弊。打开[路线手册](skills/minecraft-ssg/references/route.md)。 |
| 在 Codex 里使用 | 将 [minecraft-ssg](skills/minecraft-ssg) 整个文件夹安装到技能目录，开新会话输入 `$minecraft-ssg`。 |
| 复盘一局 | 用下方两个 Python 工具检查上柱角度和最终存档。 |

[控制器源码](skills/minecraft-ssg/scripts/controller)和[命令行脚本](skills/minecraft-ssg/scripts/ssg.py)随 Skill 一起安装。仓库不分发 Minecraft 客户端、游戏资源、个人存档、登录资料或原视频。

## 安装到 Codex

下载并解压 ZIP。复制里面的 `skills/minecraft-ssg` 文件夹到 `~/.codex/skills/`。如已设置 `CODEX_HOME`，改用其下的 `skills/`。也可以在解压后的仓库根目录打开 PowerShell 运行以下命令。

```powershell
$codexHome = if ($env:CODEX_HOME) { $env:CODEX_HOME } else { Join-Path $HOME '.codex' }
$skills = Join-Path $codexHome 'skills'
$target = Join-Path $skills 'minecraft-ssg'
if (Test-Path -LiteralPath $target) { throw '已安装同名技能，请先检查原目录。' }
New-Item -ItemType Directory -Path $skills -Force | Out-Null
Copy-Item -LiteralPath './skills/minecraft-ssg' -Destination $target -Recurse
```

新开会话试一下。

> $minecraft-ssg 我有 5 颗珍珠、3 根线、1 支箭、10 个普通黑曜石。该继续交易还是出发？列出还要检查的物资。

这时应该预留三珠给末地，选下界两珠路线。三根线刚好做弓，羊毛缺了可用其他块。出发前还要核实船、木棍、食物、打火石和建造用方块。

## 两个复盘工具

在仓库根目录运行，使用 Python 3.9+ 标准库。两个脚本都不联网，不修改存档。

### 计算登柱角度

[aim.py](skills/minecraft-ssg/scripts/aim.py) 输入起跳后第一刻的脚部 XYZ。下面是演示局第二颗末地珍珠的出手点。

```sh
python skills/minecraft-ssg/scripts/aim.py 29.815 62.42 12.663 --vy 0.3332 --health 11.5 --json
```

预期得到 `aim`，yaw 约 `60.117°`，pitch 约 `−47.927°`。若返回 `hold`，先按提示调整。工具不读取游戏，未模拟随机散布、实体和障碍物。

### 检查通关存档

[verify_run.py](skills/minecraft-ssg/scripts/verify_run.py) 读取单人世界里的 `level.dat`、`stats` 和 `advancements`。请先保存退出，把示例路径替换为包含 `level.dat` 的存档文件夹。

```sh
python skills/minecraft-ssg/scripts/verify_run.py "存档文件夹" --json
```

| 结果 | 含义 |
| --- | --- |
| `match` · 0 | 存档显示生存、关闭作弊、弓使用一次、击杀一条龙、无死亡记录、使用过船且乘船移动过、至少用过一颗珍珠、已过字幕且存活在主世界等。 |
| `mismatch` · 1 | 有明确冲突。看 `mismatches`。例如已击杀但还在末地，继续完成出口流程。 |
| `unknown` · 2 | 缺文件、版本不符或信息不足。即使已知其他冲突，缺项也会优先返回 `unknown`。同时核对 `mismatches`。 |

统计是累计值。缺少死亡计数时，工具会对照游玩刻数与存活刻数来推断零死亡，并在 `zero_deaths_inferred` 标明。工具不验证种子或完整路线。通过检查也无法证明箭命中了谁、是否自动操作、火箭造型或精确用时。

## 较早一次实跑的分段记录

以下是本项目实跑记录，计时从首个可操作刻开始。该局使用 TAS 自动走位和瞄准、珍珠和线的随机交易加权，以及预设的龙初始航向和航点。原版练习保留自然交易和龙航线。这些设置与时间仅用于复盘本项目，不代表原视频设置或排行榜成绩。

| 事件 | 累计用时 |
| --- | ---: |
| 木材与工具准备完成 | 0:21.509 |
| 进入下界 | 0:43.104 |
| 堡垒物资齐备 | 0:55.302 |
| 点燃回程门 | 1:11.603 |
| 进入末地 | 1:18.452 |
| 离船放箭，龙当时为 200 血 | 1:39.518 |
| 确认落在祭坛内 | 1:40.050 |
| 四格高火箭完成 | 1:54.350 |
| 交还玩家操作 | 1:54.803 |

交接后存档显示已看过字幕、存活回到主世界。回程没有单独的计时记录，因此不能据此认定两分钟内完成全程。
