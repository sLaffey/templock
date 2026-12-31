package dev.laffey.templock.template;

import java.util.List;
import java.util.Set;

import dev.laffey.templock.action.ActionDomain;
import dev.laffey.templock.action.ActionPermission;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * 一枚具名模板的定义。复合模板没有固定定义，其内容由数据组件承载。
 *
 * @param id            物品注册名
 * @param kind          模板种类
 * @param tier          阶位
 * @param domain        所属功能域，材料类模板为 null
 * @param permissions   授予的原子权限，催化与材料类模板为空
 * @param ultimate      是否为终极形态（不可再作为合并输入）
 * @param catalyst      催化模板的晋升信息
 * @param expansionFrom 扩容模板使用前的槽位数
 * @param expansionTo   扩容模板使用后的槽位数
 */
public record TemplateDefinition(
		Identifier id,
		TemplateKind kind,
		TemplateTier tier,
		@Nullable ActionDomain domain,
		Set<ActionPermission> permissions,
		boolean ultimate,
		@Nullable CatalystInfo catalyst,
		int expansionFrom,
		int expansionTo
) {
	/** 催化模板的晋升信息，仅用于显示；实际配方以数据包为准。 */
	public record CatalystInfo(Identifier base, List<Identifier> ingredients, Identifier result) {
	}

	public boolean equippable() {
		return this.kind == TemplateKind.ACTION;
	}

	public String translationKey() {
		return "item.templock." + this.id.getPath();
	}
}
