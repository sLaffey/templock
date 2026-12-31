package dev.laffey.templock.item;

import java.util.function.Consumer;

import dev.laffey.templock.net.TemplockFeedback;
import dev.laffey.templock.template.TemplateStacks;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** 不可装备的升级催化模板。 */
public class CatalystItem extends TemplateItem {
	public CatalystItem(final Properties properties) {
		super(properties);
	}

	@Override
	protected Component displayName(final ItemStack stack) {
		return Component.translatable(this.getDescriptionId()).withStyle(ChatFormatting.AQUA);
	}

	@Override
	protected void appendTemplateTooltip(final ItemStack stack, final Consumer<Component> builder) {
		TemplateTooltips.catalyst(stack, builder);
	}

	@Override
	public InteractionResult use(final Level level, final Player player, final InteractionHand hand) {
		if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
			var definition = TemplateStacks.definition(player.getItemInHand(hand));

			if (definition != null) {
				TemplockFeedback.catalystOnly(serverPlayer, definition);
			}
		}

		return InteractionResult.FAIL;
	}
}
