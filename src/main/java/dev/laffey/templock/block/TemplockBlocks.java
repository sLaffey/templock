package dev.laffey.templock.block;

import dev.laffey.templock.Templock;
import dev.laffey.templock.station.TemplockStation;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** 功能方块的注册。 */
public final class TemplockBlocks {
	public static Block CRUDE_SMITHING_TABLE;

	private TemplockBlocks() {
	}

	public static void register() {
		Identifier id = Identifier.fromNamespaceAndPath(Templock.MOD_ID, "crude_smithing_table");
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id);
		Block block = new CrudeSmithingTableBlock(
				BlockBehaviour.Properties.of()
						.setId(blockKey)
						.strength(1.0F, 2.5F)
		);
		CRUDE_SMITHING_TABLE = Registry.register(BuiltInRegistries.BLOCK, blockKey, block);

		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id);
		Registry.register(BuiltInRegistries.ITEM, itemKey,
				new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));

		TemplockStation.register();
	}
}
