package dev.laffey.templock.action;

import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

/** 模板与权限所属的功能域。 */
public enum ActionDomain implements StringRepresentable {
	MOBILITY("mobility"),
	HARVEST("harvest"),
	CRAFTING("crafting"),
	SURVIVAL("survival"),
	SOCIAL("social");

	private final String id;

	ActionDomain(final String id) {
		this.id = id;
	}

	public String id() {
		return this.id;
	}

	public String translationKey() {
		return "domain.templock." + this.id;
	}

	@Override
	public String getSerializedName() {
		return this.id;
	}

	public static @Nullable ActionDomain byId(final String id) {
		for (ActionDomain domain : values()) {
			if (domain.id.equals(id)) {
				return domain;
			}
		}

		return null;
	}
}
