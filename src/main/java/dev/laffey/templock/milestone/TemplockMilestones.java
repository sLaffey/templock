package dev.laffey.templock.milestone;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import dev.laffey.templock.Templock;
import dev.laffey.templock.lifecycle.MilestoneProgress;
import dev.laffey.templock.state.TemplockAttachments;
import dev.laffey.templock.state.TemplockState;
import dev.laffey.templock.state.TemplockStateOps;
import dev.laffey.templock.template.TemplateDefinition;
import dev.laffey.templock.template.TemplateRegistry;
import dev.laffey.templock.template.TemplockItems;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** 里程碑的注册、数据加载、条件判定与奖励发放。 */
public final class TemplockMilestones {
	public static final Identifier RELOAD_ID = Identifier.fromNamespaceAndPath(Templock.MOD_ID, "milestones");

	private static final double MAX_WALK_STEP = 1.5;
	private static final int NEAR_ENTITY_INTERVAL = 20;
	private static final float MILESTONE_SOUND_VOLUME = 0.4F;
	private static final float MILESTONE_SOUND_PITCH = 1.2F;

	private static final Map<UUID, Position> LAST_POSITIONS = new ConcurrentHashMap<>();
	private static final Map<UUID, Integer> PUSH_STREAKS = new ConcurrentHashMap<>();

	private static volatile List<Milestone> milestones = List.of();
	private static long tickCounter;

	private TemplockMilestones() {
	}

	public static void register() {
		ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(RELOAD_ID, new MilestoneReloadListener());
		PlayerBlockBreakEvents.AFTER.register(TemplockMilestones::afterBlockBreak);
		ServerLivingEntityEvents.AFTER_DAMAGE.register(TemplockMilestones::afterDamage);
		ServerLivingEntityEvents.AFTER_DEATH.register(TemplockMilestones::afterDeath);
		ServerTickEvents.END_SERVER_TICK.register(TemplockMilestones::endServerTick);
	}

	/** 当前已加载的里程碑数量。 */
	public static int count() {
		return milestones.size();
	}

	/** 数据包重载时替换定义列表。 */
	static void applyDefinitions(final Map<Identifier, MilestoneDefinition> definitions) {
		List<Milestone> resolved = new ArrayList<>();

		for (Map.Entry<Identifier, MilestoneDefinition> entry : definitions.entrySet()) {
			MilestoneDefinition definition = entry.getValue();
			Identifier templateId = definition.template();
			TemplateDefinition template = TemplateRegistry.byId(templateId);
			Item item = TemplockItems.item(templateId);

			if (template == null || item == null) {
				Templock.LOGGER.warn("Skipping milestone {}: unknown template {}", entry.getKey(), templateId);
				continue;
			}

			List<Condition> conditions = new ArrayList<>();
			int index = 0;

			for (MilestoneCondition raw : definition.conditions()) {
				Condition condition = resolve(raw, templateId.getPath() + "#" + index);

				if (condition != null) {
					conditions.add(condition);
				}

				index++;
			}

			if (conditions.isEmpty()) {
				Templock.LOGGER.warn("Skipping milestone {}: no valid conditions", entry.getKey());
				continue;
			}

			resolved.add(new Milestone(templateId.getPath(), item, List.copyOf(conditions)));
		}

		resolved.sort(Comparator.comparing(Milestone::path));
		milestones = List.copyOf(resolved);
		Templock.LOGGER.info("Loaded {} milestone definitions", resolved.size());
	}

	private static @Nullable Condition resolve(final MilestoneCondition raw, final String key) {
		String type = raw.type();

		return switch (type) {
			case "pickup", "craft", "night_or_pickup" -> new Condition(type, parseItems(raw.items(), key),
					BlockTargets.EMPTY, EntityTargets.EMPTY, raw.count(), raw.distance(), raw.seconds(),
					raw.level(), raw.radius(), key);
			case "mine_count" -> new Condition(type, ItemTargets.EMPTY, parseBlocks(raw.blocks(), key),
					EntityTargets.EMPTY, Math.max(1, raw.count()), raw.distance(), raw.seconds(),
					raw.level(), raw.radius(), key);
			case "kill", "near_entity" -> new Condition(type, ItemTargets.EMPTY, BlockTargets.EMPTY,
					parseEntities(raw.entities(), key), raw.count(), raw.distance(), raw.seconds(),
					raw.level(), Math.max(1.0, raw.radius()), key);
			case "walk_forward", "fall_survive", "push_against_block", "hunger_below", "hurt_by_mob" ->
					new Condition(type, ItemTargets.EMPTY, BlockTargets.EMPTY, EntityTargets.EMPTY,
							raw.count(), raw.distance(), raw.seconds(), raw.level(), raw.radius(), key);
			default -> {
				Templock.LOGGER.warn("Unknown milestone condition type '{}' in {}", type, key);
				yield null;
			}
		};
	}

	private static ItemTargets parseItems(final List<String> targets, final String key) {
		if (targets.isEmpty()) {
			return ItemTargets.EMPTY;
		}

		Set<Identifier> ids = new java.util.HashSet<>();
		List<TagKey<Item>> tags = new ArrayList<>();

		for (String target : targets) {
			if (target.startsWith("#")) {
				Identifier id = Identifier.tryParse(target.substring(1));

				if (id == null) {
					Templock.LOGGER.warn("Invalid item tag '{}' in {}", target, key);
					continue;
				}

				tags.add(TagKey.create(Registries.ITEM, id));
			} else {
				Identifier id = Identifier.tryParse(target);

				if (id == null) {
					Templock.LOGGER.warn("Invalid item id '{}' in {}", target, key);
					continue;
				}

				ids.add(id);
			}
		}

		return new ItemTargets(Set.copyOf(ids), List.copyOf(tags));
	}

	private static BlockTargets parseBlocks(final List<String> targets, final String key) {
		if (targets.isEmpty()) {
			return BlockTargets.EMPTY;
		}

		Set<Identifier> ids = new java.util.HashSet<>();
		List<TagKey<net.minecraft.world.level.block.Block>> tags = new ArrayList<>();

		for (String target : targets) {
			if (target.startsWith("#")) {
				Identifier id = Identifier.tryParse(target.substring(1));

				if (id == null) {
					Templock.LOGGER.warn("Invalid block tag '{}' in {}", target, key);
					continue;
				}

				tags.add(TagKey.create(Registries.BLOCK, id));
			} else {
				Identifier id = Identifier.tryParse(target);

				if (id == null) {
					Templock.LOGGER.warn("Invalid block id '{}' in {}", target, key);
					continue;
				}

				ids.add(id);
			}
		}

		return new BlockTargets(Set.copyOf(ids), List.copyOf(tags));
	}

	private static EntityTargets parseEntities(final List<String> targets, final String key) {
		if (targets.isEmpty()) {
			return EntityTargets.EMPTY;
		}

		Set<Identifier> ids = new java.util.HashSet<>();

		for (String target : targets) {
			Identifier id = Identifier.tryParse(target.startsWith("#") ? target.substring(1) : target);

			if (id == null) {
				Templock.LOGGER.warn("Invalid entity id '{}' in {}", target, key);
				continue;
			}

			ids.add(id);
		}

		return new EntityTargets(Set.copyOf(ids));
	}

	// ------------------------------------------------------------ 事件入口

	private static void afterBlockBreak(final Level level, final Player player, final BlockPos pos,
			final BlockState state, final @Nullable BlockEntity blockEntity) {
		if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
			return;
		}

		List<Milestone> snapshot = milestones;

		if (snapshot.isEmpty()) {
			return;
		}

		TemplockState coreState = TemplockAttachments.get(serverPlayer);

		for (Milestone milestone : snapshot) {
			if (coreState.isUnlocked(milestone.path())) {
				continue;
			}

			for (Condition condition : milestone.conditions()) {
				if (!"mine_count".equals(condition.type()) || !condition.blocks().matches(state)) {
					continue;
				}

				double value = MilestoneProgress.add(serverPlayer, condition.key(), 1.0);

				if (value >= condition.count()) {
					complete(serverPlayer, milestone);
					coreState = TemplockAttachments.get(serverPlayer);
					break;
				}
			}
		}
	}

	private static void afterDamage(final LivingEntity victim, final DamageSource source, final float dealt,
			final float taken, final boolean blocked) {
		if (!(victim instanceof ServerPlayer player)) {
			return;
		}

		Entity attacker = source.getEntity();

		if (!(attacker instanceof LivingEntity) || attacker instanceof Player) {
			return;
		}

		trigger(player, "hurt_by_mob", condition -> true);
	}

	private static void afterDeath(final LivingEntity victim, final DamageSource source) {
		Entity killerEntity = source.getEntity();

		if (!(killerEntity instanceof ServerPlayer killer) || victim == killer) {
			return;
		}

		trigger(killer, "kill", condition -> condition.entities().matches(victim));
	}

	/** ResultSlot#onTake TAIL 调用。 */
	public static void onCraft(final ServerPlayer player, final ItemStack result) {
		if (result.isEmpty()) {
			return;
		}

		trigger(player, "craft", condition -> condition.items().matches(result));
	}

	/** ItemEntity#playerTouch TAIL 调用。 */
	public static void onPickup(final ServerPlayer player, final ItemStack stack) {
		if (stack.isEmpty()) {
			return;
		}

		trigger(player, "pickup", condition -> condition.items().matches(stack));
		trigger(player, "night_or_pickup", condition -> condition.items().matches(stack));
	}

	/** Player#causeFallDamage RETURN 调用。 */
	public static void onFall(final ServerPlayer player, final double fallDistance) {
		if (!player.isAlive()) {
			return;
		}

		trigger(player, "fall_survive", condition -> fallDistance >= condition.distance());
	}

	public static void onPlayerLeave(final UUID playerId) {
		LAST_POSITIONS.remove(playerId);
		PUSH_STREAKS.remove(playerId);
	}

	public static void resetPlayer(final UUID playerId) {
		onPlayerLeave(playerId);
	}

	private static void endServerTick(final MinecraftServer server) {
		List<Milestone> snapshot = milestones;

		if (snapshot.isEmpty()) {
			return;
		}

		tickCounter++;
		boolean scanNear = tickCounter % NEAR_ENTITY_INTERVAL == 0;

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player.isSpectator()) {
				LAST_POSITIONS.remove(player.getUUID());
				PUSH_STREAKS.remove(player.getUUID());
				continue;
			}

			updateWalk(player, snapshot);
			updatePush(player, snapshot);
			updateHunger(player, snapshot);
			updateNight(player, snapshot);

			if (scanNear) {
				updateNearEntities(player, snapshot);
			}
		}
	}

	// ------------------------------------------------------------ 逐 tick 条件

	private static void updateWalk(final ServerPlayer player, final List<Milestone> snapshot) {
		TemplockState state = TemplockAttachments.get(player);

		if (!hasIncomplete(state, snapshot, "walk_forward")) {
			LAST_POSITIONS.remove(player.getUUID());
			return;
		}

		UUID playerId = player.getUUID();
		Position previous = LAST_POSITIONS.get(playerId);
		double x = player.getX();
		double z = player.getZ();
		LAST_POSITIONS.put(playerId, new Position(x, z));

		if (previous == null) {
			return;
		}

		double dx = x - previous.x();
		double dz = z - previous.z();
		double distance = Math.sqrt(dx * dx + dz * dz);

		// 过滤传送与载具/鞘翅造成的单 tick 大位移
		if (distance < 1.0E-4 || distance > MAX_WALK_STEP) {
			return;
		}

		Vec3 look = player.getLookAngle();
		double horizontalLength = Math.sqrt(look.x * look.x + look.z * look.z);

		if (horizontalLength < 1.0E-4) {
			return;
		}

		double forward = (dx * look.x + dz * look.z) / horizontalLength;

		if (forward <= 0.0) {
			return;
		}

		for (Milestone milestone : snapshot) {
			if (state.isUnlocked(milestone.path())) {
				continue;
			}

			for (Condition condition : milestone.conditions()) {
				if (!"walk_forward".equals(condition.type())) {
					continue;
				}

				double value = MilestoneProgress.add(player, condition.key(), forward);

				if (value >= condition.distance()) {
					complete(player, milestone);
					state = TemplockAttachments.get(player);
					break;
				}
			}
		}
	}

	private static void updatePush(final ServerPlayer player, final List<Milestone> snapshot) {
		TemplockState state = TemplockAttachments.get(player);
		UUID playerId = player.getUUID();

		if (!hasIncomplete(state, snapshot, "push_against_block")) {
			PUSH_STREAKS.remove(playerId);
			return;
		}

		if (!isPushingAgainstBlock(player)) {
			PUSH_STREAKS.remove(playerId);
			return;
		}

		int streak = PUSH_STREAKS.getOrDefault(playerId, 0) + 1;
		PUSH_STREAKS.put(playerId, streak);

		for (Milestone milestone : snapshot) {
			if (state.isUnlocked(milestone.path())) {
				continue;
			}

			for (Condition condition : milestone.conditions()) {
				if (!"push_against_block".equals(condition.type())) {
					continue;
				}

				double needed = Math.max(1.0, condition.seconds() * 20.0);

				if (streak >= needed) {
					complete(player, milestone);
					state = TemplockAttachments.get(player);
					break;
				}
			}
		}
	}

	/**
	 * 判定"正在顶住一格高的方块"：在地面、按住前进，且紧贴玩家碰撞箱前方的方块有碰撞体积、其上方可通过。
	 * 不依赖服务端的水平碰撞标志：玩家静止顶墙时该标志会在每刻的移动处理中被重置。
	 */
	private static boolean isPushingAgainstBlock(final ServerPlayer player) {
		if (!player.onGround() || !player.getLastClientInput().forward() || player.isPassenger()) {
			return false;
		}

		Vec3 look = player.getLookAngle();
		double horizontalLength = Math.sqrt(look.x * look.x + look.z * look.z);

		if (horizontalLength < 1.0E-4) {
			return false;
		}

		double nx = look.x / horizontalLength;
		double nz = look.z / horizontalLength;
		double reach = player.getBbWidth() / 2.0 + 0.1;
		BlockPos front = BlockPos.containing(player.getX() + nx * reach, player.getY() + 0.1,
				player.getZ() + nz * reach);
		BlockState frontState = player.level().getBlockState(front);

		if (frontState.getCollisionShape(player.level(), front).isEmpty()) {
			return false;
		}

		BlockPos above = front.above();
		return player.level().getBlockState(above).getCollisionShape(player.level(), above).isEmpty();
	}

	private static void updateHunger(final ServerPlayer player, final List<Milestone> snapshot) {
		TemplockState state = TemplockAttachments.get(player);

		if (!hasIncomplete(state, snapshot, "hunger_below")) {
			return;
		}

		int foodLevel = player.getFoodData().getFoodLevel();
		trigger(player, "hunger_below", condition -> foodLevel < condition.level());
	}

	private static void updateNight(final ServerPlayer player, final List<Milestone> snapshot) {
		if (!player.level().isDarkOutside()) {
			return;
		}

		TemplockState state = TemplockAttachments.get(player);

		if (!hasIncomplete(state, snapshot, "night_or_pickup")) {
			return;
		}

		trigger(player, "night_or_pickup", condition -> true);
	}

	private static void updateNearEntities(final ServerPlayer player, final List<Milestone> snapshot) {
		TemplockState state = TemplockAttachments.get(player);
		double maxRadius = 0.0;
		boolean any = false;

		for (Milestone milestone : snapshot) {
			if (state.isUnlocked(milestone.path())) {
				continue;
			}

			for (Condition condition : milestone.conditions()) {
				if ("near_entity".equals(condition.type())) {
					any = true;
					maxRadius = Math.max(maxRadius, condition.radius());
				}
			}
		}

		if (!any) {
			return;
		}

		AABB box = player.getBoundingBox().inflate(maxRadius);
		List<Entity> nearby = player.level().getEntities(player, box,
				entity -> entity.isAlive() && !(entity instanceof Player));

		if (nearby.isEmpty()) {
			return;
		}

		for (Milestone milestone : snapshot) {
			if (state.isUnlocked(milestone.path())) {
				continue;
			}

			boolean completed = false;

			for (Condition condition : milestone.conditions()) {
				if (!"near_entity".equals(condition.type())) {
					continue;
				}

				double radiusSqr = condition.radius() * condition.radius();

				for (Entity entity : nearby) {
					if (entity.distanceToSqr(player) <= radiusSqr && condition.entities().matches(entity)) {
						complete(player, milestone);
						state = TemplockAttachments.get(player);
						completed = true;
						break;
					}
				}

				if (completed) {
					break;
				}
			}
		}
	}

	// ------------------------------------------------------------ 触发与奖励

	private static void trigger(final ServerPlayer player, final String type,
			final java.util.function.Predicate<Condition> matcher) {
		List<Milestone> snapshot = milestones;

		if (snapshot.isEmpty()) {
			return;
		}

		TemplockState state = TemplockAttachments.get(player);

		for (Milestone milestone : snapshot) {
			if (state.isUnlocked(milestone.path())) {
				continue;
			}

			for (Condition condition : milestone.conditions()) {
				if (!type.equals(condition.type()) || !matcher.test(condition)) {
					continue;
				}

				complete(player, milestone);
				state = TemplockAttachments.get(player);
				break;
			}
		}
	}

	private static void complete(final ServerPlayer player, final Milestone milestone) {
		if (TemplockAttachments.get(player).isUnlocked(milestone.path())) {
			return;
		}

		ItemStack reward = new ItemStack(milestone.item());
		// grant(announce=true) 内部已经 unlock 并按结果发送 toastAcquired / toastStashed
		TemplockStateOps.grant(player, reward, true);
		TemplockStateOps.unlock(player, milestone.path());
		player.playSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, MILESTONE_SOUND_VOLUME,
				MILESTONE_SOUND_PITCH);
	}

	private static boolean hasIncomplete(final TemplockState state, final List<Milestone> snapshot,
			final String type) {
		for (Milestone milestone : snapshot) {
			if (state.isUnlocked(milestone.path())) {
				continue;
			}

			for (Condition condition : milestone.conditions()) {
				if (type.equals(condition.type())) {
					return true;
				}
			}
		}

		return false;
	}

	/** 供命令输出使用：模板路径列表。 */
	public static List<String> templatePaths() {
		return milestones.stream().map(Milestone::path).collect(Collectors.toList());
	}

	private record Position(double x, double z) {
	}

	private record Milestone(String path, Item item, List<Condition> conditions) {
	}

	private record Condition(
			String type,
			ItemTargets items,
			BlockTargets blocks,
			EntityTargets entities,
			int count,
			double distance,
			double seconds,
			int level,
			double radius,
			String key
	) {
	}

	private record ItemTargets(Set<Identifier> ids, List<TagKey<Item>> tags) {
		static final ItemTargets EMPTY = new ItemTargets(Set.of(), List.of());

		boolean matches(final ItemStack stack) {
			if (stack.isEmpty()) {
				return false;
			}

			Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());

			if (id != null && this.ids.contains(id)) {
				return true;
			}

			for (TagKey<Item> tag : this.tags) {
				if (stack.getItem().builtInRegistryHolder().is(tag)) {
					return true;
				}
			}

			return false;
		}
	}

	private record BlockTargets(Set<Identifier> ids, List<TagKey<net.minecraft.world.level.block.Block>> tags) {
		static final BlockTargets EMPTY = new BlockTargets(Set.of(), List.of());

		boolean matches(final BlockState state) {
			Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());

			if (id != null && this.ids.contains(id)) {
				return true;
			}

			for (TagKey<net.minecraft.world.level.block.Block> tag : this.tags) {
				if (state.getBlock().builtInRegistryHolder().is(tag)) {
					return true;
				}
			}

			return false;
		}
	}

	private record EntityTargets(Set<Identifier> ids) {
		static final EntityTargets EMPTY = new EntityTargets(Set.of());

		boolean matches(final Entity entity) {
			Identifier id = EntityType.getKey(entity.getType());
			return id != null && this.ids.contains(id);
		}
	}
}
