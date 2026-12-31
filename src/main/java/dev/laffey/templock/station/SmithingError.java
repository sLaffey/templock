package dev.laffey.templock.station;

/** 锻造菜单结果槽的错误状态，通过 DataSlot 同步到客户端。 */
public enum SmithingError {
	NONE(""),
	NO_RECIPE("gui.templock.smithing.no_recipe"),
	NEED_VANILLA("gui.templock.smithing.need_vanilla"),
	TIER_TOO_HIGH("gui.templock.smithing.tier_too_high");

	private final String translationKey;

	SmithingError(final String translationKey) {
		this.translationKey = translationKey;
	}

	public String translationKey() {
		return this.translationKey;
	}

	public static SmithingError byOrdinal(final int ordinal) {
		SmithingError[] values = values();
		return ordinal >= 0 && ordinal < values.length ? values[ordinal] : NONE;
	}
}
