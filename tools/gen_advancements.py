#!/usr/bin/env python3
"""生成 Templock 的成就数据文件：data/templock/advancement/*.json。

用法：python3 tools/gen_advancements.py
输出目录：src/main/resources/data/templock/advancement/

模板清单、阶位、功能域、催化与扩容数值直接解析自 TemplateRegistry.java，
避免与 Java 侧定义重复维护。成就标题与说明的语言键在 tools/gen_assets.py 中生成。
"""

import json
import os
import re

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ADVANCEMENTS = os.path.join(ROOT, "src", "main", "resources", "data", "templock", "advancement")
JAVA_DIR = os.path.join(ROOT, "src", "main", "java", "dev", "laffey", "templock")
REGISTRY_FILE = os.path.join(JAVA_DIR, "template", "TemplateRegistry.java")
DOMAIN_FILE = os.path.join(JAVA_DIR, "action", "ActionDomain.java")

TRIGGER_ID = "templock:template_obtained"
ROOT_ICON = "composite_action_template"
ROOT_BACKGROUND = "minecraft:gui/advancements/backgrounds/stone"
FRAMES = {0: "task", 1: "task", 2: "challenge", 3: "goal"}

ACTION_RE = re.compile(
    r'action\("([a-z0-9_]+)",\s*TemplateTier\.T(\d),\s*ActionDomain\.([A-Z]+),\s*(?:true|false),([^;]*?)\);',
    re.S,
)
CATALYST_RE = re.compile(
    r'catalyst\("([a-z0-9_]+)",\s*TemplateTier\.T(\d),\s*ActionDomain\.([A-Z]+),\s*"([a-z0-9_]+)",\s*List\.of\(([^)]*)\),\s*"([a-z0-9_]+)"\);',
    re.S,
)
MATERIAL_RE = re.compile(r'material\("([a-z0-9_]+)",\s*TemplateTier\.T(\d)\);')
EXPANSION_RE = re.compile(r'expansion\("([a-z0-9_]+)",\s*TemplateTier\.T(\d),\s*(\d+),\s*(\d+)\);')
DOMAIN_RE = re.compile(r'^\t([A-Z]+)\("([a-z0-9_]+)"\)', re.M)


def parse_domains():
    """按 ActionDomain 声明顺序返回 [(枚举名, 域标识)]。"""
    with open(DOMAIN_FILE, encoding="utf-8") as handle:
        return DOMAIN_RE.findall(handle.read())


def parse_definitions():
    """解析 TemplateRegistry 中全部具名模板，返回按声明顺序排列的定义字典列表。"""
    with open(REGISTRY_FILE, encoding="utf-8") as handle:
        source = handle.read()

    found = []

    for match in ACTION_RE.finditer(source):
        path, tier, domain, permissions = match.groups()
        found.append((match.start(), {
            "path": path,
            "kind": "action",
            "tier": int(tier),
            "domain": domain.lower(),
            "permissions": [name.lower() for name in re.findall(r"ActionPermission\.([A-Z0-9_]+)", permissions)],
        }))

    for match in CATALYST_RE.finditer(source):
        path, tier, domain, base, _ingredients, result = match.groups()
        found.append((match.start(), {
            "path": path,
            "kind": "catalyst",
            "tier": int(tier),
            "domain": domain.lower(),
            "permissions": [],
            "base": base,
            "result": result,
        }))

    for match in MATERIAL_RE.finditer(source):
        path, tier = match.groups()
        found.append((match.start(), {
            "path": path,
            "kind": "material",
            "tier": int(tier),
            "domain": None,
            "permissions": [],
        }))

    for match in EXPANSION_RE.finditer(source):
        path, tier, expansion_from, expansion_to = match.groups()
        found.append((match.start(), {
            "path": path,
            "kind": "expansion",
            "tier": int(tier),
            "domain": None,
            "permissions": [],
            "expansion_from": int(expansion_from),
            "expansion_to": int(expansion_to),
        }))

    found.sort(key=lambda item: item[0])
    definitions = [definition for _start, definition in found]
    paths = [definition["path"] for definition in definitions]

    if len(paths) != len(set(paths)):
        raise AssertionError("TemplateRegistry 中存在重复的模板路径")

    return definitions


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as handle:
        json.dump(data, handle, ensure_ascii=False, indent=2, sort_keys=True)
        handle.write("\n")


def clean_output():
    if not os.path.isdir(ADVANCEMENTS):
        return

    for directory, _subdirs, files in os.walk(ADVANCEMENTS, topdown=False):
        for name in files:
            if name.endswith(".json"):
                os.remove(os.path.join(directory, name))

        if directory != ADVANCEMENTS and not os.listdir(directory):
            os.rmdir(directory)


def display(title_key, description_key, icon, frame, announce_to_chat, background=None):
    data = {
        "announce_to_chat": announce_to_chat,
        "description": {"translate": description_key},
        "frame": frame,
        "hidden": False,
        "icon": {"id": "templock:" + icon},
        "show_toast": True,
        "title": {"translate": title_key},
    }

    if background is not None:
        data["background"] = background

    return data


def build_root():
    return {
        "criteria": {
            "obtained": {
                "trigger": TRIGGER_ID,
            },
        },
        "display": display(
            "advancement.templock.root.title",
            "advancement.templock.root.desc",
            ROOT_ICON,
            "task",
            False,
            ROOT_BACKGROUND,
        ),
        "requirements": [
            ["obtained"],
        ],
    }


def build_group(domain, icon):
    return {
        "parent": "templock:root",
        "criteria": {
            "impossible": {
                "trigger": "minecraft:impossible",
            },
        },
        "display": display(
            "domain.templock." + domain,
            "advancement.templock." + domain + ".desc",
            icon,
            "task",
            False,
        ),
        "requirements": [
            ["impossible"],
        ],
    }


def build_template(definition):
    path = definition["path"]
    domain = definition["domain"]
    parent = "templock:group/" + domain if domain is not None else "templock:root"

    return {
        "parent": parent,
        "criteria": {
            "obtained": {
                "conditions": {
                    "template": "templock:" + path,
                },
                "trigger": TRIGGER_ID,
            },
        },
        "display": display(
            "item.templock." + path,
            "advancement.templock." + path + ".desc",
            path,
            FRAMES[definition["tier"]],
            definition["tier"] == 3,
        ),
        "requirements": [
            ["obtained"],
        ],
    }


def main():
    domains = parse_domains()
    definitions = parse_definitions()
    clean_output()

    write_json(os.path.join(ADVANCEMENTS, "root.json"), build_root())

    for domain, _domain_id in domains:
        candidates = [
            (definition["tier"], index, definition["path"])
            for index, definition in enumerate(definitions)
            if definition["domain"] == domain.lower()
        ]

        if not candidates:
            raise AssertionError("功能域没有任何模板可作为分组图标：" + domain)

        icon = min(candidates)[2]
        write_json(os.path.join(ADVANCEMENTS, "group", domain.lower() + ".json"),
                   build_group(domain.lower(), icon))

    for definition in definitions:
        write_json(os.path.join(ADVANCEMENTS, definition["path"] + ".json"),
                   build_template(definition))

    written = sum(
        1
        for _directory, _subdirs, files in os.walk(ADVANCEMENTS)
        for name in files
        if name.endswith(".json")
    )
    expected = len(definitions) + 1 + len(domains)

    assert written == expected, f"成就文件数 {written} 与预期 {expected} 不一致"
    print("advancements:", written, "(root 1 + groups", len(domains), "+ templates", len(definitions), ")")


if __name__ == "__main__":
    main()
