package dev.laffey.templock.client.station.mixin;

import dev.laffey.templock.client.station.TemplockSmithingScreen;
import dev.laffey.templock.station.TemplockSmithingMenu;
import dev.laffey.templock.station.TemplockStation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 为 Templock 锻造菜单创建自定义界面。 */
@Mixin(MenuScreens.class)
public abstract class MenuScreensMixin {
	@Inject(
			method = "create(Lnet/minecraft/world/inventory/MenuType;Lnet/minecraft/client/Minecraft;ILnet/minecraft/network/chat/Component;)V",
			at = @At("HEAD"),
			cancellable = true
	)
	private static void templock$createSmithingScreen(
			final MenuType<?> type,
			final Minecraft minecraft,
			final int containerId,
			final Component title,
			final CallbackInfo ci
	) {
		if (ci.isCancelled()) {
			return;
		}

		if (type != TemplockStation.SMITHING_MENU || minecraft.player == null) {
			return;
		}

		Inventory inventory = minecraft.player.getInventory();
		AbstractContainerMenu menu = type.create(containerId, inventory);

		if (menu instanceof TemplockSmithingMenu smithingMenu) {
			TemplockSmithingScreen screen = new TemplockSmithingScreen(smithingMenu, inventory, title);
			minecraft.player.containerMenu = screen.getMenu();
			minecraft.gui.setScreen(screen);
			ci.cancel();
		}
	}
}
