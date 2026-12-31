package dev.laffey.templock.client.state;

import dev.laffey.templock.action.ActionPermission;
import dev.laffey.templock.permission.PermissionResolver;
import dev.laffey.templock.state.TemplockAttachments;
import dev.laffey.templock.state.TemplockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** 客户端读取本地玩家的模板权限。没有玩家、非本地玩家或服务端状态尚未同步时全部放行。 */
public final class ClientPermissions {
	// 以服务端附件同步实际到达本地玩家为准；LoadoutScreen 本地 getAttachedOrCreate 不会置位。
	private static @Nullable LocalPlayer syncedPlayer;

	private ClientPermissions() {
	}

	/** 创造/旁观模式、无玩家、非本地玩家或服务端状态尚未同步时跳过拦截。 */
	public static boolean bypass() {
		LocalPlayer player = Minecraft.getInstance().player;

		if (player == null || PermissionResolver.bypass(player)) {
			return true;
		}

		return syncedState(player) == null;
	}

	/** 当前可用权限位掩码；全部放行时返回 -1L（所有位为 1）。 */
	public static long mask() {
		LocalPlayer player = Minecraft.getInstance().player;

		if (player == null || PermissionResolver.bypass(player)) {
			return -1L;
		}

		TemplockState state = syncedState(player);
		return state == null ? -1L : PermissionResolver.mask(state);
	}

	public static boolean has(final ActionPermission permission) {
		LocalPlayer player = Minecraft.getInstance().player;

		if (player == null || PermissionResolver.bypass(player)) {
			return true;
		}

		TemplockState state = syncedState(player);
		return state == null || (PermissionResolver.mask(state) & permission.mask()) != 0L;
	}

	/** 服务端同步的状态写入本地玩家后标记为已同步。 */
	public static void markSynced() {
		LocalPlayer player = Minecraft.getInstance().player;

		if (player != null) {
			syncedPlayer = player;
		}
	}

	/** 同一连接内重生后沿用已同步标记；新玩家实体已由 Fabric 复制旧玩家的附件。 */
	public static void adoptRespawnedPlayer() {
		if (syncedPlayer == null) {
			return;
		}

		LocalPlayer player = Minecraft.getInstance().player;

		if (player != null) {
			syncedPlayer = player;
		}
	}

	public static void reset() {
		syncedPlayer = null;
	}

	/** 本地玩家已收到服务端同步且玩家实例匹配时返回状态，否则返回 null。 */
	public static @Nullable TemplockState syncedState(final @Nullable Player player) {
		Minecraft minecraft = Minecraft.getInstance();

		if (!(player instanceof LocalPlayer local) || local != minecraft.player || local != syncedPlayer) {
			return null;
		}

		return TemplockAttachments.get(local);
	}
}
