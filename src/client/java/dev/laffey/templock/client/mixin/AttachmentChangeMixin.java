package dev.laffey.templock.client.mixin;

import dev.laffey.templock.client.state.ClientPermissions;
import dev.laffey.templock.state.TemplockAttachments;
import net.fabricmc.fabric.impl.attachment.sync.AttachmentChange;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 以服务端附件同步实际写入本地玩家为准，标记客户端权限已同步。 */
@Mixin(AttachmentChange.class)
public abstract class AttachmentChangeMixin {
	@Inject(method = "tryApply", at = @At("RETURN"))
	private void templock$markStateSynced(final Level level, final CallbackInfo ci) {
		AttachmentChange self = (AttachmentChange)(Object)this;

		if (self.type() == TemplockAttachments.STATE
				&& self.targetInfo().getTarget(level) == Minecraft.getInstance().player) {
			ClientPermissions.markSynced();
		}
	}
}
