# Jarvis pour Android — version 5 (assistant façon Siri)

Assistant vocal qui tourne **en arrière-plan** : dites « Jarvis », il répond à voix haute, et une petite orbe apparaît en bas de l'écran.

## Utilisation
1. Ouvrez l'app une première fois, collez votre clé Groq (console.groq.com/keys) ou choisissez « sans clé », puis activez les réglages en orange.
2. Quittez l'app : Jarvis reste à l'écoute (notification « Jarvis est à l'écoute »). Dites **« Jarvis »** → « J'écoute » → dites votre demande, sans répéter Jarvis. Après deux silences, il revient en veille.
3. **Mode vocal permanent** : touchez le cœur de l'orbe dans l'app. Vous parlez sans jamais dire « Jarvis ». Quand Jarvis parle, le micro est coupé ; dès qu'il a fini, le micro se rallume. Touchez de nouveau le cœur pour arrêter.
4. « Stop », « tais-toi » coupent la voix. « Au revoir » termine la conversation.
5. Arrêter complètement : bouton « Arrêter » de la notification (il redémarre à la prochaine ouverture de l'app).

## Réglages (bouton RÉGLAGES)
Micro, notifications, **bulle par-dessus les apps** (l'orbe façon Siri), batterie sans restriction, accessibilité, tous les fichiers, contacts/appels/SMS/agenda/position, réglages système.
Options : écoute en arrière-plan, écouter écran éteint, couper les bips du micro (coupe aussi les sons de notification pendant l'écoute), vitesse de la voix.

## Limites d'Android
- Écran verrouillé : Jarvis entend et répond à voix haute, mais Android interdit d'afficher la bulle au-dessus de l'écran de verrouillage.
- Après un redémarrage du téléphone, ouvrez l'app une fois (Android interdit de relancer un micro en arrière-plan au démarrage).
- L'écoute permanente consomme de la batterie.
- Les actions sensibles (SMS, suppression, téléchargement) demandent « oui / non » : fenêtre dans l'app, ou question à voix haute en arrière-plan.

## Hors ligne (sans internet ni clé)
Lampe (allumer **et éteindre**), volume, luminosité, silencieux/vibreur, alarmes, minuteurs, rappels (« rappelle-moi dans 10 minutes de… »), heure (même dans une autre ville), date, jours avant une date, calculs et équations (1er, 2nd degré, bicarrées), conversions, notes, lecture des SMS et de l'agenda, envoi de SMS (« envoie un SMS à Moussa : … »), appels, GPS, musique, photo, vidéo, capture d'écran, fichiers et photos, blagues, pile ou face, dé.
La reconnaissance vocale elle-même peut demander internet : installez le français hors ligne dans l'app Google (Paramètres vocaux).

## En ligne (Groq)
Recherche web, Wikipédia, météo, devises, images (recherche et création), description de photos, PDF, code en fichier avec carte copiable, vidéos, contrôle de l'écran, et tout le reste. Le modèle est choisi automatiquement.

## Installer
Android Studio : File > Open, attendre Gradle, Build > Build APK(s), installer sur le téléphone.
