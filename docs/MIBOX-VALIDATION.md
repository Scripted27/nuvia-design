# Protocole de validation physique — Xiaomi TV Box S (3e génération)

> État : protocole préparé, **aucun essai physique n'est déclaré exécuté**. Les captures et mesures GitHub Actions/SwiftShader ne remplacent pas ce protocole.

## Cible et conditions

- Appareil : Xiaomi TV Box S, 3e génération.
- Système attendu d'après la cible de projet : Android 14 / Google TV. Relever la version réellement installée avant chaque campagne.
- Utiliser l'APK de démonstration généré par la CI, vérifier son SHA-256 avant transfert.
- Aucun compte personnel, média privé ou donnée d'utilisateur dans les jeux d'essai.
- Alimentation secteur stable ; noter HDMI, résolution, fréquence, densité, espace libre et température/état thermique si disponible.
- Relever le modèle exact, build fingerprint, SDK, ABI, RAM totale et propriétés GPU/renderer. Ne pas déduire le GPU depuis le seul nom commercial.

## 1. Identification et installation

Depuis un poste avec ADB autorisé :

```sh
adb devices -l
adb shell getprop ro.build.version.release
adb shell getprop ro.build.version.sdk
adb shell getprop ro.build.fingerprint
adb shell getprop ro.product.model
adb shell getprop ro.product.device
adb shell getprop ro.product.cpu.abi
adb shell wm size
adb shell wm density
adb shell cat /proc/meminfo
```

Vérifier le digest local puis installer l'APK de démonstration :

```sh
sha256sum demo-tv-release-unsigned.apk
adb install -r demo-tv-release-unsigned.apk
adb shell pm path io.nuvia.design.demo.tv
```

L'APK de CI est non signé pour publication. Si Android refuse l'installation pour une raison de signature ou de politique système, arrêter et documenter le blocage ; ne pas contourner les protections de l'appareil.

## 2. Démarrage et mémoire

Effectuer cinq démarrages à froid (force-stop avant chaque essai), puis cinq démarrages à chaud. Mesurer le temps jusqu'au processus, à l'activité reprise et à la fenêtre focalisée. Conserver chaque valeur, médiane et p95.

```sh
adb shell am force-stop io.nuvia.design.demo.tv
adb shell am start -W -n io.nuvia.design.demo.tv/io.nuvia.design.tv.TvDemoActivity
adb shell pidof io.nuvia.design.demo.tv
adb shell dumpsys activity activities
adb shell dumpsys window | grep mCurrentFocus
adb shell dumpsys meminfo io.nuvia.design.demo.tv
```

Relever PSS, RSS, heap Java/native, swap et mémoire graphique si exposée. Ne pas assimiler PSS et RSS ni extrapoler à partir d'une seule capture.

## 3. Navigation et rétention

- Vérifier les quatre onglets par D-pad gauche/droite, focus et sélection sans touche OK.
- Descendre jusqu'à au moins l'élément 13, changer d'onglet, revenir et vérifier élément focalisé, premier index visible et offset.
- Répéter dix cycles aller/retour.
- Parcourir une rangée de 50 cartes, puis répéter en conservant le focus.
- Exécuter 480 événements D-pad espacés de 300 ms après 5 secondes d'échauffement.
- Capturer `dumpsys gfxinfo`, framestats bruts et timestamps d'entrée/sortie. Rapporter p50/p90/p95, frames janky et latence d'entrée ; ne pas ignorer les frames invalides.

## 4. Menus, matériaux et flou

Sur une image de test locale non sensible, vérifier côte à côte :

1. image visible, surface transparente ;
2. aperçu flouté derrière le menu, surface translucide ;
3. surface opaque de repli ;
4. menu fixe puis flottant ;
5. onglets en haut, bas, gauche, droite et flottants.

Le flou doit toucher uniquement l'aperçu derrière la surface. Les textes, icônes et contrôles du menu doivent rester nets. Vérifier la lisibilité et le contraste après composition finale, avec fonds clairs, sombres et mixtes. Capturer chaque mode et noter le rayon, l'opacité, la résolution et la fréquence d'affichage.

## 5. Hero et images

- Laisser tourner le Hero au moins trois intervalles ; vérifier les identifiants d'artworks et le fondu.
- Tester pause/reprise via cycle de vie, focus des actions et alpha de défilement strictement supérieur à zéro.
- Charger images locales et distantes autorisées à plusieurs tailles ; tester annulation, hors-ligne, erreur HTTP, URI locale et cache.
- Répéter avec pression mémoire et vérifier que le cache reste dans le budget déclaré et que les requêtes annulées ne publient pas de bitmap obsolète.

## 6. Rapport et critères

Joindre : SHA-256 APK, modèle/build/SDK, paramètres d'affichage, captures PNG, journaux ADB, framestats, gfxinfo, PSS/RSS, mesures brutes et méthode de calcul. Séparer explicitement :

- succès de compilation/tests ;
- succès émulateur CI ;
- validation physique sur Xiaomi.

Un résultat physique n'est validé qu'après exécution réelle sur la box identifiée. Toute anomalie doit être conservée avec les logs et le commit testé ; ne pas relever les seuils ni supprimer de tests pour faire passer la campagne.
