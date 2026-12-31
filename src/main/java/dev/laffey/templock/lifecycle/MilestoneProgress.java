package dev.laffey.templock.lifecycle;

import java.util.HashMap;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.laffey.templock.Templock;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

/**
 * 里程碑累计型条件的进度计数器（挖掘数量、行走距离）。
 *
 * <p>不写入核心 {@code TemplockState}，作为独立附件持久化并随死亡复制。
 */
public record MilestoneProgress(Map<String, Double> counters) {
	public static final Codec<MilestoneProgress> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.unboundedMap(Codec.STRING, Codec.DOUBLE).fieldOf("counters").forGetter(MilestoneProgress::counters)
	).apply(instance, MilestoneProgress::new));

	public static final AttachmentType<MilestoneProgress> TYPE = AttachmentRegistry.create(
			Identifier.fromNamespaceAndPath(Templock.MOD_ID, "milestone_progress"),
			builder -> builder
					.persistent(CODEC)
					.copyOnDeath()
					.initializer(MilestoneProgress::empty)
	);

	public MilestoneProgress {
		counters = Map.copyOf(counters);
	}

	public static MilestoneProgress empty() {
		return new MilestoneProgress(Map.of());
	}

	/** 触发类加载，完成附件注册。 */
	public static void register() {
	}

	public static double get(final Player player, final String key) {
		return player.getAttachedOrCreate(TYPE).counters().getOrDefault(key, 0.0);
	}

	/** 增加计数并持久化，返回增加后的值。 */
	public static double add(final Player player, final String key, final double delta) {
		MilestoneProgress current = player.getAttachedOrCreate(TYPE);
		double value = current.counters().getOrDefault(key, 0.0) + delta;
		Map<String, Double> next = new HashMap<>(current.counters());
		next.put(key, value);
		player.setAttached(TYPE, new MilestoneProgress(next));
		return value;
	}

	public static void reset(final Player player) {
		player.setAttached(TYPE, empty());
	}
}
