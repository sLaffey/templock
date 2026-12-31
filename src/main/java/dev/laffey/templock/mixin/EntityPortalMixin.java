package dev.laffey.templock.mixin;

import dev.laffey.templock.action.ActionPermission;
import dev.laffey.templock.net.TemplockFeedback;
import dev.laffey.templock.permission.ActionRules;
import dev.laffey.templock.permission.PermissionResolver;
import dev.laffey.templock.state.TemplockAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Portal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 服务端传送门穿越拦截：无对应通行权限时阻止玩家或玩家所乘载具进入传送门。 */
@Mixin(Entity.class)
public abstract class EntityPortalMixin {
	@Inject(method = "setAsInsidePortal", at = @At("HEAD"), cancellable = true)
	private void templock$guardPortal(final Portal portal, final BlockPos pos, final CallbackInfo ci) {
		Entity self = (Entity)(Object)this;
		ActionPermission permission = ActionRules.portalPermission(self.level().getBlockState(pos).getBlock());

		if (permission == null) {
			return;
		}

		if (self instanceof ServerPlayer player) {
			if (this.templock$deny(player, permission)) {
				ci.cancel();
			}

			return;
		}

		for (Entity passenger : self.getIndirectPassengers()) {
			if (passenger instanceof ServerPlayer player && this.templock$deny(player, permission)) {
				ci.cancel();
				return;
			}
		}
	}

	private boolean templock$deny(final ServerPlayer player, final ActionPermission permission) {
		if (PermissionResolver.bypass(player)) {
			return false;
		}

		long mask = PermissionResolver.mask(TemplockAttachments.get(player));

		if ((mask & permission.mask()) != 0L) {
			return false;
		}

		TemplockFeedback.lockedAction(player, permission);
		return true;
	}
}
