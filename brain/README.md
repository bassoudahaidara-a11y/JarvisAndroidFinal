# Bassouda Brain — architecture originale

Ce dossier est la première base technique du cerveau neuronal de Bassouda. Il ne contient aucun poids préentraîné et ne télécharge aucun modèle externe : l'architecture et les poids seront créés et appris à partir de zéro.

## Architecture initiale

- Modèle autorégressif de type Transformer décodeur.
- Configuration cible : 24 blocs, largeur 2 048, 16 têtes, vocabulaire SentencePiece de 32 000 unités.
- Embeddings de tokens et de positions appris, normalisation RMS, attention causale et réseau feed-forward SwiGLU.
- Poids d'embedding et de sortie partagés.
- Tokenizer BPE entraîné sur le corpus du projet.
- Entraînement supervisé à partir de textes préparés par le projet.

La configuration cible contient exactement 1 300 858 880 paramètres entraînables selon cette architecture (embeddings partagés inclus). Ce nombre est calculé à partir des dimensions ; il ne signifie pas que ces paramètres ont déjà été entraînés.

## Étapes

1. Constituer un corpus légal, propre et de bonne qualité : français général, français scolaire, mathématiques, physique, chimie, biologie, et plus tard Bamanankan.
2. Entraîner le tokenizer depuis ce corpus.
3. Entraîner les poids depuis une initialisation aléatoire sur des GPU adaptés.
4. Évaluer les réponses, corriger les données et poursuivre l'entraînement.
5. Exporter une version optimisée, puis développer et tester son moteur d'inférence Android.
6. Garder les moteurs Kotlin spécialisés comme vérificateurs et solutions de secours.

## Contrôle de provenance et de fuite des données

Avant de lancer l'entraînement, chaque exemple question-réponse doit être accompagné de métadonnées : `source_id` (identifiant stable du cours ou document), `license` (licence ou origine autorisant l'usage), et `verified` (`true` uniquement après vérification humaine du contenu). Exemple :

```json
{"instruction":"Définis la masse.","response":"La masse mesure l'inertie d'un corps.","source_id":"cours-physique-01","license":"user-created","verified":true}
```

L'auditeur ne devine pas les droits d'utilisation : il signale les métadonnées absentes et les réponses non vérifiées. Il détecte aussi les paires dupliquées et les identifiants de source présents dans les deux ensembles, afin d'éviter une fuite entre entraînement et validation.

```bash
python brain/audit_dataset.py --train data/train.jsonl --validation data/validation.jsonl
# Mode strict : code de sortie non nul si un problème est détecté
python brain/audit_dataset.py --train data/train.jsonl --validation data/validation.jsonl --strict
```

Une sortie sans problème signifie seulement que les contrôles automatiques sont passés ; elle ne certifie ni la vérité scientifique ni la validité juridique d'une licence. Une relecture humaine reste nécessaire.

## Classement pédagogique

Chaque exemple doit indiquer une matière, un niveau et un thème. Les matières reconnues sont `general_french`, `mathematics`, `physics`, `chemistry`, `biology` et `bamanankan`. Le champ `level` reste libre (par exemple `11eme`, `lycee` ou `college`) afin de ne pas imposer un programme scolaire unique.

Après préparation, contrôle le classement :

```bash
python brain/audit_curriculum.py --dataset data/instructions.jsonl --strict
```

Le rapport donne la répartition par matière, niveau et thème. Il signale les champs manquants, les matières non reconnues et les fichiers vides. Il ne vérifie pas la justesse scientifique : une relecture pédagogique reste nécessaire.
## Entraînement

Environnement de développement recommandé : Linux avec Python 3.11+, PyTorch récent, SentencePiece et GPU NVIDIA. Le téléphone Android et l'ancien PC de 4 Go ne peuvent pas entraîner ce modèle de cette taille. Le script fourni est une base d'entraînement mono-GPU pour valider le pipeline. Il prend en charge fp32/fp16/bf16, les checkpoints de reprise et l'activation du gradient checkpointing pour réduire la mémoire au prix d'un calcul plus lent. Un entraînement cible à 1,3B nécessitera malgré cela une stratégie distribuée (FSDP ou équivalent), plusieurs GPU et beaucoup de mémoire.

Préparer un fichier texte UTF-8 contenant les données autorisées, une conversation ou un document par ligne dans `data/corpus.txt`, puis :

```bash
python -m venv .venv
source .venv/bin/activate
pip install -r brain/requirements.txt
python brain/prepare_corpus.py --input data/raw/francais data/raw/sciences --output data/corpus.txt
python brain/train_tokenizer.py --input data/corpus.txt --output brain/tokenizer
python brain/train.py --corpus data/corpus.txt --tokenizer brain/tokenizer/bassouda.model
# Reprendre un entraînement interrompu :
python brain/train.py --corpus data/corpus.txt --tokenizer brain/tokenizer/bassouda.model --resume brain/checkpoints/bassouda-step-1000.pt
# Tester un checkpoint entraîné :
python brain/chat.py --checkpoint brain/checkpoints/bassouda-step-1000.pt --tokenizer brain/tokenizer/bassouda.model --prompt "Explique la gravité."
```

Ne placez dans `data/raw/` que des textes que vous avez le droit d'utiliser : vos propres cours et notes, des textes du domaine public ou des ressources dont la licence autorise explicitement l'entraînement. Le préparateur retire les paragraphes trop courts ou trop longs, normalise le texte et élimine les doublons exacts ; il ne vérifie pas automatiquement les droits d'auteur ni la qualité scientifique. Faites relire les contenus importants.

Pour exécuter les tests de l'architecture et du préparateur de corpus, depuis la racine du dépôt :

```bash
pip install torch
cd brain
python -m unittest -v test_model.py test_prepare_corpus.py
```

La méthode `estimated_parameter_count()` calcule la taille de la configuration cible sans allouer le réseau de 1,3B en mémoire. La méthode `generate()` permet de tester la génération ; elle recalcule le contexte à chaque token et n'est pas encore optimisée pour une utilisation mobile. `chat.py` sert à interroger un checkpoint après entraînement. Le mode de reprise restaure les poids, l'optimiseur et les états aléatoires enregistrés.

## Apprentissage question-réponse (après le pré-entraînement)

Le cerveau doit ensuite apprendre le format de dialogue à partir d'exemples rédigés et vérifiés. Chaque ligne de `data/raw/questions_reponses.jsonl` doit contenir `instruction` et `response`. Ajoute aussi les métadonnées `source_id`, `license`, `verified`, `subject` et, si disponible, `source_url`. Le préparateur conserve ces champs afin que l'audit puisse les vérifier. Exemple de structure (réponse illustrative, à faire vérifier avant de marquer `verified` à `true`) :

```json
{"instruction":"Explique la gravité.","response":"La gravité est ...","source_id":"mes-notes-physique-01","license":"user-created","verified":false,"subject":"physics","level":"11eme","topic":"gravitation"}
```

Préparer puis ajuster le checkpoint maison :

```bash
python brain/prepare_instructions.py --input data/raw/questions_reponses.jsonl --output data/instructions.jsonl
python brain/finetune.py --dataset data/instructions.jsonl --tokenizer brain/tokenizer/bassouda.model --checkpoint brain/checkpoints/bassouda-step-1000.pt
```

L'ajustement supervisé vient après le pré-entraînement ; il ne transforme pas des poids aléatoires en assistant compétent à lui seul. Les réponses doivent être contrôlées, particulièrement en sciences. Réserver des exemples différents pour la validation et ne pas fabriquer de résultats de test.

## Évaluation sur des questions inédites

Créer un fichier JSONL séparé pour l’évaluation. Chaque ligne doit contenir `instruction`, `reference`, `subject`, `level`, `topic`, `source_id`, `license` et `verified: true`. Les questions et références doivent être vérifiées et ne pas avoir servi à l’entraînement. Le paramètre `--training-data` compare les `source_id` et bloque les sources communes. Ne pas marquer une réponse comme vérifiée sans contrôle humain.

Après avoir entraîné un checkpoint, lancer :

```bash
python brain/evaluate.py --dataset data/evaluation.jsonl --training-data data/instructions.jsonl --checkpoint brain/checkpoints/bassouda-step-1000.pt --tokenizer brain/tokenizer/bassouda.model --report reports/evaluation.json
```

Le rapport donne le score exact normalisé et le chevauchement de mots (précision, rappel, F1), globalement et par matière, niveau et thème. Il liste les réponses différentes de la référence pour révision. Ces mesures sont lexicales : elles ne prouvent pas la vérité scientifique, ne comprennent pas les synonymes et ne remplacent pas une correction humaine.

Le script ne peut pas évaluer un modèle non entraîné. Il refuse également la configuration cible de 1,3B sur CPU, car elle est trop grande pour cette machine.
## État honnête

Cette première étape crée l'architecture et le pipeline source. Aucun modèle neuronal entraîné n'est livré à ce stade, aucun milliard de poids n'a encore été appris, et l'application Android n'utilise pas encore ce réseau. Ces étapes nécessitent le corpus, le calcul GPU, des évaluations, puis l'intégration et la validation sur le téléphone. Ne pas présenter une compilation Android comme preuve que le cerveau est entraîné.
