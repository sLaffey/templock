package dev.laffey.templock.block;

import dev.laffey.templock.station.TemplockStation;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/** 简易锻造台：只支持 T0–T1 的合并/晋升，空手可破坏并掉落自身。 */
public class CrudeSmithingTableBlock extends Block {
	public CrudeSmithingTableBlock(final BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos,
			final Player player, final BlockHitResult hitResult) {
		if (!level.isClientSide()) {
			TemplockStation.openCrude(player, level, pos);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	protected @Nullable MenuProvider getMenuProvider(final BlockState state, final Level level, final BlockPos pos) {
		return new SimpleMenuProvider(
				(containerId, inventory, player) -> new dev.laffey.templock.station.TemplockSmithingMenu(
						containerId, inventory, true, ContainerLevelAccess.create(level, pos)),
				Component.translatable("gui.templock.smithing.crude_title")
		);
	}
}
