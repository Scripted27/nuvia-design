# Rapport de benchmark et démonstrateur Android TV

Référence : dépôt `Scripted27/nuvia-design`, branche
`feat/core-contracts-prototype`, commit
`e544224f87ff101e7726291bcbf67665a968abe3`.

## CI et artefacts

- Push run `52893695550` : SUCCESS.
- Pull-request run `52893700652` : SUCCESS.
- Artefact push inspecté : `compose-demo-evidence`, ID `18300369056`.
- Le workflow a exécuté les tests `:engine-core:test`, construit les démos
  mobile et TV en debug, construit la release TV optimisée, puis exécuté le
  smoke Android TV et le benchmark soutenu.
- Aucun seuil n'a été relevé et aucun test n'a été supprimé.

## Démonstrateur TV réel dans l'émulateur Android TV

- Application : `io.nuvia.design.demo.tv`, activité
  `io.nuvia.design.tv.TvDemoActivity`.
- Image : Android TV API 36, fingerprint
  `google/sdk_google_atv64_x86_64/emu64xa:16/BT2A.260319.001/15058170:user/dev-keys`.
- Features confirmées : `android.software.leanback` et
  `android.software.leanback_only` ; catégorie
  `LEANBACK_LAUNCHER`.
- Capture PNG inspectée : 1920×1080, 547 148 octets. L'onglet
  Bibliothèque est réellement sélectionné par D-pad.
- Contrats affichés : icône 32 dp / CIRCLE ; menu 544×720 dp ;
  thème DARK ; flou demandé 22 dp ; opacité 0,88 ; fallback actif.
- 480 événements D-pad gauche/droite ont été envoyés à 300 ms d'intervalle ;
  490 transitions `focused_tab` sont visibles dans le logcat (480 événements
  soutenus plus les événements de warm-up).

## Démarrage, mémoire et taille

- `am start -W` : TotalTime 3 269 ms ; WaitTime 3 347 ms ; lancement froid.
- Démarrage hôte monotone jusqu'au PID + activité reprise + fenêtre focalisée :
  4 505,3 ms.
- Mémoire TV API 36 : PSS 72 969 KB ; RSS 146 312 KB.
- Release TV minifiée et shrinkée, non signée :
  784 063 octets ; SHA-256
  `6291231603eadb4d7a28bd22044a824b68302a5d244ed741628729014d94016f`.
  Cette taille est celle de la démo autonome, pas celle d'une migration Nuvia.

## Benchmark soutenu — résultat et diagnostic

Le benchmark est désormais exécuté sur l'émulateur Android TV API 36, après
warm-up exclu. Échantillon de 480 événements à 300 ms, durée 157,9 s :

| Mesure | Résultat |
|---|---:|
| Frames valides dédupliquées | 954 |
| Snapshots framestats | 22 |
| Frames janky | 883 / 954 = 92,56 % |
| Gfxinfo p50 / p90 / p95 | 48 / 53 / 57 ms |
| Frames high input latency | 120 |
| Slow issue draw commands | 883 |
| Frame deadline missed | 883 |
| Swap → complétion p50 / p90 / p95 | 41,759 / 47,883 / 51,063 ms |
| Traversal UI p50 / p90 / p95 | 0,053 / 0,077 / 0,087 ms |
| Issue → swap p50 / p90 / p95 | 1,123 / 4,682 / 5,748 ms |
| Latence de complétion p50 / p90 / p95 | 57,499 / 71,667 / 80,470 ms |
| Latence de complétion maximale | 104,687 ms |

Les percentiles GPU sont **invalides** : Android a renvoyé le bucket
sentinelle `4950ms` aux p50/p90/p95. Le compteur du bucket d'overflow est
938 ; ce nombre ne signifie pas 938 frames ayant réellement duré 4 950 ms.

Le renderer est explicitement logiciel : `ro.hardware.egl=emulation`,
`debug.hwui.renderer=skiagl`, image Google Android TV x86_64 et log
émulateur SwiftShader. La traversal UI est très courte alors que
swap→complétion dépasse 41 ms au p50 ; les compteurs de draw/deadline et le
bucket GPU confirment un goulot dans le chemin de rendu logiciel de
l'émulateur. Ce résultat n'est **pas** une mesure de la Xiaomi TV Box et ne
permet pas d'attribuer le jank au moteur Compose sur matériel réel.

## Limites de validation

- Le plancher de 300 frames est respecté (954), sans changement de seuil.
- Le résultat de fluidité SwiftShader est rouge (92,56 % janky) ; il n'est pas
  masqué ni présenté comme une performance acceptable.
- Le script `tools/run-tv-device-benchmark.sh` refuse les émulateurs et est
  prêt pour une vraie Android TV autorisée par ADB. Aucun appareil physique
  n'est connecté au runner GitHub ; aucune mesure MiBox n'est donc publiée.
- Le moteur est encore un noyau de contrats Kotlin pur consommé par les
  démos. Le Compose UI visible réside dans `demo-tv`, pas dans un module
  réutilisable `engine-ui`. Le démonstrateur prouve l'indépendance du client
  Nuvia et le rendu TV, pas encore l'achèvement d'une bibliothèque de
  composants Compose universelle.
- Aucun écran Nuvia n'a été migré.

## Conclusion

Le harness et la CI du moteur sont verts sur push et PR ; le démonstrateur TV
indépendant est construit, lancé, capturé et piloté au D-pad. Le benchmark
soutenu est mesuré mais révèle une limite sévère du renderer SwiftShader.
La preuve matérielle sur MiBox, le module UI réutilisable et la vérification
du coût intégré à Nuvia restent des portes bloquantes avant toute migration
d'écran.
