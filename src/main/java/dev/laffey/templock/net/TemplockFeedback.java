package dev.laffey.templock.net;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import dev.laffey.templock.action.ActionPermission;
import dev.laffey.templock.config.TemplockConfig;
import dev.laffey.templock.template.TemplateDefinition;
import dev.laffey.templock.template.TemplateRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;

/** 服务端反馈通道：Action Bar（带节流）、Toast、聊天栏。 */
public final class TemplockFeedback {
	private static final long THROTTLE_MS = 1000L;
	private static final Map<UUID, Map<String, Long>> LAST_SENT = new ConcurrentHashMap<>();

	private TemplockFeedback() {
	}

	/** 发送 Action Bar 提示，同一 key 在 1 秒内只发送一次。 */
	public static void actionBar(final ServerPlayer player, final Component message, final String key) {
		long now = System.currentTimeMillis();
		Map<String, Long> perPlayer = LAST_SENT.computeIfAbsent(player.getUUID(), id -> new ConcurrentHashMap<>());
		Long last = perPlayer.get(key);

		if (last != null && now - last < THROTTLE_MS) {
			return;
		}

		perPlayer.put(key, now);
		player.sendOverlayMessage(message);
	}

	public static void forget(final UUID playerId) {
		LAST_SENT.remove(playerId);
	}

	/** 动作被拦截：提示缺少哪个权限与对应模板。 */
	public static void lockedAction(final ServerPlayer player, final ActionPermission permission) {
		Component message = prefix(ChatFormatting.RED)
				.append(Component.translatable("msg.templock.locked_action",
						Component.translatable(permission.translationKey())))
				.append(requires(permission));

		actionBar(player, message, "locked:" + permission.getSerializedName());
	}

	/** 工具有但等级权限不足。 */
	public static void tierLocked(final ServerPlayer player, final Block block, final ActionPermission permission) {
		Component message = prefix(ChatFormatting.RED)
				.append(Component.translatable("msg.templock.tier_locked", block.getName()))
				.append(requires(permission));

		actionBar(player, message, "tier:" + permission.getSerializedName());
	}

	/** 催化模板被误用。 */
	public static void catalystOnly(final ServerPlayer player, final TemplateDefinition catalyst) {
		Component base = catalyst.catalyst() == null
				? Component.empty()
				: Component.translatable(catalyst.catalyst().base().toLanguageKey("item"));

		actionBar(player, prefix(ChatFormatting.YELLOW)
				.append(Component.translatable("msg.templock.catalyst_only", base)), "catalyst:" + catalyst.id());
	}

	/** 通用提示，key 为语言键。 */
	public static void message(final ServerPlayer player, final String key, final Object... args) {
		actionBar(player, prefix(ChatFormatting.RED).append(Component.translatable(key, args)), key);
	}

	public static void toastAcquired(final ServerPlayer player, final ItemStack stack) {
		ServerPlayNetworking.send(player, new ToastPayload(ToastPayload.KIND_ACQUIRED, stack, 0));
	}

	public static void toastStashed(final ServerPlayer player, final ItemStack stack) {
		ServerPlayNetworking.send(player, new ToastPayload(ToastPayload.KIND_STASHED, stack, 0));
	}

	public static void toastExpanded(final ServerPlayer player, final int max) {
		ServerPlayNetworking.send(player, new ToastPayload(ToastPayload.KIND_EXPANDED, ItemStack.EMPTY, max));
	}

	/** 聊天栏广播终局模板的锻造。 */
	public static void broadcastUltimate(final ServerPlayer player, final ItemStack stack) {
		if (!TemplockConfig.get().broadcastUltimateForges) {
			return;
		}

		Component message = prefix(ChatFormatting.LIGHT_PURPLE)
				.append(Component.translatable("chat.templock.ultimate_forged",
						player.getDisplayName(), stack.getHoverName()));

		for (ServerPlayer target : PlayerLookup.all(player.level().getServer())) {
			target.sendSystemMessage(message);
		}
	}

	public static void chat(final ServerPlayer player, final Component message) {
		player.sendSystemMessage(message);
	}

	private static MutableComponent prefix(final ChatFormatting color) {
		return Component.translatable("prefix.templock").withStyle(color);
	}

	private static MutableComponent requires(final ActionPermission permission) {
		TemplateDefinition definition = TemplateRegistry.granting(permission);

		if (definition == null) {
			return Component.empty().copy();
		}

		return Component.translatable("msg.templock.locked_action.requires",
				Component.translatable(definition.translationKey())).withStyle(ChatFormatting.GRAY);
	}

	/** 供外部查询某权限对应的模板。 */
	public static @Nullable TemplateDefinition templateFor(final ActionPermission permission) {
		return TemplateRegistry.granting(permission);
	}
}
