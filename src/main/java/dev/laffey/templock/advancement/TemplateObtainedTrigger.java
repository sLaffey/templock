package dev.laffey.templock.advancement;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.triggers.SimpleCriterionTrigger;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/**
 * 玩家获得某枚具名模板时触发。
 *
 * <p>条件可指定模板标识；省略时匹配任意一枚具名模板，供根成就使用。
 */
public class TemplateObtainedTrigger extends SimpleCriterionTrigger<TemplateObtainedTrigger.TriggerInstance> {
	public static final Codec<TriggerInstance> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Identifier.CODEC.optionalFieldOf("template").forGetter(TriggerInstance::template)
	).apply(instance, TriggerInstance::new));

	@Override
	public Codec<TriggerInstance> codec() {
		return CODEC;
	}

	public void trigger(final ServerPlayer player, final Identifier template) {
		this.trigger(player, instance -> instance.matches(template));
	}

	public record TriggerInstance(Optional<Identifier> template) implements SimpleCriterionTrigger.SimpleInstance {
		public boolean matches(final Identifier obtained) {
			return this.template.isEmpty() || this.template.get().equals(obtained);
		}

		@Override
		public Optional<Holder<LootItemCondition>> player() {
			return Optional.empty();
		}
	}
}
