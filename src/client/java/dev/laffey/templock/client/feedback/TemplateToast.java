package dev.laffey.templock.client.feedback;

import dev.laffey.templock.net.ToastPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** 模板锁 Toast：获得模板、转入暂存、槽位扩容。 */
public final class TemplateToast implements Toast {
	private static final Identifier SYSTEM_SPRITE = Identifier.withDefaultNamespace("toast/system");
	private static final Identifier ADVANCEMENT_SPRITE = Identifier.withDefaultNamespace("toast/advancement");
	private static final long DISPLAY_TIME_MS = 5000L;
	private static final int TITLE_COLOR = -256;
	private static final int BODY_COLOR = -1;
	private final Component title;
	private final Component body;
	private final ItemStack icon;
	private final boolean hasIcon;
	private final Identifier background;
	private final int width;
	private Toast.Visibility wantedVisibility = Toast.Visibility.HIDE;

	public TemplateToast(final ToastPayload payload) {
		int kind = payload.kind();
		ItemStack stack = payload.stack();

		if (kind == ToastPayload.KIND_ACQUIRED) {
			this.title = Component.translatable("toast.templock.acquired.title");
			this.body = stack.isEmpty() ? Component.empty() : stack.getHoverName();
			this.icon = stack;
			this.hasIcon = !stack.isEmpty();
			this.background = ADVANCEMENT_SPRITE;
		} else if (kind == ToastPayload.KIND_STASHED) {
			this.title = Component.translatable("toast.templock.stashed.title");
			this.body = Component.translatable("toast.templock.stashed.body");
			this.icon = ItemStack.EMPTY;
			this.hasIcon = false;
			this.background = SYSTEM_SPRITE;
		} else {
			this.title = Component.translatable("toast.templock.expanded.title");
			this.body = Component.translatable("toast.templock.expanded.body", payload.count());
			this.icon = ItemStack.EMPTY;
			this.hasIcon = false;
			this.background = SYSTEM_SPRITE;
		}

		int textX = this.hasIcon ? 30 : 10;
		Font font = Minecraft.getInstance().font;
		int titleWidth = font.width(this.title);
		int bodyWidth = this.body.getString().isEmpty() ? 0 : font.width(this.body);
		this.width = Math.max(DEFAULT_WIDTH, Math.max(titleWidth, bodyWidth) + textX + 8);
	}

	@Override
	public Toast.Visibility getWantedVisibility() {
		return this.wantedVisibility;
	}

	@Override
	public void update(final ToastManager manager, final long fullyVisibleForMs) {
		long displayTime = (long)(DISPLAY_TIME_MS * manager.getNotificationDisplayTimeMultiplier());
		this.wantedVisibility = fullyVisibleForMs >= displayTime ? Toast.Visibility.HIDE : Toast.Visibility.SHOW;
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics, final Font font, final long fullyVisibleForMs) {
		graphics.blitSprite(GuiPipeline.TEXTURED, this.background, 0, 0, this.width(), this.height());
		int textX = this.hasIcon ? 30 : 10;

		if (this.hasIcon) {
			graphics.fakeItem(this.icon, 8, 8);
		}

		graphics.text(font, this.title, textX, 7, TITLE_COLOR, false);
		graphics.text(font, this.body, textX, 18, BODY_COLOR, false);
	}

	@Override
	public int width() {
		return this.width;
	}
}
