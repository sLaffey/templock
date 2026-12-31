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

/** 通用复合模板，权限集合由数据组件承载。 */
public class CompositeTemplateItem extends TemplateItem {
	public CompositeTemplateItem(final Properties properties) {
		super(properties);
	}

	@Override
	protected Component displayName(final ItemStack stack) {
		return Component.translatable(this.getDescriptionId())
				.withStyle(TemplateStacks.tier(stack).color());
	}

	@Override
	protected void appendTemplateTooltip(final ItemStack stack, final Consumer<Component> builder) {
		TemplateTooltips.composite(stack, builder);
	}

	@Override
	public InteractionResult use(final Level level, final Player player, final InteractionHand hand) {
		if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
			TemplockMenus.openLoadout(serverPlayer);
		}

		return InteractionResult.SUCCESS;
	}
}
