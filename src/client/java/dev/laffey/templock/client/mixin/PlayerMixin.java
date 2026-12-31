package dev.laffey.templock.client.mixin;

import dev.laffey.templock.action.ActionPermission;
import dev.laffey.templock.client.ClientFeedback;
import dev.laffey.templock.client.state.ClientPermissions;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 客户端鞘翅权限：阻止开始滑翔，并在权限被卸下时结束滑翔。 */
@Mixin(Player.class)
public abstract class PlayerMixin {
	@Invoker("canGlide")
	protected abstract boolean templock$canGlide();

	@Inject(method = "tryToStartFallFlying", at = @At("HEAD"), cancellable = true)
	private void templock$blockFallFlying(final CallbackInfoReturnable<Boolean> cir) {
		if (!((Object)this instanceof LocalPlayer player) || ClientPermissions.bypass()
				|| ClientPermissions.has(ActionPermission.ELYTRA)) {
			return;
		}

		// 仅在原版本可开始滑翔时提示，避免普通空中跳跃刷屏。
		if (!player.isFallFlying() && this.templock$canGlide() && !player.isInLiquid()) {
			ClientFeedback.lockedAction(ActionPermission.ELYTRA);
		}

		cir.setReturnValue(false);
	}

	@Inject(method = "tick", at = @At("HEAD"))
	private void templock$stopFallFlying(final CallbackInfo ci) {
		if (!((Object)this instanceof LocalPlayer player) || ClientPermissions.bypass()
				|| !player.isFallFlying() || ClientPermissions.has(ActionPermission.ELYTRA)) {
			return;
		}

		player.stopFallFlying();
	}
}
