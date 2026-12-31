package dev.laffey.templock.client.gui;

import java.util.List;

import dev.laffey.templock.menu.LoadoutActionPayload;
import dev.laffey.templock.menu.LoadoutFeedbackPayload;
import dev.laffey.templock.menu.LoadoutMenu;
import dev.laffey.templock.state.TemplockAttachments;
import dev.laffey.templock.state.TemplockState;
import dev.laffey.templock.template.TemplateStacks;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** 模板装配界面。 */
@Environment(EnvType.CLIENT)
public class LoadoutScreen extends AbstractContainerScreen<LoadoutMenu> {
	private static final int IMAGE_WIDTH = 330;
	private static final int MIN_IMAGE_HEIGHT = 192;
	private static final int INVENTORY_HEIGHT = 74;
	private static final int INVENTORY_BOTTOM_MARGIN = 12;
	private static final int PENDING_X = 186;
	private static final int PENDING_TOP = 50;
	private static final int PENDING_ROW_HEIGHT = 19;
	private static final int MAX_PENDING_ROWS = 5;

	private static final int PANEL_BG = 0xFFC6C6C6;
	private static final int PANEL_BORDER = 0xFF373737;
	private static final int SLOT_BG = 0xFF8B8B8B;
	private static final int SLOT_BORDER = 0xFF373737;
	private static final int LOCKED_SLOT_BG = 0xFF6E6E6E;
	private static final int LOCKED_SLOT_BORDER = 0xFF4A4A4A;
	private static final int PENDING_BG = 0xFFB8B8B8;
	private static final int TEXT_COLOR = 0xFF404040;
	private static final int WARN_COLOR = 0xFFAA0000;
	private static final int WHITE = 0xFFFFFFFF;

	private Button resetButton;
	private Button reclaimButton;

	private boolean resetStatusKnown;
	private boolean resetEnabled;
	private long resetReadyAt;
	private boolean reclaimStatusKnown;
	private boolean reclaimEnabled;
	private long reclaimReadyAt;

	private Component feedbackMessage;
	private int feedbackColor;
	private long feedbackUntil;

	public LoadoutScreen(final LoadoutMenu menu, final Inventory inventory, final Component title) {
		super(menu, inventory, title, IMAGE_WIDTH, imageHeightFor(menu.templateSlotCount()));
		this.inventoryLabelX = LoadoutMenu.INVENTORY_X;
		this.inventoryLabelY = LoadoutMenu.inventoryLabelYFor(menu.templateSlotCount());
	}

	private static int imageHeightFor(final int templateSlotCount) {
		int inventoryBottom = LoadoutMenu.inventoryYFor(templateSlotCount) + INVENTORY_HEIGHT;
		return Math.max(MIN_IMAGE_HEIGHT, inventoryBottom + INVENTORY_BOTTOM_MARGIN);
	}

	@Override
	protected void init() {
		super.init();
		int x = this.leftPos;
		int y = this.topPos;

		this.resetButton = Button.builder(
						Component.translatable("gui.templock.reclaim_starter"),
						button -> this.sendAction(LoadoutActionPayload.ACTION_RESET_STARTERS, 0))
				.bounds(x + PENDING_X, y + 148, IMAGE_WIDTH - PENDING_X - 6, 18)
				.build();
		this.reclaimButton = Button.builder(
						Component.translatable("gui.templock.reclaim_milestone"),
						button -> this.sendAction(LoadoutActionPayload.ACTION_RECLAIM_UNLOCKED, 0))
				.bounds(x + PENDING_X, y + 168, IMAGE_WIDTH - PENDING_X - 6, 18)
				.build();
		this.addRenderableWidget(this.resetButton);
		this.addRenderableWidget(this.reclaimButton);
		this.updateButtons();
		// 按钮可用性与冷却以服务端当前配置和状态为准
		this.sendAction(LoadoutActionPayload.ACTION_REQUEST_STATUS, 0);
	}

	@Override
	public void extractBackground(final GuiGraphicsExtractor graphics) {
		super.extractBackground(graphics);
		int x = this.leftPos;
		int y = this.topPos;

		// 主面板
		graphics.fill(x, y, x + IMAGE_WIDTH, y + this.imageHeight, PANEL_BG);
		graphics.outline(x, y, IMAGE_WIDTH, this.imageHeight, PANEL_BORDER);

		// 侧边待领取区域
		graphics.fill(x + PENDING_X - 4, y + 32, x + IMAGE_WIDTH - 6, y + 145, PENDING_BG);
		graphics.outline(x + PENDING_X - 4, y + 32, IMAGE_WIDTH - PENDING_X - 2, 113, SLOT_BORDER);

		TemplockState state = this.state();

		for (int index = 0; index < this.menu.slots.size(); index++) {
			Slot slot = this.menu.slots.get(index);
			int sx = x + slot.x - 1;
			int sy = y + slot.y - 1;
			boolean locked = index < this.menu.templateSlotCount() && index >= state.slotCount();

			graphics.fill(sx, sy, sx + 18, sy + 18, locked ? LOCKED_SLOT_BG : SLOT_BG);
			graphics.outline(sx, sy, 18, 18, locked ? LOCKED_SLOT_BORDER : SLOT_BORDER);
		}
	}

	@Override
	protected void extractLabels(final GuiGraphicsExtractor graphics) {
		TemplockState state = this.state();
		int used = 0;

		for (int index = 0; index < state.slotCount(); index++) {
			if (!state.slot(index).isEmpty()) {
				used++;
			}
		}

		graphics.text(this.font,
				Component.translatable("gui.templock.loadout.title", used, state.slotCount()),
				10, 8, TEXT_COLOR, false);
		graphics.text(this.font, this.playerInventoryTitle,
				this.inventoryLabelX, this.inventoryLabelY, TEXT_COLOR, false);
	}

	@Override
	public void extractContents(final GuiGraphicsExtractor graphics) {
		super.extractContents(graphics);

		TemplockState state = this.state();
		long now = this.clientGameTime(state.syncedGameTime());
		int x = this.leftPos;
		int y = this.topPos;
		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();

		this.extractSlotOverlays(graphics, state, now, x, y, mouseX, mouseY);
		this.extractCombatBanner(graphics, state, now, x, y);

		// 权限重叠警告：紧贴最后一行模板槽下方
		if (hasRedundantPermissions(state)) {
			int rows = LoadoutMenu.templateRowsFor(this.menu.templateSlotCount());
			int warnY = LoadoutMenu.TEMPLATE_ORIGIN_Y + rows * LoadoutMenu.TEMPLATE_SLOT_SPACING - 4;
			graphics.text(this.font, Component.translatable("gui.templock.redundant"),
					x + 10, y + warnY, WARN_COLOR, false);
		}

		this.extractPendingList(graphics, state, x, y, mouseX, mouseY);

		// 操作反馈
		if (this.feedbackMessage != null && System.currentTimeMillis() <= this.feedbackUntil) {
			int textY = y > 14 ? y - 11 : y + this.imageHeight + 4;
			graphics.centeredText(this.font, this.feedbackMessage, x + IMAGE_WIDTH / 2, textY, this.feedbackColor);
		}
	}

	private void extractSlotOverlays(final GuiGraphicsExtractor graphics, final TemplockState state,
			final long now, final int x, final int y, final int mouseX, final int mouseY) {
		for (int index = 0; index < this.menu.templateSlotCount(); index++) {
			Slot slot = this.menu.slots.get(index);
			int sx = x + slot.x - 1;
			int sy = y + slot.y - 1;

			if (index >= state.slotCount()) {
				// 锁定槽位蒙层 + 悬停提示
				graphics.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0x55000000);

				if (this.isHovering(slot.x, slot.y, 16, 16, mouseX, mouseY)) {
					graphics.setComponentTooltipForNextFrame(this.font, List.of(
							Component.translatable("gui.templock.slot.locked", index + 1),
							Component.translatable("gui.templock.slot.locked_hint", index + 1)
					), mouseX, mouseY);
				}

				continue;
			}

			long remaining = state.slotCooldownUntil(index) - now;

			if (remaining > 0) {
				long seconds = (remaining + 19L) / 20L;
				// 半透明遮罩 + 冷却文字
				graphics.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0x99E8E8E8);
				graphics.pose().pushMatrix();
				graphics.pose().translate(sx + 9.0F, sy + 9.0F);
				graphics.pose().scale(0.5F, 0.5F);
				graphics.centeredText(this.font,
						Component.translatable("gui.templock.slot.cooldown", seconds),
						0, -4, WARN_COLOR);
				graphics.pose().popMatrix();
			}
		}
	}

	private void extractCombatBanner(final GuiGraphicsExtractor graphics, final TemplockState state,
			final long now, final int x, final int y) {
		long remaining = state.combatLockUntil() - now;

		if (remaining <= 0) {
			return;
		}

		long seconds = (remaining + 19L) / 20L;
		graphics.fill(x + 2, y + 19, x + IMAGE_WIDTH - 2, y + 31, 0xDD8B0000);
		graphics.centeredText(this.font,
				Component.translatable("gui.templock.combat_lock", seconds),
				x + IMAGE_WIDTH / 2, y + 21, WHITE);
	}

	private void extractPendingList(final GuiGraphicsExtractor graphics, final TemplockState state,
			final int x, final int y, final int mouseX, final int mouseY) {
		int pendingX = x + PENDING_X;
		Component title = Component.translatable("gui.templock.pending");
		graphics.text(this.font, title, pendingX, y + 38, TEXT_COLOR, false);

		List<ItemStack> pending = state.pending();

		if (pending.isEmpty()) {
			graphics.text(this.font, Component.translatable("gui.templock.pending.empty"),
					pendingX, y + PENDING_TOP, 0xFF707070, false);
			return;
		}

		// 红色角标：总数
		String count = String.valueOf(pending.size());
		int badgeX = pendingX + this.font.width(title) + 5;
		int badgeWidth = this.font.width(count) + 4;
		graphics.fill(badgeX, y + 36, badgeX + badgeWidth, y + 47, 0xFFC81E1E);
		graphics.text(this.font, count, badgeX + 2, y + 37, WHITE, false);

		int shown = Math.min(pending.size(), MAX_PENDING_ROWS);

		for (int i = 0; i < shown; i++) {
			ItemStack stack = pending.get(i);
			int ix = pendingX;
			int iy = y + PENDING_TOP + i * PENDING_ROW_HEIGHT;

			graphics.fill(ix - 1, iy - 1, ix + 17, iy + 17, SLOT_BG);
			graphics.outline(ix - 1, iy - 1, 18, 18, SLOT_BORDER);
			graphics.item(stack, ix, iy);
			graphics.itemDecorations(this.font, stack, ix, iy);

			// 红色角标
			graphics.fill(ix + 12, iy - 2, ix + 19, iy + 5, 0xFFC81E1E);

			if (mouseX >= ix - 1 && mouseX < ix + 17 && mouseY >= iy - 1 && mouseY < iy + 17) {
				graphics.setComponentTooltipForNextFrame(this.font, List.of(
						stack.getHoverName(),
						Component.translatable("gui.templock.pending.click")
				), mouseX, mouseY);
			}
		}

		if (pending.size() > shown) {
			graphics.text(this.font, Component.literal("+" + (pending.size() - shown)),
					pendingX + 22, y + PENDING_TOP + (shown - 1) * PENDING_ROW_HEIGHT + 4,
					WARN_COLOR, false);
		}
	}

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
		if (event.button() == 0) {
			int index = this.pendingIndexAt(event.x(), event.y());

			if (index >= 0) {
				this.sendAction(LoadoutActionPayload.ACTION_CLAIM_PENDING, index);
				return true;
			}
		}

		return super.mouseClicked(event, doubleClick);
	}

	private int pendingIndexAt(final double mouseX, final double mouseY) {
		TemplockState state = this.state();
		int shown = Math.min(state.pending().size(), MAX_PENDING_ROWS);
		int ix = this.leftPos + PENDING_X;

		for (int i = 0; i < shown; i++) {
			int iy = this.topPos + PENDING_TOP + i * PENDING_ROW_HEIGHT;

			if (mouseX >= ix - 1 && mouseX < ix + 17 && mouseY >= iy - 1 && mouseY < iy + 17) {
				return i;
			}
		}

		return -1;
	}

	@Override
	protected void containerTick() {
		if (this.feedbackMessage != null && System.currentTimeMillis() > this.feedbackUntil) {
			this.feedbackMessage = null;
		}

		this.updateButtons();
	}

	public void showFeedback(final LoadoutFeedbackPayload payload) {
		switch (payload.kind()) {
			case LoadoutFeedbackPayload.KIND_COOLDOWN -> {
				this.feedbackMessage = Component.translatable("msg.templock.action_cooldown", payload.value());
				this.feedbackColor = WARN_COLOR;
			}
			case LoadoutFeedbackPayload.KIND_NONE -> {
				this.feedbackMessage = Component.translatable("gui.templock.reclaim_none");
				this.feedbackColor = TEXT_COLOR;
			}
			case LoadoutFeedbackPayload.KIND_RECLAIMED -> {
				this.feedbackMessage = Component.translatable("msg.templock.reclaim_result", payload.value());
				this.feedbackColor = 0xFF1E6B1E;
			}
			case LoadoutFeedbackPayload.KIND_INVENTORY_FULL -> {
				this.feedbackMessage = Component.translatable("msg.templock.inventory_full");
				this.feedbackColor = WARN_COLOR;
			}
			case LoadoutFeedbackPayload.KIND_DISABLED -> {
				this.feedbackMessage = Component.translatable("msg.templock.feature_disabled");
				this.feedbackColor = WARN_COLOR;
			}
			case LoadoutFeedbackPayload.KIND_RESET_STATUS -> {
				this.resetStatusKnown = true;
				this.resetEnabled = payload.value() >= 0;
				this.resetReadyAt = payload.value() > 0 ? this.clientGameTime(0L) + payload.value() : 0L;
				this.updateButtons();
				return;
			}
			case LoadoutFeedbackPayload.KIND_RECLAIM_STATUS -> {
				this.reclaimStatusKnown = true;
				this.reclaimEnabled = payload.value() >= 0;
				this.reclaimReadyAt = payload.value() > 0 ? this.clientGameTime(0L) + payload.value() : 0L;
				this.updateButtons();
				return;
			}
			default -> {
				return;
			}
		}

		this.feedbackUntil = System.currentTimeMillis() + 3000L;
	}

	private void updateButtons() {
		this.updateButton(this.resetButton, this.resetStatusKnown, this.resetEnabled, this.resetReadyAt,
				"gui.templock.reclaim_starter.hint");
		this.updateButton(this.reclaimButton, this.reclaimStatusKnown, this.reclaimEnabled, this.reclaimReadyAt,
				"gui.templock.reclaim_milestone.hint");
	}

	private void updateButton(final Button button, final boolean statusKnown, final boolean enabled,
			final long readyAt, final String hintKey) {
		if (button == null) {
			return;
		}

		long remaining = Math.max(0L, readyAt - this.clientGameTime(0L));
		button.active = statusKnown && enabled && remaining <= 0L;
		Component tooltip;

		if (!statusKnown) {
			tooltip = Component.translatable("gui.templock.button.syncing");
		} else if (!enabled) {
			tooltip = Component.translatable("msg.templock.feature_disabled");
		} else if (remaining > 0L) {
			tooltip = Component.translatable("msg.templock.action_cooldown", (remaining + 19L) / 20L);
		} else {
			tooltip = Component.translatable(hintKey);
		}

		button.setTooltip(Tooltip.create(tooltip));
	}

	private void sendAction(final int action, final int index) {
		ClientPlayNetworking.send(new LoadoutActionPayload(action, index));
	}

	private TemplockState state() {
		if (this.minecraft.player == null) {
			return TemplockState.initial();
		}

		return TemplockAttachments.get(this.minecraft.player);
	}

	/**
	 * 客户端与服务端共用同一套游戏时间刻度：客户端每 tick 本地递增，
	 * 并由服务端的 SetTime 包定期校正。冷却时刻以服务端游戏时间记录，直接比较即可。
	 */
	private long clientGameTime(final long fallback) {
		if (this.minecraft != null && this.minecraft.level != null) {
			return this.minecraft.level.getGameTime();
		}

		return fallback;
	}

	private static boolean hasRedundantPermissions(final TemplockState state) {
		int size = Math.min(state.slotCount(), state.slots().size());
		long[] masks = new long[size];

		for (int i = 0; i < size; i++) {
			masks[i] = TemplateStacks.mask(state.slot(i));
		}

		for (int i = 0; i < size; i++) {
			if (masks[i] == 0L) {
				continue;
			}

			for (int j = 0; j < size; j++) {
				if (i == j || masks[j] == 0L) {
					continue;
				}

				// P(S_i) ⊆ P(S_j)
				if ((masks[i] & ~masks[j]) == 0L) {
					return true;
				}
			}
		}

		return false;
	}
}
