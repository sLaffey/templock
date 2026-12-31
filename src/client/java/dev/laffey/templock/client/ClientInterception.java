package dev.laffey.templock.client;

import dev.laffey.templock.action.ActionPermission;
import dev.laffey.templock.client.state.ClientPermissions;
import dev.laffey.templock.permission.ActionRules;
import dev.laffey.templock.template.TemplateStacks;
import net.fabricmc.fabric.api.event.player.ItemEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * 客户端输入与动作拦截的注册入口。
 *
 * <p>移动、视角、挖掘与攻击由 mixin 完成。物品的使用路径（放置方块、锄地、进食、射击等）
 * 在这里拦截：事件只在物品真正被使用时触发，因此不会误伤"打开容器或工作站界面"。
 */
public final class ClientInterception {
	private ClientInterception() {
	}

	public static void register() {
		ItemEvents.USE_ON.register(ClientInterception::useOn);
		ItemEvents.USE.register(ClientInterception::use);
	}

	private static @Nullable InteractionResult useOn(final UseOnContext context) {
		Player player = context.getPlayer();
		Level level = context.getLevel();

		if (player == null || !level.isClientSide() || ClientPermissions.bypass()) {
			return null;
		}

		ItemStack stack = context.getItemInHand();

		if (TemplateStacks.isTemplate(stack)) {
			return null;
		}

		BlockState state = level.getBlockState(context.getClickedPos());
		ActionPermission permission = ActionRules.useBlockPermission(state, stack);

		if (permission == null) {
			permission = ActionRules.useItemPermission(stack);
		}

		if (permission == null || ClientPermissions.has(permission)) {
			return null;
		}

		ClientFeedback.lockedAction(permission);
		return InteractionResult.FAIL;
	}

	private static @Nullable InteractionResult use(final Level level, final Player player, final InteractionHand hand) {
		if (!level.isClientSide() || ClientPermissions.bypass()) {
			return null;
		}

		ItemStack stack = player.getItemInHand(hand);

		if (TemplateStacks.isTemplate(stack)) {
			return null;
		}

		ActionPermission permission = ActionRules.useItemPermission(stack);

		if (permission == null || ClientPermissions.has(permission)) {
			return null;
		}

		ClientFeedback.lockedAction(permission);
		return InteractionResult.FAIL;
	}
}
