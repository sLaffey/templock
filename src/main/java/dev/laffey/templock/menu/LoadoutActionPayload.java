package dev.laffey.templock.menu;

import dev.laffey.templock.Templock;
import dev.laffey.templock.config.TemplockConfig;
import dev.laffey.templock.state.TemplockAttachments;
import dev.laffey.templock.state.TemplockState;
import dev.laffey.templock.state.TemplockStateOps;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/** 客户端对装配界面的操作请求：领取待领取模板、重置基础模板、补领已解锁模板。 */
public record LoadoutActionPayload(int action, int index) implements CustomPacketPayload {
	public static final int ACTION_CLAIM_PENDING = 0;
	public static final int ACTION_RESET_STARTERS = 1;
	public static final int ACTION_RECLAIM_UNLOCKED = 2;
	public static final int ACTION_REQUEST_STATUS = 3;

	public static final Type<LoadoutActionPayload> TYPE = new Type<>(
			Identifier.fromNamespaceAndPath(Templock.MOD_ID, "loadout_action"));

	public static final StreamCodec<RegistryFriendlyByteBuf, LoadoutActionPayload> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, LoadoutActionPayload::action,
			ByteBufCodecs.VAR_INT, LoadoutActionPayload::index,
			LoadoutActionPayload::new
	);

	public static void register() {
		PayloadTypeRegistry.serverboundPlay().register(TYPE, STREAM_CODEC);
		ServerPlayNetworking.registerGlobalReceiver(TYPE,
				(payload, context) -> handle(context.player(), payload));
	}

	private static void handle(final ServerPlayer player, final LoadoutActionPayload payload) {
		// 仅处理当前确实打开了装配界面的玩家请求
		if (!(player.containerMenu instanceof LoadoutMenu)) {
			return;
		}

		switch (payload.action()) {
			case ACTION_CLAIM_PENDING -> handleClaim(player, payload.index());
			case ACTION_RESET_STARTERS -> handleReset(player);
			case ACTION_RECLAIM_UNLOCKED -> handleReclaim(player);
			case ACTION_REQUEST_STATUS -> sendStatus(player);
			default -> {
			}
		}
	}

	private static void handleClaim(final ServerPlayer player, final int index) {
		TemplockState state = TemplockAttachments.get(player);

		if (index < 0 || index >= state.pending().size()) {
			return;
		}

		if (!TemplockStateOps.claimPending(player, index)) {
			sendFeedback(player, LoadoutFeedbackPayload.KIND_INVENTORY_FULL, 0);
		}
	}

	private static void handleReset(final ServerPlayer player) {
		if (!TemplockConfig.get().allowEmergencyReset) {
			sendFeedback(player, LoadoutFeedbackPayload.KIND_DISABLED, 0);
			return;
		}

		TemplockState state = TemplockAttachments.get(player);
		long remaining = state.resetCooldownUntil() - TemplockStateOps.now(player);

		if (remaining > 0) {
			sendFeedback(player, LoadoutFeedbackPayload.KIND_COOLDOWN, seconds(remaining));
			return;
		}

		TemplockStateOps.resetStarters(player);
		sendStatus(player);
	}

	private static void handleReclaim(final ServerPlayer player) {
		if (!TemplockConfig.get().allowMilestoneReclaim) {
			sendFeedback(player, LoadoutFeedbackPayload.KIND_DISABLED, 0);
			return;
		}

		TemplockState state = TemplockAttachments.get(player);
		long remaining = state.reclaimCooldownUntil() - TemplockStateOps.now(player);

		if (remaining > 0) {
			sendFeedback(player, LoadoutFeedbackPayload.KIND_COOLDOWN, seconds(remaining));
			return;
		}

		int granted = TemplockStateOps.reclaimUnlocked(player);

		if (granted > 0) {
			sendFeedback(player, LoadoutFeedbackPayload.KIND_RECLAIMED, granted);
		} else {
			sendFeedback(player, LoadoutFeedbackPayload.KIND_NONE, 0);
		}

		sendStatus(player);
	}

	/** 同步两个功能按钮的可用性与剩余冷却（剩余 tick，-1 表示被配置禁用）。 */
	private static void sendStatus(final ServerPlayer player) {
		TemplockConfig config = TemplockConfig.get();
		TemplockState state = TemplockAttachments.get(player);
		long now = TemplockStateOps.now(player);
		sendFeedback(player, LoadoutFeedbackPayload.KIND_RESET_STATUS,
				statusValue(config.allowEmergencyReset, state.resetCooldownUntil() - now));
		sendFeedback(player, LoadoutFeedbackPayload.KIND_RECLAIM_STATUS,
				statusValue(config.allowMilestoneReclaim, state.reclaimCooldownUntil() - now));
	}

	private static int statusValue(final boolean enabled, final long remaining) {
		if (!enabled) {
			return LoadoutFeedbackPayload.STATUS_DISABLED;
		}

		if (remaining <= 0) {
			return 0;
		}

		return (int) Math.min(Integer.MAX_VALUE, remaining);
	}

	private static int seconds(final long ticks) {
		return (int) ((ticks + 19L) / 20L);
	}

	private static void sendFeedback(final ServerPlayer player, final int kind, final int value) {
		ServerPlayNetworking.send(player, new LoadoutFeedbackPayload(kind, value));
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
