import importlib.util
import pathlib
import unittest
from unittest.mock import patch

spec = importlib.util.spec_from_file_location("verify", pathlib.Path(__file__).with_name("verify-dependency-fingerprints.py"))
verify = importlib.util.module_from_spec(spec)
spec.loader.exec_module(verify)

class FingerprintTests(unittest.TestCase):
    def test_conflicting_repository_cannot_be_hidden(self):
        item = ("example", "sample", "1", "sample-1.jar", "a" * 64)
        with patch.object(verify, "fetch", side_effect=[b"b"*64, b"a"*64, b"a"*64]), patch.object(verify, "exists", return_value=False):
            self.assertEqual(verify.check(item)["status"], "divergent")

    def test_malformed_sidecar_recalculates(self):
        item = ("example", "sample", "1", "sample-1.jar", "a" * 64)
        with patch.object(verify, "fetch", return_value=b"not-a-sha"), patch.object(verify, "fetch_hash", return_value="a"*64), patch.object(verify, "exists", return_value=False):
            result = verify.check(item)
            self.assertEqual(result["status"], "confirmed")
            self.assertEqual(result["method"], "official-download-recalculated")

if __name__ == "__main__":
    unittest.main()
