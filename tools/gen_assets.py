#!/usr/bin/env python3
"""生成 Templock 的资源文件：物品贴图、物品与方块模型、语言文件。

用法：python3 tools/gen_assets.py
输出目录：src/main/resources/assets/templock/

本脚本是物品清单与显示名的唯一来源，Java 侧只定义玩法数据（权限集合、配方、里程碑）。
"""

import json
import os
import struct
import zlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "templock")

# ---------------------------------------------------------------- 权限与功能域

DOMAINS = {
    "mobility": ("感知与机动", "Mobility"),
    "harvest": ("采集与建造", "Harvest and Build"),
    "crafting": ("合成与加工", "Crafting"),
    "survival": ("生存与战斗", "Survival and Combat"),
    "social": ("社交与维度", "Social and Dimensions"),
}

PERMISSIONS = [
    ("mobility", "look_yaw", "水平视角转向", "Horizontal Look (Yaw)"),
    ("mobility", "look_pitch", "垂直视角转向", "Vertical Look (Pitch)"),
    ("mobility", "move_forward", "向前移动", "Move Forward"),
    ("mobility", "move_left", "向左平移", "Strafe Left"),
    ("mobility", "move_right", "向右平移", "Strafe Right"),
    ("mobility", "move_backward", "向后移动", "Move Backward"),
    ("mobility", "jump", "跳跃", "Jump"),
    ("mobility", "sneak", "潜行", "Sneak"),
    ("mobility", "sprint", "疾跑", "Sprint"),
    ("mobility", "swim", "游泳与水中冲刺", "Swim and Sprint in Water"),
    ("mobility", "elytra", "鞘翅滑翔", "Elytra Gliding"),
    ("mobility", "firework_boost", "烟花加速", "Firework Boost"),
    ("harvest", "break_bare_hand", "空手破坏低硬度方块", "Break Soft Blocks by Hand"),
    ("harvest", "place_block", "放置方块", "Place Blocks"),
    ("harvest", "tool_pickaxe_low", "使用木镐与石镐挖掘", "Mine with Wood or Stone Pickaxe"),
    ("harvest", "tool_axe_low", "使用木斧与石斧砍伐", "Chop with Wood or Stone Axe"),
    ("harvest", "tool_shovel_hoe_low", "使用木锹、石锹、锄与剪刀", "Use Wood or Stone Shovel, Hoe and Shears"),
    ("harvest", "tool_all_iron", "铁级工具挖掘", "Mine with Iron Tools"),
    ("harvest", "tool_all_diamond", "钻石与下界合金级工具挖掘", "Mine with Diamond or Netherite Tools"),
    ("harvest", "use_block_items", "使用桶、打火石、骨粉与红石", "Use Buckets, Flint and Steel, Bone Meal and Redstone"),
    ("crafting", "craft_2x2", "背包 2×2 合成", "Craft in the 2×2 Inventory Grid"),
    ("crafting", "craft_3x3", "工作台 3×3 合成", "Craft at a Crafting Table"),
    ("crafting", "use_container", "箱子、木桶、潜影盒与漏斗", "Use Chests, Barrels, Shulker Boxes and Hoppers"),
    ("crafting", "use_furnace", "熔炉、高炉与烟熏炉", "Use Furnaces, Blast Furnaces and Smokers"),
    ("crafting", "use_workstation_block", "切石机、织布机与制图台", "Use Stonecutter, Loom and Cartography Table"),
    ("crafting", "use_arcane", "铁砧、附魔台与酿造台", "Use Anvil, Enchanting Table and Brewing Stand"),
    ("survival", "consume", "进食与饮水", "Eat and Drink"),
    ("survival", "sleep", "睡觉并设置重生点", "Sleep and Set Spawn"),
    ("survival", "melee", "近战攻击", "Melee Attack"),
    ("survival", "armor_offhand_shield", "穿戴护甲、使用副手与举盾", "Wear Armor, Use Offhand and Block"),
    ("survival", "ranged", "弓、弩、三叉戟与投掷物", "Bows, Crossbows, Tridents and Thrown Items"),
    ("social", "entity_interact", "村民交易、驯服与骑乘", "Trade, Tame and Ride"),
    ("social", "nether_portal", "点燃并穿越下界传送门", "Light and Enter Nether Portals"),
    ("social", "end_portal", "放置末影之眼并穿越末地传送门", "Place Eyes of Ender and Enter the End Portal"),
    ("social", "use_respawn_anchor", "重生锚交互", "Use Respawn Anchors"),
]

# ---------------------------------------------------------------- 物品清单
# (key, kind, tier, domain, 中文名, 英文名)
# kind: action（可装备动作模板）/ catalyst（升级催化）/ expansion（槽位扩容）
#       / material（合成材料）/ composite（复合模板）
ITEMS = [
    # 感知与机动域
    ("yaw_look_action_template", "action", 0, "mobility", "水平转向模板", "Yaw Look Template"),
    ("pitch_look_action_template", "action", 0, "mobility", "垂直转向模板", "Pitch Look Template"),
    ("move_forward_action_template", "action", 0, "mobility", "前进模板", "Move Forward Template"),
    ("move_strafe_action_template", "action", 1, "mobility", "侧移与后退模板", "Strafe and Back Template"),
    ("jump_action_template", "action", 1, "mobility", "跳跃模板", "Jump Template"),
    ("sneak_action_template", "action", 1, "mobility", "潜行模板", "Sneak Template"),
    ("free_look_action_template", "action", 1, "mobility", "自由视角模板", "Free Look Template"),
    ("planar_move_action_template", "action", 1, "mobility", "平面移动模板", "Planar Movement Template"),
    ("vertical_move_action_template", "action", 2, "mobility", "立体机动模板", "Vertical Movement Template"),
    ("swift_move_action_template", "action", 2, "mobility", "迅捷移动模板", "Swift Movement Template"),
    ("amphibious_move_action_template", "action", 3, "mobility", "水陆机动模板", "Amphibious Movement Template"),
    ("aerial_move_action_template", "action", 3, "mobility", "制空机动模板", "Aerial Movement Template"),
    # 采集与建造域
    ("bare_hand_action_template", "action", 0, "harvest", "空手破坏模板", "Bare Hand Template"),
    ("place_block_action_template", "action", 1, "harvest", "放置方块模板", "Place Block Template"),
    ("pickaxe_action_template", "action", 1, "harvest", "镐类许可模板", "Pickaxe License Template"),
    ("axe_action_template", "action", 1, "harvest", "斧类许可模板", "Axe License Template"),
    ("shovel_hoe_action_template", "action", 1, "harvest", "锹锄许可模板", "Shovel and Hoe License Template"),
    ("all_tools_action_template", "action", 2, "harvest", "全能工具模板", "All Tools Template"),
    ("precision_build_action_template", "action", 2, "harvest", "精密建造模板", "Precision Build Template"),
    ("master_excavation_action_template", "action", 3, "harvest", "大师采掘模板", "Master Excavation Template"),
    # 合成与加工域
    ("craft_2x2_action_template", "action", 0, "crafting", "背包合成模板", "Inventory Crafting Template"),
    ("craft_3x3_action_template", "action", 1, "crafting", "工作台合成模板", "Workbench Crafting Template"),
    ("container_action_template", "action", 1, "crafting", "容器交互模板", "Container Template"),
    ("smelting_action_template", "action", 1, "crafting", "熔炼加工模板", "Smelting Template"),
    ("storage_process_action_template", "action", 2, "crafting", "仓储与加工模板", "Storage and Processing Template"),
    ("arcane_craft_action_template", "action", 3, "crafting", "奥术工艺模板", "Arcane Craft Template"),
    # 生存与战斗域
    ("consume_action_template", "action", 1, "survival", "进食饮水模板", "Consume Template"),
    ("sleep_action_template", "action", 1, "survival", "睡眠重生模板", "Sleep Template"),
    ("melee_action_template", "action", 1, "survival", "近战攻击模板", "Melee Template"),
    ("vital_sustenance_action_template", "action", 2, "survival", "生理维持模板", "Vital Sustenance Template"),
    ("defense_offhand_action_template", "action", 2, "survival", "防护与副手模板", "Defense and Offhand Template"),
    ("ranged_action_template", "action", 2, "survival", "远程射击模板", "Ranged Template"),
    ("full_combat_action_template", "action", 3, "survival", "全武装战斗模板", "Full Combat Template"),
    # 社交与维度域
    ("entity_interact_action_template", "action", 2, "social", "生物交互模板", "Entity Interaction Template"),
    ("nether_transit_action_template", "action", 2, "social", "下界通行模板", "Nether Transit Template"),
    ("end_transit_action_template", "action", 3, "social", "末地通行模板", "End Transit Template"),
    ("dimensional_transit_action_template", "action", 3, "social", "跨维通行模板", "Dimensional Transit Template"),
    # 升级催化模板
    ("workbench_upgrade_template", "catalyst", 1, "crafting", "工作台升级模板", "Workbench Upgrade Template"),
    ("sprint_upgrade_template", "catalyst", 2, "mobility", "疾跑升级模板", "Sprint Upgrade Template"),
    ("swim_upgrade_template", "catalyst", 3, "mobility", "游泳升级模板", "Swim Upgrade Template"),
    ("environment_upgrade_template", "catalyst", 2, "harvest", "环境交互升级模板", "Environment Upgrade Template"),
    ("high_tier_material_upgrade_template", "catalyst", 3, "harvest", "高阶材质升级模板", "High-Tier Material Upgrade Template"),
    ("arcane_upgrade_template", "catalyst", 3, "crafting", "奥术升级模板", "Arcane Upgrade Template"),
    # 槽位扩容与合成材料
    ("blank_slot_expansion_template", "material", 1, None, "空白扩容模板", "Blank Slot Expansion Template"),
    ("blank_core", "material", 2, None, "空白核心", "Blank Core"),
    ("slot_expansion_iron_template", "expansion", 1, None, "铁级槽位扩容模板", "Iron Slot Expansion Template"),
    ("slot_expansion_diamond_template", "expansion", 2, None, "钻石级槽位扩容模板", "Diamond Slot Expansion Template"),
    ("slot_expansion_nether_template", "expansion", 3, None, "下界级槽位扩容模板", "Nether Slot Expansion Template"),
    ("slot_expansion_end_template", "expansion", 4, None, "终局级槽位扩容模板", "Endgame Slot Expansion Template"),
    # 复合模板
    ("composite_action_template", "composite", 0, None, "复合模板", "Composite Template"),
]

BLOCKS = [
    ("crude_smithing_table", "简易锻造台", "Crude Smithing Table"),
]

# ---------------------------------------------------------------- 界面与提示文案

UI = {
    "prefix.templock": ("[模板锁] ", "[Templock] "),
    "key.categories.templock": ("模板锁", "Templock"),
    "key.category.templock.main": ("模板锁", "Templock"),
    "key.templock.open_loadout": ("打开模板装配界面", "Open Templock Loadout"),
    "gui.templock.loadout.title": ("模板装配 · 已激活 %s/%s", "Templock Loadout · %s/%s"),
    "gui.templock.slot.action": ("动作槽位 #%s", "Action Slot #%s"),
    "gui.templock.slot.locked": ("未解锁槽位 #%s", "Locked Slot #%s"),
    "gui.templock.slot.locked_hint": ("需要：槽位扩容模板（第 %s 格）", "Requires: Slot Expansion Template (Slot #%s)"),
    "gui.templock.slot.cooldown": ("冷却 %ss", "CD %ss"),
    "gui.templock.combat_lock": ("战斗状态中：槽位已锁定 (%ss)", "In Combat: Slots Locked (%ss)"),
    "gui.templock.redundant": ("注意：存在重复权限，建议卸下低阶模板", "Warning: Redundant permissions equipped"),
    "gui.templock.reclaim_starter": ("重置基础模板", "Reclaim Starter Templates"),
    "gui.templock.reclaim_starter.hint": ("重新发放 4 枚易碎基础模板", "Reissues 4 fragile starter templates"),
    "gui.templock.reclaim_milestone": ("补领已解锁模板", "Reclaim Unlocked Templates"),
    "gui.templock.reclaim_milestone.hint": ("补领已解锁但当前未拥有的模板（易碎）", "Reissues unlocked templates you no longer have (fragile)"),
    "gui.templock.button.syncing": ("正在同步服务器状态…", "Syncing server state..."),
    "gui.templock.reclaim_none": ("没有可补领的模板", "Nothing to reclaim"),
    "gui.templock.pending": ("待领取模板", "Pending Templates"),
    "gui.templock.pending.empty": ("暂无待领取模板", "No pending templates"),
    "gui.templock.pending.click": ("点击领取", "Click to claim"),
    "gui.templock.smithing.crude_title": ("简易锻造台 (限 T0–T1)", "Crude Smithing Table (T0–T1)"),
    "gui.templock.smithing.need_vanilla": ("该配方需要原版锻造台", "This recipe requires a Smithing Table"),
    "gui.templock.smithing.tier_too_high": ("简易锻造台仅支持 T0–T1 模板", "The Crude Smithing Table only supports T0–T1 templates"),
    "gui.templock.smithing.no_recipe": ("没有匹配的配方", "No matching recipe"),
    "gui.templock.smithing.composite": ("合并为复合模板", "Merge into a composite template"),
    "itemGroup.templock": ("模板锁", "Templock"),
    "msg.templock.locked_action": ("未解锁动作：%s", "Locked: %s"),
    "msg.templock.locked_action.requires": ("（需装备：%s）", "(Requires: %s)"),
    "msg.templock.tier_locked": ("工具等级受限：无法挖掘 %s", "Tier Locked: Cannot mine %s"),
    "msg.templock.catalyst_only": ("该模板为催化材料，请在锻造台与 %s 配合使用", "Catalyst only. Combine with %s in a Smithing Table"),
    "msg.templock.not_equippable": ("该模板不可装备", "This template cannot be equipped"),
    "msg.templock.slot_locked": ("该槽位正在冷却", "This slot is on cooldown"),
    "msg.templock.combat_locked": ("战斗状态中，无法装卸模板", "In combat, slots are locked"),
    "msg.templock.slot_unavailable": ("该槽位尚未解锁", "This slot is not unlocked yet"),
    "msg.templock.expansion_order": ("请先使用更低阶的槽位扩容模板", "Use the lower-tier slot expansion template first"),
    "msg.templock.expansion_max": ("槽位已达上限", "Slots are already at the maximum"),
    "msg.templock.inventory_full": ("背包已满", "Inventory full"),
    "msg.templock.action_cooldown": ("操作冷却中（剩余 %s 秒）", "On cooldown (%s s left)"),
    "msg.templock.feature_disabled": ("该功能已被服务器禁用", "This feature is disabled on this server"),
    "msg.templock.reclaim_result": ("已补领 %s 枚易碎模板", "Reclaimed %s fragile templates"),
    "msg.templock.fragile": ("易碎：不可复制、不可合并、不可交易", "Fragile: cannot be duplicated, merged or traded"),
    "toast.templock.acquired.title": ("获得动作模板", "Template Acquired"),
    "toast.templock.stashed.title": ("模板已转入暂存", "Template Stashed"),
    "toast.templock.stashed.body": ("背包已满，请打开装配界面领取", "Inventory full. Claim in Loadout UI"),
    "toast.templock.expanded.title": ("槽位容量提升", "Slot Capacity Expanded"),
    "toast.templock.expanded.body": ("活跃动作槽位已扩充至 %s 格", "Active slots increased to %s"),
    "chat.templock.ultimate_forged": ("%s 锻造出了终局模板：%s！", "%s forged an Ultimate Template: %s!"),
    "chat.templock.emergency_reset": ("已重新发放易碎基础模板（冷却 %s 秒）。", "Reclaimed fragile starter templates (%s s cooldown)."),
    "tooltip.templock.action_template": ("动作锻造模板 · %s [T%s]", "Action Template · %s [T%s]"),
    "tooltip.templock.grants": ("授予权限：", "Grants Permissions:"),
    "tooltip.templock.applies_to": ("适用位置：", "Applies to:"),
    "tooltip.templock.action_slot": ("模板装配槽位", "Templock Action Slot"),
    "tooltip.templock.soulbound": ("（装备后灵魂绑定，死亡不掉落）", "(Soulbound while equipped)"),
    "tooltip.templock.catalyst": ("上位催化模板（不可直接装备）", "Upgrade Catalyst (Not Equippable)"),
    "tooltip.templock.catalyst.base": ("适用基底：", "Applies to:"),
    "tooltip.templock.catalyst.ingredient": ("所需材料：", "Ingredients:"),
    "tooltip.templock.catalyst.result": ("晋升产物：", "Produces:"),
    "tooltip.templock.expansion": ("一次性扩容消耗品", "Consumable Slot Upgrade"),
    "tooltip.templock.expansion.effect": ("效果：", "Effect:"),
    "tooltip.templock.expansion.use": ("右键使用，将活跃槽位上限由 %s 扩充至 %s", "Use to expand active slots: %s -> %s"),
    "tooltip.templock.material": ("模板合成材料", "Template crafting material"),
    "tooltip.templock.composite": ("复合动作模板 · %s [T%s]", "Composite Action Template · %s [T%s]"),
    "tooltip.templock.composite.hint": ("可继续与同域非终极模板合并", "Can be merged with other non-ultimate templates of the same domain"),
    "tooltip.templock.ultimate": ("终极形态：不可再合并", "Ultimate form: cannot be merged further"),
    "command.templock.unknown_template": ("未知模板：%s", "Unknown template: %s"),
    "command.templock.granted": ("已向 %s 发放模板：%s", "Gave %s the template %s"),
    "command.templock.list": ("模板列表（共 %s 项）：%s", "Templates (%s): %s"),
    "command.templock.status.header": ("%s 的模板锁状态：", "Templock status for %s:"),
    "command.templock.status.slots": ("已解锁槽位：%s / %s", "Unlocked slots: %s / %s"),
    "command.templock.status.slot": ("  #%s %s", "  #%s %s"),
    "command.templock.status.slot_empty": ("空", "empty"),
    "command.templock.status.permissions": ("当前权限：%s", "Active permissions: %s"),
    "command.templock.status.unlocked": ("已解锁模板：%s", "Unlocked templates: %s"),
    "command.templock.status.none": ("无", "none"),
    "command.templock.reset": ("已重置 %s 的模板锁状态并重新发放开局模板", "Reset Templock state for %s and reissued starter templates"),
    "command.templock.reloaded": ("已重载里程碑定义（共 %s 条）", "Reloaded milestone definitions (%s entries)"),
    "command.templock.reload_failed": ("重载里程碑定义失败，详见日志", "Failed to reload milestone definitions, see log"),
}

TIER_NAMES = {
    0: ("T0", "T0"),
    1: ("T1", "T1"),
    2: ("T2", "T2"),
    3: ("T3", "T3"),
    4: ("终局", "Endgame"),
}

# ---------------------------------------------------------------- 贴图绘制

GLYPHS = {
    "mobility": [
        "........",
        "...##...",
        "..####..",
        ".######.",
        "...##...",
        "...##...",
        "...##...",
        "........",
    ],
    "harvest": [
        ".####...",
        "#....#..",
        "#.....#.",
        "......#.",
        ".....#..",
        "....#...",
        "...#....",
        "........",
    ],
    "crafting": [
        "###.###.",
        "###.###.",
        "###.###.",
        "........",
        "###.###.",
        "###.###.",
        "###.###.",
        "........",
    ],
    "survival": [
        ".##..##.",
        "########",
        "########",
        "########",
        ".######.",
        "..####..",
        "...##...",
        "........",
    ],
    "social": [
        "..####..",
        ".##..##.",
        "##....##",
        "##....##",
        "##....##",
        "##....##",
        ".##..##.",
        "..####..",
    ],
    "catalyst": [
        "...##...",
        "..####..",
        ".######.",
        "########",
        "...##...",
        "...##...",
        "...##...",
        "........",
    ],
    "expansion": [
        "..####..",
        "..####..",
        "########",
        "########",
        "########",
        "########",
        "..####..",
        "..####..",
    ],
    "material": [
        "########",
        "#......#",
        "#......#",
        "#......#",
        "#......#",
        "#......#",
        "#......#",
        "########",
    ],
    "composite": [
        "####....",
        "####....",
        "#######.",
        "#######.",
        ".#######",
        "....####",
        "....####",
        "........",
    ],
}

FILL = {
    ("action", 0): ((176, 176, 176), (92, 92, 92), (40, 40, 40)),
    ("action", 1): ((240, 240, 240), (120, 120, 120), (40, 40, 40)),
    ("action", 2): ((240, 200, 60), (140, 100, 20), (50, 35, 10)),
    ("action", 3): ((220, 90, 220), (110, 40, 110), (250, 240, 250)),
    ("catalyst", 0): ((90, 220, 230), (30, 110, 120), (20, 50, 60)),
    ("catalyst", 1): ((90, 220, 230), (30, 110, 120), (20, 50, 60)),
    ("catalyst", 2): ((90, 220, 230), (30, 110, 120), (20, 50, 60)),
    ("catalyst", 3): ((90, 220, 230), (30, 110, 120), (20, 50, 60)),
    ("expansion", 1): ((245, 175, 45), (140, 90, 10), (60, 35, 5)),
    ("expansion", 2): ((245, 175, 45), (140, 90, 10), (60, 35, 5)),
    ("expansion", 3): ((245, 175, 45), (140, 90, 10), (60, 35, 5)),
    ("expansion", 4): ((245, 175, 45), (140, 90, 10), (60, 35, 5)),
    ("material", 1): ((160, 160, 170), (80, 80, 90), (40, 40, 50)),
    ("material", 2): ((160, 160, 170), (80, 80, 90), (40, 40, 50)),
    ("composite", 0): ((150, 120, 220), (70, 50, 120), (245, 240, 255)),
}


def blank_canvas():
    return [[(0, 0, 0, 0) for _ in range(16)] for _ in range(16)]


def draw_plate(canvas, fill, border, glyph_color, glyph):
    for y in range(1, 15):
        for x in range(1, 15):
            if x in (1, 14) and y in (1, 14):
                continue
            canvas[y][x] = border + (255,)
    for y in range(2, 14):
        for x in range(2, 14):
            canvas[y][x] = fill + (255,)
    for x in range(2, 14):
        canvas[2][x] = tuple(min(255, c + 30) for c in fill) + (255,)
        canvas[13][x] = tuple(max(0, c - 30) for c in fill) + (255,)
    for y in range(8):
        for x in range(8):
            if glyph[y][x] == "#":
                canvas[4 + y][4 + x] = glyph_color + (255,)


def write_png(path, canvas):
    raw = bytearray()
    for row in canvas:
        raw.append(0)
        for r, g, b, a in row:
            raw.extend((r, g, b, a))

    def chunk(tag, data):
        out = struct.pack(">I", len(data)) + tag + data
        return out + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", 16, 16, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(bytes(raw), 9))
    png += chunk(b"IEND", b"")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as handle:
        handle.write(png)


def plank_texture(seed, top=False):
    """生成木板风格的方块贴图。"""
    canvas = blank_canvas()
    base = (158, 122, 74)
    dark = (112, 84, 48)
    light = (182, 146, 96)
    for y in range(16):
        for x in range(16):
            shade = base
            if y % 4 == 3:
                shade = dark
            elif (x + (y // 4) * 5) % 16 == 0:
                shade = dark
            elif y % 4 == 0:
                shade = light
            canvas[y][x] = shade + (255,)
    if top:
        # 台面：中央刻出 2×2 网格，暗示这是工作面
        for i in range(3, 13):
            canvas[3][i] = dark + (255,)
            canvas[12][i] = dark + (255,)
            canvas[i][3] = dark + (255,)
            canvas[i][12] = dark + (255,)
        for i in range(4, 12):
            canvas[7][i] = (96, 70, 40, 255)
            canvas[8][i] = (96, 70, 40, 255)
            canvas[i][7] = (96, 70, 40, 255)
            canvas[i][8] = (96, 70, 40, 255)
    else:
        for y in range(0, 4):
            for x in range(0, 16):
                canvas[y][x] = (120, 90, 52, 255)
        for y in range(4, 16):
            canvas[y][0] = (96, 70, 40, 255)
            canvas[y][15] = (96, 70, 40, 255)
    return canvas


# ---------------------------------------------------------------- 生成

def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as handle:
        json.dump(data, handle, ensure_ascii=False, indent=2)
        handle.write("\n")


def generate_items():
    for key, kind, tier, domain, _zh, _en in ITEMS:
        fill, border, glyph_color = FILL[(kind, tier)]
        glyph_name = domain if kind == "action" else kind
        canvas = blank_canvas()
        draw_plate(canvas, fill, border, glyph_color, GLYPHS[glyph_name])
        write_png(os.path.join(ASSETS, "textures", "item", key + ".png"), canvas)
        write_json(
            os.path.join(ASSETS, "models", "item", key + ".json"),
            {
                "parent": "minecraft:item/generated",
                "textures": {"layer0": "templock:item/" + key},
            },
        )
        write_json(
            os.path.join(ASSETS, "items", key + ".json"),
            {"model": {"type": "minecraft:model", "model": "templock:item/" + key}},
        )


def generate_blocks():
    for key, _zh, _en in BLOCKS:
        write_png(os.path.join(ASSETS, "textures", "block", key + "_top.png"), plank_texture(1, top=True))
        write_png(os.path.join(ASSETS, "textures", "block", key + "_side.png"), plank_texture(2))
        write_png(os.path.join(ASSETS, "textures", "block", key + "_bottom.png"), plank_texture(3))
        write_json(
            os.path.join(ASSETS, "blockstates", key + ".json"),
            {"variants": {"": {"model": "templock:block/" + key}}},
        )
        write_json(
            os.path.join(ASSETS, "models", "block", key + ".json"),
            {
                "parent": "minecraft:block/cube",
                "textures": {
                    "down": "templock:block/" + key + "_bottom",
                    "east": "templock:block/" + key + "_side",
                    "north": "templock:block/" + key + "_side",
                    "particle": "templock:block/" + key + "_side",
                    "south": "templock:block/" + key + "_side",
                    "up": "templock:block/" + key + "_top",
                    "west": "templock:block/" + key + "_side",
                },
            },
        )
        write_json(
            os.path.join(ASSETS, "items", key + ".json"),
            {"model": {"type": "minecraft:model", "model": "templock:block/" + key}},
        )


def generate_lang():
    zh = {}
    en = {}
    for key, _kind, _tier, _domain, zh_name, en_name in ITEMS:
        zh["item.templock." + key] = zh_name
        en["item.templock." + key] = en_name
    for key, zh_name, en_name in BLOCKS:
        zh["block.templock." + key] = zh_name
        en["block.templock." + key] = en_name
    for domain, (zh_name, en_name) in DOMAINS.items():
        zh["domain.templock." + domain] = zh_name
        en["domain.templock." + domain] = en_name
    for domain, pid, zh_name, en_name in PERMISSIONS:
        zh["permission.templock." + domain + "." + pid] = zh_name
        en["permission.templock." + domain + "." + pid] = en_name
    for key, (zh_text, en_text) in UI.items():
        zh[key] = zh_text
        en[key] = en_text
    write_json(os.path.join(ASSETS, "lang", "zh_cn.json"), dict(sorted(zh.items())))
    write_json(os.path.join(ASSETS, "lang", "en_us.json"), dict(sorted(en.items())))


def main():
    generate_items()
    generate_blocks()
    generate_lang()
    print("items:", len(ITEMS), "permissions:", len(PERMISSIONS), "blocks:", len(BLOCKS))


if __name__ == "__main__":
    main()
