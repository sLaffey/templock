package dev.laffey.templock.client.gui.mixin;

import dev.laffey.templock.client.gui.LoadoutScreen;
import dev.laffey.templock.menu.LoadoutMenu;
import dev.laffey.templock.menu.TemplockMenus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 在没有 Fabric 客户端菜单注册 API 的情况下，自行为模板装配菜单构造界面。 */
@Mixin(MenuScreens.class)
public abstract class MenuScreensMixin {
	@Inject(method = "create", at = @At("HEAD"), cancellable = true)
	private static void templock$createLoadoutScreen(final MenuType<?> type, final Minecraft minecraft,
			final int containerId, final Component title, final CallbackInfo ci) {
		// 另一条开发线也可能注入同一方法，先尊重已有的取消
		if (ci.isCancelled()) {
			return;
		}

		if (type != TemplockMenus.LOADOUT || minecraft.player == null) {
			return;
		}

		LoadoutMenu menu = TemplockMenus.LOADOUT.create(containerId, minecraft.player.getInventory());
		LoadoutScreen screen = new LoadoutScreen(menu, minecraft.player.getInventory(), title);
		minecraft.player.containerMenu = screen.getMenu();
		minecraft.gui.setScreen(screen);
		ci.cancel();
	}
}
