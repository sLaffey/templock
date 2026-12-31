package dev.laffey.templock.template;

import dev.laffey.templock.Templock;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

/** 创造模式物品栏分组。 */
public final class TemplockCreativeTab {
	public static final ResourceKey<CreativeModeTab> KEY = ResourceKey.create(
			Registries.CREATIVE_MODE_TAB,
			Identifier.fromNamespaceAndPath(Templock.MOD_ID, "templates")
	);

	private TemplockCreativeTab() {
	}

	public static void register() {
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, KEY,
				CreativeModeTab.builder(CreativeModeTab.Row.TOP, 8)
						.title(Component.translatable("itemGroup.templock"))
						.icon(() -> TemplockItems.stack(
								Identifier.fromNamespaceAndPath(Templock.MOD_ID, "free_look_action_template")))
						.displayItems((params, output) -> {
							for (ItemStack stack : TemplockItems.allStacks()) {
								output.accept(stack);
							}
						})
						.build());
	}
}
