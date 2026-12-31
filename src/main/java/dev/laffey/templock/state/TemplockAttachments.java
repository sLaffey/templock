package dev.laffey.templock.state;

import java.util.function.UnaryOperator;

import dev.laffey.templock.Templock;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

/** 玩家状态的附件注册与读写。附件类型在公共代码中注册，两端都可用。 */
public final class TemplockAttachments {
	public static final AttachmentType<TemplockState> STATE = AttachmentRegistry.create(
			Identifier.fromNamespaceAndPath(Templock.MOD_ID, "state"),
			builder -> builder
					.persistent(TemplockState.CODEC)
					.copyOnDeath()
					.initializer(TemplockState::initial)
					.syncWith(ByteBufCodecs.fromCodecWithRegistries(TemplockState.CODEC),
							AttachmentSyncPredicate.targetOnly())
	);

	private TemplockAttachments() {
	}

	/** 触发类加载，完成附件注册。 */
	public static void register() {
	}

	public static TemplockState get(final Player player) {
		return player.getAttachedOrCreate(STATE);
	}

	public static void set(final Player player, final TemplockState state) {
		player.setAttached(STATE, state);
	}

	/** 读取、变换并写回状态，返回新状态。 */
	public static TemplockState update(final Player player, final UnaryOperator<TemplockState> operator) {
		TemplockState next = operator.apply(get(player));
		set(player, next);
		return next;
	}
}
