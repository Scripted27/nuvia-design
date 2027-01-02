#!/usr/bin/env python3
import importlib.util
import tempfile
import unittest
from pathlib import Path

spec=importlib.util.spec_from_file_location("guard",Path(__file__).with_name("check-engine-independence.py"))
guard=importlib.util.module_from_spec(spec)
spec.loader.exec_module(guard)


class EngineIndependenceTest(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory()
        self.root=Path(self.temp.name)
        for module in guard.MODULES:
            (self.root/module/"src/main").mkdir(parents=True)
            (self.root/module/"build.gradle.kts").write_text("",encoding="utf-8")
        (self.root/"engine-core/build.gradle.kts").write_text(
            'plugins { kotlin("jvm") }\ndependencies { testImplementation(kotlin("test")) }\n',encoding="utf-8")
        (self.root/"engine-ui/build.gradle.kts").write_text(
            'dependencies { api(project(":engine-core")) }\n',encoding="utf-8")
        for demo in ("demo-android","demo-tv"):
            (self.root/demo/"build.gradle.kts").write_text(
                'dependencies { implementation(project(":engine-core")); implementation(project(":engine-ui")) }\n',encoding="utf-8")
        (self.root/"engine-core/src/main/Core.kt").write_text(
            "package io.nuvia.design.core\nclass Core\n",encoding="utf-8")
        (self.root/"engine-ui/src/main/Ui.kt").write_text(
            "package io.nuvia.design.ui\nimport io.nuvia.design.core.Core\n",encoding="utf-8")
        (self.root/"demo-android/src/main/Main.kt").write_text(
            "package io.nuvia.design.demo\nimport io.nuvia.design.ui.Ui\n",encoding="utf-8")
        (self.root/"demo-tv/src/main/Tv.kt").write_text(
            "package io.nuvia.design.tv\nimport io.nuvia.design.ui.Ui\n",encoding="utf-8")

    def tearDown(self):
        self.temp.cleanup()

    def test_clean_independent_modules_pass(self):
        result=guard.inspect(self.root)
        self.assertEqual(result["status"],"pass")
        self.assertEqual(result["finding_count"],0)

    def test_client_namespace_in_demo_fails(self):
        p=self.root/"demo-tv/src/main/Tv.kt"
        p.write_text("package io.nuvia.design.tv\nimport io.nuvia.tv.HomeView\n",encoding="utf-8")
        result=guard.inspect(self.root)
        self.assertIn("no-client-namespace",{x["rule"] for x in result["findings"]})

    def test_android_import_in_core_fails(self):
        p=self.root/"engine-core/src/main/Core.kt"
        p.write_text("import android.graphics.Bitmap\n",encoding="utf-8")
        result=guard.inspect(self.root)
        self.assertIn("core-platform-neutral",{x["rule"] for x in result["findings"]})

    def test_core_android_gradle_plugin_fails(self):
        (self.root/"engine-core/build.gradle.kts").write_text(
            'plugins { id("com.android.library") }\n',encoding="utf-8")
        result=guard.inspect(self.root)
        self.assertIn("core-gradle-neutral",{x["rule"] for x in result["findings"]})

    def test_demo_must_consume_both_engine_modules(self):
        (self.root/"demo-tv/build.gradle.kts").write_text(
            'dependencies { implementation(project(":engine-ui")) }\n',encoding="utf-8")
        result=guard.inspect(self.root)
        self.assertIn("demo-consumes-engine",{x["rule"] for x in result["findings"]})


if __name__=="__main__":
    unittest.main(verbosity=2)
