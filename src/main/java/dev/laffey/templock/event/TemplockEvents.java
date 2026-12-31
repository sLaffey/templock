package dev.laffey.templock.event;

/** 服务端事件监听与 Mixin 的注册入口。 */
public final class TemplockEvents {
	private TemplockEvents() {
	}

	public static void register() {
		ActionGuards.register();
	}
}
