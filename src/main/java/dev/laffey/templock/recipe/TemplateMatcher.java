package dev.laffey.templock.recipe;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.laffey.templock.action.ActionPermission;
import dev.laffey.templock.template.TemplateStacks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * 配方中的模板输入匹配器。支持两种写法：
 * 1. 直接指定物品 ID（JSON 字符串，或 {"item": "..."}）；
 * 2. 权限集包含（{"permissions": [...]}），匹配任意权限集覆盖该集合的具名或复合动作模板。
 */
public record TemplateMatcher(@Nullable Identifier item, Set<ActionPermission> permissions) {
	private record Spec(Optional<Identifier> item, List<ActionPermission> permissions) {
	}

	private static final Codec<Spec> SPEC_CODEC = RecordCodecBuilder.create(i -> i.group(
			Identifier.CODEC.optionalFieldOf("item").forGetter(Spec::item),
			ActionPermission.CODEC.listOf().optionalFieldOf("permissions", List.of()).forGetter(Spec::permissions)
	).apply(i, Spec::new));

	public static final Codec<TemplateMatcher> CODEC = Codec.either(Identifier.CODEC, SPEC_CODEC).xmap(
			either -> either.map(
					TemplateMatcher::ofItem,
					spec -> new TemplateMatcher(spec.item().orElse(null), Set.copyOf(spec.permissions()))
			),
			matcher -> matcher.permissions().isEmpty()
					? Either.left(matcher.item() == null ? Identifier.withDefaultNamespace("air") : matcher.item())
					: Either.right(new Spec(Optional.ofNullable(matcher.item()), List.copyOf(matcher.permissions())))
	);

	public static final StreamCodec<RegistryFriendlyByteBuf, TemplateMatcher> STREAM_CODEC = new StreamCodec<>() {
		@Override
		public TemplateMatcher decode(final RegistryFriendlyByteBuf buf) {
			boolean hasItem = buf.readBoolean();
			Identifier item = hasItem ? Identifier.STREAM_CODEC.decode(buf) : null;
			int count = buf.readVarInt();
			ActionPermission[] all = ActionPermission.values();

			if (count == 0) {
				return new TemplateMatcher(item, Set.of());
			}

			java.util.EnumSet<ActionPermission> permissions = java.util.EnumSet.noneOf(ActionPermission.class);

			for (int i = 0; i < count; i++) {
				int ordinal = buf.readVarInt();

				if (ordinal >= 0 && ordinal < all.length) {
					permissions.add(all[ordinal]);
				}
			}

			return new TemplateMatcher(item, permissions);
		}

		@Override
		public void encode(final RegistryFriendlyByteBuf buf, final TemplateMatcher matcher) {
			buf.writeBoolean(matcher.item() != null);

			if (matcher.item() != null) {
				Identifier.STREAM_CODEC.encode(buf, matcher.item());
			}

			buf.writeVarInt(matcher.permissions().size());

			for (ActionPermission permission : matcher.permissions()) {
				buf.writeVarInt(permission.ordinal());
			}
		}
	};

	public static TemplateMatcher ofItem(final Identifier item) {
		return new TemplateMatcher(item, Set.of());
	}

	public static TemplateMatcher ofPermissions(final Collection<ActionPermission> permissions) {
		return new TemplateMatcher(null, Set.copyOf(permissions));
	}

	/** 易碎模板不能作为任何配方输入。 */
	public boolean matches(final ItemStack stack) {
		if (stack.isEmpty() || TemplateStacks.isFragile(stack)) {
			return false;
		}

		if (this.item != null) {
			Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());

			if (!this.item.equals(key)) {
				return false;
			}
		}

		if (!this.permissions.isEmpty()) {
			if (!TemplateStacks.isActionTemplate(stack)) {
				return false;
			}

			if (!TemplateStacks.permissions(stack).containsAll(this.permissions)) {
				return false;
			}
		}

		return this.item != null || !this.permissions.isEmpty();
	}
}
