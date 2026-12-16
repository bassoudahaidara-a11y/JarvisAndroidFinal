import unittest
from app import default_config, ModelClient


class WindowsJarvisTests(unittest.TestCase):
    def test_default_provider_is_local_ollama(self):
        cfg = default_config()
        self.assertEqual(cfg["provider"], "ollama")
        self.assertEqual(cfg["base_url"], "http://127.0.0.1:11434")
        self.assertEqual(cfg["api_key"], "")

    def test_model_is_required_before_chat(self):
        cfg = default_config()
        with self.assertRaisesRegex(RuntimeError, "Choisis d'abord un modèle"):
            ModelClient(cfg).chat([])

    def test_provider_defaults_to_safe_temperature(self):
        self.assertGreaterEqual(default_config()["temperature"], 0)
        self.assertLessEqual(default_config()["temperature"], 2)


if __name__ == "__main__":
    unittest.main()
