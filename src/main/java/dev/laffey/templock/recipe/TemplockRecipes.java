package dev.laffey.templock.recipe;

import dev.laffey.templock.Templock;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;

/** 自定义配方类型与序列化器的注册。 */
public final class TemplockRecipes {
	public static RecipeType<MergeRecipe> MERGE;
	public static RecipeType<PromoteRecipe> PROMOTE;
	public static RecipeType<ExpandRecipe> EXPAND;
	public static RecipeType<CraftingRecipe> DUPLICATE;

	public static RecipeSerializer<MergeRecipe> MERGE_SERIALIZER;
	public static RecipeSerializer<PromoteRecipe> PROMOTE_SERIALIZER;
	public static RecipeSerializer<ExpandRecipe> EXPAND_SERIALIZER;
	public static RecipeSerializer<DuplicateRecipe> DUPLICATE_SERIALIZER;

	private TemplockRecipes() {
	}

	public static void register() {
		MERGE = registerType("merge", new RecipeType<MergeRecipe>() { });
		PROMOTE = registerType("promote", new RecipeType<PromoteRecipe>() { });
		EXPAND = registerType("expand", new RecipeType<ExpandRecipe>() { });
		DUPLICATE = registerType("duplicate", new RecipeType<CraftingRecipe>() { });

		MERGE_SERIALIZER = registerSerializer("merge", new RecipeSerializer<>(MergeRecipe.CODEC, MergeRecipe.STREAM_CODEC));
		PROMOTE_SERIALIZER = registerSerializer("promote", new RecipeSerializer<>(PromoteRecipe.CODEC, PromoteRecipe.STREAM_CODEC));
		EXPAND_SERIALIZER = registerSerializer("expand", new RecipeSerializer<>(ExpandRecipe.CODEC, ExpandRecipe.STREAM_CODEC));
		DUPLICATE_SERIALIZER = registerSerializer("duplicate", new RecipeSerializer<>(DuplicateRecipe.CODEC, DuplicateRecipe.STREAM_CODEC));
	}

	private static Identifier id(final String path) {
		return Identifier.fromNamespaceAndPath(Templock.MOD_ID, path);
	}

	private static <T extends RecipeType<?>> T registerType(final String path, final T type) {
		return Registry.register(BuiltInRegistries.RECIPE_TYPE, id(path), type);
	}

	private static <T extends RecipeSerializer<?>> T registerSerializer(final String path, final T serializer) {
		return Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, id(path), serializer);
	}
}
