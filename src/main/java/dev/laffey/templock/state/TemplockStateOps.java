package dev.laffey.templock.state;

import java.util.ArrayList;
import java.util.List;

import dev.laffey.templock.config.TemplockConfig;
import dev.laffey.templock.net.TemplockFeedback;
import dev.laffey.templock.template.TemplateDefinition;
import dev.laffey.templock.template.TemplateKind;
import dev.laffey.templock.template.TemplateRegistry;
import dev.laffey.templock.template.TemplateStacks;
import dev.laffey.templock.template.TemplockItems;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** 对玩家状态的服务端操作。所有方法都在服务端线程调用。 */
public final class TemplockStateOps {
	private TemplockStateOps() {
	}

	public static long now(final Player player) {
		return player.level().getGameTime();
	}

	/** 首次进入世界时发放并预装四枚开局模板。 */
	public static void ensureStarterTemplates(final ServerPlayer player) {
		TemplockState state = TemplockAttachments.get(player);

		if (state.starterGranted()) {
			return;
		}

		List<TemplateDefinition> starters = TemplateRegistry.starters();
		TemplockState next = state;

		for (int index = 0; index < starters.size(); index++) {
			ItemStack stack = TemplockItems.stack(starters.get(index).id());

			if (next.slot(index).isEmpty()) {
				next = next.withSlot(index, stack, 0L);
			} else {
				give(player, stack, false);
			}
		}

		TemplockAttachments.set(player, next.withStarterGranted(true).withSyncedGameTime(now(player)));
	}

	/** 记录模板已解锁，供补领使用。 */
	public static void unlock(final ServerPlayer player, final String path) {
		TemplockAttachments.update(player, state -> state.withUnlocked(path).withSyncedGameTime(now(player)));
	}

	/**
	 * 发放一枚模板：优先进入背包，背包已满时写入待领取缓存。
	 *
	 * @param announce 是否弹出"获得动作模板"提示
	 */
	public static void grant(final ServerPlayer player, final ItemStack stack, final boolean announce) {
		TemplateDefinition definition = TemplateStacks.definition(stack);

		if (definition != null) {
			unlock(player, definition.id().getPath());
		}

		give(player, stack, announce);
	}

	private static void give(final ServerPlayer player, final ItemStack stack, final boolean announce) {
		ItemStack copy = stack.copy();

		if (player.getInventory().add(copy)) {
			if (announce) {
				TemplockFeedback.toastAcquired(player, stack);
			}

			return;
		}

		TemplockAttachments.update(player, state -> {
			List<ItemStack> pending = new ArrayList<>(state.pending());
			pending.add(stack.copy());
			return state.withPending(pending).withSyncedGameTime(now(player));
		});

		TemplockFeedback.toastStashed(player, stack);
	}

	/** 受到敌对伤害后进入战斗锁定。 */
	public static void markCombat(final ServerPlayer player) {
		long until = now(player) + TemplockConfig.get().combatLockTicks;
		TemplockAttachments.update(player, state -> state.withCombatLockUntil(until).withSyncedGameTime(now(player)));
	}

	public static boolean inCombat(final Player player, final TemplockState state) {
		return now(player) < state.combatLockUntil();
	}

	public static boolean slotCoolingDown(final Player player, final TemplockState state, final int index) {
		return now(player) < state.slotCooldownUntil(index);
	}

	/** 槽位是否允许装卸。 */
	public static boolean canModifySlot(final Player player, final TemplockState state, final int index) {
		return index >= 0
				&& index < state.slotCount()
				&& !inCombat(player, state)
				&& !slotCoolingDown(player, state, index);
	}

	public static boolean canPlaceInSlot(final Player player, final TemplockState state, final int index,
			final ItemStack stack) {
		return canModifySlot(player, state, index) && TemplateStacks.isActionTemplate(stack);
	}

	/** 使用槽位扩容模板。 */
	public static boolean tryExpand(final ServerPlayer player, final ItemStack stack) {
		TemplateDefinition definition = TemplateStacks.definition(stack);

		if (definition == null || definition.kind() != TemplateKind.EXPANSION) {
			return false;
		}

		TemplockState state = TemplockAttachments.get(player);
		int max = TemplockConfig.get().maxSlotCount;

		if (state.slotCount() >= max || definition.expansionTo() > max) {
			TemplockFeedback.message(player, "msg.templock.expansion_max");
			return false;
		}

		if (state.slotCount() != definition.expansionFrom()) {
			TemplockFeedback.message(player, "msg.templock.expansion_order");
			return false;
		}

		TemplockAttachments.update(player, current -> current
				.withSlotCount(definition.expansionTo())
				.withSyncedGameTime(now(player)));

		stack.shrink(1);
		TemplockFeedback.toastExpanded(player, definition.expansionTo());
		player.level().playSound(null, player, SoundEvents.SMITHING_TABLE_USE, SoundSource.PLAYERS, 1.0F, 1.0F);
		player.level().playSound(null, player, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.0F);
		return true;
	}

	/** 领取待领取缓存中的一枚模板。 */
	public static boolean claimPending(final ServerPlayer player, final int index) {
		TemplockState state = TemplockAttachments.get(player);

		if (index < 0 || index >= state.pending().size()) {
			return false;
		}

		ItemStack stack = state.pending().get(index);

		if (!player.getInventory().add(stack.copy())) {
			TemplockFeedback.message(player, "msg.templock.inventory_full");
			return false;
		}

		List<ItemStack> pending = new ArrayList<>(state.pending());
		pending.remove(index);
		TemplockAttachments.set(player, state.withPending(pending).withSyncedGameTime(now(player)));
		return true;
	}

	/** 应急重置：发放四枚易碎的开局模板。 */
	public static boolean resetStarters(final ServerPlayer player) {
		TemplockConfig config = TemplockConfig.get();

		if (!config.allowEmergencyReset) {
			return false;
		}

		TemplockState state = TemplockAttachments.get(player);

		if (now(player) < state.resetCooldownUntil()) {
			return false;
		}

		long until = now(player) + config.emergencyResetCooldownTicks;
		TemplockAttachments.set(player, state.withResetCooldownUntil(until).withSyncedGameTime(now(player)));

		for (TemplateDefinition starter : TemplateRegistry.starters()) {
			give(player, TemplateStacks.markFragile(TemplockItems.stack(starter.id())), false);
		}

		TemplockFeedback.chat(player, Component.translatable("chat.templock.emergency_reset",
				config.emergencyResetCooldownTicks / 20));
		return true;
	}

	/** 补领已解锁但当前未拥有的模板，发放易碎版本。返回发放数量。 */
	public static int reclaimUnlocked(final ServerPlayer player) {
		TemplockConfig config = TemplockConfig.get();

		if (!config.allowMilestoneReclaim) {
			return 0;
		}

		TemplockState state = TemplockAttachments.get(player);

		if (now(player) < state.reclaimCooldownUntil()) {
			return 0;
		}

		int granted = 0;

		for (String path : state.unlocked()) {
			if (owns(player, state, path)) {
				continue;
			}

			TemplateDefinition definition = TemplateRegistry.byPath(path);

			if (definition == null) {
				continue;
			}

			give(player, TemplateStacks.markFragile(TemplockItems.stack(definition.id())), false);
			granted++;
		}

		if (granted > 0) {
			long until = now(player) + config.milestoneReclaimCooldownTicks;
			TemplockAttachments.update(player,
					current -> current.withReclaimCooldownUntil(until).withSyncedGameTime(now(player)));
		}

		return granted;
	}

	/** 玩家是否已拥有某枚具名模板（槽位、背包或待领取缓存）。 */
	public static boolean owns(final Player player, final TemplockState state, final String path) {
		TemplateDefinition definition = TemplateRegistry.byPath(path);

		if (definition == null) {
			return false;
		}

		Item item = TemplockItems.item(definition.id());

		if (item == null) {
			return false;
		}

		for (ItemStack stack : state.slots()) {
			if (stack.getItem() == item) {
				return true;
			}
		}

		for (ItemStack stack : state.pending()) {
			if (stack.getItem() == item) {
				return true;
			}
		}

		for (int index = 0; index < player.getInventory().getContainerSize(); index++) {
			if (player.getInventory().getItem(index).getItem() == item) {
				return true;
			}
		}

		return false;
	}
}
