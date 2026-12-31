package dev.laffey.templock.recipe.mixin;

import java.util.Optional;

import dev.laffey.templock.recipe.DuplicateRecipe;
import dev.laffey.templock.recipe.TemplockRecipes;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 让 3×3 工作台的配方查询也能命中自定义复制配方。 */
@Mixin(RecipeManager.class)
public abstract class RecipeManagerMixin {
	@Shadow
	@Final
	private RecipeMap recipes;

	@SuppressWarnings({"rawtypes", "unchecked"})
	@Inject(
			method = "getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;",
			at = @At("HEAD"),
			cancellable = true
	)
	private void templock$matchDuplicate(
			final RecipeType type,
			final RecipeInput input,
			final Level level,
			final CallbackInfoReturnable<Optional<RecipeHolder>> cir
	) {
		if (type != RecipeType.CRAFTING || !(input instanceof CraftingInput crafting)) {
			return;
		}

		for (RecipeHolder<?> holder : this.recipes.byType(TemplockRecipes.DUPLICATE)) {
			Recipe<?> recipe = holder.value();

			if (recipe instanceof DuplicateRecipe duplicate && duplicate.matches(crafting, level)) {
				cir.setReturnValue(Optional.of(holder));
				return;
			}
		}
	}
}
