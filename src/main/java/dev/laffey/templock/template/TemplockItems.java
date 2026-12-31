package dev.laffey.templock.template;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.laffey.templock.Templock;
import dev.laffey.templock.item.ActionTemplateItem;
import dev.laffey.templock.item.CatalystItem;
import dev.laffey.templock.item.CompositeTemplateItem;
import dev.laffey.templock.item.ExpansionItem;
import dev.laffey.templock.item.MaterialItem;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** 全部模板物品的注册与查询。 */
public final class TemplockItems {
	private static final Map<Identifier, Item> ITEMS = new LinkedHashMap<>();

	private TemplockItems() {
	}

	public static void register() {
		for (TemplateDefinition definition : TemplateRegistry.definitions()) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, definition.id());
			Item.Properties properties = new Item.Properties().setId(key).stacksTo(16).fireResistant();
			Item item = switch (definition.kind()) {
				case ACTION -> new ActionTemplateItem(properties);
				case CATALYST -> new CatalystItem(properties);
				case EXPANSION -> new ExpansionItem(properties);
				case MATERIAL -> new MaterialItem(properties);
				case COMPOSITE -> new CompositeTemplateItem(properties);
			};

			ITEMS.put(definition.id(), Registry.register(BuiltInRegistries.ITEM, key, item));
		}

		Identifier compositeId = Identifier.fromNamespaceAndPath(Templock.MOD_ID, TemplateStacks.COMPOSITE_PATH);
		ResourceKey<Item> compositeKey = ResourceKey.create(Registries.ITEM, compositeId);
		Item.Properties compositeProperties = new Item.Properties().setId(compositeKey).stacksTo(1).fireResistant();
		ITEMS.put(compositeId, Registry.register(BuiltInRegistries.ITEM, compositeKey,
				new CompositeTemplateItem(compositeProperties)));
	}

	public static @Nullable Item item(final Identifier identifier) {
		return ITEMS.get(identifier);
	}

	public static ItemStack stack(final Identifier identifier) {
		Item item = ITEMS.get(identifier);

		if (item == null) {
			throw new IllegalArgumentException("Unknown templock item: " + identifier);
		}

		return new ItemStack(item);
	}

	public static Collection<Item> all() {
		return List.copyOf(ITEMS.values());
	}

	/** 创造模式物品栏中展示的全部模板物品。 */
	public static List<ItemStack> allStacks() {
		List<ItemStack> stacks = new ArrayList<>();

		for (Item item : ITEMS.values()) {
			stacks.add(new ItemStack(item));
		}

		for (Identifier key : BuiltInRegistries.ITEM.keySet()) {
			if (Templock.MOD_ID.equals(key.getNamespace()) && !ITEMS.containsKey(key)) {
				stacks.add(new ItemStack(BuiltInRegistries.ITEM.getValue(key)));
			}
		}

		return stacks;
	}
}
