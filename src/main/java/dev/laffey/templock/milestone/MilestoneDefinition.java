package dev.laffey.templock.milestone;

import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;

/**
 * 一个里程碑的定义：奖励模板 + 任意一个满足即达成的条件列表。
 *
 * @param template   奖励模板的物品 ID（templock 命名空间）
 * @param conditions 或关系的条件列表
 */
public record MilestoneDefinition(Identifier template, List<MilestoneCondition> conditions) {
	public static final Codec<MilestoneDefinition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Identifier.CODEC.fieldOf("template").forGetter(MilestoneDefinition::template),
			MilestoneCondition.CODEC.listOf().fieldOf("conditions").forGetter(MilestoneDefinition::conditions)
	).apply(instance, MilestoneDefinition::new));

	public MilestoneDefinition {
		conditions = List.copyOf(conditions);
	}
}
