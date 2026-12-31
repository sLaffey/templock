package dev.laffey.templock.template;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.laffey.templock.Templock;
import dev.laffey.templock.action.ActionDomain;
import dev.laffey.templock.action.ActionPermission;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.core.registries.BuiltInRegistries;
import org.jspecify.annotations.Nullable;

/** 全部具名模板的定义表。复合模板不在此列，其内容由数据组件承载。 */
public final class TemplateRegistry {
	private static final Map<Identifier, TemplateDefinition> DEFINITIONS = new LinkedHashMap<>();

	private static final List<String> STARTER_PATHS = List.of(
			"yaw_look_action_template",
			"pitch_look_action_template",
			"move_forward_action_template",
			"bare_hand_action_template"
	);

	static {
		// 感知与机动域
		action("yaw_look_action_template", TemplateTier.T0, ActionDomain.MOBILITY, false,
				ActionPermission.LOOK_YAW);
		action("pitch_look_action_template", TemplateTier.T0, ActionDomain.MOBILITY, false,
				ActionPermission.LOOK_PITCH);
		action("move_forward_action_template", TemplateTier.T0, ActionDomain.MOBILITY, false,
				ActionPermission.MOVE_FORWARD);
		action("move_strafe_action_template", TemplateTier.T1, ActionDomain.MOBILITY, false,
				ActionPermission.MOVE_LEFT, ActionPermission.MOVE_RIGHT, ActionPermission.MOVE_BACKWARD);
		action("jump_action_template", TemplateTier.T1, ActionDomain.MOBILITY, false,
				ActionPermission.JUMP);
		action("sneak_action_template", TemplateTier.T1, ActionDomain.MOBILITY, false,
				ActionPermission.SNEAK);
		action("free_look_action_template", TemplateTier.T1, ActionDomain.MOBILITY, true,
				ActionPermission.LOOK_YAW, ActionPermission.LOOK_PITCH);
		action("planar_move_action_template", TemplateTier.T1, ActionDomain.MOBILITY, false,
				ActionPermission.MOVE_FORWARD, ActionPermission.MOVE_LEFT,
				ActionPermission.MOVE_RIGHT, ActionPermission.MOVE_BACKWARD);
		action("vertical_move_action_template", TemplateTier.T2, ActionDomain.MOBILITY, false,
				ActionPermission.JUMP, ActionPermission.SNEAK);
		action("swift_move_action_template", TemplateTier.T2, ActionDomain.MOBILITY, true,
				ActionPermission.MOVE_FORWARD, ActionPermission.MOVE_LEFT, ActionPermission.MOVE_RIGHT,
				ActionPermission.MOVE_BACKWARD, ActionPermission.SPRINT);
		action("amphibious_move_action_template", TemplateTier.T3, ActionDomain.MOBILITY, true,
				ActionPermission.JUMP, ActionPermission.SNEAK, ActionPermission.SWIM);
		action("aerial_move_action_template", TemplateTier.T3, ActionDomain.MOBILITY, true,
				ActionPermission.ELYTRA, ActionPermission.FIREWORK_BOOST);

		// 采集与建造域
		action("bare_hand_action_template", TemplateTier.T0, ActionDomain.HARVEST, false,
				ActionPermission.BREAK_BARE_HAND);
		action("place_block_action_template", TemplateTier.T1, ActionDomain.HARVEST, false,
				ActionPermission.PLACE_BLOCK);
		action("pickaxe_action_template", TemplateTier.T1, ActionDomain.HARVEST, false,
				ActionPermission.TOOL_PICKAXE_LOW);
		action("axe_action_template", TemplateTier.T1, ActionDomain.HARVEST, false,
				ActionPermission.TOOL_AXE_LOW);
		action("shovel_hoe_action_template", TemplateTier.T1, ActionDomain.HARVEST, false,
				ActionPermission.TOOL_SHOVEL_HOE_LOW);
		action("all_tools_action_template", TemplateTier.T2, ActionDomain.HARVEST, false,
				ActionPermission.BREAK_BARE_HAND, ActionPermission.TOOL_PICKAXE_LOW,
				ActionPermission.TOOL_AXE_LOW, ActionPermission.TOOL_SHOVEL_HOE_LOW,
				ActionPermission.TOOL_ALL_IRON);
		action("precision_build_action_template", TemplateTier.T2, ActionDomain.HARVEST, true,
				ActionPermission.PLACE_BLOCK, ActionPermission.USE_BLOCK_ITEMS);
		action("master_excavation_action_template", TemplateTier.T3, ActionDomain.HARVEST, true,
				ActionPermission.BREAK_BARE_HAND, ActionPermission.TOOL_PICKAXE_LOW,
				ActionPermission.TOOL_AXE_LOW, ActionPermission.TOOL_SHOVEL_HOE_LOW,
				ActionPermission.TOOL_ALL_IRON, ActionPermission.TOOL_ALL_DIAMOND);

		// 合成与加工域
		action("craft_2x2_action_template", TemplateTier.T0, ActionDomain.CRAFTING, false,
				ActionPermission.CRAFT_2X2);
		action("craft_3x3_action_template", TemplateTier.T1, ActionDomain.CRAFTING, false,
				ActionPermission.CRAFT_2X2, ActionPermission.CRAFT_3X3);
		action("container_action_template", TemplateTier.T1, ActionDomain.CRAFTING, false,
				ActionPermission.USE_CONTAINER);
		action("smelting_action_template", TemplateTier.T1, ActionDomain.CRAFTING, false,
				ActionPermission.USE_FURNACE);
		action("storage_process_action_template", TemplateTier.T2, ActionDomain.CRAFTING, true,
				ActionPermission.USE_CONTAINER, ActionPermission.USE_FURNACE,
				ActionPermission.USE_WORKSTATION_BLOCK);
		action("arcane_craft_action_template", TemplateTier.T3, ActionDomain.CRAFTING, true,
				ActionPermission.CRAFT_2X2, ActionPermission.CRAFT_3X3, ActionPermission.USE_ARCANE);

		// 生存与战斗域
		action("consume_action_template", TemplateTier.T1, ActionDomain.SURVIVAL, false,
				ActionPermission.CONSUME);
		action("sleep_action_template", TemplateTier.T1, ActionDomain.SURVIVAL, false,
				ActionPermission.SLEEP);
		action("melee_action_template", TemplateTier.T1, ActionDomain.SURVIVAL, false,
				ActionPermission.MELEE);
		action("vital_sustenance_action_template", TemplateTier.T2, ActionDomain.SURVIVAL, true,
				ActionPermission.CONSUME, ActionPermission.SLEEP);
		action("defense_offhand_action_template", TemplateTier.T2, ActionDomain.SURVIVAL, false,
				ActionPermission.ARMOR_OFFHAND_SHIELD);
		action("ranged_action_template", TemplateTier.T2, ActionDomain.SURVIVAL, false,
				ActionPermission.RANGED);
		action("full_combat_action_template", TemplateTier.T3, ActionDomain.SURVIVAL, true,
				ActionPermission.MELEE, ActionPermission.ARMOR_OFFHAND_SHIELD, ActionPermission.RANGED);

		// 社交与维度域
		action("entity_interact_action_template", TemplateTier.T2, ActionDomain.SOCIAL, true,
				ActionPermission.ENTITY_INTERACT);
		action("nether_transit_action_template", TemplateTier.T2, ActionDomain.SOCIAL, false,
				ActionPermission.NETHER_PORTAL);
		action("end_transit_action_template", TemplateTier.T3, ActionDomain.SOCIAL, false,
				ActionPermission.END_PORTAL);
		action("dimensional_transit_action_template", TemplateTier.T3, ActionDomain.SOCIAL, true,
				ActionPermission.NETHER_PORTAL, ActionPermission.END_PORTAL,
				ActionPermission.USE_RESPAWN_ANCHOR);

		// 升级催化模板
		catalyst("workbench_upgrade_template", TemplateTier.T1, ActionDomain.CRAFTING,
				"craft_2x2_action_template", List.of("minecraft:oak_planks"), "craft_3x3_action_template");
		catalyst("sprint_upgrade_template", TemplateTier.T2, ActionDomain.MOBILITY,
				"planar_move_action_template", List.of("minecraft:sugar"), "swift_move_action_template");
		catalyst("swim_upgrade_template", TemplateTier.T3, ActionDomain.MOBILITY,
				"vertical_move_action_template", List.of("minecraft:cod", "minecraft:kelp"),
				"amphibious_move_action_template");
		catalyst("environment_upgrade_template", TemplateTier.T2, ActionDomain.HARVEST,
				"place_block_action_template", List.of("minecraft:redstone"), "precision_build_action_template");
		catalyst("high_tier_material_upgrade_template", TemplateTier.T3, ActionDomain.HARVEST,
				"all_tools_action_template", List.of("minecraft:diamond"), "master_excavation_action_template");
		catalyst("arcane_upgrade_template", TemplateTier.T3, ActionDomain.CRAFTING,
				"craft_3x3_action_template", List.of("minecraft:lapis_lazuli"), "arcane_craft_action_template");

		// 槽位扩容模板与合成材料
		material("blank_slot_expansion_template", TemplateTier.T1);
		material("blank_core", TemplateTier.T2);
		expansion("slot_expansion_iron_template", TemplateTier.T1, 4, 5);
		expansion("slot_expansion_diamond_template", TemplateTier.T2, 5, 6);
		expansion("slot_expansion_nether_template", TemplateTier.T3, 6, 7);
		expansion("slot_expansion_end_template", TemplateTier.T3, 7, 8);
	}

	private TemplateRegistry() {
	}

	private static Identifier id(final String path) {
		return Identifier.fromNamespaceAndPath(Templock.MOD_ID, path);
	}

	private static void action(final String path, final TemplateTier tier, final ActionDomain domain,
			final boolean ultimate, final ActionPermission... permissions) {
		put(new TemplateDefinition(id(path), TemplateKind.ACTION, tier, domain,
				Set.of(permissions), ultimate, null, 0, 0));
	}

	private static void catalyst(final String path, final TemplateTier tier, final ActionDomain domain,
			final String base, final List<String> ingredients, final String result) {
		List<Identifier> ingredientIds = new ArrayList<>();

		for (String ingredient : ingredients) {
			ingredientIds.add(Identifier.parse(ingredient));
		}

		put(new TemplateDefinition(id(path), TemplateKind.CATALYST, tier, domain, Set.of(), false,
				new TemplateDefinition.CatalystInfo(id(base), List.copyOf(ingredientIds), id(result)), 0, 0));
	}

	private static void material(final String path, final TemplateTier tier) {
		put(new TemplateDefinition(id(path), TemplateKind.MATERIAL, tier, null, Set.of(), false, null, 0, 0));
	}

	private static void expansion(final String path, final TemplateTier tier, final int from, final int to) {
		put(new TemplateDefinition(id(path), TemplateKind.EXPANSION, tier, null, Set.of(), false, null, from, to));
	}

	private static void put(final TemplateDefinition definition) {
		DEFINITIONS.put(definition.id(), definition);
	}

	public static Collection<TemplateDefinition> definitions() {
		return List.copyOf(DEFINITIONS.values());
	}

	public static @Nullable TemplateDefinition byId(final Identifier identifier) {
		return DEFINITIONS.get(identifier);
	}

	public static @Nullable TemplateDefinition byPath(final String path) {
		return DEFINITIONS.get(id(path));
	}

	public static @Nullable TemplateDefinition byItem(final Item item) {
		Identifier key = BuiltInRegistries.ITEM.getKey(item);
		return key == null ? null : DEFINITIONS.get(key);
	}

	/** 授予指定权限的具名动作模板，优先返回阶位最低、权限集合最小的一个。 */
	public static @Nullable TemplateDefinition granting(final ActionPermission permission) {
		TemplateDefinition best = null;

		for (TemplateDefinition definition : DEFINITIONS.values()) {
			if (definition.kind() != TemplateKind.ACTION || !definition.permissions().contains(permission)) {
				continue;
			}

			if (best == null
					|| definition.tier().level() < best.tier().level()
					|| (definition.tier().level() == best.tier().level()
							&& definition.permissions().size() < best.permissions().size())) {
				best = definition;
			}
		}

		return best;
	}

	/** 开局预装的四枚模板。 */
	public static List<TemplateDefinition> starters() {
		List<TemplateDefinition> starters = new ArrayList<>();

		for (String path : STARTER_PATHS) {
			TemplateDefinition definition = byPath(path);

			if (definition == null) {
				throw new IllegalStateException("Missing starter template definition: " + path);
			}

			starters.add(definition);
		}

		return List.copyOf(starters);
	}
}
