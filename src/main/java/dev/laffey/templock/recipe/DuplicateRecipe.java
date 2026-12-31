package dev.laffey.templock.recipe;

import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.laffey.templock.template.TemplateStacks;
import dev.laffey.templock.template.TemplateTier;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/**
 * 复制配方（3×3 工作台）：7 催化材料 + 1 基底方块 + 1 原模板 → 2 份原模板（保留数据组件）。
 * 材料位置不固定，按份数匹配。
 */
public record DuplicateRecipe(
		Ingredient catalyst,
		Ingredient base,
		List<TemplateTier> tiers,
		int resultCount
) implements CraftingRecipe {
	public static final Codec<TemplateTier> TIER_CODEC = StringRepresentable.fromEnum(TemplateTier::values);

	public static final MapCodec<DuplicateRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			Ingredient.CODEC.fieldOf("catalyst").forGetter(DuplicateRecipe::catalyst),
			Ingredient.CODEC.fieldOf("base").forGetter(DuplicateRecipe::base),
			TIER_CODEC.listOf().fieldOf("tiers").forGetter(DuplicateRecipe::tiers),
			Codec.intRange(1, 64).optionalFieldOf("result_count", 2).forGetter(DuplicateRecipe::resultCount)
	).apply(i, DuplicateRecipe::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, DuplicateRecipe> STREAM_CODEC = new StreamCodec<>() {
		@Override
		public DuplicateRecipe decode(final RegistryFriendlyByteBuf buf) {
			Ingredient catalyst = Ingredient.CONTENTS_STREAM_CODEC.decode(buf);
			Ingredient base = Ingredient.CONTENTS_STREAM_CODEC.decode(buf);
			int tierCount = buf.readVarInt();
			java.util.List<TemplateTier> tiers = new java.util.ArrayList<>(tierCount);

			for (int i = 0; i < tierCount; i++) {
				tiers.add(TemplateTier.byLevel(buf.readVarInt()));
			}

			return new DuplicateRecipe(catalyst, base, List.copyOf(tiers), buf.readVarInt());
		}

		@Override
		public void encode(final RegistryFriendlyByteBuf buf, final DuplicateRecipe recipe) {
			Ingredient.CONTENTS_STREAM_CODEC.encode(buf, recipe.catalyst());
			Ingredient.CONTENTS_STREAM_CODEC.encode(buf, recipe.base());
			buf.writeVarInt(recipe.tiers().size());

			for (TemplateTier tier : recipe.tiers()) {
				buf.writeVarInt(tier.level());
			}

			buf.writeVarInt(recipe.resultCount());
		}
	};

	@Override
	public boolean matches(final CraftingInput input, final Level level) {
		if (input.width() != 3 || input.height() != 3 || input.size() != 9) {
			return false;
		}

		int templateIndex = -1;

		for (int i = 0; i < 9; i++) {
			ItemStack stack = input.getItem(i);

			if (stack.isEmpty()) {
				return false;
			}

			if (TemplateStacks.isActionTemplate(stack)) {
				if (templateIndex != -1) {
					return false;
				}

				templateIndex = i;
			}
		}

		if (templateIndex == -1) {
			return false;
		}

		ItemStack template = input.getItem(templateIndex);

		if (TemplateStacks.isFragile(template) || !this.tiers.contains(TemplateStacks.tier(template))) {
			return false;
		}

		// 其余 8 格必须能分成 1 份基底与 7 份催化材料
		for (int baseIndex = 0; baseIndex < 9; baseIndex++) {
			if (baseIndex == templateIndex || !this.base.test(input.getItem(baseIndex))) {
				continue;
			}

			boolean othersMatch = true;

			for (int i = 0; i < 9; i++) {
				if (i == templateIndex || i == baseIndex) {
					continue;
				}

				if (!this.catalyst.test(input.getItem(i))) {
					othersMatch = false;
					break;
				}
			}

			if (othersMatch) {
				return true;
			}
		}

		return false;
	}

	@Override
	public ItemStack assemble(final CraftingInput input) {
		for (int i = 0; i < input.size(); i++) {
			ItemStack stack = input.getItem(i);

			if (TemplateStacks.isActionTemplate(stack)) {
				return stack.copyWithCount(this.resultCount);
			}
		}

		return ItemStack.EMPTY;
	}

	@Override
	public CraftingBookCategory category() {
		return CraftingBookCategory.MISC;
	}

	@Override
	public boolean isSpecial() {
		return true;
	}

	@Override
	public boolean showNotification() {
		return true;
	}

	@Override
	public String group() {
		return "";
	}

	@Override
	public RecipeSerializer<? extends CraftingRecipe> getSerializer() {
		return TemplockRecipes.DUPLICATE_SERIALIZER;
	}

	@Override
	public RecipeType<CraftingRecipe> getType() {
		return TemplockRecipes.DUPLICATE;
	}

	@Override
	public PlacementInfo placementInfo() {
		return PlacementInfo.NOT_PLACEABLE;
	}

	@Override
	public RecipeBookCategory recipeBookCategory() {
		return RecipeBookCategories.CRAFTING_MISC;
	}
}
