# Validation sur une vraie Android TV

Le workflow CI valide le moteur sur un AOSP API 35 (SwiftShader) et le
démonstrateur sur une image Android TV API 36 (SwiftShader). Ces deux
environnements ne remplacent pas une mesure sur la Xiaomi TV Box / MiBox
physique.

## Pré-requis

- Une vraie Android TV connectée et autorisée par ADB.
- `demo-tv-debug.apk` construit depuis cette branche.
- Aucune connexion au dépôt Nuvia client n'est requise.

## Exécution

Depuis la racine du dépôt moteur, avec un appareil déjà visible dans
`adb devices` :

    gradle --no-daemon :demo-tv:assembleDebug
    export ANDROID_SERIAL="<serial adb exact>"
    bash tools/run-tv-device-benchmark.sh

Le script refuse les émulateurs et les appareils sans caractéristique TV ou
sans feature Leanback. Il ne modifie ni résolution ni densité de l'appareil.
Il installe uniquement le démonstrateur autonome, vérifie le lancement,
exerce le D-pad pendant un échantillon soutenu, puis collecte :

- au moins 300 frames valides et les snapshots framestats bruts ;
- les percentiles frame-time et le taux de jank fournis par gfxinfo ;
- la latence de complétion calculée depuis les framestats ;
- le PSS/RSS, le démarrage, les propriétés matérielles et la capture PNG.

Les fichiers sont placés dans `artifacts/tv-device/`. Les mesures doivent
être conservées avec le modèle, le fingerprint, l'API, la résolution et le
renderer réellement reportés. Aucun résultat SwiftShader ne doit être
présenté comme une mesure de MiBox.
