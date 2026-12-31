package dev.laffey.templock.item;

import java.util.function.Consumer;

import dev.laffey.templock.state.TemplockStateOps;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** 一次性槽位扩容模板。 */
public class ExpansionItem extends TemplateItem {
	public ExpansionItem(final Properties properties) {
		super(properties);
	}

	@Override
	protected Component displayName(final ItemStack stack) {
		return Component.translatable(this.getDescriptionId()).withStyle(ChatFormatting.GOLD);
	}

	@Override
	protected void appendTemplateTooltip(final ItemStack stack, final Consumer<Component> builder) {
		TemplateTooltips.expansion(stack, builder);
	}

	@Override
	public InteractionResult use(final Level level, final Player player, final InteractionHand hand) {
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}

		if (player instanceof ServerPlayer serverPlayer
				&& TemplockStateOps.tryExpand(serverPlayer, player.getItemInHand(hand))) {
			return InteractionResult.SUCCESS;
		}

		return InteractionResult.FAIL;
	}
}
