package dev.laffey.templock.advancement;

import java.util.LinkedHashSet;
import java.util.Set;

import dev.laffey.templock.Templock;
import dev.laffey.templock.state.TemplockAttachments;
import dev.laffey.templock.state.TemplockState;
import dev.laffey.templock.template.TemplateDefinition;
import dev.laffey.templock.template.TemplateStacks;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 注册模板成就触发器，并周期扫描在线玩家已拥有的具名模板。
 *
 * <p>成就系统自身负责去重，这里只报告玩家当前拥有的模板，不记录已授予状态。
 * 扫描范围限定为装配槽位、待领取列表与背包，背包满时模板仍在待领取列表中可见。
 */
public final class TemplockAdvancements {
	public static final Identifier TRIGGER_ID = Identifier.fromNamespaceAndPath(Templock.MOD_ID, "template_obtained");
	public static final TemplateObtainedTrigger TEMPLATE_OBTAINED = Registry.register(
			BuiltInRegistries.TRIGGER_TYPES, TRIGGER_ID, new TemplateObtainedTrigger());
	private static final int SCAN_INTERVAL_TICKS = 20;
	private static int tickCounter;

	private TemplockAdvancements() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(TemplockAdvancements::onEndTick);
	}

	private static void onEndTick(final MinecraftServer server) {
		if (++tickCounter < SCAN_INTERVAL_TICKS) {
			return;
		}

		tickCounter = 0;

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player.isSpectator()) {
				continue;
			}

			scan(player);
		}
	}

	private static void scan(final ServerPlayer player) {
		TemplockState state = TemplockAttachments.get(player);
		Set<Identifier> owned = new LinkedHashSet<>();

		for (ItemStack stack : state.slots()) {
			collect(stack, owned);
		}

		for (ItemStack stack : state.pending()) {
			collect(stack, owned);
		}

		for (int index = 0; index < player.getInventory().getContainerSize(); index++) {
			collect(player.getInventory().getItem(index), owned);
		}

		for (Identifier id : owned) {
			TEMPLATE_OBTAINED.trigger(player, id);
		}
	}

	private static void collect(final ItemStack stack, final Set<Identifier> owned) {
		TemplateDefinition definition = TemplateStacks.definition(stack);

		// 复合模板没有固定定义，不设成就。
		if (definition != null) {
			owned.add(definition.id());
		}
	}
}
