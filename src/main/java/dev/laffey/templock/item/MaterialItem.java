package dev.laffey.templock.item;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** 模板合成材料（空白扩容模板、空白核心）。 */
public class MaterialItem extends TemplateItem {
	public MaterialItem(final Properties properties) {
		super(properties);
	}

	@Override
	protected Component displayName(final ItemStack stack) {
		return Component.translatable(this.getDescriptionId()).withStyle(ChatFormatting.GRAY);
	}

	@Override
	protected void appendTemplateTooltip(final ItemStack stack, final Consumer<Component> builder) {
		TemplateTooltips.material(stack, builder);
	}
}
