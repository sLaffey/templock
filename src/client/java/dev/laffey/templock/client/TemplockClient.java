package dev.laffey.templock.client;

import dev.laffey.templock.client.state.ClientPermissions;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

public class TemplockClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientInterception.register();
		ClientFeedback.register();
		ClientMenus.register();
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientPermissions.reset());
		// 重生时客户端会本地复制附件，沿用同步标记；真正同步到达仍由 AttachmentChangeMixin 标记。
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> ClientPermissions.reset());
	}
}
