package dev.laffey.templock.milestone;

import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * 里程碑条件的数据定义，字段按条件类型取用：
 *
 * <ul>
 *   <li>{@code pickup}/{@code craft}/{@code night_or_pickup}: {@code items}（物品 ID 或 {@code #标签}）</li>
 *   <li>{@code mine_count}: {@code blocks} + {@code count}</li>
 *   <li>{@code walk_forward}/{@code fall_survive}: {@code distance}</li>
 *   <li>{@code push_against_block}: {@code seconds}</li>
 *   <li>{@code hunger_below}: {@code level}</li>
 *   <li>{@code kill}/{@code near_entity}: {@code entities}（{@code near_entity} 可用 {@code radius}）</li>
 *   <li>{@code hurt_by_mob}: 无参数</li>
 * </ul>
 */
public record MilestoneCondition(
		String type,
		List<String> items,
		List<String> blocks,
		List<String> entities,
		int count,
		double distance,
		double seconds,
		int level,
		double radius
) {
	public static final Codec<MilestoneCondition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.STRING.fieldOf("type").forGetter(MilestoneCondition::type),
			Codec.STRING.listOf().optionalFieldOf("items", List.of()).forGetter(MilestoneCondition::items),
			Codec.STRING.listOf().optionalFieldOf("blocks", List.of()).forGetter(MilestoneCondition::blocks),
			Codec.STRING.listOf().optionalFieldOf("entities", List.of()).forGetter(MilestoneCondition::entities),
			Codec.INT.optionalFieldOf("count", 1).forGetter(MilestoneCondition::count),
			Codec.DOUBLE.optionalFieldOf("distance", 0.0).forGetter(MilestoneCondition::distance),
			Codec.DOUBLE.optionalFieldOf("seconds", 0.0).forGetter(MilestoneCondition::seconds),
			Codec.INT.optionalFieldOf("level", 0).forGetter(MilestoneCondition::level),
			Codec.DOUBLE.optionalFieldOf("radius", 8.0).forGetter(MilestoneCondition::radius)
	).apply(instance, MilestoneCondition::new));

	public MilestoneCondition {
		items = List.copyOf(items);
		blocks = List.copyOf(blocks);
		entities = List.copyOf(entities);
	}
}
