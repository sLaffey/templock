package dev.laffey.templock.mixin;

import java.util.Map;
import java.util.WeakHashMap;

import dev.laffey.templock.action.ActionPermission;
import dev.laffey.templock.net.TemplockFeedback;
import dev.laffey.templock.permission.ActionRules;
import dev.laffey.templock.permission.PermissionResolver;
import dev.laffey.templock.state.TemplockAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 服务端移动输入净化、位置/视角合法性兜底与主副手交换拦截。
 *
 * <p>客户端输入层已经拦截视角与移动按键，这里只对改装客户端或异常位置包做兜底：
 * 位置包按玩家朝向分解为前/后/左/右分量，缺少对应权限时取消并拉回。视角转动只在客户端约束，
 * 服务端不做比对，避免正常转头时触发拉回造成画面回弹；
 * 服务器速度、流体、惯性、台阶、攀爬等正常位移来源均放行。
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {
	@Unique
	private static final double templock$HORIZONTAL_THRESHOLD = 0.03D;
	@Unique
	private static final double templock$STEP_HEIGHT = 0.62D;
	@Unique
	private static final double templock$VERTICAL_THRESHOLD = 0.02D;
	@Unique
	private static final double templock$WATER_UP_THRESHOLD = 0.015D;
	@Unique
	private static final double templock$WATER_UP_STEP = 0.6D;
	@Unique
	private static final double templock$VELOCITY_DECAY_HORIZONTAL = 0.91D;
	@Unique
	private static final double templock$VELOCITY_DECAY_VERTICAL = 0.98D;
	@Unique
	private static final double templock$MOMENTUM_DECAY = 0.92D;
	@Unique
	private static final double templock$MAX_VELOCITY = 2.0D;
	@Unique
	private static final double templock$FLUID_VELOCITY_CAP = 0.3D;
	@Unique
	private static final double templock$MAX_MOMENTUM = 0.8D;
	@Unique
	private static final double templock$MAX_INPUT_STEP = 0.5D;
	@Unique
	private static final double templock$RAW_VELOCITY_EPSILON = 0.005D;
	@Unique
	private static final double templock$WATER_FLOW_STEP = 0.09D;
	@Unique
	private static final double templock$LAVA_FLOW_STEP = 0.03D;

	@Unique
	private static final Map<ServerPlayer, MoveState> templock$states = new WeakHashMap<>();

	@Shadow
	public ServerPlayer player;

	@Shadow
	private Vec3 awaitingPositionFromClient;

	@ModifyVariable(method = "handlePlayerInput", at = @At("HEAD"), argsOnly = true)
	private ServerboundPlayerInputPacket templock$sanitizeInput(final ServerboundPlayerInputPacket packet) {
		if (PermissionResolver.bypass(this.player)) {
			return packet;
		}

		long mask = PermissionResolver.mask(TemplockAttachments.get(this.player));
		return new ServerboundPlayerInputPacket(ActionRules.sanitizeInput(packet.input(), mask));
	}

	@Inject(method = "handlePlayerAction", at = @At("HEAD"), cancellable = true)
	private void templock$guardOffhandSwap(final ServerboundPlayerActionPacket packet, final CallbackInfo ci) {
		if (packet.getAction() != ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND
				|| PermissionResolver.bypass(this.player)) {
			return;
		}

		long mask = PermissionResolver.mask(TemplockAttachments.get(this.player));

		if ((mask & ActionPermission.ARMOR_OFFHAND_SHIELD.mask()) != 0L) {
			return;
		}

		TemplockFeedback.lockedAction(this.player, ActionPermission.ARMOR_OFFHAND_SHIELD);
		ci.cancel();
	}

	@Inject(method = "handleMovePlayer", at = @At("HEAD"), cancellable = true)
	private void templock$guardMovePlayer(final ServerboundMovePlayerPacket packet, final CallbackInfo ci) {
		ServerGamePacketListenerImpl self = (ServerGamePacketListenerImpl)(Object)this;
		PacketUtils.ensureRunningOnSameThread(packet, self, this.player.level());

		if (!self.hasClientLoaded()) {
			return;
		}

		ServerPlayer player = this.player;

		if (this.awaitingPositionFromClient != null) {
			templock$states.remove(player);
			return;
		}

		if (PermissionResolver.bypass(player) || player.wonGame) {
			return;
		}

		long mask = PermissionResolver.mask(TemplockAttachments.get(player));
		long guarded = templock$guardedMask();

		if ((mask & guarded) == guarded) {
			return;
		}

		if (templock$isExempt(player)) {
			return;
		}

		boolean hasPosition = packet.hasPosition();
		double targetX = player.getX();
		double targetY = player.getY();
		double targetZ = player.getZ();

		if (hasPosition) {
			targetX = packet.getX(targetX);
			targetY = packet.getY(targetY);
			targetZ = packet.getZ(targetZ);

			if (!Double.isFinite(targetX) || !Double.isFinite(targetY) || !Double.isFinite(targetZ)) {
				// 非法坐标交给原版断开连接逻辑处理
				return;
			}
		}

		float currentYaw = player.getYRot();

		if (!hasPosition || player.isFallFlying() || player.getAbilities().flying || player.getAbilities().mayfly) {
			return;
		}

		ActionPermission violation = null;

		MoveState state = templock$states.get(player);

		if (state == null) {
			state = new MoveState();
			templock$states.put(player, state);
		}

		long gameTime = player.level().getGameTime();
		double px = player.getX();
		double py = player.getY();
		double pz = player.getZ();

		if (!state.hasLastServer || Math.abs(px - state.lastServerX) > 1.0E-4D
				|| Math.abs(py - state.lastServerY) > 1.0E-4D || Math.abs(pz - state.lastServerZ) > 1.0E-4D) {
			// 服务端传送、活塞推动、上下载具等外部位置变化后重置瞬态
			state.clearTransient();
			state.lastServerX = px;
			state.lastServerY = py;
			state.lastServerZ = pz;
			state.hasLastServer = true;
		}

		if (player.onGround()) {
			state.groundY = py;
			state.hasGround = true;

			if (!state.wasOnGround && (mask & ActionPermission.JUMP.mask()) == 0L) {
				BlockState belowState = player.level().getBlockState(player.getBlockPosBelowThatAffectsMyMovement());

				if (belowState.getBlock().getBounceRestitution() > 0.0F) {
					state.bounceUntil = gameTime + 80L;
				}
			}

			state.wasOnGround = true;
		} else {
			if (!state.hasGround) {
				state.groundY = py;
				state.hasGround = true;
			}

			state.wasOnGround = false;
		}

		templock$updateVelocityAllowance(player, state, gameTime);

		double dx = targetX - px;
		double dy = targetY - py;
		double dz = targetZ - pz;
		double rx = dx;
		double rz = dz;

		// 服务器速度（击退、爆炸、水流、气泡柱、史莱姆弹射等）
		double velLen = Math.sqrt(state.velX * state.velX + state.velZ * state.velZ);

		if (velLen > 0.01D) {
			double ux = state.velX / velLen;
			double uz = state.velZ / velLen;
			double along = rx * ux + rz * uz;

			if (along > 0.0D) {
				if (along > velLen) {
					along = velLen;
				}

				rx -= ux * along;
				rz -= uz * along;
			}
		}

		// 玩家自身上一包的惯性：转向、冰面滑行、空中惯性
		double momX = state.momX;
		double momZ = state.momZ;
		double momLen = Math.sqrt(momX * momX + momZ * momZ);

		if (momLen > 0.01D) {
			long elapsed = gameTime - state.momTick;
			double factor = elapsed <= 0L ? 1.0D : (elapsed >= 40L ? 0.0D : Math.pow(templock$MOMENTUM_DECAY, elapsed));
			momX *= factor;
			momZ *= factor;
			momLen *= factor;

			if (momLen > templock$MAX_MOMENTUM) {
				double scale = templock$MAX_MOMENTUM / momLen;
				momX *= scale;
				momZ *= scale;
				momLen = templock$MAX_MOMENTUM;
			}
		} else {
			momLen = 0.0D;
		}

		double usedMomX = 0.0D;
		double usedMomZ = 0.0D;

		if (momLen > 0.01D) {
			double ux = momX / momLen;
			double uz = momZ / momLen;
			double along = rx * ux + rz * uz;

			if (along > 0.0D) {
				if (along > momLen) {
					along = momLen;
				}

				usedMomX = ux * along;
				usedMomZ = uz * along;
				rx -= usedMomX;
				rz -= usedMomZ;
			}
		}

		boolean inWater = player.isInWater();
		boolean inLava = player.isInLava();
		boolean onClimbable = player.onClimbable();
		boolean hasSwim = (mask & ActionPermission.SWIM.mask()) != 0L;
		boolean missingSwimInWater = inWater && !onClimbable && !hasSwim;

		// 水流/岩浆流被动漂移：仅在仍有剩余水平位移时查询脚下流体
		if ((inWater || inLava) && (Math.abs(rx) > templock$HORIZONTAL_THRESHOLD || Math.abs(rz) > templock$HORIZONTAL_THRESHOLD)) {
			BlockPos fluidPos = player.blockPosition();
			FluidState fluid = player.level().getFluidState(fluidPos);

			if (!fluid.isEmpty()) {
				Vec3 flow = fluid.getFlow(player.level(), fluidPos);
				double flowLen = Math.sqrt(flow.x * flow.x + flow.z * flow.z);
				double limit = inWater ? templock$WATER_FLOW_STEP : templock$LAVA_FLOW_STEP;

				if (flowLen > 0.05D) {
					double ux = flow.x / flowLen;
					double uz = flow.z / flowLen;
					double maxAlong = limit * Math.min(flowLen, 1.0D);
					double along = rx * ux + rz * uz;

					if (along > 0.0D) {
						if (along > maxAlong) {
							along = maxAlong;
						}

						rx -= ux * along;
						rz -= uz * along;
					}
				}
			}
		}

		// 视角只在客户端约束，服务端不做比对；分解位移时统一使用服务端记录的朝向
		float moveYaw = currentYaw;
		float sin = Mth.sin(moveYaw * ((float)Math.PI / 180.0F));
		float cos = Mth.cos(moveYaw * ((float)Math.PI / 180.0F));
		double forward = -rx * sin + rz * cos;
		double left = rx * cos + rz * sin;
		double allowedForward = 0.0D;
		double allowedLeft = 0.0D;
		ActionPermission movementViolation = null;
		boolean slid = false;

		if (missingSwimInWater) {
			if (Math.abs(rx) > templock$HORIZONTAL_THRESHOLD || Math.abs(rz) > templock$HORIZONTAL_THRESHOLD) {
				movementViolation = ActionPermission.SWIM;
			}
		} else {
			if (forward > templock$HORIZONTAL_THRESHOLD && (mask & ActionPermission.MOVE_FORWARD.mask()) == 0L) {
				movementViolation = ActionPermission.MOVE_FORWARD;
			} else if (forward < -templock$HORIZONTAL_THRESHOLD && (mask & ActionPermission.MOVE_BACKWARD.mask()) == 0L) {
				movementViolation = ActionPermission.MOVE_BACKWARD;
			} else if (left > templock$HORIZONTAL_THRESHOLD && (mask & ActionPermission.MOVE_LEFT.mask()) == 0L) {
				movementViolation = ActionPermission.MOVE_LEFT;
			} else if (left < -templock$HORIZONTAL_THRESHOLD && (mask & ActionPermission.MOVE_RIGHT.mask()) == 0L) {
				movementViolation = ActionPermission.MOVE_RIGHT;
			}

			if (movementViolation != null
					&& templock$isWallSlide(player, dx, dz, moveYaw, player.getLastClientInput())) {
				movementViolation = null;
				slid = true;
			}

			if (forward > 0.0D && (mask & ActionPermission.MOVE_FORWARD.mask()) != 0L) {
				allowedForward = forward;
			} else if (forward < 0.0D && (mask & ActionPermission.MOVE_BACKWARD.mask()) != 0L) {
				allowedForward = forward;
			}

			if (left > 0.0D && (mask & ActionPermission.MOVE_LEFT.mask()) != 0L) {
				allowedLeft = left;
			} else if (left < 0.0D && (mask & ActionPermission.MOVE_RIGHT.mask()) != 0L) {
				allowedLeft = left;
			}
		}

		if (violation == null && movementViolation != null) {
			violation = movementViolation;
		}

		if (violation == null) {
			double up = dy;

			if (state.velY > 0.01D && up > 0.0D) {
				double along = Math.min(up, state.velY);
				up -= along;
			}

			boolean levitation = player.hasEffect(MobEffects.LEVITATION) || player.isNoGravity();

			if (!levitation) {
				if (inWater && !onClimbable) {
					if (!hasSwim) {
						if (state.velY <= 0.02D && up > templock$WATER_UP_THRESHOLD) {
							violation = ActionPermission.SWIM;
						}
					} else if ((mask & ActionPermission.JUMP.mask()) == 0L && up > templock$WATER_UP_STEP) {
						violation = ActionPermission.JUMP;
					}
				} else if (!onClimbable && (mask & ActionPermission.JUMP.mask()) == 0L) {
					if (targetY - state.groundY > templock$STEP_HEIGHT && up > templock$VERTICAL_THRESHOLD
							&& gameTime > state.bounceUntil) {
						violation = ActionPermission.JUMP;
					}
				}
			}
		}

		if (violation != null) {
			templock$states.remove(player);
			templock$reject(self, player, violation, ci);
			return;
		}

		state.lastServerX = targetX;
		state.lastServerY = targetY;
		state.lastServerZ = targetZ;
		state.hasLastServer = true;

		double newMomX;
		double newMomZ;

		if (slid) {
			newMomX = dx;
			newMomZ = dz;
		} else if (missingSwimInWater) {
			newMomX = 0.0D;
			newMomZ = 0.0D;
		} else {
			// 只把被权限允许的分量并入惯性，避免阈值内的越权残差累积成持续位移
			newMomX = usedMomX + (-sin * allowedForward + cos * allowedLeft);
			newMomZ = usedMomZ + (cos * allowedForward + sin * allowedLeft);
		}

		double newMomLen = Math.sqrt(newMomX * newMomX + newMomZ * newMomZ);

		if (newMomLen > templock$MAX_MOMENTUM) {
			double scale = templock$MAX_MOMENTUM / newMomLen;
			newMomX *= scale;
			newMomZ *= scale;
		}

		state.momX = newMomX;
		state.momZ = newMomZ;
		state.momTick = gameTime;
	}

	/** 缺少 jump 权限时阻止原版在上升位置包上调用 jumpFromGround，避免服务端为越权起跳注入速度。 */
	@Redirect(method = "handlePlayerPositionChange",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;jumpFromGround()V"))
	private void templock$guardJumpFromGround(final ServerPlayer player) {
		if (PermissionResolver.bypass(player)
				|| (PermissionResolver.mask(TemplockAttachments.get(player)) & ActionPermission.JUMP.mask()) != 0L) {
			player.jumpFromGround();
		}
	}

	@Inject(method = "handlePlayerCommand", at = @At("HEAD"), cancellable = true)
	private void templock$guardPlayerCommand(final ServerboundPlayerCommandPacket packet, final CallbackInfo ci) {
		if (packet.getAction() != ServerboundPlayerCommandPacket.Action.START_FALL_FLYING) {
			return;
		}

		ServerGamePacketListenerImpl self = (ServerGamePacketListenerImpl)(Object)this;
		PacketUtils.ensureRunningOnSameThread(packet, self, this.player.level());

		if (!self.hasClientLoaded() || PermissionResolver.bypass(this.player)) {
			return;
		}

		long mask = PermissionResolver.mask(TemplockAttachments.get(this.player));

		if ((mask & ActionPermission.ELYTRA.mask()) != 0L) {
			return;
		}

		TemplockFeedback.lockedAction(this.player, ActionPermission.ELYTRA);
		ci.cancel();
	}

	private void templock$reject(final ServerGamePacketListenerImpl self, final ServerPlayer player,
			final ActionPermission permission, final CallbackInfo ci) {
		TemplockFeedback.lockedAction(player, permission);
		// 传送回服务端当前状态；走 connection.teleport 以保持等待客户端确认传送的状态机
		self.teleport(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
		ci.cancel();
	}

	private static long templock$guardedMask() {
		return ActionPermission.MOVE_FORWARD.mask() | ActionPermission.MOVE_BACKWARD.mask()
				| ActionPermission.MOVE_LEFT.mask() | ActionPermission.MOVE_RIGHT.mask()
				| ActionPermission.JUMP.mask() | ActionPermission.SWIM.mask();
	}

	private static boolean templock$isExempt(final ServerPlayer player) {
		if (player.isChangingDimension() || player.isSleeping() || player.isDeadOrDying()
				|| player.isRemoved() || player.isPassenger() || player.isAutoSpinAttack()) {
			return true;
		}

		return player.portalProcess != null && player.portalProcess.getPortalTime() > 0;
	}

	private static void templock$updateVelocityAllowance(final ServerPlayer player, final MoveState state,
			final long gameTime) {
		Vec3 raw = player.getDeltaMovement();
		double rawX = raw.x;
		double rawY = raw.y;
		double rawZ = raw.z;
		boolean changed = !state.hasRawVelocity
				|| Math.abs(rawX - state.lastRawX) > templock$RAW_VELOCITY_EPSILON
				|| Math.abs(rawY - state.lastRawY) > templock$RAW_VELOCITY_EPSILON
				|| Math.abs(rawZ - state.lastRawZ) > templock$RAW_VELOCITY_EPSILON;

		if (changed) {
			boolean fluid = player.isInWater() || player.isInLava();
			double capH = fluid ? templock$FLUID_VELOCITY_CAP : templock$MAX_VELOCITY;
			double rawH = Math.sqrt(rawX * rawX + rawZ * rawZ);
			double scaleH = rawH > capH ? capH / rawH : 1.0D;
			state.velX = rawX * scaleH;
			state.velZ = rawZ * scaleH;
			state.velY = Math.max(-templock$MAX_VELOCITY, Math.min(templock$MAX_VELOCITY, rawY));
			state.lastRawX = rawX;
			state.lastRawY = rawY;
			state.lastRawZ = rawZ;
			state.hasRawVelocity = true;
			state.velTick = gameTime;
		} else {
			long elapsed = gameTime - state.velTick;

			if (elapsed > 0L) {
				double factorH = elapsed >= 60L ? 0.0D : Math.pow(templock$VELOCITY_DECAY_HORIZONTAL, elapsed);
				double factorV = elapsed >= 120L ? 0.0D : Math.pow(templock$VELOCITY_DECAY_VERTICAL, elapsed);
				state.velX *= factorH;
				state.velZ *= factorH;
				state.velY *= factorV;
				state.velTick = gameTime;
			}
		}

		if (Math.abs(state.velX) < 0.005D) {
			state.velX = 0.0D;
		}

		if (Math.abs(state.velY) < 0.005D) {
			state.velY = 0.0D;
		}

		if (Math.abs(state.velZ) < 0.005D) {
			state.velZ = 0.0D;
		}
	}

	/** 判断本包水平位移是否可由“已允许方向输入 + 轴对齐碰撞滑动”解释。 */
	private static boolean templock$isWallSlide(final ServerPlayer player, final double dx, final double dz,
			final float yaw, final Input input) {
		int forwardIntent = input.forward() == input.backward() ? 0 : (input.forward() ? 1 : -1);
		int leftIntent = input.left() == input.right() ? 0 : (input.left() ? 1 : -1);

		if (forwardIntent == 0 && leftIntent == 0) {
			return false;
		}

		float sin = Mth.sin(yaw * ((float)Math.PI / 180.0F));
		float cos = Mth.cos(yaw * ((float)Math.PI / 180.0F));
		double ix = leftIntent * cos - forwardIntent * sin;
		double iz = forwardIntent * cos + leftIntent * sin;
		double ilen = Math.sqrt(ix * ix + iz * iz);

		if (ilen < 1.0E-4D) {
			return false;
		}

		ix /= ilen;
		iz /= ilen;

		if (Math.abs(iz) > 0.05D) {
			double m = dz / iz;

			if (m > 0.0D && m <= templock$MAX_INPUT_STEP) {
				double fullX = ix * m;

				if (Math.abs(fullX) > 1.0E-3D
						&& (Math.abs(dx) <= 1.0E-3D || (dx * fullX > 0.0D && Math.abs(dx) <= Math.abs(fullX) + 1.0E-3D))
						&& !player.level().noCollision(player, player.getBoundingBox().move(fullX, 0.0D, 0.0D))) {
					return true;
				}
			}
		}

		if (Math.abs(ix) > 0.05D) {
			double m = dx / ix;

			if (m > 0.0D && m <= templock$MAX_INPUT_STEP) {
				double fullZ = iz * m;

				if (Math.abs(fullZ) > 1.0E-3D
						&& (Math.abs(dz) <= 1.0E-3D || (dz * fullZ > 0.0D && Math.abs(dz) <= Math.abs(fullZ) + 1.0E-3D))
						&& !player.level().noCollision(player, player.getBoundingBox().move(0.0D, 0.0D, fullZ))) {
					return true;
				}
			}
		}

		return false;
	}

	private static final class MoveState {
		boolean hasLastServer;
		double lastServerX;
		double lastServerY;
		double lastServerZ;
		double groundY;
		boolean hasGround;
		double momX;
		double momZ;
		long momTick;
		double velX;
		double velY;
		double velZ;
		double lastRawX;
		double lastRawY;
		double lastRawZ;
		boolean hasRawVelocity;
		long velTick;
		boolean wasOnGround;
		long bounceUntil;

		void clearTransient() {
			this.hasLastServer = false;
			this.momX = 0.0D;
			this.momZ = 0.0D;
			this.momTick = 0L;
			this.velX = 0.0D;
			this.velY = 0.0D;
			this.velZ = 0.0D;
			this.hasRawVelocity = false;
			this.hasGround = false;
			this.wasOnGround = false;
			this.bounceUntil = 0L;
		}
	}
}
