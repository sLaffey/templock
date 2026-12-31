package dev.laffey.templock.menu;

import dev.laffey.templock.Templock;
import dev.laffey.templock.state.TemplockAttachments;
import dev.laffey.templock.state.TemplockState;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;

/** 菜单注册与打开入口。 */
public final class TemplockMenus {
	public static final MenuType<LoadoutMenu> LOADOUT = Registry.register(
			BuiltInRegistries.MENU,
			Identifier.fromNamespaceAndPath(Templock.MOD_ID, "loadout"),
			new MenuType<>(LoadoutMenu::new, FeatureFlags.VANILLA_SET)
	);

	private TemplockMenus() {
	}

	/** 注册菜单类型与装配界面网络载荷。 */
	public static void register() {
		LoadoutActionPayload.register();
		LoadoutFeedbackPayload.register();
	}

	/** 打开模板装配界面。 */
	public static void openLoadout(final ServerPlayer player) {
		// 已经打开时忽略重复请求
		if (player.containerMenu instanceof LoadoutMenu) {
			return;
		}

		TemplockState state = TemplockAttachments.get(player);
		int used = 0;

		for (int index = 0; index < state.slotCount(); index++) {
			if (!state.slot(index).isEmpty()) {
				used++;
			}
		}

		Component title = Component.translatable("gui.templock.loadout.title", used, state.slotCount());
		player.openMenu(new SimpleMenuProvider(
				(containerId, inventory, p) -> new LoadoutMenu(containerId, inventory), title));
	}
}
