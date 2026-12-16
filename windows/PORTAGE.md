# Portage Windows fidèle de Jarvis

## Source de référence

- Branche Android de départ : `phase-9-evolutionary-learning`
- Le projet Android d'origine reste intact.
- La branche `windows-desktop` n'est pas utilisée comme interface finale : son écran Tkinter est différent de l'interface Android.

## Objectif non négociable

Créer une version Windows distribuable, avec la même identité visuelle et la même organisation que l'application Android :
- écran de clé Groq / mode hors ligne ;
- écran principal avec HUD, orbe animée, conversation et zone de commande ;
- réglages ;
- tableau de bord d'apprentissage et ses pourcentages ;
- sélection des modèles IA.

Aucune nouvelle interface simplifiée ne doit remplacer ces écrans.

## Architecture de portage

L'application Android actuelle est une application Kotlin native. Elle utilise `Activity`, `Service`, `SharedPreferences`, les permissions Android, `SpeechRecognizer`, `TextToSpeech`, les notifications, les fenêtres superposées et le service d'accessibilité. Ces API ne sont pas disponibles directement sur Windows.

Le portage doit donc séparer :

1. **Cœur commun** : client Groq, logique de dialogue hors ligne, nettoyage du texte, apprentissage, calculs et logique indépendante du système.
2. **Interface Windows fidèle** : reproduire les mêmes écrans, couleurs, composants, libellés et états de l'orbe.
3. **Adaptateurs Windows** : microphone, synthèse vocale, fichiers, presse-papiers, notifications et contrôle du clavier/souris. Les actions sensibles doivent demander une confirmation.
4. **Fonctions Android non transposables** : rôle d'assistant Android, permissions Android, bulle système Android et écoute Android écran verrouillé. Elles doivent être remplacées par des fonctions Windows équivalentes lorsqu'elles existent, et non simulées comme si elles étaient identiques.

## Étapes de validation

- [ ] Inventorier toutes les fonctions et dépendances du cerveau Android.
- [ ] Extraire les parties Kotlin indépendantes d'Android dans un module JVM partagé.
- [ ] Reproduire et valider visuellement les quatre écrans avant de brancher les fonctions.
- [ ] Ajouter les adaptateurs Windows et les confirmations d'actions.
- [ ] Ajouter les tests de régression du dialogue, de l'apprentissage et des réglages.
- [ ] Compiler un paquet Windows x64 et tester son démarrage.
- [ ] Vérifier la mémoire utilisée et le fonctionnement sur Windows 10.

## État actuel au 16 décembre 2026

Une première coquille Windows est présente dans `windows-port/` : écran de clé, conversation, réglages, apprentissage, client Groq texte, protection DPAPI de la clé et quelques commandes Windows explicitement autorisées. Le workflow de génération EXE est défini.

Ce n'est pas une parité fonctionnelle complète : le cerveau hors ligne Android, le micro, la synthèse vocale, le service permanent, l'accessibilité et la majorité des DeviceTools ne sont pas encore portés. L'interface reprend les repères visuels et l'organisation, mais n'est pas encore validée pixel par pixel. Aucun EXE n'est déclaré prêt tant que la compilation Windows et un test réel n'ont pas réussi.
