package dev.laffey.templock.menu;

import dev.laffey.templock.Templock;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** 服务端反馈装配界面请求的结果。 */
public record LoadoutFeedbackPayload(int kind, int value) implements CustomPacketPayload {
	public static final int KIND_COOLDOWN = 0;
	public static final int KIND_NONE = 1;
	public static final int KIND_RECLAIMED = 2;
	public static final int KIND_INVENTORY_FULL = 3;
	/** 请求的功能被服务端配置禁用。 */
	public static final int KIND_DISABLED = 4;
	/** 服务端同步的应急重置可用性：value 为剩余冷却 tick，STATUS_DISABLED 表示禁用。 */
	public static final int KIND_RESET_STATUS = 5;
	/** 服务端同步的里程碑补领可用性：value 为剩余冷却 tick，STATUS_DISABLED 表示禁用。 */
	public static final int KIND_RECLAIM_STATUS = 6;
	public static final int STATUS_DISABLED = -1;

	public static final Type<LoadoutFeedbackPayload> TYPE = new Type<>(
			Identifier.fromNamespaceAndPath(Templock.MOD_ID, "loadout_feedback"));

	public static final StreamCodec<RegistryFriendlyByteBuf, LoadoutFeedbackPayload> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, LoadoutFeedbackPayload::kind,
			ByteBufCodecs.VAR_INT, LoadoutFeedbackPayload::value,
			LoadoutFeedbackPayload::new
	);

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(TYPE, STREAM_CODEC);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
