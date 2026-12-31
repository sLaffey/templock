package dev.laffey.templock.client.mixin;

import dev.laffey.templock.action.ActionPermission;
import dev.laffey.templock.client.state.ClientPermissions;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** 分轴拦截视角：x 参数对应 yaw，y 参数对应 pitch。 */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
	@ModifyArgs(
			method = "turnPlayer(D)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V")
	)
	private void templock$lockLook(final Args args) {
		if (!ClientPermissions.has(ActionPermission.LOOK_YAW)) {
			args.set(0, 0.0D);
		}

		if (!ClientPermissions.has(ActionPermission.LOOK_PITCH)) {
			args.set(1, 0.0D);
		}
	}
}
