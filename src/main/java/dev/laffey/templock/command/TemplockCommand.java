package dev.laffey.templock.command;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.laffey.templock.Templock;
import dev.laffey.templock.config.TemplockConfig;
import dev.laffey.templock.lifecycle.MilestoneProgress;
import dev.laffey.templock.milestone.TemplockMilestones;
import dev.laffey.templock.permission.PermissionResolver;
import dev.laffey.templock.state.TemplockAttachments;
import dev.laffey.templock.state.TemplockState;
import dev.laffey.templock.state.TemplockStateOps;
import dev.laffey.templock.template.TemplateDefinition;
import dev.laffey.templock.template.TemplateRegistry;
import dev.laffey.templock.template.TemplockItems;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** 管理命令 /templock，权限等级 2（GAMEMASTERS）。 */
public final class TemplockCommand {
	private TemplockCommand() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
				register(dispatcher));
	}

	private static void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("templock")
				.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
				.then(Commands.literal("grant")
						.then(Commands.argument("player", EntityArgument.player())
								.then(Commands.argument("template", StringArgument.word())
										.suggests(SuggestionProviders.serverOnly(TemplockCommand::suggestTemplates))
										.executes(context -> grant(context.getSource(),
												EntityArgument.getPlayer(context, "player"),
												StringArgument.getString(context, "template"))))))
				.then(Commands.literal("list")
						.executes(context -> list(context.getSource())))
				.then(Commands.literal("status")
						.then(Commands.argument("player", EntityArgument.player())
								.executes(context -> status(context.getSource(),
										EntityArgument.getPlayer(context, "player")))))
				.then(Commands.literal("reset")
						.then(Commands.argument("player", EntityArgument.player())
								.executes(context -> reset(context.getSource(),
										EntityArgument.getPlayer(context, "player")))))
				.then(Commands.literal("reload")
						.executes(context -> reload(context.getSource()))));
	}

	/** 模板标识的补全由服务端生成，不同步到客户端。 */
	private static CompletableFuture<Suggestions> suggestTemplates(final MinecraftServer server,
			final CommandContext<? extends SuggestionContext> context, final SuggestionsBuilder builder) {
		for (TemplateDefinition definition : TemplateRegistry.definitions()) {
			builder.suggest(definition.id().getPath());
			builder.suggest(definition.id().toString());
		}

		return builder.buildFuture();
	}

	private static @Nullable TemplateDefinition resolveDefinition(final String raw) {
		TemplateDefinition definition = TemplateRegistry.byPath(raw);

		if (definition != null) {
			return definition;
		}

		Identifier id = Identifier.tryParse(raw);
		return id == null ? null : TemplateRegistry.byId(id);
	}

	private static int grant(final CommandSourceStack source, final ServerPlayer target, final String templateId) {
		TemplateDefinition definition = resolveDefinition(templateId);

		if (definition == null) {
			source.sendFailure(Component.translatable("command.templock.unknown_template", templateId));
			return 0;
		}

		Item item = TemplockItems.item(definition.id());

		if (item == null) {
			source.sendFailure(Component.translatable("command.templock.unknown_template", templateId));
			return 0;
		}

		ItemStack stack = new ItemStack(item);
		TemplockStateOps.grant(target, stack, true);
		source.sendSuccess(() -> Component.translatable("command.templock.granted",
				target.getDisplayName(), stack.getHoverName()), true);
		return 1;
	}

	private static int list(final CommandSourceStack source) {
		List<TemplateDefinition> definitions = new ArrayList<>(TemplateRegistry.definitions());
		String ids = definitions.stream()
				.map(definition -> definition.id().toString())
				.collect(Collectors.joining(", "));
		source.sendSuccess(() -> Component.translatable("command.templock.list", definitions.size(), ids), false);
		return definitions.size();
	}

	private static int status(final CommandSourceStack source, final ServerPlayer target) {
		TemplockState state = TemplockAttachments.get(target);
		source.sendSuccess(() -> Component.translatable("command.templock.status.header",
				target.getDisplayName()), false);
		source.sendSuccess(() -> Component.translatable("command.templock.status.slots",
				state.slotCount(), TemplockConfig.get().maxSlotCount), false);

		for (int index = 0; index < state.slotCount(); index++) {
			int display = index + 1;
			ItemStack stack = state.slot(index);
			Component name = stack.isEmpty()
					? Component.translatable("command.templock.status.slot_empty")
					: stack.getHoverName();
			source.sendSuccess(() -> Component.translatable("command.templock.status.slot", display, name), false);
		}

		String permissionList = PermissionResolver.active(state).stream()
				.map(permission -> permission.identifier().toString())
				.collect(Collectors.joining(", "));
		Component permissions = permissionList.isEmpty()
				? Component.translatable("command.templock.status.none")
				: Component.literal(permissionList);
		source.sendSuccess(() -> Component.translatable("command.templock.status.permissions", permissions), false);

		Component unlocked = state.unlocked().isEmpty()
				? Component.translatable("command.templock.status.none")
				: Component.literal(String.join(", ", state.unlocked()));
		source.sendSuccess(() -> Component.translatable("command.templock.status.unlocked", unlocked), false);
		return state.slotCount();
	}

	private static int reset(final CommandSourceStack source, final ServerPlayer target) {
		TemplockAttachments.set(target, TemplockState.initial());
		TemplockStateOps.ensureStarterTemplates(target);
		MilestoneProgress.reset(target);
		TemplockMilestones.resetPlayer(target.getUUID());
		source.sendSuccess(() -> Component.translatable("command.templock.reset", target.getDisplayName()), true);
		return 1;
	}

	private static int reload(final CommandSourceStack source) {
		MinecraftServer server = source.getServer();
		server.reloadResources(server.getPackRepository().getSelectedIds())
				.thenRun(() -> server.execute(() -> source.sendSuccess(
						() -> Component.translatable("command.templock.reloaded", TemplockMilestones.count()), true)))
				.exceptionally(throwable -> {
					Templock.LOGGER.warn("Failed to reload milestones", throwable);
					server.execute(() -> source.sendFailure(Component.translatable("command.templock.reload_failed")));
					return null;
				});
		return 1;
	}
}
