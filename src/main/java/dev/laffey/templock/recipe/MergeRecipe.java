package dev.laffey.templock.recipe;

import java.util.Optional;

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

/** 合并配方：模板 A + 模板 B（可选）+ 粘合材料 → 具名模板。 */
public record MergeRecipe(
		TemplateMatcher templateA,
		Optional<TemplateMatcher> templateB,
		Ingredient addition,
		ItemStackTemplate result
) implements Recipe<SmithingRecipeInput> {
	public static final MapCodec<MergeRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			TemplateMatcher.CODEC.fieldOf("template_a").forGetter(MergeRecipe::templateA),
			TemplateMatcher.CODEC.optionalFieldOf("template_b").forGetter(MergeRecipe::templateB),
			Ingredient.CODEC.fieldOf("addition").forGetter(MergeRecipe::addition),
			ItemStackTemplate.CODEC.fieldOf("result").forGetter(MergeRecipe::result)
	).apply(i, MergeRecipe::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, MergeRecipe> STREAM_CODEC = new StreamCodec<>() {
		@Override
		public MergeRecipe decode(final RegistryFriendlyByteBuf buf) {
			TemplateMatcher a = TemplateMatcher.STREAM_CODEC.decode(buf);
			boolean hasB = buf.readBoolean();
			TemplateMatcher b = hasB ? TemplateMatcher.STREAM_CODEC.decode(buf) : null;
			Ingredient addition = Ingredient.CONTENTS_STREAM_CODEC.decode(buf);
			ItemStackTemplate result = ItemStackTemplate.STREAM_CODEC.decode(buf);
			return new MergeRecipe(a, Optional.ofNullable(b), addition, result);
		}

		@Override
		public void encode(final RegistryFriendlyByteBuf buf, final MergeRecipe recipe) {
			TemplateMatcher.STREAM_CODEC.encode(buf, recipe.templateA());
			buf.writeBoolean(recipe.templateB().isPresent());

			if (recipe.templateB().isPresent()) {
				TemplateMatcher.STREAM_CODEC.encode(buf, recipe.templateB().get());
			}

			Ingredient.CONTENTS_STREAM_CODEC.encode(buf, recipe.addition());
			ItemStackTemplate.STREAM_CODEC.encode(buf, recipe.result());
		}
	};

	@Override
	public boolean matches(final SmithingRecipeInput input, final Level level) {
		ItemStack a = input.getItem(0);
		ItemStack b = input.getItem(1);

		if (!this.templateA.matches(a)) {
			return false;
		}

		if (this.templateB.isPresent()) {
			if (!this.templateB.get().matches(b)) {
				return false;
			}
		} else if (!b.isEmpty()) {
			return false;
		}

		if (!this.addition.test(input.getItem(2))) {
			return false;
		}

		// 终极形态不可作为合并输入
		return !TemplateStacks.isUltimate(a) && !TemplateStacks.isUltimate(b);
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
		return TemplockRecipes.MERGE_SERIALIZER;
	}

	@Override
	public RecipeType<? extends Recipe<SmithingRecipeInput>> getType() {
		return TemplockRecipes.MERGE;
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
