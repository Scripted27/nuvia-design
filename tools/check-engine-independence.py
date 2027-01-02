#!/usr/bin/env python3
"""Enforce the engine's source and Gradle dependency boundary without client code."""
import argparse
import json
import re
from pathlib import Path

SOURCE_SUFFIXES = {".kt", ".java", ".xml"}
CLIENT_NAMESPACE = re.compile(
    r"(?:^|\b)(?:io\.nuvia\.(?:tv|app|famille)|com\.nuvia)(?:\.|\b)"
)
IMPORT = re.compile(r"^\s*import\s+([\w.*]+)", re.M)
PROJECT_DEP = re.compile(r"""(?:api|implementation|compileOnly|runtimeOnly)\s*\(\s*project\(\s*["'](:[^"']+)["']\s*\)""")

MODULES = {
    "engine-core": Path("engine-core"),
    "engine-ui": Path("engine-ui"),
    "demo-android": Path("demo-android"),
    "demo-tv": Path("demo-tv"),
}


def read_module(root, module):
    base = root / MODULES[module]
    if not base.is_dir():
        raise ValueError(f"Required module directory missing: {base}")
    files = sorted(p for p in base.rglob("*") if p.is_file()
                   and p.suffix in SOURCE_SUFFIXES
                   and "build" not in p.parts)
    build_file = base / "build.gradle.kts"
    if not build_file.is_file():
        raise ValueError(f"Required Gradle file missing: {build_file}")
    return files, build_file.read_text(encoding="utf-8")


def inspect(root):
    findings = []
    inventory = {}
    gradle = {}
    for module in MODULES:
        files, build_text = read_module(root, module)
        inventory[module] = len(files)
        gradle[module] = sorted(PROJECT_DEP.findall(build_text))
        for path in files:
            text = path.read_text(encoding="utf-8")
            rel = path.relative_to(root).as_posix()
            for match in CLIENT_NAMESPACE.finditer(text):
                line = text.count("\n", 0, match.start()) + 1
                findings.append({"module": module, "file": rel, "line": line,
                                 "rule": "no-client-namespace",
                                 "evidence": match.group(0)[:120]})
            if module == "engine-core":
                for match in IMPORT.finditer(text):
                    name = match.group(1)
                    if name.startswith(("android.", "androidx.", "io.nuvia.design.ui")):
                        line = text.count("\n", 0, match.start()) + 1
                        findings.append({"module": module, "file": rel, "line": line,
                                         "rule": "core-platform-neutral",
                                         "evidence": name})
    core_build = (root / "engine-core/build.gradle.kts").read_text(encoding="utf-8")
    if re.search(r'com\.android|androidx\.compose|project\(["\']:(?:engine-ui|demo-)', core_build):
        findings.append({"module":"engine-core","file":"engine-core/build.gradle.kts",
                         "line":1,"rule":"core-gradle-neutral",
                         "evidence":"Android/Compose/demo dependency or plugin"})
    if ":engine-core" not in gradle["engine-ui"]:
        findings.append({"module":"engine-ui","file":"engine-ui/build.gradle.kts",
                         "line":1,"rule":"ui-depends-on-core","evidence":str(gradle["engine-ui"])})
    for demo in ("demo-android", "demo-tv"):
        if not {":engine-core", ":engine-ui"}.issubset(set(gradle[demo])):
            findings.append({"module":demo,"file":f"{demo}/build.gradle.kts",
                             "line":1,"rule":"demo-consumes-engine",
                             "evidence":str(gradle[demo])})
    return {
        "schema_version":1,
        "scope":"engine-core, engine-ui, demo-android and demo-tv source plus module Gradle dependency declarations",
        "source_file_counts":inventory,
        "project_dependencies":gradle,
        "rules":[
            "No Nuvia client namespaces in engine or demo sources/resources.",
            "engine-core has no Android, AndroidX, Compose or engine-ui imports/dependencies.",
            "engine-ui depends on engine-core.",
            "Both independent demos consume engine-core and engine-ui."
        ],
        "finding_count":len(findings),
        "findings":findings,
        "status":"pass" if not findings else "fail"
    }


def main():
    parser=argparse.ArgumentParser()
    parser.add_argument("--root",type=Path,default=Path("."))
    parser.add_argument("--output",type=Path,default=Path("artifacts/engine-independence.json"))
    args=parser.parse_args()
    root=args.root.resolve()
    result=inspect(root)
    args.output.parent.mkdir(parents=True,exist_ok=True)
    args.output.write_text(json.dumps(result,indent=2)+"\n",encoding="utf-8")
    print(json.dumps(result,indent=2))
    if result["finding_count"]:
        raise SystemExit(1)


if __name__=="__main__":
    main()
