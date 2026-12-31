package dev.laffey.templock.loot;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.laffey.templock.Templock;
import dev.laffey.templock.template.TemplockItems;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableSource;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

/** 战利品表注入：只按战利品表 ID 修改原版表，整合包覆盖这些表时注入依然生效。 */
public final class TemplockLoot {
	private static final Map<String, List<Entry>> INJECTIONS = new LinkedHashMap<>();

	static {
		// 村庄各类房屋：疾跑升级催化 + 生物交互模板
		List<Entry> village = List.of(
				entry("sprint_upgrade_template", 0.25F),
				entry("entity_interact_action_template", 0.20F));
		for (String house : List.of(
				"village_armorer", "village_butcher", "village_cartographer", "village_desert_house",
				"village_fisher", "village_fletcher", "village_mason", "village_plains_house",
				"village_savanna_house", "village_shepherd", "village_snowy_house", "village_taiga_house",
				"village_tannery", "village_temple", "village_toolsmith", "village_weaponsmith")) {
			INJECTIONS.put("chests/village/" + house, village);
		}

		// 地牢（刷怪笼房间）
		INJECTIONS.put("chests/simple_dungeon", List.of(
				entry("sprint_upgrade_template", 0.15F),
				entry("blank_core", 0.20F)));

		// 沙漠神殿
		INJECTIONS.put("chests/desert_pyramid", List.of(
				entry("ranged_action_template", 0.15F),
				entry("environment_upgrade_template", 0.25F)));

		// 丛林神庙等地表遗迹
		INJECTIONS.put("chests/jungle_temple", List.of(entry("environment_upgrade_template", 0.25F)));
		INJECTIONS.put("chests/pillager_outpost", List.of(entry("environment_upgrade_template", 0.20F)));

		// 废弃矿井
		INJECTIONS.put("chests/abandoned_mineshaft", List.of(
				entry("high_tier_material_upgrade_template", 0.15F),
				entry("blank_core", 0.20F)));

		// 沉船与海底废墟
		INJECTIONS.put("chests/shipwreck_treasure", List.of(entry("swim_upgrade_template", 0.25F)));
		INJECTIONS.put("chests/shipwreck_supply", List.of(entry("swim_upgrade_template", 0.15F)));
		INJECTIONS.put("chests/shipwreck_map", List.of(entry("swim_upgrade_template", 0.10F)));
		INJECTIONS.put("chests/underwater_ruin_big", List.of(entry("swim_upgrade_template", 0.25F)));
		INJECTIONS.put("chests/underwater_ruin_small", List.of(entry("swim_upgrade_template", 0.15F)));

		// 要塞（原版没有女巫小屋宝箱表）
		INJECTIONS.put("chests/stronghold_corridor", List.of(entry("arcane_upgrade_template", 0.15F)));
		INJECTIONS.put("chests/stronghold_crossing", List.of(entry("arcane_upgrade_template", 0.15F)));
		INJECTIONS.put("chests/stronghold_library", List.of(entry("arcane_upgrade_template", 0.25F)));

		// 废弃传送门：下界通行模板必定产出（独立 rolls=1 池）
		INJECTIONS.put("chests/ruined_portal", List.of(entry("nether_transit_action_template", 1.0F)));

		// 下界要塞与猪灵堡垒
		List<Entry> nether = List.of(
				entry("end_transit_action_template", 0.15F),
				entry("blank_core", 0.20F),
				entry("arcane_upgrade_template", 0.20F));
		INJECTIONS.put("chests/nether_bridge", nether);
		INJECTIONS.put("chests/bastion_bridge", nether);
		INJECTIONS.put("chests/bastion_hoglin_stable", nether);
		INJECTIONS.put("chests/bastion_other", List.of(
				entry("end_transit_action_template", 0.15F),
				entry("blank_core", 0.20F),
				entry("arcane_upgrade_template", 0.25F)));
		INJECTIONS.put("chests/bastion_treasure", List.of(
				entry("end_transit_action_template", 0.30F),
				entry("blank_core", 0.30F),
				entry("arcane_upgrade_template", 0.30F)));

		// 末地城（末地船宝箱共用这张表，无法单独区分）
		INJECTIONS.put("chests/end_city_treasure", List.of(
				entry("blank_core", 0.20F),
				entry("aerial_move_action_template", 0.10F)));

		// 远古城市
		INJECTIONS.put("chests/ancient_city", List.of(entry("blank_core", 0.20F)));
		INJECTIONS.put("chests/ancient_city_ice_box", List.of(entry("blank_core", 0.20F)));
	}

	private TemplockLoot() {
	}

	public static void register() {
		LootTableEvents.MODIFY.register(TemplockLoot::modifyLootTable);
	}

	private static Entry entry(final String path, final float chance) {
		return new Entry(Identifier.fromNamespaceAndPath(Templock.MOD_ID, path), chance);
	}

	private static void modifyLootTable(final ResourceKey<LootTable> key, final LootTable.Builder builder,
			final LootTableSource source, final HolderLookup.Provider registries) {
		Identifier location = key.identifier();

		if (!"minecraft".equals(location.getNamespace())) {
			return;
		}

		List<Entry> entries = INJECTIONS.get(location.getPath());

		if (entries == null) {
			return;
		}

		for (Entry entry : entries) {
			Item item = TemplockItems.item(entry.item());

			if (item == null) {
				Templock.LOGGER.warn("Skipping loot injection {} into {}: unknown item", entry.item(), location);
				continue;
			}

			LootPool.Builder pool = LootPool.lootPool()
					.setRolls(ContextIntProviders.exactly(1))
					.add(LootItem.lootTableItem(item));

			if (entry.chance() < 1.0F) {
				pool.when(LootItemRandomChanceCondition.randomChance(entry.chance()));
			}

			builder.withPool(pool);
		}
	}

	private record Entry(Identifier item, float chance) {
	}
}
