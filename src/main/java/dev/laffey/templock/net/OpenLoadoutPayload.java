package dev.laffey.templock.net;

import dev.laffey.templock.Templock;
import dev.laffey.templock.menu.TemplockMenus;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** 客户端请求打开模板装配界面。 */
public record OpenLoadoutPayload() implements CustomPacketPayload {
	public static final Type<OpenLoadoutPayload> TYPE =
			new Type<>(Identifier.fromNamespaceAndPath(Templock.MOD_ID, "open_loadout"));

	public static final StreamCodec<RegistryFriendlyByteBuf, OpenLoadoutPayload> STREAM_CODEC =
			StreamCodec.unit(new OpenLoadoutPayload());

	public static void register() {
		PayloadTypeRegistry.serverboundPlay().register(TYPE, STREAM_CODEC);
		ServerPlayNetworking.registerGlobalReceiver(TYPE,
				(payload, context) -> TemplockMenus.openLoadout(context.player()));
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
