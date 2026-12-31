#!/usr/bin/env python3
"""Read-only, deterministic lexical audit of a pinned Nuvia client checkout."""
import argparse, json, re, subprocess
from collections import Counter
from pathlib import Path

CLIENT_REPO = "Scripted27/nuvia"
CLIENT_SHA = "8edeb0f5cb2564f9771dc9bc03f003e2f2c7c71a"
IMPORT = re.compile(r"^\s*import\s+(?:static\s+)?([\w.]+)(?:\.\*)?;\s*$")
VISUAL = re.compile(r"\b(?:Canvas|Paint|draw\w*|setPadding|setTextSize|setBackground|setWidth|setHeight|LayoutParams|GradientDrawable|Rect|radius|margin|padding|width|height|iconSize|cornerRadius|dp|px)\b", re.I)
NUMBER = re.compile(r"(?<![\w.])-?(?:0[xX][0-9a-fA-F]+|\d+(?:\.\d+)?)(?![\w.])")
BUSINESS = ("HomeData","ProfileStore","Prefs","Catalog","Provider","Repository","Account","Profile","Playback","Watchlist","SearchResult","MediaItem","Tmdb","TMDB","Firebase","Subscription")


def scan(root, files, expected_sha):
    java, imports, consumers, engine = [], Counter(), [], []
    android_refs, nuvia_refs, business_hits, visual = [], [], Counter(), []
    for path in sorted(files):
        rel = path.relative_to(root).as_posix()
        try:
            lines = path.read_text(encoding="utf-8").splitlines()
        except UnicodeDecodeError:
            continue
        java.append(rel)
        file_imports = []
        for n, line in enumerate(lines, 1):
            m = IMPORT.match(line)
            if m:
                target = m.group(1)
                file_imports.append(target)
                if target.startswith("android."): imports["android"] += 1
                if target.startswith("androidx."): imports["androidx"] += 1
                if target.startswith("io.nuvia"): imports["io.nuvia"] += 1
                if target.startswith("io.nuvia.engine"): imports["io.nuvia.engine"] += 1
            if rel.startswith("engine/src/") and re.search(r"\bimport\s+android(?:x)?\.", line): android_refs.append(rel)
            if rel.startswith("engine/src/") and re.search(r"\bio\.nuvia\.(?:tv|app)\b", line): nuvia_refs.append(rel)
            if rel.startswith("app/src/") and ("io.nuvia.engine" in line or re.search(r"\bEngineConfig\b", line)):
                consumers.append({"file":rel,"line":n,"text":line.strip()[:240]})
            for token in BUSINESS:
                if re.search(r"\b"+re.escape(token)+r"\b", line): business_hits[token] += 1
            if VISUAL.search(line):
                nums = NUMBER.findall(line)
                if nums: visual.append({"file":rel,"line":n,"numbers":nums[:12],"text":line.strip()[:240]})
        if rel.startswith("engine/src/"):
            engine.append({"file":rel,
                "android_imports":sum(x.startswith(("android.","androidx.")) for x in file_imports),
                "nuvia_imports":sum(x.startswith("io.nuvia") for x in file_imports)})
    app = [x for x in java if x.startswith("app/src/")]
    tests = [x for x in java if x.startswith("tests/")]
    engine_src = [x for x in java if x.startswith("engine/src/")]
    neutral = [x["file"] for x in engine if not x["android_imports"] and not x["nuvia_imports"]]
    return {
      "schema_version":1,"client_repository":CLIENT_REPO,"client_expected_sha":expected_sha,
      "scan_method":"git-tracked Java sources; deterministic lexical/regex scan; no AST or bytecode analysis",
      "inventory":{"java_files_total":len(java),"java_files_app_src":len(app),"java_files_tests":len(tests),
                   "java_files_engine_src":len(engine_src),"tracked_java_paths":java},
      "imports":dict(sorted(imports.items())),
      "incoming_engine_references":{"app_source_files_with_reference":len({x["file"] for x in consumers}),"reference_lines":consumers},
      "engine_boundary":{"source_files":engine,"candidate_platform_neutral_files":sorted(neutral),
                         "files_with_android_reference":sorted(set(android_refs)),
                         "files_with_nuvia_package_reference":sorted(set(nuvia_refs))},
      "business_model_candidates":{"method":"identifier-token heuristic; candidates only, not confirmed dependencies",
                                   "line_hits_by_token":dict(sorted(business_hits.items()))},
      "visual_numeric_candidates":{"method":"numeric literals on lines matching visual/layout context tokens; candidates only",
                                   "line_count":len(visual),"lines":visual},
      "limitations":[
        "Lexical scan can miss reflection, generated code, aliases, indirect dependencies and semantic type references.",
        "Business-token matches are candidates requiring source review, not confirmed violations.",
        "Visual numeric candidates require design review; not every number is a hard-coded design token.",
        "Only tracked Java files are scanned; Kotlin, XML, resources, manifests, build scripts and runtime behavior are excluded.",
        "Platform-neutral classification is provisional; independent consumer compilation is not proven by this scan."
      ]}


def markdown(d):
    i,r,b=d["inventory"],d["incoming_engine_references"],d["engine_boundary"]
    out=["# Nuvia client boundary audit","",f"- Client: {d['client_repository']}",
         f"- Pinned SHA: {d['client_expected_sha']}",f"- Method: {d['scan_method']}","",
         "## Inventory","",f"- Java tracked: **{i['java_files_total']}**",
         f"- app/src: {i['java_files_app_src']}",f"- tests: {i['java_files_tests']}",
         f"- engine/src: {i['java_files_engine_src']}","","## Imports",""]
    out += [f"- {k}: {v}" for k,v in d["imports"].items()] or ["- No matching imports."]
    out += ["","## Incoming references to engine","",
            f"- App source files with lexical reference: **{r['app_source_files_with_reference']}**"]
    out += [f"- {x['file']}:{x['line']} — {x['text']}" for x in r["reference_lines"]]
    out += ["","## Engine source boundary","",
            "- Candidate platform-neutral files: "+(", ".join(b["candidate_platform_neutral_files"]) or "none"),
            "- Files with Android references: "+(", ".join(b["files_with_android_reference"]) or "none"),
            "- Files with Nuvia package references: "+(", ".join(b["files_with_nuvia_package_reference"]) or "none"),
            "","## Business-model token candidates",""]
    out += [f"- {k}: {v} line hits" for k,v in d["business_model_candidates"]["line_hits_by_token"].items()] or ["- None found."]
    out += ["","## Visual numeric candidates","",
            f"- Candidate lines: **{d['visual_numeric_candidates']['line_count']}**",
            "- Full paths, line numbers and excerpts are in nuvia-boundary-audit.json.",
            "","## Limitations",""]
    out += [f"- {x}" for x in d["limitations"]]
    out += ["","Candidates are evidence for review, not automatic violations or migration instructions.",""]
    return "\n".join(out)


def main():
    p=argparse.ArgumentParser()
    p.add_argument("--source",type=Path,required=True)
    p.add_argument("--expected-sha",default=CLIENT_SHA)
    p.add_argument("--output-dir",type=Path,required=True)
    a=p.parse_args(); root=a.source.resolve()
    actual=subprocess.run(["git","-C",str(root),"rev-parse","HEAD"],check=True,capture_output=True,text=True).stdout.strip()
    if actual != a.expected_sha: raise SystemExit(f"Client SHA mismatch: expected {a.expected_sha}, got {actual}")
    raw=subprocess.run(["git","-C",str(root),"ls-files","-z","--","*.java"],check=True,capture_output=True).stdout
    files=sorted(root/x.decode() for x in raw.split(b"\0") if x)
    result=scan(root,files,actual); a.output_dir.mkdir(parents=True,exist_ok=True)
    (a.output_dir/"nuvia-boundary-audit.json").write_text(json.dumps(result,indent=2,ensure_ascii=False)+"\n",encoding="utf-8")
    (a.output_dir/"nuvia-boundary-audit.md").write_text(markdown(result),encoding="utf-8")
    print(markdown(result))


if __name__ == "__main__": main()
