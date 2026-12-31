package dev.laffey.templock.mixin;

import java.util.Set;

import dev.laffey.templock.action.ActionPermission;
import dev.laffey.templock.net.TemplockFeedback;
import dev.laffey.templock.permission.ActionRules;
import dev.laffey.templock.permission.PermissionResolver;
import dev.laffey.templock.state.TemplockAttachments;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 服务端菜单点击拦截：界面内存取与取产物按 ActionRules.missingClickPermission 判定。 */
@Mixin(AbstractContainerMenu.class)
public abstract class AbstractContainerMenuMixin {
	@Shadow
	@Final
	public NonNullList<Slot> slots;

	@Shadow
	@Final
	private Set<Slot> quickcraftSlots;

	@Shadow
	protected abstract void resetQuickCraft();

	@Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
	private void templock$guardClick(final int slotIndex, final int buttonNum,
			final ContainerInput containerInput, final Player player, final CallbackInfo ci) {
		if (!(player instanceof ServerPlayer serverPlayer) || PermissionResolver.bypass(serverPlayer)) {
			return;
		}

		long mask = PermissionResolver.mask(TemplockAttachments.get(serverPlayer));
		AbstractContainerMenu menu = (AbstractContainerMenu)(Object)this;

		if (containerInput == ContainerInput.QUICK_CRAFT) {
			// 拖拽在 END 包才真正落槽，此时检查本次拖拽涉及的全部槽位
			if (AbstractContainerMenu.getQuickcraftHeader(buttonNum) != AbstractContainerMenu.QUICKCRAFT_HEADER_END) {
				return;
			}

			for (Slot slot : this.quickcraftSlots) {
				int index = menu.slots.indexOf(slot);
				ActionPermission missing = ActionRules.missingClickPermission(mask, menu, index,
						ContainerInput.QUICK_CRAFT, buttonNum, menu.getCarried(), serverPlayer);

				if (missing != null) {
					TemplockFeedback.lockedAction(serverPlayer, missing);
					this.resetQuickCraft();
					ci.cancel();
					return;
				}
			}

			return;
		}

		if (slotIndex < 0 || slotIndex >= menu.slots.size()) {
			return;
		}

		ActionPermission missing = ActionRules.missingClickPermission(mask, menu, slotIndex,
				containerInput, buttonNum, menu.getCarried(), serverPlayer);

		if (missing != null) {
			TemplockFeedback.lockedAction(serverPlayer, missing);
			ci.cancel();
		}
	}
}
