package dev.laffey.templock.menu;

import dev.laffey.templock.net.TemplockFeedback;
import dev.laffey.templock.state.LoadoutContainer;
import dev.laffey.templock.state.TemplockAttachments;
import dev.laffey.templock.state.TemplockState;
import dev.laffey.templock.state.TemplockStateOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** 模板装配界面中的动作模板槽位。 */
public final class LoadoutSlot extends Slot {
	private final Player player;
	private final int templateIndex;

	public LoadoutSlot(final LoadoutContainer container, final Player player, final int index, final int x, final int y) {
		super(container, index, x, y, Slot.Section.CONTAINER);
		this.player = player;
		this.templateIndex = index;
	}

	@Override
	public boolean mayPlace(final ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}

		TemplockState state = TemplockAttachments.get(this.player);

		if (TemplockStateOps.canPlaceInSlot(this.player, state, this.templateIndex, stack)) {
			return true;
		}

		notifyDenied(this.player, state, this.templateIndex, true);
		return false;
	}

	@Override
	public boolean mayPickup(final Player player) {
		TemplockState state = TemplockAttachments.get(player);

		if (TemplockStateOps.canModifySlot(player, state, this.templateIndex)) {
			return true;
		}

		// 空槽位被点击时不刷屏提示
		if (!this.getItem().isEmpty()) {
			notifyDenied(player, state, this.templateIndex, false);
		}

		return false;
	}

	@Override
	public int getMaxStackSize() {
		return 1;
	}

	@Override
	public int getMaxStackSize(final ItemStack stack) {
		return 1;
	}

	/** 装卸被拒绝时的统一提示。 */
	static void notifyDenied(final Player player, final TemplockState state, final int index, final boolean placing) {
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return;
		}

		String key;

		if (index < 0 || index >= state.slotCount()) {
			key = "msg.templock.slot_unavailable";
		} else if (TemplockStateOps.inCombat(player, state)) {
			key = "msg.templock.combat_locked";
		} else if (TemplockStateOps.slotCoolingDown(player, state, index)) {
			key = "msg.templock.slot_locked";
		} else if (placing) {
			key = "msg.templock.not_equippable";
		} else {
			key = "msg.templock.slot_locked";
		}

		TemplockFeedback.message(serverPlayer, key);
	}
}
