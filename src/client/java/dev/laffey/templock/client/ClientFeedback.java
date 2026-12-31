package dev.laffey.templock.client;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import dev.laffey.templock.action.ActionPermission;
import dev.laffey.templock.client.feedback.TemplateToast;
import dev.laffey.templock.net.ToastPayload;
import dev.laffey.templock.template.TemplateDefinition;
import dev.laffey.templock.template.TemplateRegistry;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Block;

/** 客户端反馈（Toast、音效、Action Bar）。 */
public final class ClientFeedback {
	private static final long ACTION_THROTTLE_MS = 1000L;
	private static final long SOUND_THROTTLE_MS = 500L;
	private static final Map<String, Long> LAST_ACTION = new ConcurrentHashMap<>();
	private static long lastBlockedSound;

	private ClientFeedback() {
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(ToastPayload.TYPE, (payload, context) ->
				context.client().execute(() -> showToast(payload)));
	}

	private static void showToast(final ToastPayload payload) {
		Minecraft minecraft = Minecraft.getInstance();

		if (minecraft.gui != null) {
			minecraft.gui.toastManager().addToast(new TemplateToast(payload));
		}
	}

	/** 本地拦截提示：Action Bar 按动作节流 1 秒，拦截音效全局节流 0.5 秒。 */
	public static void lockedAction(final ActionPermission permission) {
		showBlocked("locked:" + permission.getSerializedName(), lockedMessage(permission));
	}

	/** 工具等级受限提示，文案与服务端 {@code TemplockFeedback.tierLocked} 保持一致。 */
	public static void tierLocked(final Block block, final ActionPermission permission) {
		showBlocked("tier:" + permission.getSerializedName(), tierLockedMessage(block, permission));
	}

	private static void showBlocked(final String key, final Component message) {
		long now = System.currentTimeMillis();
		Long last = LAST_ACTION.get(key);

		if (last == null || now - last >= ACTION_THROTTLE_MS) {
			LAST_ACTION.put(key, now);
			Minecraft minecraft = Minecraft.getInstance();

			if (minecraft.gui != null && minecraft.gui.hud != null) {
				minecraft.gui.hud.setOverlayMessage(message, false);
			}
		}

		if (now - lastBlockedSound >= SOUND_THROTTLE_MS) {
			lastBlockedSound = now;
			playUi(SoundEvents.IRON_TRAPDOOR_CLOSE, 0.6F, 1.0F);
		}
	}

	private static Component lockedMessage(final ActionPermission permission) {
		MutableComponent message = Component.translatable("prefix.templock").withStyle(ChatFormatting.RED)
				.append(Component.translatable("msg.templock.locked_action",
						Component.translatable(permission.translationKey())));
		return appendRequires(message, permission);
	}

	private static Component tierLockedMessage(final Block block, final ActionPermission permission) {
		MutableComponent message = Component.translatable("prefix.templock").withStyle(ChatFormatting.RED)
				.append(Component.translatable("msg.templock.tier_locked", block.getName()));
		return appendRequires(message, permission);
	}

	private static Component appendRequires(final MutableComponent message, final ActionPermission permission) {
		TemplateDefinition definition = TemplateRegistry.granting(permission);

		if (definition != null) {
			message.append(Component.translatable("msg.templock.locked_action.requires",
					Component.translatable(definition.translationKey())).withStyle(ChatFormatting.GRAY));
		}

		return message;
	}

	private static void playUi(final SoundEvent event, final float pitch, final float volume) {
		playUi(Holder.direct(event), pitch, volume);
	}

	private static void playUi(final Holder<SoundEvent> event, final float pitch, final float volume) {
		Minecraft minecraft = Minecraft.getInstance();

		if (minecraft.getSoundManager() != null) {
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(event, pitch, volume));
		}
	}
}
