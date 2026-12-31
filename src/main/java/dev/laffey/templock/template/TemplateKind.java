package dev.laffey.templock.template;

/** 模板物品的种类。 */
public enum TemplateKind {
	/** 可装备的动作模板。 */
	ACTION,
	/** 不可装备的升级催化模板。 */
	CATALYST,
	/** 一次性槽位扩容模板。 */
	EXPANSION,
	/** 模板合成材料。 */
	MATERIAL,
	/** 通用复合模板，权限集合由数据组件承载。 */
	COMPOSITE
}
