package dev.laffey.templock.component;

import com.mojang.serialization.Codec;
import dev.laffey.templock.Templock;
import dev.laffey.templock.action.ActionDomain;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;

/** 模板物品使用的数据组件。 */
public final class TemplockComponents {
	/** 复合模板的权限集合，以位掩码存储。 */
	public static final DataComponentType<Long> PERMISSIONS = register(
			"permissions",
			DataComponentType.<Long>builder().persistent(Codec.LONG)
	);

	/** 复合模板所属的功能域。 */
	public static final DataComponentType<ActionDomain> DOMAIN = register(
			"domain",
			DataComponentType.<ActionDomain>builder()
					.persistent(StringRepresentable.fromValues(ActionDomain::values))
	);

	/** 复合模板的阶位。 */
	public static final DataComponentType<Integer> TIER = register(
			"tier",
			DataComponentType.<Integer>builder().persistent(Codec.INT)
	);

	/** 易碎标记：不可复制、不可合并、不可交易。 */
	public static final DataComponentType<Boolean> FRAGILE = register(
			"fragile",
			DataComponentType.<Boolean>builder().persistent(Codec.BOOL)
	);

	private TemplockComponents() {
	}

	private static <T> DataComponentType<T> register(final String name, final DataComponentType.Builder<T> builder) {
		return Registry.register(
				BuiltInRegistries.DATA_COMPONENT_TYPE,
				Identifier.fromNamespaceAndPath(Templock.MOD_ID, name),
				builder.build()
		);
	}

	/** 触发类加载，完成组件注册。 */
	public static void register() {
	}
}
