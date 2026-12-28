"""Regression cases for shutdown verification, without loading a Minecraft client."""
import unittest
from verify_broadcast_restart import lifetime


class ChunkLifetimeTest(unittest.TestCase):
    LOAD = "WORLD_LIFETIME true time=90 id=314"
    OLD = "WORLD_LIFETIME false time=125 id=314"
    PASS = "PROBE_ALL_PASS"
    SAVED = "ThreadedAnvilChunkStorage: All dimensions are saved"

    def verify(self, *lines):
        return lifetime("\n".join(lines) + "\n", False)

    def test_world_preparation_before_real_scene_is_allowed(self):
        self.assertEqual(self.verify("WORLD_LIFETIME true time=0 id=6", "WORLD_LIFETIME false time=2 id=6",
                                     self.LOAD, self.PASS, self.OLD, self.SAVED), (90, 125))

    def test_reloading_an_older_chunk_during_shutdown_fails_even_if_the_save_completed(self):
        with self.assertRaisesRegex(ValueError, "reloaded"):
            self.verify(self.LOAD, self.PASS, self.OLD, "WORLD_LIFETIME true time=125 id=991",
                        "WORLD_LIFETIME false time=125 id=991", self.SAVED)

    def test_an_earlier_save_does_not_substitute_for_shutdown(self):
        with self.assertRaisesRegex(ValueError, "final save"):
            self.verify(self.LOAD, self.SAVED, self.PASS, self.OLD)

    def test_wrong_instance_or_failed_save_rejected(self):
        with self.assertRaisesRegex(ValueError, "identities"):
            self.verify(self.LOAD, self.PASS, self.OLD.replace("314", "222"), self.SAVED)
        with self.assertRaisesRegex(ValueError, "clean"):
            self.verify(self.LOAD, self.PASS, self.OLD, "Failed to save chunk (0, 0)", self.SAVED)

    def test_truncated_or_concatenated_logs_rejected(self):
        with self.assertRaisesRegex(ValueError, "incomplete"):
            self.verify(self.LOAD, self.PASS)
        with self.assertRaisesRegex(ValueError, "clean"):
            self.verify(*([self.LOAD, self.PASS, self.OLD, self.SAVED] * 2))


if __name__ == "__main__":
    unittest.main()
