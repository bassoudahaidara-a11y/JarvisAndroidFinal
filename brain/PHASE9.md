# Phase 9 — Système d'apprentissage évolutif

## Objectif

Faire progresser Jarvis de façon mesurable, prudente et réversible, sans confondre
l'enregistrement d'une conversation avec l'apprentissage effectif des poids du modèle.

## Capacités déjà présentes dans la branche de départ

- Capture locale optionnelle des conversations.
- Marquage des exemples comme en attente, approuvés ou rejetés.
- Extraction prudente de notions candidates.
- Audit de provenance, de doublons et de fuite entre ensembles.
- Évaluation du modèle et rapport des réponses incorrectes.
- Architecture originale Bassouda Brain et scripts de préparation/entraînement.

## Fonctions pratiques de Jarvis

Les fonctions suivantes existaient déjà dans le code de départ et sont conservées :

- Création de PDF et de documents texte (TXT, Markdown, HTML et CSV).
- Recherche d'images sur Wikimedia Commons et affichage dans l'application.
- Téléchargement de fichiers dans Téléchargements/Jarvis après confirmation.
- Enregistrement des images dans la Galerie.

La gestion réseau a été renforcée dans Services.kt et LlmClient.kt :
- Vérification des réponses HTTP au lieu de supposer qu'une requête a réussi.
- Messages distincts pour absence de réseau, délai dépassé, serveur inaccessible et échec TLS.
- Fermeture des connexions dans tous les cas.
- Refus des fichiers dépassant la limite de téléchargement, y compris lorsque la taille annoncée est connue.
- Gestion des réponses serveur vides et des erreurs HTTP Groq.

Le prompt de Groq demande maintenant de distinguer [SOURCE CONSULTÉE],
[CONFIRMÉ PAR SOURCE], [À CONFIRMER] et [CALCULÉ]. Ce sont des consignes au
modèle, pas une preuve mathématique de vérité : l'utilisateur doit toujours pouvoir
voir la source et les limites de la vérification.

## Ajouts de cette phase

Le module brain/learning_manager.py apporte deux opérations indépendantes :

1. **Promotion contrôlée** : ajoute au dataset uniquement les exemples complets,
   explicitement vérifiés, classés et accompagnés d'une provenance et d'une licence.
   Les exemples déjà présents ne sont jamais remplacés. Les doublons sont ignorés.
2. **Analyse des erreurs récurrentes** : regroupe les échecs d'évaluation par matière,
   thème et consigne normalisée. Chaque groupe suggère une relecture et un test de
   non-régression.

Exemples :

```bash
python brain/learning_manager.py promote \
  --reviewed data/reviewed.jsonl \
  --dataset data/train.jsonl

python brain/learning_manager.py errors \
  --report evaluation-report.json \
  --output learning-errors.json \
  --minimum 2
```

Un exemple n'est pas admissible si verified n'est pas true, si une métadonnée
requise manque, ou si la licence est encore pending-human-review. Les conversations
brutes ne deviennent donc pas automatiquement des données d'entraînement.

## Cycle d'amélioration recommandé

1. Capturer un échange uniquement si l'option d'apprentissage est activée.
2. Analyser et classer l'échange comme candidat ; conserver sa source.
3. Faire vérifier le contenu et les droits d'utilisation par une personne.
4. Promouvoir les exemples admissibles dans une nouvelle version du dataset, en ajout
   append-only.
5. Auditer les doublons, la provenance et la séparation entraînement/validation.
6. Exécuter les tests automatiques et l'évaluation sur un jeu indépendant.
7. Examiner les erreurs récurrentes et ajouter des tests de non-régression.
8. Entraîner une copie/version candidate du modèle, jamais le seul checkpoint connu.
9. Comparer les métriques et conserver l'ancienne version si la candidate régresse.
10. Déployer uniquement après validation.

## Indicateurs à suivre

- Nombre d'échanges capturés, analysés, examinés, approuvés et rejetés.
- Nombre de notions candidates et de notions validées.
- Nombre d'exemples admissibles ajoutés au dataset.
- Doublons, champs de provenance manquants et sources qui se chevauchent.
- Exact match et F1 lexical, par matière, niveau et thème.
- Nombre d'erreurs récurrentes et de tests de non-régression ajoutés.

Les scores lexicaux ne prouvent pas la vérité scientifique. Les réponses de sciences
doivent aussi être relues avec des références pédagogiques fiables.

## Limites explicites

- L'ajout d'exemples au dataset ne modifie pas les poids du modèle.
- L'exécution des tests ne signifie pas que Bassouda Brain a été entraîné.
- L'entraînement du modèle cible de 1,3 milliard de paramètres n'est pas réalisable
  sur le téléphone Android de 4 Go ; il nécessitera une infrastructure GPU adaptée.
- Cette phase prépare le pipeline et les contrôles. Elle ne prétend pas produire
  automatiquement un modèle neuronal déjà compétent.
