package dev.laffey.templock.item;

import java.util.Set;
import java.util.function.Consumer;

import dev.laffey.templock.action.ActionPermission;
import dev.laffey.templock.template.TemplateDefinition;
import dev.laffey.templock.template.TemplateKind;
import dev.laffey.templock.template.TemplateRegistry;
import dev.laffey.templock.template.TemplateStacks;
import org.jspecify.annotations.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** 模板物品的 Tooltip 文案。 */
public final class TemplateTooltips {
	private static final ChatFormatting LABEL = ChatFormatting.GRAY;
	private static final ChatFormatting VALUE = ChatFormatting.BLUE;

	private TemplateTooltips() {
	}

	public static void action(final ItemStack stack, final Consumer<Component> builder) {
		TemplateDefinition definition = TemplateStacks.definition(stack);

		if (definition == null) {
			return;
		}

		builder.accept(Component.translatable("tooltip.templock.action_template",
				domainName(definition), definition.tier().level()).withStyle(LABEL));
		permissions(stack, builder);
		builder.accept(Component.empty());
		builder.accept(Component.translatable("tooltip.templock.applies_to").withStyle(LABEL));
		builder.accept(Component.translatable("tooltip.templock.action_slot").withStyle(VALUE));
		builder.accept(Component.translatable("tooltip.templock.soulbound").withStyle(ChatFormatting.DARK_GRAY));
		ultimate(stack, builder);
		fragile(stack, builder);
	}

	public static void composite(final ItemStack stack, final Consumer<Component> builder) {
		builder.accept(Component.translatable("tooltip.templock.composite",
				domainName(stack), TemplateStacks.tier(stack).level()).withStyle(LABEL));
		permissions(stack, builder);
		builder.accept(Component.empty());
		builder.accept(Component.translatable("tooltip.templock.composite.hint").withStyle(ChatFormatting.DARK_GRAY));

		TemplateDefinition named = equivalentNamed(stack);

		if (named != null) {
			builder.accept(Component.translatable("tooltip.templock.compressible",
					Component.translatable(named.translationKey())).withStyle(ChatFormatting.YELLOW));
		}

		fragile(stack, builder);
	}

	public static void catalyst(final ItemStack stack, final Consumer<Component> builder) {
		TemplateDefinition definition = TemplateStacks.definition(stack);

		if (definition == null || definition.catalyst() == null) {
			return;
		}

		TemplateDefinition.CatalystInfo info = definition.catalyst();
		builder.accept(Component.translatable("tooltip.templock.catalyst").withStyle(LABEL));
		builder.accept(Component.empty());
		builder.accept(Component.translatable("tooltip.templock.catalyst.base").withStyle(LABEL));
		builder.accept(itemName(info.base()).withStyle(VALUE));
		builder.accept(Component.translatable("tooltip.templock.catalyst.ingredient").withStyle(LABEL));

		for (Identifier ingredient : info.ingredients()) {
			builder.accept(itemName(ingredient).withStyle(VALUE));
		}

		builder.accept(Component.translatable("tooltip.templock.catalyst.result").withStyle(LABEL));
		builder.accept(itemName(info.result()).withStyle(ChatFormatting.YELLOW));
		fragile(stack, builder);
	}

	public static void expansion(final ItemStack stack, final Consumer<Component> builder) {
		TemplateDefinition definition = TemplateStacks.definition(stack);

		if (definition == null) {
			return;
		}

		builder.accept(Component.translatable("tooltip.templock.expansion").withStyle(LABEL));
		builder.accept(Component.empty());
		builder.accept(Component.translatable("tooltip.templock.expansion.effect").withStyle(LABEL));
		builder.accept(Component.translatable("tooltip.templock.expansion.use",
				definition.expansionFrom(), definition.expansionTo()).withStyle(VALUE));
	}

	public static void material(final ItemStack stack, final Consumer<Component> builder) {
		builder.accept(Component.translatable("tooltip.templock.material").withStyle(LABEL));
	}

	private static void permissions(final ItemStack stack, final Consumer<Component> builder) {
		builder.accept(Component.empty());
		builder.accept(Component.translatable("tooltip.templock.grants").withStyle(LABEL));

		for (ActionPermission permission : TemplateStacks.permissions(stack)) {
			builder.accept(Component.translatable(permission.translationKey()).withStyle(VALUE));
		}
	}

	private static void ultimate(final ItemStack stack, final Consumer<Component> builder) {
		if (TemplateStacks.isUltimate(stack)) {
			builder.accept(Component.translatable("tooltip.templock.ultimate")
					.withStyle(ChatFormatting.LIGHT_PURPLE));
		}
	}

	private static void fragile(final ItemStack stack, final Consumer<Component> builder) {
		if (TemplateStacks.isFragile(stack)) {
			builder.accept(Component.translatable("msg.templock.fragile").withStyle(ChatFormatting.DARK_GRAY));
		}
	}

	/** 权限集合与该复合模板完全相同的具名动作模板。 */
	private static @Nullable TemplateDefinition equivalentNamed(final ItemStack stack) {
		Set<ActionPermission> permissions = TemplateStacks.permissions(stack);

		for (TemplateDefinition definition : TemplateRegistry.definitions()) {
			if (definition.kind() == TemplateKind.ACTION && definition.permissions().equals(permissions)) {
				return definition;
			}
		}

		return null;
	}

	private static Component domainName(final TemplateDefinition definition) {
		return definition.domain() == null
				? Component.empty()
				: Component.translatable(definition.domain().translationKey());
	}

	private static Component domainName(final ItemStack stack) {
		return stack.get(dev.laffey.templock.component.TemplockComponents.DOMAIN) == null
				? Component.empty()
				: Component.translatable(stack.get(dev.laffey.templock.component.TemplockComponents.DOMAIN)
						.translationKey());
	}

	private static net.minecraft.network.chat.MutableComponent itemName(final Identifier identifier) {
		return Component.translatable(identifier.toLanguageKey("item"));
	}
}
