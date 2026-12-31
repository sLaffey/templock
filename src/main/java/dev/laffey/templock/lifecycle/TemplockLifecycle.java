package dev.laffey.templock.lifecycle;

import dev.laffey.templock.config.TemplockConfig;
import dev.laffey.templock.milestone.TemplockMilestones;
import dev.laffey.templock.net.TemplockFeedback;
import dev.laffey.templock.state.TemplockAttachments;
import dev.laffey.templock.state.TemplockState;
import dev.laffey.templock.state.TemplockStateOps;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * 玩家生命周期相关的服务端逻辑：登录发放开局模板、战斗锁定、饥饿保护、
 * 死亡处理、掉落物保护。
 *
 * <p>由第二轮服务端线填充实现，入口固定为 {@link #register()}。
 */
public final class TemplockLifecycle {
	private TemplockLifecycle() {
	}

	public static void register() {
		MilestoneProgress.register();

		ServerPlayerEvents.JOIN.register(TemplockLifecycle::onJoin);
		ServerPlayerEvents.LEAVE.register(TemplockLifecycle::onLeave);
		ServerLivingEntityEvents.AFTER_DAMAGE.register(TemplockLifecycle::afterDamage);
		ServerPlayerEvents.COPY_FROM.register(TemplockLifecycle::copyFrom);
		ServerPlayerEvents.AFTER_RESPAWN.register(TemplockLifecycle::afterRespawn);
	}

	private static void onJoin(final ServerPlayer player) {
		TemplockStateOps.ensureStarterTemplates(player);
		// Fabric 的附件同步在 JOIN 阶段会以 fabric_computeInitialSyncChanges 下发初始快照；
		// setAttached 只在值确实变化时发包，因此对已有状态这是幂等的防御性写回。
		TemplockAttachments.set(player, TemplockAttachments.get(player));
	}

	private static void onLeave(final ServerPlayer player) {
		TemplockFeedback.forget(player.getUUID());
		TemplockMilestones.onPlayerLeave(player.getUUID());
	}

	private static void afterDamage(final LivingEntity victim, final DamageSource source, final float dealt,
			final float taken, final boolean blocked) {
		if (!(victim instanceof ServerPlayer player)) {
			return;
		}

		Entity attacker = source.getEntity();

		if (attacker == null || attacker == player || !(attacker instanceof LivingEntity)) {
			return;
		}

		TemplockStateOps.markCombat(player);
	}

	private static void copyFrom(final ServerPlayer oldPlayer, final ServerPlayer newPlayer, final boolean alive) {
		TemplockState state = TemplockAttachments.get(oldPlayer);
		TemplockState next = state.withCombatLockUntil(0L);

		if (!alive && !TemplockConfig.get().keepEquippedOnDeath) {
			ServerLevel level = oldPlayer.level();
			boolean keepInventory = level.getGameRules().get(GameRules.KEEP_INVENTORY);

			if (!keepInventory) {
				for (int index = 0; index < state.slotCount() && index < state.slots().size(); index++) {
					ItemStack stack = state.slot(index);

					if (stack.isEmpty()) {
						continue;
					}

					ItemEntity drop = new ItemEntity(level, oldPlayer.getX(), oldPlayer.getY(), oldPlayer.getZ(),
							stack.copy());
					drop.setDefaultPickUpDelay();
					level.addFreshEntity(drop);
					next = next.withSlot(index, ItemStack.EMPTY, 0L);
				}
			}
		}

		// Fabric 的 copyOnDeath 附件转交发生在 AFTER_RESPAWN，从旧玩家读取附件；
		// 因此这里先写回旧玩家（清空槽位与战斗锁定），保证转交给新玩家的是处理后的状态。
		TemplockAttachments.set(oldPlayer, next);
	}

	private static void afterRespawn(final ServerPlayer oldPlayer, final ServerPlayer newPlayer,
			final boolean alive) {
		TemplockState state = TemplockAttachments.get(newPlayer).withCombatLockUntil(0L);
		TemplockAttachments.set(newPlayer, state.withSyncedGameTime(TemplockStateOps.now(newPlayer)));
	}
}
