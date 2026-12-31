package dev.laffey.templock.client.station;

import dev.laffey.templock.station.SmithingError;
import dev.laffey.templock.station.TemplockSmithingMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/** 锻造界面：标题区分工作站类型，结果槽不可用时显示红叉与原因。 */
public class TemplockSmithingScreen extends AbstractContainerScreen<TemplockSmithingMenu> {
	private static final Identifier BACKGROUND =
			Identifier.withDefaultNamespace("textures/gui/container/smithing.png");
	private static final int RESULT_X = 98;
	private static final int RESULT_Y = 48;
	private static final int ERROR_COLOR = 0xFFB02020;
	private static final int CROSS_COLOR = 0xFFFF3333;

	public TemplockSmithingScreen(final TemplockSmithingMenu menu, final Inventory inventory, final Component title) {
		super(menu, inventory, title);
		this.titleLabelX = 8;
		this.titleLabelY = 6;
	}

	@Override
	public void extractBackground(final GuiGraphicsExtractor graphics) {
		super.extractBackground(graphics);
		graphics.blit(GuiPipeline.TEXTURED, BACKGROUND, this.leftPos, this.topPos,
				0.0F, 0.0F, this.imageWidth, this.imageHeight, 256, 256);
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		SmithingError error = this.menu.errorState();

		if (error == SmithingError.NONE) {
			return;
		}

		int x = this.leftPos + RESULT_X;
		int y = this.topPos + RESULT_Y;

		for (int i = 0; i < 15; i++) {
			graphics.fill(x + 1 + i, y + 1 + i, x + 3 + i, y + 3 + i, CROSS_COLOR);
			graphics.fill(x + 14 - i, y + 1 + i, x + 16 - i, y + 3 + i, CROSS_COLOR);
		}

		Component reason = Component.translatable(error.translationKey());
		java.util.List<net.minecraft.util.FormattedCharSequence> lines =
				this.font.split(reason, this.imageWidth - 16);

		for (int i = 0; i < lines.size(); i++) {
			graphics.centeredText(this.font, lines.get(i),
					this.leftPos + this.imageWidth / 2, this.topPos + 27 + i * 9, ERROR_COLOR);
		}
	}
}
