package dev.laffey.templock.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.laffey.templock.Templock;
import dev.laffey.templock.client.gui.LoadoutScreen;
import dev.laffey.templock.menu.LoadoutFeedbackPayload;
import dev.laffey.templock.net.OpenLoadoutPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

/** 客户端界面与按键绑定的注册入口。 */
public final class ClientMenus {
	private static KeyMapping openLoadoutKey;

	private ClientMenus() {
	}

	public static void register() {
		KeyMapping.Category category = KeyMapping.Category.register(
				Identifier.fromNamespaceAndPath(Templock.MOD_ID, "main"));
		openLoadoutKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.templock.open_loadout", InputConstants.KEY_K, category));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (openLoadoutKey.consumeClick()) {
				if (client.player != null && client.gui.screen() == null) {
					ClientPlayNetworking.send(new OpenLoadoutPayload());
				}
			}
		});

		ClientPlayNetworking.registerGlobalReceiver(LoadoutFeedbackPayload.TYPE, (payload, context) ->
				context.client().execute(() -> {
					if (context.client().gui.screen() instanceof LoadoutScreen screen) {
						screen.showFeedback(payload);
					}
				}));
	}
}
