package dev.laffey.templock.client.mixin;

import dev.laffey.templock.action.ActionPermission;
import dev.laffey.templock.client.ClientFeedback;
import dev.laffey.templock.client.state.ClientPermissions;
import dev.laffey.templock.permission.ActionRules;
import dev.laffey.templock.template.TemplateStacks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 拦截无权限的攻击与使用动作，取消后不会挥手/发包，并给出本地提示。 */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
	@Shadow
	public @Nullable LocalPlayer player;

	@Shadow
	public @Nullable ClientLevel level;

	@Shadow
	public @Nullable MultiPlayerGameMode gameMode;

	@Shadow
	public @Nullable HitResult hitResult;

	@Inject(method = "startAttack()Z", at = @At("HEAD"), cancellable = true)
	private void templock$startAttack(final CallbackInfoReturnable<Boolean> cir) {
		if (this.player == null || this.level == null || this.gameMode == null || ClientPermissions.bypass()) {
			return;
		}

		if (this.hitResult instanceof EntityHitResult entityHit) {
			Entity target = entityHit.getEntity();
			ActionPermission required = ActionRules.attackPermission(target);

			if (required != null && !ClientPermissions.has(required)) {
				ClientFeedback.lockedAction(required);
				cir.setReturnValue(false);
			}
		} else if (this.hitResult instanceof BlockHitResult blockHit) {
			BlockState state = this.level.getBlockState(blockHit.getBlockPos());
			ActionPermission missing = ActionRules.missingBreakPermission(ClientPermissions.mask(), state);

			if (missing != null) {
				notifyBlockLocked(state, missing);
				cir.setReturnValue(false);
			}
		}
	}

	@Inject(method = "continueAttack(Z)V", at = @At("HEAD"), cancellable = true)
	private void templock$continueAttack(final boolean down, final CallbackInfo ci) {
		if (!down || this.player == null || this.level == null || this.gameMode == null
				|| ClientPermissions.bypass()) {
			return;
		}

		if (this.hitResult instanceof BlockHitResult blockHit) {
			BlockState state = this.level.getBlockState(blockHit.getBlockPos());
			ActionPermission missing = ActionRules.missingBreakPermission(ClientPermissions.mask(), state);

			if (missing != null) {
				notifyBlockLocked(state, missing);
				this.gameMode.stopDestroyBlock();
				ci.cancel();
			}
		}
	}

	@Inject(method = "startUseItem()V", at = @At("HEAD"), cancellable = true)
	private void templock$startUseItem(final CallbackInfo ci) {
		if (this.player == null || ClientPermissions.bypass()) {
			return;
		}

		ItemStack mainHand = this.player.getItemInHand(InteractionHand.MAIN_HAND);
		ItemStack offHand = this.player.getItemInHand(InteractionHand.OFF_HAND);
		ActionPermission missing;

		if (this.hitResult instanceof BlockHitResult blockHit && this.level != null) {
			// 命中方块只判定方块交互权限；物品使用由 ClientInterception 的事件负责。
			BlockState state = this.level.getBlockState(blockHit.getBlockPos());
			missing = TemplateStacks.isTemplate(mainHand)
					? null : requiredIfMissing(ActionRules.useBlockPermission(state, mainHand));
		} else if (this.hitResult instanceof EntityHitResult entityHit) {
			missing = missingEntityUse(entityHit.getEntity(), mainHand, offHand);
		} else {
			missing = missingItemUse(mainHand, offHand);
		}

		if (missing != null) {
			ClientFeedback.lockedAction(missing);
			ci.cancel();
		}
	}

	private @Nullable ActionPermission missingEntityUse(final Entity target, final ItemStack mainHand,
			final ItemStack offHand) {
		if (TemplateStacks.isTemplate(mainHand)) {
			// 模板自身的使用属于公理，主手模板时不拦，也不牵连副手
			return null;
		}

		ActionPermission mainRequired = ActionRules.interactEntityPermission(target, mainHand);
		ActionPermission missing = requiredIfMissing(mainRequired);

		if (missing != null) {
			return missing;
		}

		if ((mainHand.isEmpty() || mainRequired == null) && !TemplateStacks.isTemplate(offHand)) {
			return requiredIfMissing(ActionRules.interactEntityPermission(target, offHand));
		}

		return null;
	}

	private @Nullable ActionPermission missingItemUse(final ItemStack mainHand, final ItemStack offHand) {
		if (TemplateStacks.isTemplate(mainHand)) {
			// 模板自身的使用属于公理，主手模板时不拦，也不牵连副手
			return null;
		}

		ActionPermission mainRequired = ActionRules.useItemPermission(mainHand);
		ActionPermission missing = requiredIfMissing(mainRequired);

		if (missing != null) {
			return missing;
		}

		if ((mainHand.isEmpty() || mainRequired == null) && !TemplateStacks.isTemplate(offHand)) {
			return requiredIfMissing(ActionRules.useItemPermission(offHand));
		}

		return null;
	}

	private static @Nullable ActionPermission requiredIfMissing(final @Nullable ActionPermission permission) {
		return permission != null && !ClientPermissions.has(permission) ? permission : null;
	}

	private static void notifyBlockLocked(final BlockState state, final ActionPermission permission) {
		if (permission == ActionPermission.TOOL_ALL_IRON || permission == ActionPermission.TOOL_ALL_DIAMOND) {
			ClientFeedback.tierLocked(state.getBlock(), permission);
		} else {
			ClientFeedback.lockedAction(permission);
		}
	}
}
