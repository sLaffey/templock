package dev.laffey.templock.state;

import java.util.ArrayList;
import java.util.List;

import dev.laffey.templock.config.TemplockConfig;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 模板槽位的容器视图。服务端写入会更新玩家状态并触发同步；
 * 客户端只读取同步下来的状态，不做本地写入。
 */
public final class LoadoutContainer implements Container {
	private final Player player;
	private int capacityFloor;

	public LoadoutContainer(final Player player) {
		this.player = player;
	}

	public Player player() {
		return this.player;
	}

	private TemplockState state() {
		return TemplockAttachments.get(this.player);
	}

	private boolean isServer() {
		return !this.player.level().isClientSide();
	}

	/**
	 * 保证容器容量至少为指定槽位数。服务端会把旧存档中较短的槽位列表补齐到该长度，
	 * 不改变已有槽位内容与冷却；客户端只提高本地可读容量。
	 */
	public void ensureCapacity(final int size) {
		this.capacityFloor = Math.max(this.capacityFloor, size);

		if (!this.isServer()) {
			return;
		}

		TemplockState current = this.state();

		if (current.slots().size() >= size) {
			return;
		}

		List<ItemStack> slots = new ArrayList<>(current.slots());
		List<Long> cooldowns = new ArrayList<>(current.swapCooldownUntil());

		while (slots.size() < size) {
			slots.add(ItemStack.EMPTY);
			cooldowns.add(0L);
		}

		TemplockAttachments.set(this.player, new TemplockState(current.slotCount(), slots, cooldowns,
				current.combatLockUntil(), current.resetCooldownUntil(), current.reclaimCooldownUntil(),
				current.unlocked(), current.pending(), current.starterGranted(),
				this.player.level().getGameTime()));
	}

	@Override
	public int getContainerSize() {
		return Math.max(this.state().slots().size(), this.capacityFloor);
	}

	@Override
	public boolean isEmpty() {
		for (ItemStack stack : state().slots()) {
			if (!stack.isEmpty()) {
				return false;
			}
		}

		return true;
	}

	@Override
	public ItemStack getItem(final int slot) {
		return state().slot(slot);
	}

	@Override
	public ItemStack removeItem(final int slot, final int count) {
		ItemStack current = state().slot(slot);

		if (current.isEmpty()) {
			return ItemStack.EMPTY;
		}

		ItemStack working = current.copy();
		ItemStack taken = working.split(count);

		if (working.isEmpty()) {
			setItem(slot, ItemStack.EMPTY);
		} else {
			setItem(slot, working);
		}

		return taken;
	}

	@Override
	public ItemStack removeItemNoUpdate(final int slot) {
		ItemStack current = state().slot(slot);

		if (current.isEmpty()) {
			return ItemStack.EMPTY;
		}

		setItem(slot, ItemStack.EMPTY);
		return current.copy();
	}

	@Override
	public void setItem(final int slot, final ItemStack stack) {
		if (!isServer()) {
			return;
		}

		long now = this.player.level().getGameTime();
		long cooldownUntil = now + TemplockConfig.get().swapCooldownTicks;
		TemplockAttachments.update(this.player, state -> state
				.withSlot(slot, stack, cooldownUntil)
				.withSyncedGameTime(now));

		boolean equipping = !stack.isEmpty();
		this.player.level().playSound(null, this.player,
				equipping ? SoundEvents.ARMOR_EQUIP_IRON : SoundEvents.ARMOR_EQUIP_LEATHER,
				SoundSource.PLAYERS, 1.0F, equipping ? 1.1F : 0.9F);
	}

	@Override
	public void setChanged() {
	}

	@Override
	public boolean stillValid(final Player player) {
		return player == this.player;
	}

	@Override
	public void clearContent() {
		if (!isServer()) {
			return;
		}

		TemplockState current = state();

		for (int index = 0; index < current.slots().size(); index++) {
			if (!current.slot(index).isEmpty()) {
				setItem(index, ItemStack.EMPTY);
			}
		}
	}
}
