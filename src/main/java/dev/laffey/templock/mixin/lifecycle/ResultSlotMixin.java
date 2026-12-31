package dev.laffey.templock.mixin.lifecycle;

import dev.laffey.templock.milestone.TemplockMilestones;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 取出合成产物时触发合成类里程碑。不取消，使用 TAIL 以便与其它开发线的 HEAD 注入共存。 */
@Mixin(ResultSlot.class)
public abstract class ResultSlotMixin {
	@Inject(method = "onTake", at = @At("TAIL"))
	private void templock$onTake(final Player player, final ItemStack carried, final CallbackInfo ci) {
		if (player instanceof ServerPlayer serverPlayer) {
			TemplockMilestones.onCraft(serverPlayer, carried);
		}
	}
}
