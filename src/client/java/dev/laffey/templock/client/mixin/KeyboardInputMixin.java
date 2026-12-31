package dev.laffey.templock.client.mixin;

import dev.laffey.templock.action.ActionPermission;
import dev.laffey.templock.client.state.ClientPermissions;
import dev.laffey.templock.permission.ActionRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 在输入层按权限裁剪移动按键，并重算移动向量。 */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends ClientInput {
	@Inject(method = "tick", at = @At("TAIL"))
	private void templock$sanitizeInput(final CallbackInfo ci) {
		if (ClientPermissions.bypass()) {
			return;
		}

		Input sanitized = ActionRules.sanitizeInput(this.keyPresses, ClientPermissions.mask());
		LocalPlayer player = Minecraft.getInstance().player;

		// 缺少 swim 时清空水中主动位移与上浮输入；水流推力仍由物理层被动生效。
		if (player != null && player.isInWater() && !player.isPassenger()
				&& !ClientPermissions.has(ActionPermission.SWIM)) {
			sanitized = new Input(false, false, false, false, false, sanitized.shift(), sanitized.sprint());
		}

		this.keyPresses = sanitized;
		float forwardImpulse = templock$impulse(sanitized.forward(), sanitized.backward());
		float leftImpulse = templock$impulse(sanitized.left(), sanitized.right());
		this.moveVector = new Vec2(leftImpulse, forwardImpulse).normalized();
	}

	/** 不得与原版同名私有方法重名，否则 Mixin 会视为覆写。 */
	@Unique
	private static float templock$impulse(final boolean positive, final boolean negative) {
		if (positive == negative) {
			return 0.0F;
		}

		return positive ? 1.0F : -1.0F;
	}
}
