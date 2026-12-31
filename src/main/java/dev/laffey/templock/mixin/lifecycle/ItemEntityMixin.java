package dev.laffey.templock.mixin.lifecycle;

import dev.laffey.templock.milestone.TemplockMilestones;
import dev.laffey.templock.template.TemplateStacks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 掉落的模板物品不因超时消失；拾取时触发里程碑。 */
@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {
	@Unique
	private int templock$pickupCountBefore;

	@Inject(method = "tick", at = @At("HEAD"))
	private void templock$unlimitedLifetime(final CallbackInfo ci) {
		ItemEntity self = (ItemEntity) (Object) this;

		if (TemplateStacks.isTemplate(self.getItem()) && self.getAge() != -32768) {
			self.setUnlimitedLifetime();
		}
	}

	@Inject(method = "playerTouch", at = @At("HEAD"))
	private void templock$capturePickupCount(final Player player, final CallbackInfo ci) {
		this.templock$pickupCountBefore = ((ItemEntity) (Object) this).getItem().getCount();
	}

	@Inject(method = "playerTouch", at = @At("TAIL"))
	private void templock$onPickup(final Player player, final CallbackInfo ci) {
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return;
		}

		ItemEntity self = (ItemEntity) (Object) this;
		ItemStack stack = self.getItem();

		// 仅在拾取确实发生（整组被捡起、部分被捡起或实体已被移除）时触发
		if (self.isRemoved() || stack.getCount() < this.templock$pickupCountBefore) {
			TemplockMilestones.onPickup(serverPlayer, stack);
		}
	}
}
