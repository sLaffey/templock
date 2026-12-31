package dev.laffey.templock.net;

import dev.laffey.templock.Templock;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** 服务端通知客户端弹出 Toast。 */
public record ToastPayload(int kind, ItemStack stack, int count) implements CustomPacketPayload {
	public static final int KIND_ACQUIRED = 0;
	public static final int KIND_STASHED = 1;
	public static final int KIND_EXPANDED = 2;

	public static final Type<ToastPayload> TYPE =
			new Type<>(Identifier.fromNamespaceAndPath(Templock.MOD_ID, "toast"));

	public static final StreamCodec<RegistryFriendlyByteBuf, ToastPayload> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, ToastPayload::kind,
			ItemStack.OPTIONAL_STREAM_CODEC, ToastPayload::stack,
			ByteBufCodecs.VAR_INT, ToastPayload::count,
			ToastPayload::new
	);

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(TYPE, STREAM_CODEC);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
