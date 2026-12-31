# Démonstrateur Android TV indépendant

Cette application est un consommateur TV séparé de `:engine-core`. Elle déclare
`LEANBACK_LAUNCHER`, n'exige pas d'écran tactile et utilise exclusivement
Jetpack Compose pour son écran.

La navigation au D-pad applique `TabFocusPolicy.FOCUS_SELECT` depuis le
contrat portable du moteur. Les tokens d'icône/menu et le repli des effets sont
également résolus depuis `:engine-core`.

## Exécuter

    gradle :demo-tv:installDebug

L'émulateur Android TV API 36 est utilisé par le workflow pour vérifier le
lancement Leanback, le focus D-pad, une capture 1920×1080, PSS et gfxinfo.

Les chiffres de CI caractérisent uniquement l'émulateur Android TV logiciel.
Ils ne remplacent pas une mesure sur MiBox physique.

## Mesures sur matériel réel

Après connexion ADB d'une vraie Android TV, exécuter `bash tools/run-tv-device-benchmark.sh`. Le script refuse les émulateurs et produit un échantillon soutenu de 300+ frames, PSS/RSS, startup et capture. Voir `docs/physical-tv-validation.md`.
