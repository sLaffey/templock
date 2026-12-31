package dev.laffey.templock.permission;

import dev.laffey.templock.action.ActionPermission;
import dev.laffey.templock.template.TemplateStacks;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ArmorSlot;
import net.minecraft.world.inventory.BeaconMenu;
import net.minecraft.world.inventory.BlastFurnaceMenu;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.CrafterMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.SmokerMenu;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SolidBucketItem;
import net.minecraft.world.item.ThrowablePotionItem;
import net.minecraft.world.item.crafting.RecipePropertySet;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.EndGatewayBlock;
import net.minecraft.world.level.block.EndPortalBlock;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * 动作到所需权限的映射。客户端与服务端共用这一份规则，避免两端判定不一致。
 *
 * <p>方法返回 {@code null} 表示该动作属于公理集，不需要任何模板。
 */
public final class ActionRules {
	private ActionRules() {
	}

	private static boolean has(final long mask, final ActionPermission... any) {
		for (ActionPermission permission : any) {
			if ((mask & permission.mask()) != 0L) {
				return true;
			}
		}

		return false;
	}

	// ------------------------------------------------------------------ 破坏方块

	/** 方块所需的工具类别权限（低阶）；方块可空手破坏时返回 null。 */
	public static @Nullable ActionPermission breakToolPermission(final BlockState state) {
		if (!state.requiresCorrectToolForDrops()) {
			return null;
		}

		if (state.is(BlockTags.MINEABLE_WITH_PICKAXE)) {
			return ActionPermission.TOOL_PICKAXE_LOW;
		}

		if (state.is(BlockTags.MINEABLE_WITH_AXE)) {
			return ActionPermission.TOOL_AXE_LOW;
		}

		if (state.is(BlockTags.MINEABLE_WITH_SHOVEL) || state.is(BlockTags.MINEABLE_WITH_HOE)) {
			return ActionPermission.TOOL_SHOVEL_HOE_LOW;
		}

		return ActionPermission.TOOL_PICKAXE_LOW;
	}

	/** 方块所需的工具等级权限；木/石级方块返回 null。 */
	public static @Nullable ActionPermission breakTierPermission(final BlockState state) {
		if (state.is(BlockTags.NEEDS_DIAMOND_TOOL)) {
			return ActionPermission.TOOL_ALL_DIAMOND;
		}

		if (state.is(BlockTags.NEEDS_IRON_TOOL)) {
			return ActionPermission.TOOL_ALL_IRON;
		}

		return null;
	}

	/** 破坏方块时缺失的权限；允许破坏时返回 null。 */
	public static @Nullable ActionPermission missingBreakPermission(final long mask, final BlockState state) {
		if (state.isAir()) {
			return null;
		}

		ActionPermission tool = breakToolPermission(state);

		if (tool == null) {
			return has(mask, ActionPermission.BREAK_BARE_HAND) ? null : ActionPermission.BREAK_BARE_HAND;
		}

		if (!has(mask, tool, ActionPermission.TOOL_ALL_IRON, ActionPermission.TOOL_ALL_DIAMOND)) {
			return tool;
		}

		ActionPermission tier = breakTierPermission(state);

		if (tier == ActionPermission.TOOL_ALL_DIAMOND && !has(mask, ActionPermission.TOOL_ALL_DIAMOND)) {
			return ActionPermission.TOOL_ALL_DIAMOND;
		}

		if (tier == ActionPermission.TOOL_ALL_IRON
				&& !has(mask, ActionPermission.TOOL_ALL_IRON, ActionPermission.TOOL_ALL_DIAMOND)) {
			return ActionPermission.TOOL_ALL_IRON;
		}

		return null;
	}

	public static boolean canBreak(final long mask, final BlockState state) {
		return missingBreakPermission(mask, state) == null;
	}

	// ------------------------------------------------------------------ 使用物品与方块

	/** 右键使用物品所需权限。 */
	public static @Nullable ActionPermission useItemPermission(final ItemStack stack) {
		if (stack.isEmpty()) {
			return null;
		}

		if (TemplateStacks.isTemplate(stack)) {
			// 打开装配界面属于公理
			return null;
		}

		Item item = stack.getItem();

		if (stack.has(DataComponents.CONSUMABLE) || stack.has(DataComponents.FOOD)
				|| item == Items.MILK_BUCKET) {
			return ActionPermission.CONSUME;
		}

		if (item == Items.BOW || item == Items.CROSSBOW || item == Items.TRIDENT
				|| item == Items.FIRE_CHARGE || item == Items.ENDER_PEARL || item == Items.SNOWBALL
				|| item == Items.EGG) {
			return ActionPermission.RANGED;
		}

		if (item == Items.ELYTRA) {
			// 鞘翅带 EQUIPPABLE 组件，必须先于护甲判定
			return ActionPermission.ELYTRA;
		}

		if (item == Items.SHIELD || stack.has(DataComponents.BLOCKS_ATTACKS)) {
			return ActionPermission.ARMOR_OFFHAND_SHIELD;
		}

		Equippable equippable = stack.get(DataComponents.EQUIPPABLE);

		if (equippable != null) {
			EquipmentSlot slot = equippable.slot();

			if (slot == EquipmentSlot.OFFHAND || slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR) {
				return ActionPermission.ARMOR_OFFHAND_SHIELD;
			}

			if (slot == EquipmentSlot.SADDLE || slot.getType() == EquipmentSlot.Type.ANIMAL_ARMOR) {
				// 鞍具与动物护甲属于骑乘/实体交互
				return ActionPermission.ENTITY_INTERACT;
			}
		}

		if (item instanceof BucketItem || item instanceof SolidBucketItem
				|| item == Items.FLINT_AND_STEEL || item == Items.BONE_MEAL) {
			return ActionPermission.USE_BLOCK_ITEMS;
		}

		if (item == Items.FIREWORK_ROCKET) {
			return ActionPermission.FIREWORK_BOOST;
		}

		if (item instanceof ThrowablePotionItem) {
			// 溅射与滞留药水属于投掷物
			return ActionPermission.RANGED;
		}

		if (item == Items.REDSTONE) {
			return ActionPermission.USE_BLOCK_ITEMS;
		}

		if (item == Items.SHEARS || stack.typeHolder().is(ItemTags.HOES) || stack.typeHolder().is(ItemTags.SHOVELS)) {
			// 锄地、铲平、剪方块等右键用法
			return ActionPermission.TOOL_SHOVEL_HOE_LOW;
		}

		if (stack.typeHolder().is(ItemTags.AXES)) {
			// 剥皮、去蜡等右键用法
			return ActionPermission.TOOL_AXE_LOW;
		}

		if (item instanceof BlockItem) {
			return ActionPermission.PLACE_BLOCK;
		}

		return null;
	}

	/** 右键方块所需权限。打开容器与工作站界面属于公理，界面内的存取由菜单规则约束。 */
	public static @Nullable ActionPermission useBlockPermission(final BlockState state, final ItemStack stack) {
		if (state.is(Blocks.OBSIDIAN)
				&& (stack.getItem() == Items.FLINT_AND_STEEL || stack.getItem() == Items.FIRE_CHARGE)) {
			return ActionPermission.NETHER_PORTAL;
		}

		if (state.getBlock() instanceof CakeBlock || state.getBlock() instanceof CandleCakeBlock) {
			// 吃蛋糕走 useWithoutItem，不经过物品使用事件
			return ActionPermission.CONSUME;
		}

		if (state.is(Blocks.END_PORTAL_FRAME) && stack.getItem() == Items.ENDER_EYE) {
			return ActionPermission.END_PORTAL;
		}

		if (state.is(Blocks.RESPAWN_ANCHOR)) {
			return ActionPermission.USE_RESPAWN_ANCHOR;
		}

		if (state.getBlock() instanceof BedBlock) {
			return ActionPermission.SLEEP;
		}

		return null;
	}

	/** 穿越传送门方块所需权限；非传送门返回 null。 */
	public static @Nullable ActionPermission portalPermission(final Block block) {
		if (block instanceof NetherPortalBlock) {
			return ActionPermission.NETHER_PORTAL;
		}

		if (block instanceof EndPortalBlock || block instanceof EndGatewayBlock) {
			return ActionPermission.END_PORTAL;
		}

		return null;
	}

	// ------------------------------------------------------------------ 实体

	public static @Nullable ActionPermission attackPermission(final Entity target) {
		return ActionPermission.MELEE;
	}

	public static @Nullable ActionPermission interactEntityPermission(final Entity target, final ItemStack stack) {
		if (stack.getItem() == Items.SHEARS) {
			return ActionPermission.TOOL_SHOVEL_HOE_LOW;
		}

		return ActionPermission.ENTITY_INTERACT;
	}

	// ------------------------------------------------------------------ 菜单

	/** 在菜单中点击某个槽位所需权限（仅按槽位归属判定）。 */
	public static @Nullable ActionPermission menuPermission(final AbstractContainerMenu menu, final Slot slot) {
		if (menu instanceof InventoryMenu) {
			if (slot instanceof ResultSlot) {
				return ActionPermission.CRAFT_2X2;
			}

			if (slot instanceof ArmorSlot || slot.getSection() == Slot.Section.EQUIPMENT) {
				// 护甲槽与副手槽（背包第 40 格）
				return ActionPermission.ARMOR_OFFHAND_SHIELD;
			}

			return null;
		}

		if (menu instanceof CraftingMenu) {
			return slot instanceof ResultSlot ? ActionPermission.CRAFT_3X3 : null;
		}

		ActionPermission containerPermission = containerMenuPermission(menu);

		if (containerPermission == null) {
			return null;
		}

		if (slot.container instanceof Inventory) {
			// 玩家背包与快捷栏在任意容器界面中都属于公理
			return null;
		}

		return containerPermission;
	}

	private static @Nullable ActionPermission containerMenuPermission(final AbstractContainerMenu menu) {
		if (menu instanceof ChestMenu || menu instanceof HopperMenu || menu instanceof ShulkerBoxMenu
				|| menu instanceof DispenserMenu || menu instanceof CrafterMenu) {
			return ActionPermission.USE_CONTAINER;
		}

		if (menu instanceof AbstractFurnaceMenu) {
			return ActionPermission.USE_FURNACE;
		}

		if (menu instanceof StonecutterMenu || menu instanceof LoomMenu
				|| menu instanceof CartographyTableMenu || menu instanceof GrindstoneMenu) {
			return ActionPermission.USE_WORKSTATION_BLOCK;
		}

		if (menu instanceof AnvilMenu || menu instanceof EnchantmentMenu
				|| menu instanceof BrewingStandMenu || menu instanceof BeaconMenu) {
			return ActionPermission.USE_ARCANE;
		}

		if (menu instanceof MerchantMenu) {
			return ActionPermission.ENTITY_INTERACT;
		}

		return null;
	}

	private static @Nullable ActionPermission missing(final long mask, final @Nullable ActionPermission permission) {
		return permission == null || (mask & permission.mask()) != 0L ? null : permission;
	}

	private static boolean canAccept(final Slot slot, final ItemStack stack) {
		if (!slot.mayPlace(stack)) {
			return false;
		}

		if (!slot.hasItem()) {
			return stack.getCount() <= slot.getMaxStackSize(stack);
		}

		ItemStack existing = slot.getItem();
		return ItemStack.isSameItemSameComponents(existing, stack)
				&& existing.getCount() + stack.getCount() <= slot.getMaxStackSize(stack);
	}

	/** 快速移动（shift 点击）所需权限；覆盖背包自动装备与玩家背包移入容器。 */
	public static @Nullable ActionPermission quickMovePermission(final AbstractContainerMenu menu, final int slotIndex,
			final Player player) {
		if (slotIndex < 0 || slotIndex >= menu.slots.size()) {
			return null;
		}

		Slot slot = menu.slots.get(slotIndex);

		if (!slot.hasItem()) {
			return null;
		}

		ItemStack stack = slot.getItem();

		if (menu instanceof InventoryMenu) {
			if (slot instanceof ResultSlot) {
				return ActionPermission.CRAFT_2X2;
			}

			if (slotIndex < InventoryMenu.ARMOR_SLOT_END) {
				// 产物、2×2 合成格与护甲槽：原版直接移入背包，不触发自动穿戴
				return null;
			}

			EquipmentSlot equipmentSlot = player.getEquipmentSlotForItem(stack);

			if (equipmentSlot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR
					&& !menu.slots.get(InventoryMenu.ARMOR_SLOT_END - 1 - equipmentSlot.getIndex()).hasItem()) {
				return ActionPermission.ARMOR_OFFHAND_SHIELD;
			}

			if (equipmentSlot == EquipmentSlot.OFFHAND
					&& !menu.slots.get(InventoryMenu.SHIELD_SLOT).hasItem()) {
				return ActionPermission.ARMOR_OFFHAND_SHIELD;
			}

			return null;
		}

		if (menu instanceof CraftingMenu) {
			return slot instanceof ResultSlot ? ActionPermission.CRAFT_3X3 : null;
		}

		ActionPermission containerPermission = containerMenuPermission(menu);

		if (containerPermission == null) {
			return null;
		}

		if (!(slot.container instanceof Inventory)) {
			// 从容器或工作站自身槽位移出
			return containerPermission;
		}

		if (menu instanceof MerchantMenu) {
			// 商人界面里玩家背包的 shift 点击只在主背包与快捷栏间移动
			return null;
		}

		if (menu instanceof AbstractFurnaceMenu) {
			boolean smeltable;

			if (menu instanceof BlastFurnaceMenu) {
				smeltable = player.level().recipeAccess()
						.propertySet(RecipePropertySet.BLAST_FURNACE_INPUT).test(stack);
			} else if (menu instanceof SmokerMenu) {
				smeltable = player.level().recipeAccess()
						.propertySet(RecipePropertySet.SMOKER_INPUT).test(stack);
			} else {
				smeltable = player.level().recipeAccess()
						.propertySet(RecipePropertySet.FURNACE_INPUT).test(stack);
			}

			boolean fuel = canAccept(menu.slots.get(AbstractFurnaceMenu.FUEL_SLOT), stack);
			return smeltable || fuel ? ActionPermission.USE_FURNACE : null;
		}

		if (menu instanceof StonecutterMenu) {
			return player.level().recipeAccess().stonecutterRecipes().acceptsInput(stack)
					? ActionPermission.USE_WORKSTATION_BLOCK : null;
		}

		if (menu instanceof BeaconMenu) {
			Slot payment = menu.slots.get(0);
			return !payment.hasItem() && stack.getCount() == 1 && payment.mayPlace(stack)
					? ActionPermission.USE_ARCANE : null;
		}

		for (int i = 0; i < menu.slots.size(); i++) {
			Slot target = menu.slots.get(i);

			if (target.container instanceof Inventory || menuPermission(menu, target) == null) {
				continue;
			}

			if (canAccept(target, stack)) {
				return containerPermission;
			}
		}

		return null;
	}

	/** 菜单点击所需权限；返回首个缺失的权限，允许时返回 null。 */
	public static @Nullable ActionPermission missingClickPermission(final long mask,
			final AbstractContainerMenu menu, final int slotIndex, final ContainerInput containerInput,
			final int buttonNum, final ItemStack carried, final Player player) {
		if (containerInput == ContainerInput.THROW) {
			// 丢弃物品属于公理，包括从护甲槽与副手槽丢弃
			return null;
		}

		if (slotIndex < 0 || slotIndex >= menu.slots.size()) {
			return null;
		}

		Slot slot = menu.slots.get(slotIndex);

		if (containerInput == ContainerInput.QUICK_MOVE) {
			return missing(mask, quickMovePermission(menu, slotIndex, player));
		}

		if (containerInput == ContainerInput.PICKUP_ALL) {
			return missingPickupAllPermission(mask, menu, carried);
		}

		if (containerInput == ContainerInput.SWAP && buttonNum == 40) {
			// 与副手槽交换：既要目标槽位权限，也要副手权限
			ActionPermission slotPermission = swapSlotPermission(menu, slot);
			ActionPermission slotMissing = missing(mask, slotPermission);

			if (slotMissing != null) {
				return slotMissing;
			}

			return missing(mask, ActionPermission.ARMOR_OFFHAND_SHIELD);
		}

		ActionPermission slotPermission;

		if (containerInput == ContainerInput.PICKUP) {
			slotPermission = pickupSlotPermission(menu, slot, carried);
		} else {
			// SWAP、QUICK_CRAFT 都是向目标槽位放入或交换物品
			slotPermission = swapSlotPermission(menu, slot);
		}

		return missing(mask, slotPermission);
	}

	private static @Nullable ActionPermission pickupSlotPermission(final AbstractContainerMenu menu, final Slot slot,
			final ItemStack carried) {
		ActionPermission permission = menuPermission(menu, slot);

		if (permission == null) {
			return null;
		}

		if (!slot.hasItem() && (carried.isEmpty() || !slot.mayPlace(carried))) {
			return null;
		}

		if (permission == ActionPermission.ARMOR_OFFHAND_SHIELD && carried.isEmpty()) {
			// 取出已穿戴的护甲或副手物品不构成穿戴/使用副手
			return null;
		}

		return permission;
	}

	private static @Nullable ActionPermission swapSlotPermission(final AbstractContainerMenu menu, final Slot slot) {
		return menuPermission(menu, slot);
	}

	private static @Nullable ActionPermission missingPickupAllPermission(final long mask,
			final AbstractContainerMenu menu, final ItemStack carried) {
		if (carried.isEmpty() || menu instanceof InventoryMenu || menu instanceof CraftingMenu) {
			// 合成产物已被原版排除在批量收集之外；其余只涉及玩家背包与护甲/副手槽
			return null;
		}

		ActionPermission containerPermission = containerMenuPermission(menu);

		if (containerPermission == null) {
			return null;
		}

		for (Slot slot : menu.slots) {
			if (slot.container instanceof Inventory || !slot.hasItem()
					|| !ItemStack.isSameItemSameComponents(carried, slot.getItem())
					|| !menu.canTakeItemForPickAll(carried, slot)) {
				continue;
			}

			ActionPermission slotPermission = menuPermission(menu, slot);
			ActionPermission slotMissing = missing(mask, slotPermission);

			if (slotMissing != null) {
				return slotMissing;
			}
		}

		return null;
	}

	// ------------------------------------------------------------------ 输入

	/** 按权限裁剪移动输入。客户端与服务端共用。 */
	public static Input sanitizeInput(final Input input, final long mask) {
		return new Input(
				input.forward() && has(mask, ActionPermission.MOVE_FORWARD),
				input.backward() && has(mask, ActionPermission.MOVE_BACKWARD),
				input.left() && has(mask, ActionPermission.MOVE_LEFT),
				input.right() && has(mask, ActionPermission.MOVE_RIGHT),
				input.jump() && has(mask, ActionPermission.JUMP),
				input.shift() && has(mask, ActionPermission.SNEAK),
				input.sprint() && has(mask, ActionPermission.SPRINT)
		);
	}
}
