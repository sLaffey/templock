package dev.laffey.templock.template;

import java.util.Collection;
import java.util.Set;

import dev.laffey.templock.Templock;
import dev.laffey.templock.action.ActionDomain;
import dev.laffey.templock.action.ActionPermission;
import dev.laffey.templock.component.TemplockComponents;
import dev.laffey.templock.item.CompositeTemplateItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** 对模板物品堆的读写工具。具名模板的内容来自定义表，复合模板的内容来自数据组件。 */
public final class TemplateStacks {
	public static final String COMPOSITE_PATH = "composite_action_template";

	private TemplateStacks() {
	}

	public static boolean isTemplate(final ItemStack stack) {
		return !stack.isEmpty() && (TemplateRegistry.byItem(stack.getItem()) != null
				|| stack.getItem() instanceof CompositeTemplateItem);
	}

	public static boolean isComposite(final ItemStack stack) {
		return stack.getItem() instanceof CompositeTemplateItem;
	}

	/** 是否为可装备的动作模板（具名或复合）。 */
	public static boolean isActionTemplate(final ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}

		if (stack.getItem() instanceof CompositeTemplateItem) {
			return true;
		}

		TemplateDefinition definition = TemplateRegistry.byItem(stack.getItem());
		return definition != null && definition.kind() == TemplateKind.ACTION;
	}

	public static @Nullable TemplateDefinition definition(final ItemStack stack) {
		return stack.isEmpty() ? null : TemplateRegistry.byItem(stack.getItem());
	}

	public static Set<ActionPermission> permissions(final ItemStack stack) {
		if (stack.isEmpty()) {
			return Set.of();
		}

		if (stack.getItem() instanceof CompositeTemplateItem) {
			Long mask = stack.get(TemplockComponents.PERMISSIONS);
			return mask == null ? Set.of() : ActionPermission.fromMask(mask);
		}

		TemplateDefinition definition = TemplateRegistry.byItem(stack.getItem());
		return definition == null ? Set.of() : definition.permissions();
	}

	public static long mask(final ItemStack stack) {
		return ActionPermission.toMask(permissions(stack));
	}

	public static @Nullable ActionDomain domain(final ItemStack stack) {
		if (stack.isEmpty()) {
			return null;
		}

		if (stack.getItem() instanceof CompositeTemplateItem) {
			return stack.get(TemplockComponents.DOMAIN);
		}

		TemplateDefinition definition = TemplateRegistry.byItem(stack.getItem());
		return definition == null ? null : definition.domain();
	}

	public static TemplateTier tier(final ItemStack stack) {
		if (stack.isEmpty()) {
			return TemplateTier.T0;
		}

		if (stack.getItem() instanceof CompositeTemplateItem) {
			Integer level = stack.get(TemplockComponents.TIER);
			return level == null ? TemplateTier.T0 : TemplateTier.byLevel(level);
		}

		TemplateDefinition definition = TemplateRegistry.byItem(stack.getItem());
		return definition == null ? TemplateTier.T0 : definition.tier();
	}

	/** 终极形态的模板不可再作为合并输入。 */
	public static boolean isUltimate(final ItemStack stack) {
		TemplateDefinition definition = definition(stack);
		return definition != null && definition.ultimate();
	}

	public static boolean isFragile(final ItemStack stack) {
		return stack.has(TemplockComponents.FRAGILE) && Boolean.TRUE.equals(stack.get(TemplockComponents.FRAGILE));
	}

	/** 生成一枚复合模板。 */
	public static ItemStack composite(final Collection<ActionPermission> permissions, final ActionDomain domain,
			final TemplateTier tier) {
		Item item = TemplockItems.item(
				net.minecraft.resources.Identifier.fromNamespaceAndPath(Templock.MOD_ID, COMPOSITE_PATH));

		if (item == null) {
			throw new IllegalStateException("Composite template item is not registered");
		}

		ItemStack stack = new ItemStack(item);
		stack.set(TemplockComponents.PERMISSIONS, ActionPermission.toMask(permissions));
		stack.set(TemplockComponents.DOMAIN, domain);
		stack.set(TemplockComponents.TIER, tier.level());
		return stack;
	}

	/** 返回带易碎标记的副本。 */
	public static ItemStack markFragile(final ItemStack stack) {
		ItemStack copy = stack.copy();
		copy.set(TemplockComponents.FRAGILE, Boolean.TRUE);
		return copy;
	}
}
