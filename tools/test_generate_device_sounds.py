"""Guard tests only; mocked encoding is not audio/decoder verification."""

import importlib.util
from pathlib import Path
import sys
import tempfile
import types
import unittest
from unittest.mock import patch


class SoundGenerationGuardTest(unittest.TestCase):
    def module(self, directory):
        fake = types.SimpleNamespace(SoundFile=self.writer)
        spec = importlib.util.spec_from_file_location("device_sounds", Path(__file__).with_name("generate_device_sounds.py"))
        module = importlib.util.module_from_spec(spec)
        with patch.dict(sys.modules, {"soundfile": fake}):
            spec.loader.exec_module(module)
        module.SOUNDS = Path(directory)
        module.stable_ogg = lambda raw, name: b"synthetic-" + name.encode("ascii")
        return module

    @staticmethod
    def writer(path, *args, **kwargs):
        class Writer:
            def __enter__(self):
                return self

            def buffer_write(self, *args, **kwargs):
                path.write_bytes(b"mock-encoded")

            def __exit__(self, *args):
                pass
        return Writer()

    def test_refuses_to_replace_a_recording(self):
        with tempfile.TemporaryDirectory() as directory:
            recording = Path(directory) / "validator_success.ogg"
            recording.write_bytes(b"developer-recording")
            with self.assertRaisesRegex(ValueError, "refusing to overwrite"):
                self.module(directory).generate()
            self.assertEqual(b"developer-recording", recording.read_bytes())

    def test_matching_synthetic_outputs_can_be_reproduced(self):
        with tempfile.TemporaryDirectory() as directory:
            module = self.module(directory)
            module.generate()
            before = {p.name: p.read_bytes() for p in Path(directory).iterdir()}
            module.generate()
            self.assertEqual(3, len(before))
            self.assertEqual(before, {p.name: p.read_bytes() for p in Path(directory).iterdir()})


if __name__ == "__main__":
    unittest.main()
