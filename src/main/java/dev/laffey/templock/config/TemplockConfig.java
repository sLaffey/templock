package dev.laffey.templock.config;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.laffey.templock.Templock;
import net.fabricmc.loader.api.FabricLoader;

/** 服务端配置，文件位于 {@code config/templock.json}。 */
public final class TemplockConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final String FILE_NAME = "templock.json";

	private static TemplockConfig instance = new TemplockConfig();

	/** 初始槽位数，范围 4–8。 */
	public int starterSlotCount = 4;
	/** 槽位上限，范围 4–12。 */
	public int maxSlotCount = 8;
	/** 槽位变更锁定时长（tick）。 */
	public int swapCooldownTicks = 100;
	/** 战斗锁定时长（tick）。 */
	public int combatLockTicks = 100;
	/** 已装备的模板死亡不掉落。 */
	public boolean keepEquippedOnDeath = true;
	/** 允许应急重置基础模板。 */
	public boolean allowEmergencyReset = true;
	/** 应急重置冷却（tick）。 */
	public int emergencyResetCooldownTicks = 6000;
	/** 允许补领已解锁的里程碑模板。 */
	public boolean allowMilestoneReclaim = true;
	/** 补领冷却（tick）。 */
	public int milestoneReclaimCooldownTicks = 1200;
	/** 没有进食权限时饥饿值不低于 1，不触发饥饿伤害。 */
	public boolean hungerSafety = true;
	/** 聊天栏广播终局模板的锻造。 */
	public boolean broadcastUltimateForges = true;

	public static TemplockConfig get() {
		return instance;
	}

	public static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
	}

	/** 读取配置文件；文件缺失时写出默认值，解析失败时回退默认值。 */
	public static void load() {
		Path path = path();

		if (!Files.exists(path)) {
			instance = new TemplockConfig();
			instance.save();
			return;
		}

		try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
			TemplockConfig loaded = GSON.fromJson(reader, TemplockConfig.class);

			if (loaded == null) {
				throw new IOException("Empty configuration file");
			}

			loaded.clamp();
			instance = loaded;
		} catch (Exception exception) {
			Templock.LOGGER.error("Failed to read {}, falling back to defaults", path, exception);
			instance = new TemplockConfig();
		}
	}

	public void save() {
		Path path = path();

		try {
			Files.createDirectories(path.getParent());

			try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
				GSON.toJson(this, writer);
			}
		} catch (IOException exception) {
			Templock.LOGGER.error("Failed to write {}", path, exception);
		}
	}

	private void clamp() {
		this.starterSlotCount = clamp(this.starterSlotCount, 4, 8);
		this.maxSlotCount = clamp(this.maxSlotCount, 4, 12);
		this.swapCooldownTicks = clamp(this.swapCooldownTicks, 0, 1200);
		this.combatLockTicks = clamp(this.combatLockTicks, 0, 1200);
		this.emergencyResetCooldownTicks = clamp(this.emergencyResetCooldownTicks, 0, 72000);
		this.milestoneReclaimCooldownTicks = clamp(this.milestoneReclaimCooldownTicks, 0, 72000);

		if (this.maxSlotCount < this.starterSlotCount) {
			this.maxSlotCount = this.starterSlotCount;
		}
	}

	private static int clamp(final int value, final int min, final int max) {
		return Math.max(min, Math.min(max, value));
	}
}
