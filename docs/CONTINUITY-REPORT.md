# Rapport maître de continuité — Nuvia Design Engine

Dernière mise à jour : 2027-01-01 (UTC, CI GitHub Actions).

## État GitHub vérifié

- Dépôt : `Scripted27/nuvia-design`.
- Branche : `feat/core-contracts-prototype`.
- PR #3 : ouverte, brouillon, non fusionnée.
- Tête vérifiée après le lot flou : `e7f1a5529a2c76a1cc6765cef7bb5da74daf0d08`.
- `main` inchangée : `812255faeb2f6c3832fbbb051b122ea5e5fe00b2`.
- Aucun commit direct sur `main`, aucune fusion, aucun seuil relevé, aucun test supprimé/affaibli.

## Lots déjà validés et contexte immédiat

- Pipeline images Android relié au `PrefetchCoordinator` unique : commit `1523e9d961806dbe145d41df7269a2543290dec3`, push run `53063590984` SUCCESS, PR run `53063596468` SUCCESS.
- Démo TV utilise le pipeline pour décoder une image locale : preuve `image_pipeline_ready width=320;height=180;decoded_bytes=230400`.
- Remplacement de la fixture PNG invalide : commit `2b97a91fcf13f23e002a047650a6ec3efe7d038e`; push `53066467463` et PR `53066471557` SUCCESS.
- Nouveau composant fenêtre de menu avec flou arrière natif Android 12+ : commit `b43110ccb9da4994954377f590be293ac5fce29b`. La première CI a révélé deux erreurs d'import/unités, corrigées sans modifier les seuils/tests dans `e7f1a5529a2c76a1cc6765cef7bb5da74daf0d08`.
- Le composant `EngineBackdropMenuDialog` active `FLAG_BLUR_BEHIND` et `Window.setBackgroundBlurRadius` sur la fenêtre de dialogue Android 12+ ; sinon le contrat résout explicitement vers une surface opaque. Ce lot ne prétend pas encore à une capture visuelle du flou natif déclenché sur appareil.

## CI exacte du lot flou

- Push run `53075951385`, job `164354260918` : SUCCESS, étapes audit, indépendance, tests/compilation, taille APK, runtime API35, TV API36 et upload toutes réussies.
- PR run `53075957291`, job `164354385225` : SUCCESS, mêmes étapes.
- Artefact push `18375927892`, 28 354 946 octets, SHA-256 ZIP `869b663776fb7e1e2be1faf961e3514c0d59665256c3f2991790d3e785197f3d`.
- Artefact PR `18376915904`, 28 343 408 octets, SHA-256 ZIP `5379e3e1dbcc16f399030c69d15e22b847bd093f4c623442f37b4910e233ea42`.
- APK TV release non signé : 1 041 939 octets, SHA-256 `e42f04f16aebfe0442d7216ac5d778c2994e21ecd16ec53e7b3661d030777e8f`.
- Capture TV : 1920×1080, 651 245 octets.
- TV emulator startup : 4 769 ms Android am-start (host monotonic 6 005.79 ms jusqu'au processus/activité/fenêtre prête).
- TV mémoire : PSS 80 524 KB, RSS 159 636 KB.
- Mobile emulator startup : 2 954 ms ; PSS 74 591 KB, RSS 193 944 KB.
- Hero rotation observée : `hero-feature-2, hero-feature-3, hero-feature-1`, intervalle 5 000 ms, fondu 700 ms.
- D-pad : Library focus/sélection, restauration `library-item-13`, index 12, offset 210 px.
- Pipeline image TV : 320×180, 230 400 octets décodés.
- Benchmark TV émulateur SwiftShader : 480 événements/300 ms, 165.3 s, 1 999 frames, 1 970 janky (98.55 %), p50/p90/p95 73/117/150 ms ; GPU percentiles invalides (bucket overflow 4950 ms). Ne pas présenter ces chiffres comme performance physique.
- Audit d'indépendance : engine-core 24 fichiers, engine-ui 15, demo-android 2, demo-tv 4 ; 0 finding ; engine-core sans Android/AndroidX/Compose/Nuvia.

## Limites ouvertes

1. Déclencher le vrai dialogue flouté dans la démo TV et vérifier le rendu sur capture/émulateur Android 12+ ; documenter fallback sur API/renderer non compatibles.
2. Finaliser le placement effectif des onglets (TOP/BOTTOM/START/END/FLOATING) dans une zone écran réelle et le démontrer sur TV/mobile.
3. Vérifier le contraste sur la couleur finale réellement composée, y compris arrière-plan variable derrière une surface translucide. Les helpers de contraste exigent une couleur opaque finale explicite.
4. Ajouter contrôles interactifs unifiés pour les six curseurs d'apparence, couleurs libres, familles/poids/tailles typographiques, onglets et menus, avec aperçu sur les deux démos.
5. Validation Xiaomi TV Box S physique non exécutée. Voir `docs/MIBOX-VALIDATION.md`.

## Ordre de reprise

Poursuivre sur la branche de travail, par lots courts et CI exacte push + pull_request après chaque SHA. Ne jamais fusionner PR #3 sans approbation explicite. Aucun seuil ne doit être augmenté et aucun test ne doit être retiré/affaibli. Les résultats d'émulateur restent distincts de toute validation physique.
