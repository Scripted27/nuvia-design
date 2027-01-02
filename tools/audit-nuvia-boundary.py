#!/usr/bin/env python3
"""Deterministic read-only source, resource and build-boundary audit."""
import argparse
import json
import re
import subprocess
import xml.etree.ElementTree as ET
from collections import Counter, defaultdict
from pathlib import Path

CLIENT_REPO = "Scripted27/nuvia"
CLIENT_SHA = "0ff85d450ab7daa24e02ad5e55d9be95009f9e9f"
IMPORT_RE = re.compile(r"^\s*import\s+(static\s+)?([\w.]+)(\.\*)?\s*;\s*$", re.M)
PACKAGE_RE = re.compile(r"^\s*package\s+([\w.]+)\s*;", re.M)
TYPE_RE = re.compile(r"^\s*(?:(?:public|protected|private|abstract|static|final|sealed|non-sealed)\s+)*(?:class|interface|enum|record|@interface)\s+(\w+)", re.M)
RESOURCE_RE = re.compile(r"@(?P<create>\+)?(?:(?P<namespace>[\w.]+):)?(?P<type>id|string|dimen|color|style|drawable|layout|font|anim|menu|xml|mipmap|raw|array|bool|integer)/(?P<name>[\w.]+)")
RESOURCE_DEF_RE = re.compile(r"<(string|color|dimen|style|drawable|plurals|array|bool|integer)\b[^>]*\bname=[\"']([^\"']+)[\"']")
MANIFEST_NAME_RE = re.compile(r"android:name\s*=\s*[\"']([^\"']+)[\"']")
PROJECT_DEP_RE = re.compile(r"project\s*\(\s*[\"'](:[\w:-]+)[\"']\s*\)")
GRADLE_INCLUDE_RE = re.compile(r"include\s*(?:\(([^)]*)\)|([^\n]+))")
GRADLE_EXTERNAL_DEP_RE = re.compile(r"\b(?:implementation|api|compileOnly|runtimeOnly|testImplementation|testRuntimeOnly)\s*(?:\(\s*)?[\"']([^\"']+)[\"']")
VISUAL_RE = re.compile(r"\b(?:Canvas|Paint|draw\w*|setPadding|setTextSize|setBackground|setWidth|setHeight|LayoutParams|GradientDrawable|Rect|radius|margin|padding|width|height|iconSize|cornerRadius|dp|px)\b", re.I)
NUMBER_RE = re.compile(r"(?<![\w.])-?(?:0[xX][0-9a-fA-F]+|\d+(?:\.\d+)?)(?![\w.])")
BUSINESS = ("HomeData", "ProfileStore", "Prefs", "Catalog", "Provider", "Repository", "Account", "Profile", "Playback", "Watchlist", "SearchResult", "MediaItem", "Tmdb", "TMDB", "Firebase", "Subscription", "User", "Session", "Stream", "Channel", "Movie", "Series")


def _read_sources(root, files):
    sources, unreadable = {}, []
    for path in sorted(files):
        rel = path.relative_to(root).as_posix()
        try:
            sources[rel] = path.read_text(encoding="utf-8")
        except (UnicodeDecodeError, OSError):
            unreadable.append(rel)
    return sources, unreadable


def scan(root, files, expected_sha):
    sources, unreadable = _read_sources(root, files)
    java = {p: s for p, s in sources.items() if p.endswith(".java")}
    kotlin = {p: s for p, s in sources.items() if p.endswith(".kt")}
    xml = {p: s for p, s in sources.items() if p.endswith(".xml")}
    build = {p: s for p, s in sources.items() if p.endswith((".gradle", ".gradle.kts", ".sh", ".py", ".properties", ".toml", ".pro")) or Path(p).name in ("build.sh", "settings.gradle", "settings.gradle.kts", "gradle.properties")}

    packages, type_index, type_rows = {}, defaultdict(list), []
    imports, external_imports = Counter(), Counter()
    import_edges, candidate_edges, engine_android, engine_client = [], [], [], []
    incoming_engine, business_hits, visual = [], Counter(), []
    for rel, text in java.items():
        pkg = (PACKAGE_RE.search(text) or [None, ""])[1]
        packages[rel] = pkg
        for name in TYPE_RE.findall(text):
            fqcn = f"{pkg}.{name}" if pkg else name
            type_index[fqcn].append(rel)
            type_rows.append({"name": name, "qualified_name": fqcn, "file": rel, "package": pkg})

    for rel, text in java.items():
        pkg = packages[rel]
        for match in IMPORT_RE.finditer(text):
            is_static, target, wildcard = bool(match.group(1)), match.group(2), bool(match.group(3))
            category = ("android" if target.startswith("android.") else
                        "androidx" if target.startswith("androidx.") else
                        "nuvia" if target.startswith("io.nuvia.") else
                        "google" if target.startswith(("com.google.", "com.android.")) else
                        "java" if target.startswith(("java.", "javax.")) else "other")
            imports[category] += 1
            if category == "other":
                external_imports[target.split(".")[0]] += 1
            if rel.startswith("engine/") and category in ("android", "androidx"):
                engine_android.append({"file": rel, "import": target})
            if rel.startswith("engine/") and re.search(r"\bio\.nuvia\.(?:tv|app|famille)\b", target):
                engine_client.append({"file": rel, "import": target})
            if rel.startswith("app/src/") and ("io.nuvia.engine" in target or "EngineConfig" in target):
                incoming_engine.append({"file": rel, "import": target, "line": text[:match.start()].count("\n") + 1})
            resolved = []
            if wildcard:
                resolved = sorted({f for fq, paths in type_index.items() if fq.rpartition(".")[0] == target for f in paths})
            else:
                candidate = target
                while candidate and candidate not in type_index and "." in candidate:
                    candidate = candidate.rpartition(".")[0]
                resolved = sorted(type_index.get(candidate, []))
            for dest in resolved:
                if dest != rel:
                    import_edges.append({"from": rel, "to": dest, "import": target, "kind": "static_import" if is_static else "import"})
        for token in BUSINESS:
            count = len(re.findall(r"\b" + re.escape(token) + r"\b", text))
            if count:
                business_hits[token] += count
        for line_no, line in enumerate(text.splitlines(), 1):
            if VISUAL_RE.search(line):
                nums = NUMBER_RE.findall(line)
                if nums:
                    visual.append({"file": rel, "line": line_no, "numbers": nums[:12], "text": line.strip()[:240]})
        if pkg:
            for fqcn, paths in type_index.items():
                if fqcn.rpartition(".")[0] == pkg:
                    name = fqcn.rpartition(".")[2]
                    if name and name != Path(rel).stem and re.search(r"\b" + re.escape(name) + r"\b", text):
                        for dest in paths:
                            if dest != rel:
                                candidate_edges.append({"from": rel, "to": dest, "symbol": name, "kind": "same_package_symbol_candidate"})

    resource_refs, resource_defs, manifest_components, manifest_permissions, manifest_features, manifest_libraries, manifest_metadata, manifest_query_packages, manifest_query_actions, xml_custom_types = [], [], [], [], [], [], [], [], [], []
    for path in files:
        parts = path.relative_to(root).parts
        if "res" in parts:
            index = parts.index("res")
            if index + 2 < len(parts):
                resource_type = parts[index + 1].split("-", 1)[0]
                resource_name = Path(parts[-1]).stem
                if resource_type in {"drawable", "layout", "font", "anim", "animator", "menu", "xml", "mipmap", "raw", "color", "interpolator", "navigation", "transition"}:
                    resource_defs.append({"file": path.relative_to(root).as_posix(), "type": resource_type, "name": resource_name})
    for rel, text in xml.items():
        # XML comments are documentation, not resource references or custom view declarations.
        xml_content = re.sub(r"<!--.*?-->", "", text, flags=re.S)
        for line_no, line in enumerate(xml_content.splitlines(), 1):
            if VISUAL_RE.search(line):
                nums = NUMBER_RE.findall(line)
                if nums:
                    visual.append({"file": rel, "line": line_no, "numbers": nums[:12], "text": line.strip()[:240]})
        for m in RESOURCE_RE.finditer(xml_content):
            namespace = m.group("namespace")
            if namespace in ("android", "tools"):
                continue
            resource = {"file": rel, "type": m.group("type"), "name": m.group("name")}
            resource_refs.append(resource)
            if m.group("create"):
                resource_defs.append(resource)
        for m in RESOURCE_DEF_RE.finditer(xml_content):
            resource_defs.append({"file": rel, "type": m.group(1), "name": m.group(2)})
        if Path(rel).name == "AndroidManifest.xml":
            try:
                manifest = ET.fromstring(text)
                android_name = "{http://schemas.android.com/apk/res/android}name"
                for tag in ("application", "activity", "activity-alias", "service", "receiver", "provider"):
                    for element in manifest.iter(tag):
                        name = element.attrib.get(android_name)
                        if name:
                            manifest_components.append({"file": rel, "kind": tag, "component": name})
                for tag in ("uses-permission", "uses-permission-sdk-23", "uses-permission-sdk-m"):
                    for element in manifest.iter(tag):
                        name = element.attrib.get(android_name)
                        if name:
                            manifest_permissions.append({"file": rel, "permission": name})
                for element in manifest.iter("uses-feature"):
                    name = element.attrib.get(android_name)
                    if name:
                        manifest_features.append({"file": rel, "feature": name})
                android_required = "{http://schemas.android.com/apk/res/android}required"
                android_resource = "{http://schemas.android.com/apk/res/android}resource"
                android_value = "{http://schemas.android.com/apk/res/android}value"
                for element in manifest.iter("uses-library"):
                    name = element.attrib.get(android_name)
                    if name:
                        manifest_libraries.append({"file": rel, "library": name, "required": element.attrib.get(android_required, "true")})
                for element in manifest.iter("meta-data"):
                    name = element.attrib.get(android_name)
                    if name:
                        manifest_metadata.append({"file": rel, "name": name, "resource": element.attrib.get(android_resource), "value": element.attrib.get(android_value)})
                for element in manifest.iter("queries"):
                    for package_element in element.findall("package"):
                        name = package_element.attrib.get(android_name)
                        if name:
                            manifest_query_packages.append({"file": rel, "package": name})
                    for intent_element in element.findall("intent"):
                        for action_element in intent_element.findall("action"):
                            name = action_element.attrib.get(android_name)
                            if name:
                                manifest_query_actions.append({"file": rel, "action": name})
            except ET.ParseError:
                manifest_components.append({"file": rel, "parse_error": True})
        for tag in re.findall(r"<([A-Za-z_][\w.]*)\b", xml_content):
            if "." in tag and not tag.startswith(("android.", "com.google.")):
                xml_custom_types.append({"file": rel, "type": tag})

    gradle_project_deps, gradle_includes, gradle_external_deps, build_references = [], [], [], []
    for rel, text in build.items():
        if rel.endswith((".gradle", ".gradle.kts")):
            for m in PROJECT_DEP_RE.finditer(text):
                gradle_project_deps.append({"file": rel, "project": m.group(1)})
            for m in GRADLE_EXTERNAL_DEP_RE.finditer(text):
                gradle_external_deps.append({"file": rel, "coordinate": m.group(1)})
            if Path(rel).name.startswith("settings.gradle"):
                for m in GRADLE_INCLUDE_RE.finditer(text):
                    raw = m.group(1) or m.group(2) or ""
                    gradle_includes.extend({"file": rel, "project": x} for x in re.findall(r"[\"'](:[\w:-]+)[\"']", raw))
        for line_no, line in enumerate(text.splitlines(), 1):
            if re.search(r"\b(?:javac|kotlinc|gradle|sourceSets|fileTree|app/src|engine/src|src/main)\b", line):
                build_references.append({"file": rel, "line": line_no, "text": line.strip()[:240]})

    app_java = [p for p in java if p.startswith("app/src/")]
    test_java = [p for p in java if p.startswith(("tests/", "app/src/test/"))]
    engine_java = [p for p in java if p.startswith("engine/")]
    engine_core_java = [p for p in java if p.startswith("engine/src/")]
    engine_harness_java = [p for p in java if p.startswith("engine/harness/")]
    def layer(path):
        if path.startswith("engine/src/"): return "engine-core"
        if path.startswith("engine/harness/"): return "engine-harness"
        return path.split("/", 1)[0]
    module_edges = Counter()
    for edge in import_edges:
        src = layer(edge["from"])
        dst = layer(edge["to"])
        if src != dst:
            module_edges[(src, dst)] += 1
    return {
        "schema_version": 2,
        "client_repository": CLIENT_REPO,
        "client_expected_sha": expected_sha,
        "scan_method": "git-tracked Java/Kotlin/XML/build sources; deterministic lexical import/resource/build graph; no AST or bytecode analysis",
        "inventory": {
            "tracked_files_total": len(files), "tracked_files_scanned": len(sources), "unreadable_files": unreadable,
            "java_files_total": len(java), "java_files_app_src": len(app_java), "java_files_tests": len(test_java),
            "java_files_engine": len(engine_java), "kotlin_files_total": len(kotlin), "xml_files_total": len(xml),
            "build_and_tool_files": len(build), "tracked_paths": sorted(sources),
        },
        "imports": dict(sorted(imports.items())),
        "external_import_roots": dict(sorted(external_imports.items())),
        "types": type_rows,
        "dependency_graph": {
            "confirmed_import_edges": sorted(import_edges, key=lambda x: (x["from"], x["to"], x["import"])),
            "same_package_symbol_candidates": sorted({(x["from"], x["to"], x["symbol"]) for x in candidate_edges}),
            "module_import_edge_counts": [{"from": a, "to": b, "count": n} for (a, b), n in sorted(module_edges.items())],
        },
        "incoming_engine_references": {
            "app_source_files_with_reference": len({x["file"] for x in incoming_engine}),
            "reference_lines": incoming_engine,
        },
        "engine_boundary": {
            "source_files": engine_core_java,
            "harness_files": engine_harness_java,
            "files_with_android_reference": sorted({x["file"] for x in engine_android}),
            "android_imports": engine_android,
            "files_with_nuvia_client_reference": sorted({x["file"] for x in engine_client}),
            "nuvia_client_imports": engine_client,
        },
        "xml": {
            "resource_reference_count": len(resource_refs), "resource_references": resource_refs,
            "resource_definitions": resource_defs,
            "unresolved_resource_references": [ref for ref in resource_refs if not any(d["type"] == ref["type"] and d["name"] == ref["name"] for d in resource_defs)],
            "manifest_components": manifest_components,
            "manifest_permissions": manifest_permissions,
            "manifest_features": manifest_features,
            "manifest_libraries": manifest_libraries,
            "manifest_metadata": manifest_metadata,
            "manifest_query_packages": manifest_query_packages,
            "manifest_query_actions": manifest_query_actions,
            "custom_view_type_candidates": xml_custom_types,
        },
        "build_graph": {
            "project_dependencies": gradle_project_deps,
            "settings_includes": gradle_includes,
            "external_dependencies": gradle_external_deps,
            "build_source_references": build_references,
        },
        "business_model_candidates": {"method": "identifier-token heuristic; occurrences are candidates, not confirmed semantic dependencies", "occurrences_by_token": dict(sorted(business_hits.items()))},
        "visual_numeric_candidates": {"method": "numeric literals on lines matching visual/layout context tokens; candidates only", "line_count": len(visual), "lines": visual},
        "limitations": [
            "Import and same-package edges are lexical; reflection, generated code, aliases and semantic type resolution may be missed.",
            "Same-package symbol references are candidates, not confirmed runtime dependencies.",
            "XML resource references are lexical; generated resource binding and runtime lookup are not resolved.",
            "Gradle project/build references are lexical; full resolved transitive dependency graph is not available from source scan.",
            "Business-token matches and visual numeric literals are candidates requiring source review.",
            "No bytecode, AST, call graph, reflection, runtime trace or device behavior analysis is performed.",
        ],
    }


def markdown(d):
    i, r, g, x, b = d["inventory"], d["incoming_engine_references"], d["dependency_graph"], d["xml"], d["build_graph"]
    out = ["# Nuvia client boundary audit", "", f"- Client: {d['client_repository']}", f"- Exact SHA: {d['client_expected_sha']}", f"- Method: {d['scan_method']}", "", "## Inventory", ""]
    for key in ("tracked_files_total", "tracked_files_scanned", "java_files_total", "java_files_app_src", "java_files_tests", "java_files_engine", "kotlin_files_total", "xml_files_total", "build_and_tool_files"):
        out.append(f"- {key}: **{i[key]}**")
    out += ["", "## Imports", ""] + [f"- {k}: {v}" for k, v in d["imports"].items()]
    out += ["", "## Dependency graph", "", f"- Confirmed internal import edges: **{len(g['confirmed_import_edges'])}**", f"- Same-package symbol candidates: **{len(g['same_package_symbol_candidates'])}**", f"- Cross-module import groups: **{len(g['module_import_edge_counts'])}**"]
    out += [f"- {e['from']} → {e['to']}: {e['count']} imports" for e in g["module_import_edge_counts"]]
    out += ["", "## Incoming engine references", "", f"- App source files with engine reference: **{r['app_source_files_with_reference']}**"]
    out += [f"- {x['file']}:{x['line']} — {x.get('import', x.get('reference', ''))}" for x in r["reference_lines"]]
    out += ["", "## Engine boundary", "", f"- Engine Java sources: **{len(d['engine_boundary']['source_files'])}**", f"- Files importing Android/AndroidX: {', '.join(d['engine_boundary']['files_with_android_reference']) or 'none'}", f"- Files importing client packages: {', '.join(d['engine_boundary']['files_with_nuvia_client_reference']) or 'none'}"]
    out += ["", "## XML and build graph", "", f"- XML resource references: **{x['resource_reference_count']}**", f"- Unresolved XML resource references: **{len(x['unresolved_resource_references'])}**", f"- Manifest components: **{len(x['manifest_components'])}**", f"- Manifest permissions: **{len(x['manifest_permissions'])}**", f"- Manifest features: **{len(x['manifest_features'])}**", f"- Manifest libraries: **{len(x['manifest_libraries'])}**", f"- Manifest metadata: **{len(x['manifest_metadata'])}**", f"- Queried packages: **{len(x['manifest_query_packages'])}**", f"- Queried actions: **{len(x['manifest_query_actions'])}**", f"- Custom view candidates: **{len(x['custom_view_type_candidates'])}**", f"- Gradle project dependencies: **{len(b['project_dependencies'])}**", f"- Settings includes: **{len(b['settings_includes'])}**", f"- External dependency declarations: **{len(b['external_dependencies'])}**", f"- Build/source references: **{len(b['build_source_references'])}**"]
    out += ["", "## Business and visual candidates", ""] + [f"- {k}: {v}" for k, v in d["business_model_candidates"]["occurrences_by_token"].items()]
    out += [f"- Numeric visual candidate lines: **{d['visual_numeric_candidates']['line_count']}**", "", "## Limitations", ""] + [f"- {x}" for x in d["limitations"]]
    out += ["", "Edges are source-level evidence, not proof of runtime calls. Candidate matches are not classified as violations without review.", ""]
    return "\n".join(out)


def graph_dot(d):
    lines = ["digraph nuvia_client_dependencies {", "  rankdir=LR;", "  node [shape=box];"]
    for edge in d["dependency_graph"]["confirmed_import_edges"]:
        src, dst = edge["from"], edge["to"]
        lines.append(f'  "{src}" -> "{dst}" [label="{edge["import"]}"];')
    lines.append("}")
    return "\n".join(lines) + "\n"


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--source", type=Path, required=True)
    parser.add_argument("--expected-sha", default=CLIENT_SHA)
    parser.add_argument("--output-dir", type=Path, required=True)
    args = parser.parse_args()
    root = args.source.resolve()
    actual = subprocess.run(["git", "-C", str(root), "rev-parse", "HEAD"], check=True, capture_output=True, text=True).stdout.strip()
    if actual != args.expected_sha:
        raise SystemExit(f"Client SHA mismatch: expected {args.expected_sha}, got {actual}")
    raw = subprocess.run(["git", "-C", str(root), "ls-files", "-z"], check=True, capture_output=True).stdout
    files = sorted(root / item.decode() for item in raw.split(b"\0") if item)
    result = scan(root, files, actual)
    args.output_dir.mkdir(parents=True, exist_ok=True)
    (args.output_dir / "nuvia-boundary-audit.json").write_text(json.dumps(result, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    (args.output_dir / "nuvia-boundary-audit.md").write_text(markdown(result), encoding="utf-8")
    (args.output_dir / "nuvia-dependency-graph.dot").write_text(graph_dot(result), encoding="utf-8")
    print(markdown(result))


if __name__ == "__main__":
    main()
