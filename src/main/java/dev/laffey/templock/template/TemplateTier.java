package dev.laffey.templock.template;

import java.util.Locale;

import net.minecraft.ChatFormatting;
import net.minecraft.util.StringRepresentable;

/** 模板阶位，决定名称颜色与可用的工作站。 */
public enum TemplateTier implements StringRepresentable {
	T0(0, ChatFormatting.WHITE),
	T1(1, ChatFormatting.WHITE),
	T2(2, ChatFormatting.YELLOW),
	T3(3, ChatFormatting.LIGHT_PURPLE);

	private final int level;
	private final ChatFormatting color;

	TemplateTier(final int level, final ChatFormatting color) {
		this.level = level;
		this.color = color;
	}

	public int level() {
		return this.level;
	}

	public ChatFormatting color() {
		return this.color;
	}

	@Override
	public String getSerializedName() {
		return name().toLowerCase(Locale.ROOT);
	}

	public static TemplateTier byLevel(final int level) {
		for (TemplateTier tier : values()) {
			if (tier.level == level) {
				return tier;
			}
		}

		return T3;
	}
}
