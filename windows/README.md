# Jarvis Windows — compagnon de Jarvis Android

Cette application est développée dans un dossier séparé : elle ne remplace pas et ne modifie pas l'application Android.

## Choix techniques

- Python 3.10+ et Tkinter : interface légère, adaptée à Windows 10 et aux PC modestes.
- Aucun framework graphique lourd ni clé API obligatoire pour le mode local.
- Paramètres enregistrés dans `%APPDATA%\\Bassouda\\Jarvis\\config.json`.
- Les modèles sont exécutés par leur moteur/runtime. Jarvis se connecte à ce moteur au moyen d'une API compatible.

## Modèles pris en charge

1. **Ollama** : API locale native, généralement `http://127.0.0.1:11434`.
2. **Serveur compatible OpenAI** : LM Studio, llama.cpp server, vLLM, Groq ou autre serveur qui expose `/v1/chat/completions`.
3. **Profil personnalisé** : adresse du serveur, identifiant du modèle et clé facultative configurables.

« N'importe quel modèle » ne signifie pas qu'un fichier de poids arbitraire peut être exécuté directement. Le format du modèle doit être pris en charge par un moteur installé, et Jarvis doit pouvoir joindre son API. Le modèle choisi doit aussi être compatible avec la mémoire et le processeur du PC.

## Démarrer

Dans PowerShell, depuis le dossier `windows` :

```powershell
py -3 app.py
```

Aucune dépendance Python externe n'est requise pour l'interface et les appels API.

## Configuration

Ouvrir **RÉGLAGES IA**, choisir Ollama ou OpenAI compatible, renseigner l'adresse et le nom du modèle, puis utiliser **Tester / charger les modèles** et sélectionner le modèle souhaité. Pour un serveur local, démarrer d'abord le runtime correspondant.

## Contrôle du clavier

Le panneau clavier est volontairement explicite : l'utilisateur saisit le texte ou choisit un raccourci autorisé, puis confirme l'action. Il ne s'agit pas d'un accès silencieux ou illimité au PC. Le module `pyautogui` est facultatif ; sans lui, la conversation et les réglages restent utilisables.

## État de cette première base

Inclus : interface sombre cyan, conversation texte, profils IA configurables, découverte des modèles Ollama / API compatible OpenAI, envoi de messages, gestion des erreurs réseau et panneau clavier facultatif avec confirmation.

À porter ensuite pour atteindre la parité Android : écoute vocale persistante, synthèse vocale, orbe animée complète, outils système Windows, création/recherche/téléchargement de fichiers et images, apprentissage local, synchronisation explicite des préférences communes. Ces fonctions ne sont pas déclarées terminées dans cette première base.
