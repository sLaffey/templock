package dev.laffey.templock.station;

import java.util.EnumSet;
import java.util.Optional;

import dev.laffey.templock.Templock;
import dev.laffey.templock.action.ActionPermission;
import dev.laffey.templock.block.TemplockBlocks;
import dev.laffey.templock.recipe.ExpandRecipe;
import dev.laffey.templock.recipe.MergeRecipe;
import dev.laffey.templock.recipe.PromoteRecipe;
import dev.laffey.templock.recipe.TemplockRecipes;
import dev.laffey.templock.template.TemplateStacks;
import dev.laffey.templock.template.TemplateTier;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.tags.ItemTags;

/** 锻造工作站的菜单注册、原版锻造台拦截与配方结算。 */
public final class TemplockStation {
	public static MenuType<TemplockSmithingMenu> SMITHING_MENU;

	private TemplockStation() {
	}

	public static void register() {
		SMITHING_MENU = Registry.register(
				BuiltInRegistries.MENU,
				Identifier.fromNamespaceAndPath(Templock.MOD_ID, "smithing"),
				new MenuType<>(TemplockSmithingMenu::new, FeatureFlags.VANILLA_SET)
		);

		UseBlockCallback.EVENT.register(TemplockStation::onUseBlock);
	}

	private static InteractionResult onUseBlock(
			final Player player,
			final net.minecraft.world.level.Level level,
			final InteractionHand hand,
			final BlockHitResult hitResult
	) {
		if (level.isClientSide() || hand != InteractionHand.MAIN_HAND || player.isSecondaryUseActive()) {
			return InteractionResult.PASS;
		}

		BlockState state = level.getBlockState(hitResult.getBlockPos());

		// 只替换原版锻造台，且不干扰其他模组的方块
		if (state.getBlock() != Blocks.SMITHING_TABLE) {
			return InteractionResult.PASS;
		}

		if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
			serverPlayer.openMenu(new SimpleMenuProvider(
					(id, inventory, p) -> new TemplockSmithingMenu(
							id, inventory, false,
							ContainerLevelAccess.create(level, hitResult.getBlockPos())),
					Component.translatable("container.upgrade")
			));
			serverPlayer.awardStat(net.minecraft.stats.Stats.INTERACT_WITH_SMITHING_TABLE);
		}

		return InteractionResult.SUCCESS;
	}

	public static void openCrude(final Player player, final net.minecraft.world.level.Level level,
			final net.minecraft.core.BlockPos pos) {
		player.openMenu(new SimpleMenuProvider(
				(id, inventory, p) -> new TemplockSmithingMenu(
						id, inventory, true, ContainerLevelAccess.create(level, pos)),
				Component.translatable("gui.templock.smithing.crude_title")
		));
	}

	public record Resolution(ItemStack result, SmithingError error) {
	}

	/** 服务端解析三个输入槽对应的配方结果与错误状态。 */
	public static Resolution resolve(final ServerLevel level, final SmithingRecipeInput input, final boolean crude) {
		// 易碎模板不可作为任何配方输入
		for (int i = 0; i < 3; i++) {
			if (TemplateStacks.isFragile(input.getItem(i))) {
				return new Resolution(ItemStack.EMPTY, SmithingError.NO_RECIPE);
			}
		}

		// 简易锻造台放入 T2/T3 模板时直接提示需要原版锻造台
		if (crude) {
			for (int i = 0; i < 3; i++) {
				ItemStack stack = input.getItem(i);

				if (TemplateStacks.isTemplate(stack) && TemplateStacks.tier(stack).level() >= TemplateTier.T2.level()) {
					return new Resolution(ItemStack.EMPTY, SmithingError.NEED_VANILLA);
				}
			}
		}

		Optional<RecipeHolder<MergeRecipe>> merge = level.recipeAccess().getRecipeFor(TemplockRecipes.MERGE, input, level);

		if (merge.isPresent()) {
			return fromRecipe(merge.get().value().assemble(input), crude);
		}

		Optional<RecipeHolder<PromoteRecipe>> promote = level.recipeAccess().getRecipeFor(TemplockRecipes.PROMOTE, input, level);

		if (promote.isPresent()) {
			return fromRecipe(promote.get().value().assemble(input), crude);
		}

		Optional<RecipeHolder<ExpandRecipe>> expand = level.recipeAccess().getRecipeFor(TemplockRecipes.EXPAND, input, level);

		if (expand.isPresent()) {
			return fromRecipe(expand.get().value().assemble(input), crude);
		}

		// 通用合并：同域、非终极、非易碎的两枚动作模板 + 通用粘合材料
		ItemStack first = input.getItem(0);
		ItemStack second = input.getItem(1);
		ItemStack adhesive = input.getItem(2);

		if (TemplateStacks.isActionTemplate(first) && TemplateStacks.isActionTemplate(second)
				&& !TemplateStacks.isFragile(first) && !TemplateStacks.isFragile(second)
				&& !TemplateStacks.isUltimate(first) && !TemplateStacks.isUltimate(second)
				&& TemplateStacks.domain(first) != null && TemplateStacks.domain(first) == TemplateStacks.domain(second)
				&& isGenericAdhesive(adhesive, crude)) {
			TemplateTier tier = higherTier(TemplateStacks.tier(first), TemplateStacks.tier(second));

			if (crude && tier.level() >= TemplateTier.T2.level()) {
				return new Resolution(ItemStack.EMPTY, SmithingError.NEED_VANILLA);
			}

			EnumSet<ActionPermission> union = EnumSet.noneOf(ActionPermission.class);
			union.addAll(TemplateStacks.permissions(first));
			union.addAll(TemplateStacks.permissions(second));
			ItemStack result = TemplateStacks.composite(union, TemplateStacks.domain(first), tier);
			return new Resolution(result, SmithingError.NONE);
		}

		// 原版锻造配方
		Optional<RecipeHolder<SmithingRecipe>> vanilla = level.recipeAccess().getRecipeFor(RecipeType.SMITHING, input, level);

		if (vanilla.isPresent()) {
			if (crude) {
				return new Resolution(ItemStack.EMPTY, SmithingError.NEED_VANILLA);
			}

			return new Resolution(vanilla.get().value().assemble(input), SmithingError.NONE);
		}

		boolean allFilled = !first.isEmpty() && !second.isEmpty() && !adhesive.isEmpty();
		return new Resolution(ItemStack.EMPTY, allFilled ? SmithingError.NO_RECIPE : SmithingError.NONE);
	}

	private static Resolution fromRecipe(final ItemStack result, final boolean crude) {
		if (result.isEmpty()) {
			return new Resolution(ItemStack.EMPTY, SmithingError.NO_RECIPE);
		}

		if (crude && TemplateStacks.tier(result).level() >= TemplateTier.T2.level()) {
			return new Resolution(ItemStack.EMPTY, SmithingError.NEED_VANILLA);
		}

		return new Resolution(result, SmithingError.NONE);
	}

	private static boolean isGenericAdhesive(final ItemStack stack, final boolean crude) {
		if (stack.isEmpty()) {
			return false;
		}

		return crude ? stack.is(ItemTags.PLANKS) : stack.is(Items.IRON_INGOT);
	}

	private static TemplateTier higherTier(final TemplateTier first, final TemplateTier second) {
		return first.level() >= second.level() ? first : second;
	}
}
