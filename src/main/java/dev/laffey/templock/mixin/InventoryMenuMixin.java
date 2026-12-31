package dev.laffey.templock.mixin;

import dev.laffey.templock.action.ActionPermission;
import dev.laffey.templock.net.TemplockFeedback;
import dev.laffey.templock.permission.ActionRules;
import dev.laffey.templock.permission.PermissionResolver;
import dev.laffey.templock.state.TemplockAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 服务端背包菜单拦截：阻止无权限玩家用 shift 点击自动装备护甲或副手物品。 */
@Mixin(InventoryMenu.class)
public abstract class InventoryMenuMixin {
	@Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
	private void templock$guardQuickMove(final Player player, final int slotIndex,
			final CallbackInfoReturnable<ItemStack> cir) {
		if (!(player instanceof ServerPlayer serverPlayer) || PermissionResolver.bypass(serverPlayer)) {
			return;
		}

		ActionPermission permission = ActionRules.quickMovePermission(
				(InventoryMenu)(Object)this, slotIndex, serverPlayer);

		if (permission == null) {
			return;
		}

		long mask = PermissionResolver.mask(TemplockAttachments.get(serverPlayer));

		if ((mask & permission.mask()) != 0L) {
			return;
		}

		TemplockFeedback.lockedAction(serverPlayer, permission);
		cir.setReturnValue(ItemStack.EMPTY);
	}
}
