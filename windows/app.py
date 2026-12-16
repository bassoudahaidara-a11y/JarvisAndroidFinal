from __future__ import annotations

import json
import os
import threading
import urllib.error
import urllib.request
from pathlib import Path
import tkinter as tk
from tkinter import ttk, messagebox

APP_NAME = "JARVIS — BASSOUDA"
BG = "#020a0c"
PANEL = "#07171b"
CYAN = "#2be0e8"
TEXT = "#e4fbfc"
MUTED = "#8ab7bd"


def config_path() -> Path:
    root = Path(os.environ.get("APPDATA", str(Path.home()))) / "Bassouda" / "Jarvis"
    root.mkdir(parents=True, exist_ok=True)
    return root / "config.json"


def default_config() -> dict:
    return {
        "provider": "ollama",
        "base_url": "http://127.0.0.1:11434",
        "api_key": "",
        "model": "",
        "temperature": 0.7,
        "system_prompt": "Tu es Jarvis, l'assistant de Bassouda Haïdara. Réponds en français clair et naturel.",
    }


def load_config() -> dict:
    path = config_path()
    if not path.exists():
        return default_config()
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
        cfg = default_config()
        if isinstance(data, dict):
            cfg.update(data)
        return cfg
    except (OSError, ValueError):
        return default_config()


def save_config(cfg: dict) -> None:
    path = config_path()
    tmp = path.with_suffix(".tmp")
    tmp.write_text(json.dumps(cfg, ensure_ascii=False, indent=2), encoding="utf-8")
    tmp.replace(path)


def request_json(url: str, payload: dict | None = None, api_key: str = "", timeout: int = 25) -> dict:
    headers = {"Accept": "application/json", "User-Agent": "JarvisWindows/0.1"}
    body = None
    if payload is not None:
        body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        headers["Content-Type"] = "application/json"
    if api_key.strip():
        headers["Authorization"] = "Bearer " + api_key.strip()
    req = urllib.request.Request(url, data=body, headers=headers)
    try:
        with urllib.request.urlopen(req, timeout=timeout) as response:
            raw = response.read()
            if not raw:
                raise RuntimeError("Le serveur a renvoyé une réponse vide.")
            return json.loads(raw.decode("utf-8"))
    except urllib.error.HTTPError as exc:
        detail = exc.read(400).decode("utf-8", "replace")
        raise RuntimeError(f"Erreur HTTP {exc.code}: {detail or exc.reason}") from exc
    except urllib.error.URLError as exc:
        reason = str(exc.reason)
        if "timed out" in reason.lower():
            raise RuntimeError("Délai dépassé : le moteur IA ne répond pas.") from exc
        raise RuntimeError("Serveur inaccessible. Vérifie l'adresse, le réseau et le moteur IA.") from exc
    except json.JSONDecodeError as exc:
        raise RuntimeError("Réponse invalide : le serveur n'a pas renvoyé du JSON.") from exc


class ModelClient:
    def __init__(self, cfg: dict):
        self.cfg = cfg

    def list_models(self) -> list[str]:
        base = self.cfg["base_url"].rstrip("/")
        if self.cfg["provider"] == "ollama":
            data = request_json(base + "/api/tags")
            return [m.get("name", "") for m in data.get("models", []) if m.get("name")]
        data = request_json(base + "/v1/models", api_key=self.cfg.get("api_key", ""))
        return [m.get("id", "") for m in data.get("data", []) if m.get("id")]

    def chat(self, messages: list[dict]) -> str:
        base = self.cfg["base_url"].rstrip("/")
        model = self.cfg.get("model", "").strip()
        if not model:
            raise RuntimeError("Choisis d'abord un modèle dans les réglages.")
        if self.cfg["provider"] == "ollama":
            data = request_json(base + "/api/chat", {
                "model": model, "stream": False, "messages": messages,
                "options": {"temperature": float(self.cfg.get("temperature", 0.7))}
            }, timeout=120)
            answer = data.get("message", {}).get("content", "")
        else:
            data = request_json(base + "/v1/chat/completions", {
                "model": model, "stream": False, "messages": messages,
                "temperature": float(self.cfg.get("temperature", 0.7))
            }, api_key=self.cfg.get("api_key", ""), timeout=120)
            choices = data.get("choices", [])
            answer = choices[0].get("message", {}).get("content", "") if choices else ""
        if not isinstance(answer, str) or not answer.strip():
            raise RuntimeError("Le modèle a renvoyé une réponse vide.")
        return answer.strip()


class JarvisWindows(tk.Tk):
    def __init__(self):
        super().__init__()
        self.title(APP_NAME)
        self.geometry("940x680")
        self.minsize(760, 560)
        self.configure(bg=BG)
        self.cfg = load_config()
        self.history: list[dict] = []
        self._build()
        self._status("PRÊT · configure un modèle IA")

    def _build(self):
        header = tk.Frame(self, bg=BG)
        header.pack(fill="x", padx=20, pady=(16, 8))
        tk.Label(header, text="BASSOUDA", fg=CYAN, bg=BG,
                 font=("Consolas", 17, "bold")).pack(side="left")
        tk.Label(header, text="  /  JARVIS WINDOWS", fg=TEXT, bg=BG,
                 font=("Consolas", 12)).pack(side="left", padx=8)
        tk.Button(header, text="RÉGLAGES IA", command=self.settings,
                  bg=PANEL, fg=CYAN, activebackground=CYAN,
                  activeforeground=BG, relief="flat", padx=14, pady=8).pack(side="right")
        tk.Button(header, text="CLAVIER", command=self.keyboard_panel,
                  bg=PANEL, fg=TEXT, activebackground=CYAN,
                  activeforeground=BG, relief="flat", padx=14, pady=8).pack(side="right", padx=8)

        self.orb = tk.Canvas(self, height=112, bg=BG, highlightthickness=0)
        self.orb.pack(fill="x")
        self.orb.create_oval(410, 8, 522, 120, outline="#15545a", width=2)
        self.orb.create_oval(424, 22, 508, 106, outline=CYAN, width=2)
        self.orb.create_oval(445, 43, 487, 85, fill="#0c555b", outline=CYAN, width=1)
        self.orb.create_text(466, 64, text="J", fill=TEXT, font=("Consolas", 20, "bold"))

        self.chat = tk.Text(self, bg=PANEL, fg=TEXT, insertbackground=CYAN,
                            relief="flat", wrap="word", font=("Segoe UI", 11),
                            padx=14, pady=12, state="disabled")
        self.chat.pack(fill="both", expand=True, padx=20, pady=(4, 10))
        self.chat.tag_configure("user", foreground=CYAN, font=("Segoe UI", 10, "bold"))
        self.chat.tag_configure("assistant", foreground=TEXT)
        self.chat.tag_configure("error", foreground="#ffb38a")

        bottom = tk.Frame(self, bg=BG)
        bottom.pack(fill="x", padx=20, pady=(0, 10))
        self.entry = tk.Entry(bottom, bg="#0b2429", fg=TEXT, insertbackground=CYAN,
                              relief="flat", font=("Segoe UI", 11))
        self.entry.pack(side="left", fill="x", expand=True, ipady=11, padx=(0, 8))
        self.entry.bind("<Return>", lambda _e: self.send())
        tk.Button(bottom, text="ENVOYER", command=self.send, bg=CYAN, fg=BG,
                  activebackground="#9afaff", relief="flat", padx=20, pady=10).pack(side="right")
        self.status = tk.Label(self, text="", bg=BG, fg=MUTED, anchor="w",
                               font=("Consolas", 9))
        self.status.pack(fill="x", padx=22, pady=(0, 12))

    def _status(self, text: str):
        self.status.configure(text=text)

    def _append(self, who: str, text: str, tag: str):
        self.chat.configure(state="normal")
        self.chat.insert("end", who + "\n", tag)
        self.chat.insert("end", text + "\n\n", tag)
        self.chat.configure(state="disabled")
        self.chat.see("end")

    def send(self):
        prompt = self.entry.get().strip()
        if not prompt:
            return
        self.entry.delete(0, "end")
        self._append("VOUS", prompt, "user")
        self.history.append({"role": "user", "content": prompt})
        self._status("IA · traitement en cours…")
        threading.Thread(target=self._ask_worker, daemon=True).start()

    def _ask_worker(self):
        try:
            msgs = [{"role": "system", "content": self.cfg.get("system_prompt", "")}]
            msgs.extend(self.history[-20:])
            answer = ModelClient(self.cfg).chat(msgs)
            self.after(0, lambda: self._receive(answer))
        except Exception as exc:
            self.after(0, lambda: self._failed(str(exc)))

    def _receive(self, answer: str):
        self.history.append({"role": "assistant", "content": answer})
        self._append("JARVIS", answer, "assistant")
        self._status("RÉPONSE REÇUE · " + self.cfg.get("model", "modèle"))

    def _failed(self, error: str):
        self._append("ERREUR", error, "error")
        self._status("CONNEXION IA À VÉRIFIER")

    def settings(self):
        win = tk.Toplevel(self)
        win.title("Réglages IA — Jarvis")
        win.configure(bg=BG)
        win.resizable(False, False)
        win.transient(self)
        fields = {}
        options = [("Moteur", "provider", self.cfg.get("provider", "ollama")),
                   ("Adresse API", "base_url", self.cfg.get("base_url", "")),
                   ("Clé API (facultative en local)", "api_key", self.cfg.get("api_key", "")),
                   ("Modèle", "model", self.cfg.get("model", "")),
                   ("Température (0 à 2)", "temperature", str(self.cfg.get("temperature", 0.7)))]
        box = tk.Frame(win, bg=BG, padx=18, pady=18)
        box.pack(fill="both", expand=True)
        for label, key, value in options:
            tk.Label(box, text=label, bg=BG, fg=CYAN, anchor="w").pack(fill="x", pady=(8, 2))
            if key == "provider":
                var = tk.StringVar(value=value)
                widget = ttk.Combobox(box, textvariable=var, values=("ollama", "openai-compatible"),
                                      state="readonly", width=48)
                widget.pack(fill="x")
                fields[key] = var
            else:
                entry = tk.Entry(box, bg=PANEL, fg=TEXT, insertbackground=CYAN, width=54,
                                 relief="flat", show="*" if key == "api_key" else "")
                entry.insert(0, value)
                entry.pack(fill="x", ipady=6)
                fields[key] = entry

        models_var = tk.StringVar(value="Modèles non chargés")
        tk.Label(box, textvariable=models_var, bg=BG, fg=MUTED, anchor="w").pack(fill="x", pady=8)

        def values():
            cfg = dict(self.cfg)
            cfg["provider"] = fields["provider"].get()
            cfg["base_url"] = fields["base_url"].get().strip()
            cfg["api_key"] = fields["api_key"].get().strip()
            cfg["model"] = fields["model"].get().strip()
            try:
                cfg["temperature"] = min(2.0, max(0.0, float(fields["temperature"].get())))
            except ValueError:
                raise ValueError("Température invalide.")
            if not cfg["base_url"].startswith(("http://", "https://")):
                raise ValueError("L'adresse doit commencer par http:// ou https://.")
            return cfg

        def discover():
            try:
                cfg = values()
                models = ModelClient(cfg).list_models()
                if not models:
                    models_var.set("Aucun modèle trouvé. Vérifie que le moteur est lancé.")
                    return
                menu = tk.Menu(win, tearoff=False)
                for name in models:
                    menu.add_command(label=name, command=lambda n=name: (fields["model"].delete(0, "end"),
                                                                           fields["model"].insert(0, n)))
                models_var.set(f"{len(models)} modèle(s) trouvé(s) · clique ici pour choisir")
                link = tk.Label(box, text="CHOISIR UN MODÈLE", bg=BG, fg=CYAN, cursor="hand2")
                link.pack()
                link.bind("<Button-1>", lambda _e: menu.tk_popup(link.winfo_rootx(), link.winfo_rooty()+20))
            except Exception as exc:
                models_var.set(str(exc))

        def save():
            try:
                self.cfg = values()
                save_config(self.cfg)
                self._status("CONFIGURATION ENREGISTRÉE · " + self.cfg["model"])
                win.destroy()
            except Exception as exc:
                messagebox.showerror("Configuration", str(exc), parent=win)

        row = tk.Frame(box, bg=BG)
        row.pack(fill="x", pady=14)
        tk.Button(row, text="TESTER / CHARGER LES MODÈLES", command=discover,
                  bg=PANEL, fg=CYAN, relief="flat", padx=10, pady=8).pack(side="left")
        tk.Button(row, text="ENREGISTRER", command=save, bg=CYAN, fg=BG,
                  relief="flat", padx=14, pady=8).pack(side="right")

    def keyboard_panel(self):
        win = tk.Toplevel(self)
        win.title("Contrôle explicite du clavier")
        win.configure(bg=BG)
        win.transient(self)
        tk.Label(win, text="TEXTE À SAISIR", bg=BG, fg=CYAN).pack(anchor="w", padx=16, pady=(16, 4))
        text = tk.Entry(win, width=56, bg=PANEL, fg=TEXT, insertbackground=CYAN, relief="flat")
        text.pack(padx=16, ipady=8)
        tk.Label(win, text="RACCOURCI AUTORISÉ", bg=BG, fg=CYAN).pack(anchor="w", padx=16, pady=(14, 4))
        shortcut = ttk.Combobox(win, values=("ctrl+c", "ctrl+v", "ctrl+a", "ctrl+s", "ctrl+z",
                                             "ctrl+f", "alt+tab", "enter", "esc"), state="readonly", width=52)
        shortcut.pack(padx=16)
        def type_text():
            value = text.get()
            if not value:
                return
            if not messagebox.askyesno("Confirmer", "Jarvis va saisir ce texte dans la fenêtre actuellement active. Continuer ?", parent=win):
                return
            try:
                import pyautogui
                pyautogui.write(value, interval=0.01)
            except ImportError:
                messagebox.showerror("Module absent", "Installe pyautogui avec : py -m pip install pyautogui", parent=win)
            except Exception as exc:
                messagebox.showerror("Clavier", str(exc), parent=win)
        def press_shortcut():
            key = shortcut.get()
            if not key:
                return
            if not messagebox.askyesno("Confirmer", f"Exécuter le raccourci {key} dans la fenêtre active ?", parent=win):
                return
            try:
                import pyautogui
                pyautogui.hotkey(*key.split("+"))
            except ImportError:
                messagebox.showerror("Module absent", "Installe pyautogui avec : py -m pip install pyautogui", parent=win)
            except Exception as exc:
                messagebox.showerror("Clavier", str(exc), parent=win)
        tk.Button(win, text="SAISIR LE TEXTE", command=type_text, bg=CYAN, fg=BG,
                  relief="flat", padx=14, pady=8).pack(pady=12)
        tk.Button(win, text="EXÉCUTER LE RACCOURCI", command=press_shortcut, bg=PANEL, fg=TEXT,
                  relief="flat", padx=14, pady=8).pack(pady=(0, 16))


if __name__ == "__main__":
    app = JarvisWindows()
    app.mainloop()
