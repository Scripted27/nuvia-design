#!/usr/bin/env python3
import importlib.util
import tempfile
import unittest
from pathlib import Path

SPEC = importlib.util.spec_from_file_location("audit", Path(__file__).with_name("audit-nuvia-boundary.py"))
audit = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(audit)


class BoundaryAuditTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name)
        for directory in ("engine/src", "app/src", "tests", "app/src/main/res/layout", "app/src/main/res/values", "app/src/main"):
            (self.root / directory).mkdir(parents=True, exist_ok=True)
        (self.root / "engine/src/EngineConfig.java").write_text(
            "package io.nuvia.engine;\nimport java.util.List;\nclass EngineConfig {}\n", encoding="utf-8"
        )
        (self.root / "app/src/Screen.java").write_text(
            "package io.nuvia.tv;\nimport io.nuvia.engine.EngineConfig;\nimport android.view.View;\nclass Screen { int width = 32; }\n", encoding="utf-8"
        )
        (self.root / "tests/ScreenTest.java").write_text("class ScreenTest {}\n", encoding="utf-8")

    def tearDown(self):
        self.tmp.cleanup()

    def _scan(self):
        files = sorted(path for path in self.root.rglob("*") if path.is_file())
        return audit.scan(self.root, files, "a" * 40)

    def test_inventory_imports_and_incoming_engine_graph(self):
        result = self._scan()
        self.assertEqual(result["inventory"]["java_files_total"], 3)
        self.assertEqual(result["inventory"]["java_files_app_src"], 1)
        self.assertEqual(result["inventory"]["java_files_tests"], 1)
        self.assertEqual(result["incoming_engine_references"]["app_source_files_with_reference"], 1)
        self.assertEqual(result["imports"]["android"], 1)
        self.assertEqual(result["imports"]["nuvia"], 1)
        self.assertEqual(len(result["dependency_graph"]["confirmed_import_edges"]), 1)

    def test_platform_neutral_and_visual_candidates(self):
        result = self._scan()
        self.assertEqual(result["engine_boundary"]["source_files"], ["engine/src/EngineConfig.java"])
        self.assertEqual(result["engine_boundary"]["harness_files"], [])
        self.assertEqual(result["engine_boundary"]["files_with_android_reference"], [])
        self.assertGreaterEqual(result["visual_numeric_candidates"]["line_count"], 1)

    def test_android_adapter_is_not_platform_neutral(self):
        (self.root / "engine/src/AndroidAdapter.java").write_text(
            "import android.graphics.Bitmap;\nclass AndroidAdapter {}\n", encoding="utf-8"
        )
        result = self._scan()
        self.assertIn("engine/src/AndroidAdapter.java", result["engine_boundary"]["files_with_android_reference"])

    def test_xml_resource_and_manifest_references(self):
        (self.root / "app/src/main/AndroidManifest.xml").write_text(
            '<manifest xmlns:android="http://schemas.android.com/apk/res/android"><uses-permission android:name="android.permission.INTERNET"/><uses-feature android:name="android.software.leanback"/><queries><package android:name="com.example.tv"/><intent><action android:name="android.intent.action.VIEW"/></intent></queries><application android:name="io.nuvia.tv.Application"><uses-library android:name="cn.example.tv.api" android:required="false"/><meta-data android:name="example.metadata" android:value="enabled"/><activity android:name="io.nuvia.tv.App"/></application></manifest>',
            encoding="utf-8",
        )
        (self.root / "app/src/main/res/layout/screen.xml").write_text(
            '<io.nuvia.tv.CustomPanel android:background="@color/panel" android:id="@+id/panel" android:contentDescription="@android:string/ok"/><!-- @color/comment_only -->', encoding="utf-8"
        )
        (self.root / "app/src/main/res/values/colors.xml").write_text("<resources><color name=\"panel\">#fff</color></resources>", encoding="utf-8")
        result = self._scan()
        self.assertEqual(result["xml"]["resource_reference_count"], 2)
        self.assertTrue(any(x["kind"] == "application" and x["component"] == "io.nuvia.tv.Application" for x in result["xml"]["manifest_components"]))
        self.assertTrue(any(x["kind"] == "activity" and x["component"] == "io.nuvia.tv.App" for x in result["xml"]["manifest_components"]))
        self.assertEqual(len(result["xml"]["manifest_libraries"]), 1)
        self.assertEqual(result["xml"]["manifest_libraries"][0]["required"], "false")
        self.assertEqual(len(result["xml"]["manifest_metadata"]), 1)
        self.assertEqual(result["xml"]["manifest_query_packages"][0]["package"], "com.example.tv")
        self.assertEqual(result["xml"]["manifest_query_actions"][0]["action"], "android.intent.action.VIEW")
        self.assertEqual(len(result["xml"]["manifest_permissions"]), 1)
        self.assertEqual(len(result["xml"]["manifest_features"]), 1)
        self.assertEqual(len(result["xml"]["unresolved_resource_references"]), 0)
        self.assertEqual(result["xml"]["custom_view_type_candidates"][0]["type"], "io.nuvia.tv.CustomPanel")

    def test_gradle_and_shell_build_edges(self):
        (self.root / "settings.gradle").write_text('include(":app", ":engine")\n', encoding="utf-8")
        (self.root / "app/build.gradle").write_text('dependencies { implementation project(":engine") }\n', encoding="utf-8")
        (self.root / "build.sh").write_text('javac app/src/*.java engine/src/*.java\n', encoding="utf-8")
        result = self._scan()
        self.assertEqual(len(result["build_graph"]["project_dependencies"]), 1)
        self.assertEqual(len(result["build_graph"]["settings_includes"]), 2)
        self.assertTrue(any("javac" in row["text"] for row in result["build_graph"]["build_source_references"]))


if __name__ == "__main__":
    unittest.main(verbosity=2)
