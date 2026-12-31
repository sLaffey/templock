package dev.laffey.templock.mixin.lifecycle;

import dev.laffey.templock.action.ActionPermission;
import dev.laffey.templock.config.TemplockConfig;
import dev.laffey.templock.permission.PermissionResolver;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 无进食权限时的饥饿保护：饥饿值钳制为不低于 1，不触发饥饿伤害。 */
@Mixin(FoodData.class)
public abstract class FoodDataMixin {
	@Shadow
	private int tickTimer;

	@Inject(method = "tick", at = @At("TAIL"))
	private void templock$hungerSafety(final ServerPlayer player, final CallbackInfo ci) {
		if (!TemplockConfig.get().hungerSafety || PermissionResolver.bypass(player)) {
			return;
		}

		if (PermissionResolver.has(player, ActionPermission.CONSUME)) {
			return;
		}

		FoodData self = (FoodData) (Object) this;

		if (self.getFoodLevel() < 1) {
			self.setFoodLevel(1);
			this.tickTimer = 0;
		}
	}
}
