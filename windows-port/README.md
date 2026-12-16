# Jarvis Windows — première version de portage

Ce projet Windows est séparé du projet Android. Il ne modifie pas les fichiers Gradle Android à la racine.

## Fonctionnalités présentes dans cette étape

- Fenêtre de bureau Kotlin Compose avec la palette sombre/cyan et les écrans de clé, conversation, réglages et apprentissage.
- Client de conversation Groq par texte.
- Clé Groq protégée avec Windows DPAPI (liée au compte Windows qui l'a enregistrée).
- Choix de l'identifiant du modèle Groq par saisie dans Réglages.
- Mode hors ligne très limité : heure, date et quelques salutations.
- Archivage facultatif des échanges Groq dans `%APPDATA%\Bassouda\Jarvis\learning\pending.jsonl`.
- Quelques commandes locales sûres : ouvrir la calculatrice, le Bloc-notes, l'Explorateur, le Gestionnaire des tâches et le navigateur par défaut.

## Compilation sur Windows

Prérequis : Windows 10/11, JDK 17 et Gradle 8.10.2 ou plus récent.

Depuis la racine du dépôt :

```powershell
gradle --no-daemon -p windows-port :windows-app:packageExe
```

Le programme d'installation EXE doit être généré sous :

```
windows-port\windows-app\build\compose\binaries\main\exe\
```

Le workflow GitHub Actions utilise Windows et JDK 17 pour effectuer cette compilation.

## Limites importantes — ce n'est pas encore la parité Android

Les éléments suivants ne sont pas encore portés :
- moteur local complet `LocalBrain` ;
- commandes téléphone et intégration `DeviceTools` ;
- microphone, reconnaissance vocale et synthèse vocale ;
- écoute permanente en arrière-plan et mot de réveil ;
- orbe système superposée, service permanent et permissions Android ;
- lecture de l'écran et service d'accessibilité Android ;
- fonctions d'apprentissage validé et export complet de la version Android ;
- contrôle général de la souris, du clavier et des applications Windows.

Les échanges archivés sont seulement conservés pour examen. **Ils ne réentraînent pas les poids d'un modèle.** Les actions Windows de cette étape sont limitées à une liste fixe ; aucun texte libre n'est exécuté dans CMD ou PowerShell.

L'interface reprend l'organisation visuelle de Jarvis Android, mais la reproduction n'est pas pixel par pixel. Cette version ne doit être déclarée prête qu'après compilation réussie et tests sur un vrai PC Windows.

Le pipeline Windows est exécuté via GitHub Actions sur les changements de cette branche ou de sa pull request.
