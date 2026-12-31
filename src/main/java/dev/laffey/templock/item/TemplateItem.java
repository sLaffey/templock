package dev.laffey.templock.item;

import java.util.function.Consumer;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** 模板物品的公共基类：按阶位着色名称并追加结构化 Tooltip。 */
public abstract class TemplateItem extends Item {
	protected TemplateItem(final Item.Properties properties) {
		super(properties);
	}

	protected abstract Component displayName(ItemStack stack);

	protected abstract void appendTemplateTooltip(ItemStack stack, Consumer<Component> builder);

	@Override
	public Component getName(final ItemStack stack) {
		return this.displayName(stack);
	}

	@Override
	public void appendHoverText(final ItemStack stack, final Item.TooltipContext context,
			final TooltipDisplay display, final Consumer<Component> builder, final TooltipFlag flag) {
		this.appendTemplateTooltip(stack, builder);
	}
}
