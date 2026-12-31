package dev.laffey.templock.recipe;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.laffey.templock.template.TemplateStacks;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.level.Level;

/** 晋升配方：催化模板 + 下位具名模板 + 进阶材料 → 上位具名模板。 */
public record PromoteRecipe(
		TemplateMatcher catalyst,
		TemplateMatcher base,
		Ingredient addition,
		ItemStackTemplate result
) implements Recipe<SmithingRecipeInput> {
	public static final MapCodec<PromoteRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			TemplateMatcher.CODEC.fieldOf("catalyst").forGetter(PromoteRecipe::catalyst),
			TemplateMatcher.CODEC.fieldOf("base").forGetter(PromoteRecipe::base),
			Ingredient.CODEC.fieldOf("addition").forGetter(PromoteRecipe::addition),
			ItemStackTemplate.CODEC.fieldOf("result").forGetter(PromoteRecipe::result)
	).apply(i, PromoteRecipe::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, PromoteRecipe> STREAM_CODEC = new StreamCodec<>() {
		@Override
		public PromoteRecipe decode(final RegistryFriendlyByteBuf buf) {
			return new PromoteRecipe(
					TemplateMatcher.STREAM_CODEC.decode(buf),
					TemplateMatcher.STREAM_CODEC.decode(buf),
					Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
					ItemStackTemplate.STREAM_CODEC.decode(buf)
			);
		}

		@Override
		public void encode(final RegistryFriendlyByteBuf buf, final PromoteRecipe recipe) {
			TemplateMatcher.STREAM_CODEC.encode(buf, recipe.catalyst());
			TemplateMatcher.STREAM_CODEC.encode(buf, recipe.base());
			Ingredient.CONTENTS_STREAM_CODEC.encode(buf, recipe.addition());
			ItemStackTemplate.STREAM_CODEC.encode(buf, recipe.result());
		}
	};

	@Override
	public boolean matches(final SmithingRecipeInput input, final Level level) {
		if (!this.catalyst.matches(input.getItem(0))) {
			return false;
		}

		ItemStack baseStack = input.getItem(1);

		// 下位模板必须是配方指定的具名模板，复合模板不可作为晋升基底
		if (this.base.item() == null || TemplateStacks.isComposite(baseStack)
				|| TemplateStacks.definition(baseStack) == null || !this.base.matches(baseStack)) {
			return false;
		}

		return this.addition.test(input.getItem(2));
	}

	@Override
	public ItemStack assemble(final SmithingRecipeInput input) {
		return this.result.create();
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
	public RecipeSerializer<? extends Recipe<SmithingRecipeInput>> getSerializer() {
		return TemplockRecipes.PROMOTE_SERIALIZER;
	}

	@Override
	public RecipeType<? extends Recipe<SmithingRecipeInput>> getType() {
		return TemplockRecipes.PROMOTE;
	}

	@Override
	public PlacementInfo placementInfo() {
		return PlacementInfo.NOT_PLACEABLE;
	}

	@Override
	public RecipeBookCategory recipeBookCategory() {
		return RecipeBookCategories.SMITHING;
	}
}
