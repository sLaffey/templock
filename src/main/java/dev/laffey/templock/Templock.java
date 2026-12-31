package dev.laffey.templock;

import dev.laffey.templock.advancement.TemplockAdvancements;
import dev.laffey.templock.block.TemplockBlocks;
import dev.laffey.templock.command.TemplockCommand;
import dev.laffey.templock.component.TemplockComponents;
import dev.laffey.templock.config.TemplockConfig;
import dev.laffey.templock.event.TemplockEvents;
import dev.laffey.templock.lifecycle.TemplockLifecycle;
import dev.laffey.templock.loot.TemplockLoot;
import dev.laffey.templock.menu.TemplockMenus;
import dev.laffey.templock.milestone.TemplockMilestones;
import dev.laffey.templock.net.OpenLoadoutPayload;
import dev.laffey.templock.net.ToastPayload;
import dev.laffey.templock.recipe.TemplockRecipes;
import dev.laffey.templock.state.TemplockAttachments;
import dev.laffey.templock.template.TemplockCreativeTab;
import dev.laffey.templock.template.TemplockItems;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Templock implements ModInitializer {
	public static final String MOD_ID = "templock";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		TemplockConfig.load();
		TemplockComponents.register();
		TemplockAttachments.register();
		TemplockBlocks.register();
		TemplockItems.register();
		TemplockCreativeTab.register();
		TemplockMenus.register();
		TemplockRecipes.register();
		ToastPayload.register();
		OpenLoadoutPayload.register();
		TemplockEvents.register();
		TemplockLifecycle.register();
		TemplockAdvancements.register();
		TemplockMilestones.register();
		TemplockLoot.register();
		TemplockCommand.register();
		LOGGER.info("Templock initialized");
	}
}
