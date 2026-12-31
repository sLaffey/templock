package dev.laffey.templock.mixin.lifecycle;

import dev.laffey.templock.milestone.TemplockMilestones;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 摔落落地后判定摔落存活类里程碑。 */
@Mixin(Player.class)
public abstract class PlayerMixin {
	@Inject(method = "causeFallDamage", at = @At("RETURN"))
	private void templock$onFall(final double fallDistance, final float damageModifier,
			final DamageSource damageSource, final CallbackInfoReturnable<Boolean> cir) {
		Player self = (Player) (Object) this;

		if (self instanceof ServerPlayer serverPlayer) {
			TemplockMilestones.onFall(serverPlayer, fallDistance);
		}
	}
}
