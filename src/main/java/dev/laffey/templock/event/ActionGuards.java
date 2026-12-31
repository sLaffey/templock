package dev.laffey.templock.event;

import dev.laffey.templock.action.ActionPermission;
import dev.laffey.templock.net.TemplockFeedback;
import dev.laffey.templock.permission.ActionRules;
import dev.laffey.templock.permission.PermissionResolver;
import dev.laffey.templock.state.TemplockAttachments;
import dev.laffey.templock.template.TemplateStacks;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.ItemEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import org.jspecify.annotations.Nullable;

/** 服务端动作权限拦截：方块破坏、使用方块/物品、攻击与实体交互。 */
public final class ActionGuards {
	private ActionGuards() {
	}

	public static void register() {
		PlayerBlockBreakEvents.BEFORE.register(ActionGuards::beforeBlockBreak);
		AttackBlockCallback.EVENT.register(ActionGuards::attackBlock);
		UseBlockCallback.EVENT.register(ActionGuards::useBlock);
		UseItemCallback.EVENT.register(ActionGuards::useItem);
		ItemEvents.USE_ON.register(ActionGuards::useOn);
		AttackEntityCallback.EVENT.register(ActionGuards::attackEntity);
		UseEntityCallback.EVENT.register(ActionGuards::useEntity);
	}

	private static long mask(final Player player) {
		return PermissionResolver.mask(TemplockAttachments.get(player));
	}

	private static boolean allowed(final long mask, final @Nullable ActionPermission permission) {
		return permission == null || (mask & permission.mask()) != 0L;
	}

	private static void notifyBlockLocked(final ServerPlayer player, final BlockState state,
			final ActionPermission permission) {
		if (permission == ActionPermission.TOOL_ALL_IRON || permission == ActionPermission.TOOL_ALL_DIAMOND) {
			TemplockFeedback.tierLocked(player, state.getBlock(), permission);
		} else {
			TemplockFeedback.lockedAction(player, permission);
		}
	}

	private static InteractionResult deny(final ServerPlayer player, final ActionPermission permission) {
		TemplockFeedback.lockedAction(player, permission);
		return InteractionResult.FAIL;
	}

	private static boolean beforeBlockBreak(final Level level, final Player player, final BlockPos pos,
			final BlockState state, final @Nullable BlockEntity blockEntity) {
		if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)
				|| PermissionResolver.bypass(player)) {
			return true;
		}

		ActionPermission missing = ActionRules.missingBreakPermission(mask(player), state);

		if (missing == null) {
			return true;
		}

		notifyBlockLocked(serverPlayer, state, missing);
		return false;
	}

	private static InteractionResult attackBlock(final Player player, final Level level, final InteractionHand hand,
			final BlockPos pos, final Direction direction) {
		if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)
				|| PermissionResolver.bypass(player)) {
			return InteractionResult.PASS;
		}

		BlockState state = level.getBlockState(pos);
		ActionPermission missing = ActionRules.missingBreakPermission(mask(player), state);

		if (missing == null) {
			return InteractionResult.PASS;
		}

		notifyBlockLocked(serverPlayer, state, missing);
		return InteractionResult.FAIL;
	}

	private static InteractionResult useBlock(final Player player, final Level level, final InteractionHand hand,
			final BlockHitResult hitResult) {
		if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)
				|| PermissionResolver.bypass(player)) {
			return InteractionResult.PASS;
		}

		ItemStack stack = player.getItemInHand(hand);
		ActionPermission permission = ActionRules.useBlockPermission(
				level.getBlockState(hitResult.getBlockPos()), stack);

		if (allowed(mask(player), permission)) {
			return InteractionResult.PASS;
		}

		return deny(serverPlayer, permission);
	}

	private static InteractionResult useItem(final Player player, final Level level, final InteractionHand hand) {
		if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)
				|| PermissionResolver.bypass(player)) {
			return InteractionResult.PASS;
		}

		ItemStack stack = player.getItemInHand(hand);

		if (TemplateStacks.isTemplate(stack)) {
			// 模板自身的使用（打开装配界面等）属于公理
			return InteractionResult.PASS;
		}

		ActionPermission permission = ActionRules.useItemPermission(stack);

		if (allowed(mask(player), permission)) {
			return InteractionResult.PASS;
		}

		return deny(serverPlayer, permission);
	}

	/** 覆盖 ItemStack.useOn：方块放置与环境交互物品（打火石、骨粉、桶等）实际走这里。 */
	private static @Nullable InteractionResult useOn(final UseOnContext context) {
		Player player = context.getPlayer();
		Level level = context.getLevel();

		if (player == null || level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)
				|| PermissionResolver.bypass(player)) {
			return null;
		}

		ItemStack stack = context.getItemInHand();

		if (TemplateStacks.isTemplate(stack)) {
			return null;
		}

		BlockState state = level.getBlockState(context.getClickedPos());
		ActionPermission permission = ActionRules.useBlockPermission(state, stack);

		if (permission == null) {
			permission = ActionRules.useItemPermission(stack);
		}

		if (allowed(mask(player), permission)) {
			return null;
		}

		TemplockFeedback.lockedAction(serverPlayer, permission);
		return InteractionResult.FAIL;
	}

	private static InteractionResult attackEntity(final Player player, final Level level, final InteractionHand hand,
			final Entity target, final @Nullable EntityHitResult hitResult) {
		if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)
				|| PermissionResolver.bypass(player)) {
			return InteractionResult.PASS;
		}

		ActionPermission permission = ActionRules.attackPermission(target);

		if (allowed(mask(player), permission)) {
			return InteractionResult.PASS;
		}

		return deny(serverPlayer, permission);
	}

	private static InteractionResult useEntity(final Player player, final Level level, final InteractionHand hand,
			final Entity target, final @Nullable EntityHitResult hitResult) {
		if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)
				|| PermissionResolver.bypass(player)) {
			return InteractionResult.PASS;
		}

		ItemStack stack = player.getItemInHand(hand);
		ActionPermission permission = ActionRules.interactEntityPermission(target, stack);

		if (allowed(mask(player), permission)) {
			return InteractionResult.PASS;
		}

		return deny(serverPlayer, permission);
	}
}
