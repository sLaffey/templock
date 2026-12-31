package dev.laffey.templock.client.mixin;

import dev.laffey.templock.client.state.ClientPermissions;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 重生包处理后沿用已同步标记，避免自动复制附件的新玩家被误判为未同步。 */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
	@Inject(method = "handleRespawn", at = @At("RETURN"))
	private void templock$adoptRespawnedPlayer(final ClientboundRespawnPacket packet, final CallbackInfo ci) {
		ClientPermissions.adoptRespawnedPlayer();
	}
}
