# Templock 设计说明

本文面向要阅读或修改源码的开发者。玩法规则以 `README.md` 为准，这里说明实现方式。

## 1. 概览

Templock 把玩家可执行的动作拆成 35 项权限，每项权限由一类动作模板授予。模板装在数量有限的槽位里，玩家当前拥有的权限是所有已装备模板权限的并集。创造模式与旁观模式不受限制。

运行环境：Minecraft 26.4.x、Fabric Loader、Fabric API，使用 mojmap 映射与 Java 25。源码分为公共部分 `src/main` 与客户端部分 `src/client`。

## 2. 包结构

| 包 | 职责 |
| --- | --- |
| `action` | 功能域与权限枚举，权限位掩码 |
| `template` | 模板定义、注册表、物品注册、创造物品栏 |
| `component` | 模板物品的数据组件 |
| `item` | 模板物品类与工具提示 |
| `state` | 玩家状态、附件、状态操作、槽位容器视图 |
| `permission` | 权限集合计算与动作规则 |
| `net` | 反馈发送与网络载荷 |
| `config` | 配置文件读写 |
| `event` | 服务端动作拦截 |
| `menu` | 模板装配菜单、槽位与网络载荷 |
| `block`、`station`、`recipe` | 简易锻造台、锻造菜单、四种配方类型 |
| `milestone` | 里程碑定义加载与判定 |
| `lifecycle` | 登录、受伤、死亡、掉落物保护与里程碑计数 |
| `loot` | 战利品表注入 |
| `command` | `/templock` 命令 |
| `mixin` | 服务端注入 |
| `client` | 客户端拦截、反馈、装配界面、锻造界面 |

入口 `Templock` 依次调用各模块的 `register()`，客户端入口 `TemplockClient` 调用客户端模块的 `register()`。

## 3. 权限模型

`ActionDomain` 定义五个功能域：感知与机动、采集与建造、合成与加工、生存与战斗、社交与维度。`ActionPermission` 定义 35 项权限，每项对应一个位，因此权限集合可以用一个 `long` 表示。

每项权限有三个标识：

- 枚举名，例如 `MOVE_FORWARD`。
- 资源标识 `templock:action/<域>/<id>`，例如 `templock:action/mobility/move_forward`。
- 翻译键 `permission.templock.<域>.<id>`。

`PermissionResolver` 负责三件事：`active(state)` 汇总已装备模板的权限，`mask(state)` 返回位掩码，`bypass(player)` 判断玩家是否不受限制。

以下操作不受限制：打开背包、打开装配界面、装卸模板、拾取掉落物、切换快捷栏、丢弃物品、打开任意容器或工作站界面、打开模板物品自身的使用。界面内的存取与取出产物由槽位规则约束。

## 4. 模板与物品

模板定义是代码常量，集中在 `TemplateRegistry`。`TemplateDefinition` 记录：

| 字段 | 说明 |
| --- | --- |
| `id` | 物品标识 |
| `kind` | 动作、催化、扩容、材料或复合 |
| `tier` | 阶位 T0–T3 |
| `domain` | 所属功能域 |
| `permissions` | 授予的权限 |
| `ultimate` | 是否为终极形态 |
| `catalyst` | 催化模板的基底、进阶材料与产物 |
| `expansionFrom`、`expansionTo` | 扩容模板的适用槽位数与结果槽位数 |

复合模板不是固定物品，而是同一个物品加上数据组件：

| 组件 | 类型 | 内容 |
| --- | --- | --- |
| `templock:permissions` | long | 权限位掩码 |
| `templock:domain` | 功能域 | 所属功能域 |
| `templock:tier` | int | 阶位 |
| `templock:fragile` | boolean | 易碎标记 |

`TemplateStacks` 提供模板的判定与构造：是否为模板、是否为可装备的动作模板、读取权限集合与阶位、构造复合模板、给模板加易碎标记。物品类在 `item` 包中，工具提示由 `TemplateTooltips` 统一生成。复合模板的权限集合与某一枚具名模板完全相同时，工具提示会指出可以替换为该具名模板。

## 5. 玩家状态

玩家状态 `TemplockState` 保存在实体附件中，配置为持久化、死亡时复制、只同步给玩家本人。

| 字段 | 说明 |
| --- | --- |
| `slotCount` | 已解锁的槽位数 |
| `slots` | 槽位内容，长度等于槽位上限 |
| `swapCooldownUntil` | 每个槽位的变更冷却结束时刻 |
| `combatLockUntil` | 战斗锁定结束时刻 |
| `resetCooldownUntil`、`reclaimCooldownUntil` | 重置与补领的冷却结束时刻 |
| `unlocked` | 已达成的里程碑 |
| `pending` | 待领取的模板 |
| `starterGranted` | 是否已发放开局模板 |
| `syncedGameTime` | 写入状态时的服务端游戏时间 |

所有冷却都记录"服务端游戏时间到达时刻"，状态只在变更时写入，不随刻递减。客户端的游戏时间由服务端定期校正，与冷却记录使用同一时间基准，因此界面直接用客户端游戏时间比较冷却是否结束。

`TemplockStateOps` 提供服务端操作：发放开局模板、发放模板、记录里程碑、进入战斗锁定、判定槽位是否可修改、判定物品能否放入槽位、使用扩容模板、领取待领取模板、重置基础模板、补领已解锁模板。

`LoadoutContainer` 是槽位的容器视图，服务端写入会更新状态并触发同步，客户端只读。

## 6. 动作规则与拦截

`ActionRules` 把动作映射到所需权限，客户端与服务端共用同一份规则，避免两端判定不一致。方法返回 `null` 表示该动作不受限制。

客户端拦截负责体验：在输入层取消无权限的动作，避免挥手动画与错误的预测。服务端拦截负责校验：对到达服务端的每个动作包重新判定，缺少权限时拒绝并拉回玩家。客户端的拦截不是安全边界，改装客户端发出的包由服务端拦下。

视角权限只在客户端约束。视角转动不产生需要服务端确认的状态，服务端不对视角做比对，否则正常转头时可能触发拉回，造成画面回弹。

客户端拦截点：

| 位置 | 作用 |
| --- | --- |
| `KeyboardInput#tick` | 按权限裁剪按键并重算移动向量 |
| `MouseHandler#turnPlayer` | 缺少视角权限时把对应轴的转动量置零 |
| `Minecraft#startAttack`、`continueAttack` | 取消无权限的挖掘与攻击，工具等级不足时给出专用提示 |
| `Minecraft#startUseItem` | 命中实体时按实体交互规则取消；主手为空或主手物品不受限时补判副手 |
| `ItemEvents.USE_ON`、`ItemEvents.USE` | 取消无权限的物品使用，事件只在物品真正被使用时触发 |
| `Player#tryToStartFallFlying` | 缺少滑翔权限时禁止开始滑翔 |
| `KeyboardInput#tick` | 缺少游泳权限时在水中清零移动与上浮输入 |

服务端拦截点：

| 位置 | 作用 |
| --- | --- |
| `ServerGamePacketListenerImpl#handlePlayerInput` | 净化移动输入包 |
| `ServerGamePacketListenerImpl#handleMovePlayer` | 校验位置包：按朝向分解水平位移，缺少对应方向权限、跳跃或游泳权限时拒绝并拉回 |
| `ServerGamePacketListenerImpl#handlePlayerCommand` | 缺少滑翔权限时拒绝开始滑翔 |
| `ServerGamePacketListenerImpl#handlePlayerAction` | 拦截主副手交换 |
| `PlayerBlockBreakEvents.BEFORE`、`AttackBlockCallback` | 方块破坏与工具等级 |
| `UseBlockCallback` | 床、传送门点燃、重生锚等方块交互 |
| `UseItemCallback`、`ItemEvents.USE_ON` | 物品使用与物品对块使用 |
| `AttackEntityCallback`、`UseEntityCallback` | 攻击与实体交互 |
| `AbstractContainerMenu#clicked` | 菜单槽位点击：拖拽、与快捷栏或副手交换、批量吸取 |
| `InventoryMenu#quickMoveStack` 等各菜单的快速移动 | 拦截自动穿戴护甲与使用副手；玩家背包内部整理不要求权限 |
| `Entity#setAsInsidePortal` | 传送门穿越，含下界传送门、末地传送门与末地折跃门；骑乘坐骑时按乘坐玩家的权限判定 |

破坏规则：方块不要求工具时需要空手破坏权限；否则需要对应工具类别权限，再按方块的工具等级要求叠加铁级或钻石级权限。

菜单规则：容器与工作站菜单只对容器自身的槽位和结果槽要求权限，玩家自己的背包与快捷栏不要求权限。丢弃物品始终放行。从护甲槽或副手槽取出物品放行，放入时才需要护甲与副手权限。

## 7. 工作站与配方

简易锻造台是模组注册的方块 `templock:crude_smithing_table`，右键打开 `TemplockSmithingMenu`。原版锻造台通过 `UseBlockCallback` 打开同一个菜单。菜单的三个输入槽与一个结果槽由 `TemplockStation` 解析，结果与错误状态通过数据槽同步给客户端。输入容器在内容变化时主动通知菜单重新计算结果；26.4 的菜单不会自动监听容器，这一点与原版锻造菜单的做法相同。

配方类型：

| 类型 | 目录 | 输入 | 输出 |
| --- | --- | --- | --- |
| `templock:merge` | `data/templock/recipe/merge/` | 模板 A、模板 B（可省略）、粘合材料 | 具名模板 |
| `templock:promote` | `data/templock/recipe/promote/` | 催化模板、下位模板、进阶材料 | 上位具名模板 |
| `templock:expand` | `data/templock/recipe/expand/` | 扩容材料、基底、进阶材料 | 扩容模板 |
| `templock:duplicate` | `data/templock/recipe/duplicate/` | 3×3：1 枚原模板、1 个基底方块、7 份催化材料 | 2 份原模板 |

模板输入有两种匹配方式：指定物品标识，或指定权限集包含（`{"permissions": [...]}`）。易碎模板不能作为任何配方的输入。

通用合并：自定义配方都没有命中时，若两个输入是同功能域、非终极、非易碎的动作模板，且第三格是粘合材料，则产出复合模板，权限为并集，阶位取较高者。简易锻造台用木板作粘合材料，原版锻造台用铁锭。

阶位限制：简易锻造台拒绝 T2 与 T3 的输入与产物，并提示需要原版锻造台。

复制配方实现原版合成配方接口，由 `RecipeManager` 注入让工作台查询命中它。

## 8. 里程碑

里程碑定义是数据文件 `data/<命名空间>/milestone/<标识>.json`：

```json
{
  "template": "templock:craft_2x2_action_template",
  "conditions": [
    { "type": "pickup", "items": ["#minecraft:logs"] }
  ]
}
```

`conditions` 是"或"关系，满足任意一个即达成。条件类型：

| 类型 | 字段 | 触发方式 |
| --- | --- | --- |
| `pickup` | `items` | 拾取物品（`ItemEntity#playerTouch`） |
| `craft` | `items` | 取出合成产物（`ResultSlot#onTake`） |
| `mine_count` | `blocks`、`count` | 累计挖掘方块数 |
| `walk_forward` | `distance` | 累计沿视线方向的水平位移 |
| `push_against_block` | `seconds` | 持续顶住一格高的方块 |
| `fall_survive` | `distance` | 摔落高度达标并存活（`Player#causeFallDamage`） |
| `hunger_below` | `level` | 饥饿值降到指定值以下 |
| `night_or_pickup` | `items` | 进入夜晚或拾取物品 |
| `hurt_by_mob` | 无 | 受到生物或玩家伤害 |
| `kill` | `entities` | 击杀指定实体 |
| `near_entity` | `entities`、`radius` | 靠近指定实体 |

`items`、`blocks`、`entities` 接受物品标识、方块标识或实体类型标识，`items` 与 `blocks` 支持 `#标签`。

已达成的里程碑记录在玩家状态的 `unlocked` 中，每个里程碑只发放一次。累计型条件的计数器保存在独立附件 `MilestoneProgress` 中。达成时模板优先进入背包，背包已满时进入待领取列表，并发送提示与音效。

定义由原版 JSON 重载监听器加载，`/templock reload` 会重新加载服务端的全部数据包。

## 9. 战利品注入

`TemplockLoot` 通过 `LootTableEvents.MODIFY` 按战利品表标识修改原版战利品表，为每项注入内容单独添加一个池，概率小于 1 时附加随机概率条件。废弃传送门宝箱的下界通行模板概率为 1，必定产出。整合包覆盖了这些战利品表时，注入仍然生效。

| 战利品表 | 注入内容与概率 |
| --- | --- |
| 村庄各类房屋 | 疾跑升级催化 25%，生物交互模板 20% |
| 地牢 | 疾跑升级催化 15%，空白核心 20% |
| 沙漠神殿 | 远程射击模板 15%，环境交互升级催化 25% |
| 丛林神庙、掠夺者前哨站 | 环境交互升级催化 25%、20% |
| 废弃矿井 | 高阶材质升级催化 15%，空白核心 20% |
| 沉船、海底废墟 | 游泳升级催化 10%–25% |
| 要塞 | 奥术升级催化 15%–25% |
| 废弃传送门 | 下界通行模板 100% |
| 下界要塞、猪灵堡垒 | 末地通行模板 15%–30%，空白核心 20%–30%，奥术升级催化 20%–30% |
| 末地城 | 空白核心 20%，制空机动模板 10% |
| 远古城市 | 空白核心 20% |

## 10. 生命周期与保护

| 时机 | 处理 |
| --- | --- |
| 玩家进入服务器 | 发放并预装开局模板，写回一次状态以触发同步 |
| 玩家离开 | 清理提示节流表与里程碑缓存 |
| 受到生物或玩家伤害 | 进入战斗锁定 |
| 死亡 | 战斗锁定清零；关闭"装备不掉落"时，已装备模板按原版规则掉落 |
| 重生 | 清零战斗锁定并同步状态 |
| 饥饿刻 | 没有进食权限时把饥饿值钳制为不低于 1 |
| 物品实体刻 | 模板物品不因超时消失 |
| 物品受伤判定 | 模板物品免疫一切伤害 |

## 11. 界面、网络与反馈

装配界面由 `LoadoutMenu` 与 `LoadoutScreen` 组成，按键 `K` 发送打开请求。界面显示槽位、冷却、战斗锁定、权限重叠警告与待领取列表，并提供补领与重置按钮。界面高度随槽位上限变化，槽位按每行 4 个排列。26.4 没有便捷的客户端菜单注册接口，界面由 `MenuScreens#create` 的注入创建。

补领与重置按钮是否可用、剩余冷却时间由服务端下发，客户端不读取本地配置决定按钮状态。

网络载荷：

| 载荷 | 方向 | 用途 |
| --- | --- | --- |
| `templock:open_loadout` | 服务端接收 | 请求打开装配界面 |
| `templock:loadout_action` | 服务端接收 | 领取、重置、补领、查询按钮状态 |
| `templock:loadout_feedback` | 客户端接收 | 装配界面的操作结果、按钮状态与冷却 |
| `templock:toast` | 客户端接收 | 获得模板、模板暂存、槽位扩容的弹窗 |

反馈通道：

| 通道 | 用途 | 节流 |
| --- | --- | --- |
| 动作栏 | 动作被拦截、工具等级受限、催化模板误用 | 同一动作 1 秒 |
| 弹窗 | 获得模板、模板暂存、槽位扩容 | 无 |
| 聊天栏 | 终局模板的锻造公告 | 可配置关闭 |
| 音效 | 拦截、装入、卸下、扩容、里程碑 | 拦截音效 0.5 秒 |

## 12. 配置

配置文件 `config/templock.json` 在模组初始化时读取，缺失时写出默认值，解析失败时回退默认值。数值项在读取后钳制到合法范围，槽位上限不小于初始槽位数。字段与默认值见 `README.md`。

## 13. 扩展方式

- 新增权限或模板：修改 `ActionPermission` 与 `TemplateRegistry` 的代码常量，并补齐语言文件与贴图。贴图、模型与语言文件由 `tools/gen_assets.py` 生成，物品清单在该脚本中维护。
- 新增配方、里程碑、战利品：只添加数据包文件，不需要改代码。
- 调整数值：修改配置文件。

## 14. 已知取舍

- 服务端读不到玩家按键。"累计向前行走"按沿视线方向的水平位移累计；"顶住一格高方块"按在地面、最近一次输入为前进、紧贴玩家碰撞箱前方的方块有碰撞体积且其上方可通过来判定，不使用服务端的水平碰撞标志。
- 末地折跃门也是传送门，但不在拦截范围内。
- 装配界面的待领取列表一次显示前 5 项，超出部分显示数量。
- 复合模板在配方中按阶位参与复制，产出两份。

## 15. 成就

每枚具名模板对应一个成就，达成条件是玩家拥有该模板，位置包括装配槽位、待领取列表与背包。

- `TemplateObtainedTrigger` 继承 `SimpleCriterionTrigger`，条件字段 `template` 为可选的模板标识，省略时匹配任意具名模板（供根成就使用）。触发器以 `templock:template_obtained` 注册到 `BuiltInRegistries.TRIGGER_TYPES`。
- `TemplockAdvancements.register()` 在模组初始化时注册触发器，并监听服务端 tick 结束事件：每 20 tick 遍历在线玩家，跳过旁观者（创造模式照常），从槽位、待领取列表与 36 格背包中收集具名模板并逐一触发。复合模板没有固定定义，不参与成就。不保存"已授予"状态，由原版成就系统判定与去重。
- 成就数据位于 `data/templock/advancement/`，共 55 个文件：根成就 `templock:root`、五个功能域分组节点 `templock:group/<域>` 与 49 枚具名模板各一。分组节点只作展示，条件使用 `minecraft:impossible`。动作与催化模板挂在所属域分组下，材料与扩容模板挂在根节点下。
- 边框按阶位：T0、T1 为 `task`，T2 为 `challenge`，T3 为 `goal`。仅 T3 模板开启 `announce_to_chat`；全部 `hidden` 为 false、`show_toast` 为 true。根成就使用原版 `minecraft:gui/advancements/backgrounds/stone` 背景，其余节点不带背景。
- 图标为模板物品，标题复用物品名 `item.templock.<路径>` 或功能域名 `domain.templock.<域>`，说明文字使用 `advancement.templock.<路径>.desc` 等键。数据文件由 `tools/gen_advancements.py` 生成，该脚本直接解析 `TemplateRegistry.java` 的模板清单、阶位、功能域、催化与扩容字段；说明语言键在 `tools/gen_assets.py` 中生成。
- 成就数据是普通数据包文件，整合包可以直接覆盖。
