package dev.laffey.templock.station;

import dev.laffey.templock.block.TemplockBlocks;
import dev.laffey.templock.net.TemplockFeedback;
import dev.laffey.templock.template.TemplateStacks;
import dev.laffey.templock.template.TemplateTier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.jspecify.annotations.Nullable;

/** 简易锻造台与原版锻造台共用的锻造菜单。 */
public class TemplockSmithingMenu extends AbstractContainerMenu {
	public static final int TEMPLATE_A_SLOT = 0;
	public static final int TEMPLATE_B_SLOT = 1;
	public static final int ADDITION_SLOT = 2;
	public static final int RESULT_SLOT = 3;
	public static final int INV_SLOT_START = 4;
	public static final int INV_SLOT_END = 40;

	private final Player player;
	private final boolean crude;
	private final ContainerLevelAccess access;
	/** 输入容器变更时重新计算结果；26.4 的菜单不会自动监听容器，需在此显式触发。 */
	private final SimpleContainer inputContainer = new SimpleContainer(3) {
		@Override
		public void setChanged() {
			TemplockSmithingMenu.this.slotsChanged(this);
		}
	};

	private final SimpleContainer resultContainer = new SimpleContainer(1) {
		@Override
		public void setChanged() {
			TemplockSmithingMenu.this.slotsChanged(this);
		}
	};
	private final DataSlot errorState = DataSlot.standalone();
	private ItemStack lastResult = ItemStack.EMPTY;
	private boolean updating;

	/** 客户端构造器，由 MenuType 调用。 */
	public TemplockSmithingMenu(final int containerId, final Inventory inventory) {
		this(containerId, inventory, false, ContainerLevelAccess.NULL);
	}

	public TemplockSmithingMenu(final int containerId, final Inventory inventory, final boolean crude,
			final ContainerLevelAccess access) {
		super(TemplockStation.SMITHING_MENU, containerId);
		this.player = inventory.player;
		this.crude = crude;
		this.access = access;

		this.addSlot(new Slot(this.inputContainer, 0, 8, 48, Slot.Section.INPUT) {
			@Override
			public boolean mayPlace(final ItemStack stack) {
				return !TemplateStacks.isFragile(stack);
			}
		});
		this.addSlot(new Slot(this.inputContainer, 1, 26, 48, Slot.Section.INPUT) {
			@Override
			public boolean mayPlace(final ItemStack stack) {
				return !TemplateStacks.isFragile(stack);
			}
		});
		this.addSlot(new Slot(this.inputContainer, 2, 44, 48, Slot.Section.INPUT) {
			@Override
			public boolean mayPlace(final ItemStack stack) {
				return !TemplateStacks.isFragile(stack);
			}
		});
		this.addSlot(new Slot(this.resultContainer, 0, 98, 48, Slot.Section.RESULT) {
			@Override
			public boolean mayPlace(final ItemStack stack) {
				return false;
			}

			@Override
			public boolean mayPickup(final Player player) {
				return TemplockSmithingMenu.this.canTakeResult();
			}

			@Override
			public void onTake(final Player player, final ItemStack carried) {
				TemplockSmithingMenu.this.onTakeResult(player, carried);
			}
		});

		this.addStandardInventorySlots(inventory, 8, 84);
		this.addDataSlot(this.errorState);
	}

	public boolean isCrude() {
		return this.crude;
	}

	public SmithingError errorState() {
		return SmithingError.byOrdinal(this.errorState.get());
	}

	private boolean canTakeResult() {
		return !this.resultContainer.getItem(0).isEmpty() && this.errorState() == SmithingError.NONE;
	}

	private void setError(final SmithingError error) {
		this.errorState.set(error.ordinal());
	}

	@Override
	public void slotsChanged(final Container container) {
		super.slotsChanged(container);

		if (this.updating) {
			return;
		}

		if (container == this.inputContainer) {
			this.createResult();
		}
	}

	public void createResult() {
		if (!(this.player.level() instanceof ServerLevel serverLevel)) {
			return;
		}

		SmithingRecipeInput input = new SmithingRecipeInput(
				this.inputContainer.getItem(0),
				this.inputContainer.getItem(1),
				this.inputContainer.getItem(2)
		);
		TemplockStation.Resolution resolution = TemplockStation.resolve(serverLevel, input, this.crude);
		this.lastResult = resolution.result().copy();
		this.resultContainer.setItem(0, resolution.result());
		this.setError(resolution.error());
	}

	private void onTakeResult(final Player player, final ItemStack carried) {
		// 快捷移动时 carried 可能已被清空，使用最后一次结果快照
		ItemStack taken = carried.isEmpty() ? this.lastResult : carried;
		taken.onCraftedBy(player, taken.getCount());

		if (player instanceof ServerPlayer serverPlayer
				&& TemplateStacks.isUltimate(taken)
				&& TemplateStacks.tier(taken) == TemplateTier.T3) {
			TemplockFeedback.broadcastUltimate(serverPlayer, taken);
		}

		this.updating = true;

		try {
			for (int i = 0; i < 3; i++) {
				ItemStack stack = this.inputContainer.getItem(i);

				if (!stack.isEmpty()) {
					stack.shrink(1);
					this.inputContainer.setItem(i, stack.isEmpty() ? ItemStack.EMPTY : stack);
				}
			}
		} finally {
			this.updating = false;
		}

		this.resultContainer.setItem(0, ItemStack.EMPTY);
		this.createResult();
	}

	@Override
	public boolean canTakeItemForPickAll(final ItemStack carried, final Slot target) {
		return target.container != this.resultContainer && super.canTakeItemForPickAll(carried, target);
	}

	@Override
	public ItemStack quickMoveStack(final Player player, final int slotIndex) {
		ItemStack clicked = ItemStack.EMPTY;
		Slot slot = this.slots.get(slotIndex);

		if (slot != null && slot.hasItem()) {
			ItemStack stack = slot.getItem();
			clicked = stack.copy();

			if (slotIndex == RESULT_SLOT) {
				if (!this.moveItemStackTo(stack, INV_SLOT_START, INV_SLOT_END, true)) {
					return ItemStack.EMPTY;
				}

				slot.onQuickCraft(stack, clicked);
			} else if (slotIndex < RESULT_SLOT) {
				if (!this.moveItemStackTo(stack, INV_SLOT_START, INV_SLOT_END, false)) {
					return ItemStack.EMPTY;
				}
			} else if (this.canMoveIntoInputSlots(stack) && slotIndex < INV_SLOT_START + 27) {
				if (!this.moveItemStackTo(stack, 0, RESULT_SLOT, false)) {
					return ItemStack.EMPTY;
				}
			} else if (slotIndex >= INV_SLOT_START && slotIndex < INV_SLOT_END - 9) {
				if (!this.moveItemStackTo(stack, INV_SLOT_END - 9, INV_SLOT_END, false)) {
					return ItemStack.EMPTY;
				}
			} else if (!this.moveItemStackTo(stack, INV_SLOT_START, INV_SLOT_END - 9, false)) {
				return ItemStack.EMPTY;
			}

			if (stack.isEmpty()) {
				slot.setByPlayer(ItemStack.EMPTY);
			} else {
				slot.setChanged();
			}

			if (stack.getCount() == clicked.getCount()) {
				return ItemStack.EMPTY;
			}

			slot.onTake(player, stack);
		}

		return clicked;
	}

	private boolean canMoveIntoInputSlots(final ItemStack stack) {
		return !TemplateStacks.isFragile(stack);
	}

	@Override
	public boolean stillValid(final Player player) {
		Block block = this.crude ? TemplockBlocks.CRUDE_SMITHING_TABLE : Blocks.SMITHING_TABLE;
		return stillValid(this.access, player, block);
	}

	@Override
	public void removed(final Player player) {
		super.removed(player);
		this.updating = true;

		try {
			this.clearContainer(player, this.inputContainer);
			this.resultContainer.setItem(0, ItemStack.EMPTY);
		} finally {
			this.updating = false;
		}
	}
}
