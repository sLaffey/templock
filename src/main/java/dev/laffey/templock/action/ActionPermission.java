package dev.laffey.templock.action;

import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.mojang.serialization.Codec;
import dev.laffey.templock.Templock;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;

/**
 * 原子权限。玩家可执行的动作被抽象为这些权限，模板映射到权限集合。
 * 权限总数不超过 64，因此可以用一个 long 位掩码表示任意权限集合。
 */
public enum ActionPermission implements StringRepresentable {
	LOOK_YAW(ActionDomain.MOBILITY, "look_yaw"),
	LOOK_PITCH(ActionDomain.MOBILITY, "look_pitch"),
	MOVE_FORWARD(ActionDomain.MOBILITY, "move_forward"),
	MOVE_LEFT(ActionDomain.MOBILITY, "move_left"),
	MOVE_RIGHT(ActionDomain.MOBILITY, "move_right"),
	MOVE_BACKWARD(ActionDomain.MOBILITY, "move_backward"),
	JUMP(ActionDomain.MOBILITY, "jump"),
	SNEAK(ActionDomain.MOBILITY, "sneak"),
	SPRINT(ActionDomain.MOBILITY, "sprint"),
	SWIM(ActionDomain.MOBILITY, "swim"),
	ELYTRA(ActionDomain.MOBILITY, "elytra"),
	FIREWORK_BOOST(ActionDomain.MOBILITY, "firework_boost"),

	BREAK_BARE_HAND(ActionDomain.HARVEST, "break_bare_hand"),
	PLACE_BLOCK(ActionDomain.HARVEST, "place_block"),
	TOOL_PICKAXE_LOW(ActionDomain.HARVEST, "tool_pickaxe_low"),
	TOOL_AXE_LOW(ActionDomain.HARVEST, "tool_axe_low"),
	TOOL_SHOVEL_HOE_LOW(ActionDomain.HARVEST, "tool_shovel_hoe_low"),
	TOOL_ALL_IRON(ActionDomain.HARVEST, "tool_all_iron"),
	TOOL_ALL_DIAMOND(ActionDomain.HARVEST, "tool_all_diamond"),
	USE_BLOCK_ITEMS(ActionDomain.HARVEST, "use_block_items"),

	CRAFT_2X2(ActionDomain.CRAFTING, "craft_2x2"),
	CRAFT_3X3(ActionDomain.CRAFTING, "craft_3x3"),
	USE_CONTAINER(ActionDomain.CRAFTING, "use_container"),
	USE_FURNACE(ActionDomain.CRAFTING, "use_furnace"),
	USE_WORKSTATION_BLOCK(ActionDomain.CRAFTING, "use_workstation_block"),
	USE_ARCANE(ActionDomain.CRAFTING, "use_arcane"),

	CONSUME(ActionDomain.SURVIVAL, "consume"),
	SLEEP(ActionDomain.SURVIVAL, "sleep"),
	MELEE(ActionDomain.SURVIVAL, "melee"),
	ARMOR_OFFHAND_SHIELD(ActionDomain.SURVIVAL, "armor_offhand_shield"),
	RANGED(ActionDomain.SURVIVAL, "ranged"),

	ENTITY_INTERACT(ActionDomain.SOCIAL, "entity_interact"),
	NETHER_PORTAL(ActionDomain.SOCIAL, "nether_portal"),
	END_PORTAL(ActionDomain.SOCIAL, "end_portal"),
	USE_RESPAWN_ANCHOR(ActionDomain.SOCIAL, "use_respawn_anchor");

	public static final List<ActionPermission> ALL = List.of(values());

	public static final Codec<ActionPermission> CODEC = Identifier.CODEC.xmap(
			ActionPermission::byIdentifier,
			ActionPermission::identifier
	);

	private final ActionDomain domain;
	private final String id;
	private final int bit;

	ActionPermission(final ActionDomain domain, final String id) {
		this.domain = domain;
		this.id = id;
		this.bit = ordinal();
	}

	public ActionDomain domain() {
		return this.domain;
	}

	public String id() {
		return this.id;
	}

	/** 形如 {@code templock:action/mobility/move_forward}。 */
	public Identifier identifier() {
		return Identifier.fromNamespaceAndPath(Templock.MOD_ID, "action/" + this.domain.id() + "/" + this.id);
	}

	public String translationKey() {
		return "permission.templock." + this.domain.id() + "." + this.id;
	}

	public int bit() {
		return this.bit;
	}

	public long mask() {
		return 1L << this.bit;
	}

	@Override
	public String getSerializedName() {
		return this.domain.id() + "/" + this.id;
	}

	public static ActionPermission byIdentifier(final Identifier identifier) {
		String[] parts = identifier.getPath().split("/");

		if (parts.length != 3 || !parts[0].equals("action")) {
			throw new IllegalArgumentException("Not a templock action permission: " + identifier);
		}

		ActionDomain domain = ActionDomain.byId(parts[1]);

		if (domain == null) {
			throw new IllegalArgumentException("Unknown templock action domain: " + identifier);
		}

		for (ActionPermission permission : values()) {
			if (permission.domain == domain && permission.id.equals(parts[2])) {
				return permission;
			}
		}

		throw new IllegalArgumentException("Unknown templock action permission: " + identifier);
	}

	public static long toMask(final Collection<ActionPermission> permissions) {
		long mask = 0L;

		for (ActionPermission permission : permissions) {
			mask |= permission.mask();
		}

		return mask;
	}

	public static Set<ActionPermission> fromMask(final long mask) {
		EnumSet<ActionPermission> permissions = EnumSet.noneOf(ActionPermission.class);

		for (ActionPermission permission : values()) {
			if ((mask & permission.mask()) != 0L) {
				permissions.add(permission);
			}
		}

		return permissions;
	}
}
