#!/usr/bin/env python3
import importlib.util, tempfile, unittest
from pathlib import Path
spec=importlib.util.spec_from_file_location("audit",Path(__file__).with_name("audit-nuvia-boundary.py"))
audit=importlib.util.module_from_spec(spec); spec.loader.exec_module(audit)

class BoundaryAuditTest(unittest.TestCase):
 def setUp(self):
  self.tmp=tempfile.TemporaryDirectory(); self.root=Path(self.tmp.name)
  for d in ("engine/src","app/src","tests"): (self.root/d).mkdir(parents=True)
  (self.root/"engine/src/EngineConfig.java").write_text("package io.nuvia.engine;\nimport java.util.List;\nclass EngineConfig {}\n")
  (self.root/"app/src/Screen.java").write_text("package io.nuvia.tv;\nimport io.nuvia.engine.EngineConfig;\nimport android.view.View;\nclass Screen { int width = 32; }\n")
  (self.root/"tests/ScreenTest.java").write_text("class ScreenTest {}\n")
 def tearDown(self): self.tmp.cleanup()
 def test_inventory_and_incoming_reference(self):
  d=audit.scan(self.root,sorted(self.root.rglob("*.java")),"a"*40)
  self.assertEqual(d["inventory"]["java_files_total"],3)
  self.assertEqual(d["inventory"]["java_files_app_src"],1)
  self.assertEqual(d["inventory"]["java_files_tests"],1)
  self.assertEqual(d["incoming_engine_references"]["app_source_files_with_reference"],1)
  self.assertEqual(d["imports"]["android"],1)
  self.assertEqual(d["imports"]["io.nuvia.engine"],1)
 def test_platform_neutral_and_visual_candidates(self):
  d=audit.scan(self.root,sorted(self.root.rglob("*.java")),"b"*40)
  self.assertEqual(d["engine_boundary"]["candidate_platform_neutral_files"],["engine/src/EngineConfig.java"])
  self.assertGreaterEqual(d["visual_numeric_candidates"]["line_count"],1)
 def test_android_adapter_not_neutral(self):
  p=self.root/"engine/src/AndroidAdapter.java"
  p.write_text("import android.graphics.Bitmap;\nclass AndroidAdapter {}\n")
  d=audit.scan(self.root,sorted(self.root.rglob("*.java")),"c"*40)
  self.assertIn("engine/src/AndroidAdapter.java",d["engine_boundary"]["files_with_android_reference"])
  self.assertNotIn("engine/src/AndroidAdapter.java",d["engine_boundary"]["candidate_platform_neutral_files"])

if __name__=="__main__": unittest.main(verbosity=2)
