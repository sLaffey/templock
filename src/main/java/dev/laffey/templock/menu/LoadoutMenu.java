package dev.laffey.templock.menu;

import dev.laffey.templock.config.TemplockConfig;
import dev.laffey.templock.state.LoadoutContainer;
import dev.laffey.templock.state.TemplockAttachments;
import dev.laffey.templock.state.TemplockState;
import dev.laffey.templock.state.TemplockStateOps;
import dev.laffey.templock.template.TemplateStacks;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** 模板装配界面菜单。前 maxSlotCount 个槽位为模板槽，其后是玩家背包。 */
public final class LoadoutMenu extends AbstractContainerMenu {
	public static final int COLUMNS = 4;
	public static final int TEMPLATE_ORIGIN_X = 18;
	public static final int TEMPLATE_ORIGIN_Y = 40;
	public static final int TEMPLATE_SLOT_SPACING = 24;
	public static final int INVENTORY_X = 16;
	private static final int INVENTORY_LABEL_GAP = 14;
	private static final int INVENTORY_SLOT_OFFSET = 12;

	private final LoadoutContainer container;
	private final int templateSlots;

	public LoadoutMenu(final int containerId, final Inventory inventory) {
		super(TemplockMenus.LOADOUT, containerId);
		Player player = inventory.player;
		this.container = new LoadoutContainer(player);
		this.templateSlots = TemplockConfig.get().maxSlotCount;
		this.container.ensureCapacity(this.templateSlots);

		// 4 列排列模板槽，行数随槽位上限变化
		for (int index = 0; index < this.templateSlots; index++) {
			int column = index % COLUMNS;
			int row = index / COLUMNS;
			this.addSlot(new LoadoutSlot(this.container, player, index,
					TEMPLATE_ORIGIN_X + column * TEMPLATE_SLOT_SPACING,
					TEMPLATE_ORIGIN_Y + row * TEMPLATE_SLOT_SPACING));
		}

		this.addStandardInventorySlots(inventory, INVENTORY_X, inventoryYFor(this.templateSlots));
	}

	public static int templateRowsFor(final int templateSlotCount) {
		return Math.max(1, (templateSlotCount + COLUMNS - 1) / COLUMNS);
	}

	/** 背包标题相对界面顶部的 Y 坐标，位于最后一行模板槽下方。 */
	public static int inventoryLabelYFor(final int templateSlotCount) {
		int lastRowBottom = TEMPLATE_ORIGIN_Y + (templateRowsFor(templateSlotCount) - 1) * TEMPLATE_SLOT_SPACING + 16;
		return lastRowBottom + INVENTORY_LABEL_GAP;
	}

	/** 背包首行槽位相对界面顶部的 Y 坐标。 */
	public static int inventoryYFor(final int templateSlotCount) {
		return inventoryLabelYFor(templateSlotCount) + INVENTORY_SLOT_OFFSET;
	}

	public LoadoutContainer container() {
		return this.container;
	}

	public int templateSlotCount() {
		return this.templateSlots;
	}

	@Override
	public boolean stillValid(final Player player) {
		// 打开装配界面属于公理，随时可用
		return true;
	}

	@Override
	public ItemStack quickMoveStack(final Player player, final int slotIndex) {
		if (slotIndex < 0 || slotIndex >= this.slots.size()) {
			return ItemStack.EMPTY;
		}

		Slot slot = this.slots.get(slotIndex);

		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}

		ItemStack stack = slot.getItem();
		ItemStack original = stack.copy();

		if (slotIndex < this.templateSlots) {
			// 模板槽 -> 背包
			TemplockState state = TemplockAttachments.get(player);

			if (!TemplockStateOps.canModifySlot(player, state, slotIndex)) {
				LoadoutSlot.notifyDenied(player, state, slotIndex, false);
				return ItemStack.EMPTY;
			}

			// 模板槽的物品栈直接来自状态；移动前复制，避免 moveItemStackTo 就地改动状态中的引用
			ItemStack moving = stack.copy();

			if (!this.moveItemStackTo(moving, this.templateSlots, this.slots.size(), true)) {
				return ItemStack.EMPTY;
			}

			// 通过槽位写入状态并触发变更冷却
			slot.set(moving.isEmpty() ? ItemStack.EMPTY : moving);
			return original;
		}

		if (TemplateStacks.isActionTemplate(stack)) {
			// 背包 -> 第一个可用模板槽
			if (!this.moveItemStackTo(stack, 0, this.templateSlots, false)) {
				return ItemStack.EMPTY;
			}
		} else {
			// 其他物品：背包内主背包与快捷栏之间整理
			int mainStart = this.templateSlots;
			int mainEnd = this.templateSlots + 27;
			int hotbarEnd = this.slots.size();

			if (slotIndex < mainEnd) {
				if (!this.moveItemStackTo(stack, mainEnd, hotbarEnd, false)) {
					return ItemStack.EMPTY;
				}
			} else if (!this.moveItemStackTo(stack, mainStart, mainEnd, false)) {
				return ItemStack.EMPTY;
			}
		}

		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}

		return original;
	}

	@Override
	public void removed(final Player player) {
		// 槽位内容保存在玩家状态里，关闭界面无需返还；基类仅处理光标上的物品
		super.removed(player);
	}
}
