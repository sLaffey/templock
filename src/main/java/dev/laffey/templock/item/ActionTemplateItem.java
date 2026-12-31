package dev.laffey.templock.item;

import java.util.function.Consumer;

import dev.laffey.templock.menu.TemplockMenus;
import dev.laffey.templock.template.TemplateStacks;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** 可装备的具名动作模板。 */
public class ActionTemplateItem extends TemplateItem {
	public ActionTemplateItem(final Properties properties) {
		super(properties);
	}

	@Override
	protected Component displayName(final ItemStack stack) {
		return Component.translatable(this.getDescriptionId())
				.withStyle(TemplateStacks.tier(stack).color());
	}

	@Override
	protected void appendTemplateTooltip(final ItemStack stack, final Consumer<Component> builder) {
		TemplateTooltips.action(stack, builder);
	}

	@Override
	public InteractionResult use(final Level level, final Player player, final InteractionHand hand) {
		if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
			TemplockMenus.openLoadout(serverPlayer);
		}

		return InteractionResult.SUCCESS;
	}
}
