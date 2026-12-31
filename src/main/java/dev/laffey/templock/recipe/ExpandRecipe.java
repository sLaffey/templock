package dev.laffey.templock.recipe;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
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

/** 扩容配方：扩容材料 + 基底 + 进阶材料 → 扩容模板。 */
public record ExpandRecipe(
		TemplateMatcher material,
		Ingredient base,
		Ingredient addition,
		ItemStackTemplate result
) implements Recipe<SmithingRecipeInput> {
	public static final MapCodec<ExpandRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			TemplateMatcher.CODEC.fieldOf("material").forGetter(ExpandRecipe::material),
			Ingredient.CODEC.fieldOf("base").forGetter(ExpandRecipe::base),
			Ingredient.CODEC.fieldOf("addition").forGetter(ExpandRecipe::addition),
			ItemStackTemplate.CODEC.fieldOf("result").forGetter(ExpandRecipe::result)
	).apply(i, ExpandRecipe::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, ExpandRecipe> STREAM_CODEC = new StreamCodec<>() {
		@Override
		public ExpandRecipe decode(final RegistryFriendlyByteBuf buf) {
			return new ExpandRecipe(
					TemplateMatcher.STREAM_CODEC.decode(buf),
					Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
					Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
					ItemStackTemplate.STREAM_CODEC.decode(buf)
			);
		}

		@Override
		public void encode(final RegistryFriendlyByteBuf buf, final ExpandRecipe recipe) {
			TemplateMatcher.STREAM_CODEC.encode(buf, recipe.material());
			Ingredient.CONTENTS_STREAM_CODEC.encode(buf, recipe.base());
			Ingredient.CONTENTS_STREAM_CODEC.encode(buf, recipe.addition());
			ItemStackTemplate.STREAM_CODEC.encode(buf, recipe.result());
		}
	};

	@Override
	public boolean matches(final SmithingRecipeInput input, final Level level) {
		return this.material.matches(input.getItem(0))
				&& this.base.test(input.getItem(1))
				&& this.addition.test(input.getItem(2));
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
		return TemplockRecipes.EXPAND_SERIALIZER;
	}

	@Override
	public RecipeType<? extends Recipe<SmithingRecipeInput>> getType() {
		return TemplockRecipes.EXPAND;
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
