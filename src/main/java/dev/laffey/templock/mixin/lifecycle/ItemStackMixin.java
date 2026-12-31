package dev.laffey.templock.mixin.lifecycle;

import dev.laffey.templock.template.TemplateStacks;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 模板物品免疫火、岩浆、爆炸、虚空等一切伤害。 */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
	@Inject(method = "canBeHurtBy", at = @At("HEAD"), cancellable = true)
	private void templock$protectTemplate(final DamageSource source, final CallbackInfoReturnable<Boolean> cir) {
		if (cir.isCancelled()) {
			return;
		}

		if (TemplateStacks.isTemplate((ItemStack) (Object) this)) {
			cir.setReturnValue(false);
		}
	}
}
