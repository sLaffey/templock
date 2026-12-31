package dev.laffey.templock.milestone;

import java.util.Map;

import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/** 从 {@code data/<ns>/milestone/*.json} 读取里程碑定义。 */
public final class MilestoneReloadListener extends SimpleJsonResourceReloadListener<MilestoneDefinition> {
	public MilestoneReloadListener() {
		super(MilestoneDefinition.CODEC, FileToIdConverter.json("milestone"));
	}

	@Override
	protected void apply(final Map<Identifier, MilestoneDefinition> preparations, final ResourceManager manager,
			final ProfilerFiller profiler) {
		TemplockMilestones.applyDefinitions(preparations);
	}
}
