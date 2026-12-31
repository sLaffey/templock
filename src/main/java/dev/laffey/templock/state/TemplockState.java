package dev.laffey.templock.state;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.laffey.templock.config.TemplockConfig;
import net.minecraft.world.item.ItemStack;

/**
 * 玩家的模板锁状态，存放在实体附件中并同步给本人。
 *
 * <p>所有冷却都以"服务端游戏时间到达时刻"记录，因此状态只在发生变更时写入，不随 tick 递减。
 *
 * @param slotCount           已解锁的槽位数
 * @param slots               槽位内容，长度等于槽位上限
 * @param swapCooldownUntil   每个槽位的变更锁定结束时刻
 * @param combatLockUntil     战斗锁定结束时刻
 * @param resetCooldownUntil  应急重置冷却结束时刻
 * @param reclaimCooldownUntil 里程碑补领冷却结束时刻
 * @param unlocked            已解锁的模板路径（里程碑与战利品）
 * @param pending             待领取缓存中的模板
 * @param starterGranted      是否已发放开局模板
 * @param syncedGameTime      写入状态时的服务端游戏时间，供客户端换算剩余冷却
 */
public record TemplockState(
		int slotCount,
		List<ItemStack> slots,
		List<Long> swapCooldownUntil,
		long combatLockUntil,
		long resetCooldownUntil,
		long reclaimCooldownUntil,
		List<String> unlocked,
		List<ItemStack> pending,
		boolean starterGranted,
		long syncedGameTime
) {
	public static final Codec<TemplockState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.INT.fieldOf("slot_count").forGetter(TemplockState::slotCount),
			Codec.list(ItemStack.OPTIONAL_CODEC).fieldOf("slots").forGetter(TemplockState::slots),
			Codec.list(Codec.LONG).fieldOf("swap_cooldown_until").forGetter(TemplockState::swapCooldownUntil),
			Codec.LONG.fieldOf("combat_lock_until").forGetter(TemplockState::combatLockUntil),
			Codec.LONG.fieldOf("reset_cooldown_until").forGetter(TemplockState::resetCooldownUntil),
			Codec.LONG.fieldOf("reclaim_cooldown_until").forGetter(TemplockState::reclaimCooldownUntil),
			Codec.list(Codec.STRING).fieldOf("unlocked").forGetter(TemplockState::unlocked),
			Codec.list(ItemStack.OPTIONAL_CODEC).fieldOf("pending").forGetter(TemplockState::pending),
			Codec.BOOL.fieldOf("starter_granted").forGetter(TemplockState::starterGranted),
			Codec.LONG.fieldOf("synced_game_time").forGetter(TemplockState::syncedGameTime)
	).apply(instance, TemplockState::new));

	public TemplockState {
		slots = new ArrayList<>(slots);
		swapCooldownUntil = new ArrayList<>(swapCooldownUntil);
		unlocked = List.copyOf(unlocked);
		pending = new ArrayList<>(pending);

		int size = Math.max(slots.size(), swapCooldownUntil.size());

		while (slots.size() < size) {
			slots.add(ItemStack.EMPTY);
		}

		while (swapCooldownUntil.size() < size) {
			swapCooldownUntil.add(0L);
		}

		slots = List.copyOf(slots);
		swapCooldownUntil = List.copyOf(swapCooldownUntil);
		pending = List.copyOf(pending);
	}

	/** 全新玩家的初始状态。 */
	public static TemplockState initial() {
		TemplockConfig config = TemplockConfig.get();
		int max = config.maxSlotCount;
		List<ItemStack> slots = new ArrayList<>();
		List<Long> cooldowns = new ArrayList<>();

		for (int index = 0; index < max; index++) {
			slots.add(ItemStack.EMPTY);
			cooldowns.add(0L);
		}

		return new TemplockState(config.starterSlotCount, slots, cooldowns, 0L, 0L, 0L,
				List.of(), List.of(), false, 0L);
	}

	public ItemStack slot(final int index) {
		return index >= 0 && index < this.slots.size() ? this.slots.get(index) : ItemStack.EMPTY;
	}

	public long slotCooldownUntil(final int index) {
		return index >= 0 && index < this.swapCooldownUntil.size() ? this.swapCooldownUntil.get(index) : 0L;
	}

	public boolean isUnlocked(final String path) {
		return this.unlocked.contains(path);
	}

	public TemplockState withSlot(final int index, final ItemStack stack, final long cooldownUntil) {
		List<ItemStack> nextSlots = new ArrayList<>(this.slots);
		List<Long> nextCooldowns = new ArrayList<>(this.swapCooldownUntil);

		while (nextSlots.size() <= index) {
			nextSlots.add(ItemStack.EMPTY);
			nextCooldowns.add(0L);
		}

		nextSlots.set(index, stack);
		nextCooldowns.set(index, cooldownUntil);
		return new TemplockState(this.slotCount, nextSlots, nextCooldowns, this.combatLockUntil,
				this.resetCooldownUntil, this.reclaimCooldownUntil, this.unlocked, this.pending,
				this.starterGranted, this.syncedGameTime);
	}

	public TemplockState withSlotCount(final int count) {
		return new TemplockState(count, this.slots, this.swapCooldownUntil, this.combatLockUntil,
				this.resetCooldownUntil, this.reclaimCooldownUntil, this.unlocked, this.pending,
				this.starterGranted, this.syncedGameTime);
	}

	public TemplockState withCombatLockUntil(final long until) {
		return new TemplockState(this.slotCount, this.slots, this.swapCooldownUntil, until,
				this.resetCooldownUntil, this.reclaimCooldownUntil, this.unlocked, this.pending,
				this.starterGranted, this.syncedGameTime);
	}

	public TemplockState withResetCooldownUntil(final long until) {
		return new TemplockState(this.slotCount, this.slots, this.swapCooldownUntil, this.combatLockUntil,
				until, this.reclaimCooldownUntil, this.unlocked, this.pending,
				this.starterGranted, this.syncedGameTime);
	}

	public TemplockState withReclaimCooldownUntil(final long until) {
		return new TemplockState(this.slotCount, this.slots, this.swapCooldownUntil, this.combatLockUntil,
				this.resetCooldownUntil, until, this.unlocked, this.pending,
				this.starterGranted, this.syncedGameTime);
	}

	public TemplockState withUnlocked(final String path) {
		if (this.unlocked.contains(path)) {
			return this;
		}

		List<String> next = new ArrayList<>(this.unlocked);
		next.add(path);
		return new TemplockState(this.slotCount, this.slots, this.swapCooldownUntil, this.combatLockUntil,
				this.resetCooldownUntil, this.reclaimCooldownUntil, next, this.pending,
				this.starterGranted, this.syncedGameTime);
	}

	public TemplockState withPending(final List<ItemStack> items) {
		return new TemplockState(this.slotCount, this.slots, this.swapCooldownUntil, this.combatLockUntil,
				this.resetCooldownUntil, this.reclaimCooldownUntil, this.unlocked, items,
				this.starterGranted, this.syncedGameTime);
	}

	public TemplockState withStarterGranted(final boolean granted) {
		return new TemplockState(this.slotCount, this.slots, this.swapCooldownUntil, this.combatLockUntil,
				this.resetCooldownUntil, this.reclaimCooldownUntil, this.unlocked, this.pending,
				granted, this.syncedGameTime);
	}

	public TemplockState withSyncedGameTime(final long gameTime) {
		return new TemplockState(this.slotCount, this.slots, this.swapCooldownUntil, this.combatLockUntil,
				this.resetCooldownUntil, this.reclaimCooldownUntil, this.unlocked, this.pending,
				this.starterGranted, gameTime);
	}
}
