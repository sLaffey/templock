package dev.laffey.templock.permission;

import java.util.EnumSet;
import java.util.Set;

import dev.laffey.templock.action.ActionPermission;
import dev.laffey.templock.state.TemplockAttachments;
import dev.laffey.templock.state.TemplockState;
import dev.laffey.templock.template.TemplateStacks;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** 根据槽位内容计算玩家当前可用的权限集合。 */
public final class PermissionResolver {
	private PermissionResolver() {
	}

	/** 已解锁槽位中所有模板权限的并集。 */
	public static Set<ActionPermission> active(final TemplockState state) {
		EnumSet<ActionPermission> permissions = EnumSet.noneOf(ActionPermission.class);

		for (int index = 0; index < state.slotCount() && index < state.slots().size(); index++) {
			ItemStack stack = state.slot(index);

			if (!stack.isEmpty()) {
				permissions.addAll(TemplateStacks.permissions(stack));
			}
		}

		return permissions;
	}

	public static long mask(final TemplockState state) {
		return ActionPermission.toMask(active(state));
	}

	/** 创造模式与旁观模式不受模板限制。 */
	public static boolean bypass(final Player player) {
		return player.isCreative() || player.isSpectator();
	}

	public static boolean has(final Player player, final ActionPermission permission) {
		if (bypass(player)) {
			return true;
		}

		return (mask(TemplockAttachments.get(player)) & permission.mask()) != 0L;
	}

	public static boolean has(final TemplockState state, final ActionPermission permission) {
		return (mask(state) & permission.mask()) != 0L;
	}
}
