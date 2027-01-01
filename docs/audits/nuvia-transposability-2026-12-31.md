# Nuvia Design — LOT 1 clôturé, LOT 2 audit initial (31 décembre 2026)

## Périmètre vérifié

Dépôt moteur : Scripted27/nuvia-design.
Dépôt client audité en lecture seule : Scripted27/nuvia.
Branche client : branche historique d'audit HOME.
SHA exact audité : 8edeb0f5cb2564f9771dc9bc03f003e2f2c7c71a.
Aucun fichier du dépôt client n'a été modifié.

## LOT 1 — Stabilisation du harness indépendant

Commit : 812c9fa2c2a19b6666e023d423673cc95b6bcc76
Parent : e23ec8e606b9f57d469425ecf742f4c3b3845e84
Branche : feat/core-contracts-prototype
Fichiers ajoutés : src/main/kotlin/io/nuvia/design/core/PrefetchCoordinator.kt et src/test/kotlin/io/nuvia/design/core/PrefetchCoordinatorTest.kt.

CI sur le SHA exact :
- Push 52946884445 : SUCCESS.
- Pull request 52946890433 : SUCCESS.
- Job test-and-demo et 11 étapes principales vertes dans les deux runs.
- Artefact push 18321189667 : 27 589 629 octets, digest SHA-256 5f93dffab131bd658762477b79bb4579631ee40dbeb5e226d7665f9e36ff5886.
- Artefact PR 18321359763 : 27 608 624 octets, digest SHA-256 75d172595c1b30449e1b8a251b6c20cbe3b7e29c9881b22c08f58b51d2905ba9.
- Artefact PR téléchargé, extrait et inspecté. Artefact push identifié mais non extrait.

APK TV release :
- Nom : demo-tv-release-unsigned.apk.
- Taille : 898 751 octets.
- SHA-256 recalculé : 3cfd0eb478448aff22936e88403ade8ff938a56495eaab896f4238b44c0ed545 ; conforme au fichier de hash de l'artefact.

Émulateur mobile API 35 :
- MainActivity du package io.nuvia.design.demo, PID 1777, top-resumed et fenêtre focalisée confirmés.
- Démarrage monotone hôte : 3 246 ms.
- PSS 74 284 KB ; RSS 194 164 KB ; Swap 0 KB.
- Capture compose-demo.png : 1280×720, 260 593 octets, ouverte et inspectée.

Émulateur Android TV API 36 :
- TvDemoActivity du package io.nuvia.design.demo.tv, PID 2409, top-resumed et fenêtre focalisée confirmés.
- Démarrage monotone hôte : 5 139,66 ms ; am start -W TotalTime 3 942 ms.
- PSS 73 878 KB ; RSS 132 028 KB ; SwapPss 27 720 KB.
- Capture tv-demo.png : 1920×1080, 538 089 octets, ouverte et inspectée ; quatre onglets et panneau visibles, pas de clipping visible.
- Log D-pad : les changements de focus sélectionnent Library, Discover et Settings sans action OK.
- Résumé TV : Leanback présent, catégorie LEANBACK_LAUNCHER, 16 frames.
- Gfxinfo TV : 16/16 frames janky (100 %), p50 93 ms, p90 2 050 ms, p95 2 300 ms.

Benchmark D-pad soutenu :
- 480 événements, cadence 300 ms, durée 153,6 s.
- 1 850 frames valides ; 1 539 janky, soit 83,19 %.
- p50/p90/p95 gfxinfo : 44/57/61 ms.
- Latence de complétion p50/p90/p95 : 53,028/83,461/83,774 ms ; maximum 116,899 ms.
- Traversal p50/p90/p95 : 0,038/0,053/0,063 ms.
- Swap-to-complete p50/p90/p95 : 34,574/43,126/44,939 ms.
- Renderer : émulation, SkiaGL, Android TV API 36 x86_64. Les percentiles GPU sont invalides : histogramme plafonné à 4 950 ms, sentinelle à ne pas interpréter comme une mesure.

Clôture LOT 1 :
Les 14 actions de preuve du document maître sont couvertes par l'artefact PR inspecté : archive, inventaire, APK, taille/hash, captures/dimensions/inspection, preuve d'installation/démarrage/activité, PSS/RSS, gfxinfo/frames, D-pad TV, comparaison aux critères et lacunes explicites. La chaîne build → install → start → rendu → collecte est documentée et les deux CI sont vertes sur le SHA exact. LOT 1 clôturé pour la stabilisation du harness et la collecte de preuves.

Limites non levées : performances de rendu faibles sur émulateur logiciel ; aucune validation sur la box physique cible d'environ 1,5 Go RAM ; artefact push présent mais non extrait. Cette clôture ne signifie pas que les performances sont acceptables.

## LOT 2 — Audit de transposabilité Nuvia TV, première passe

Inventaire Git du SHA client :
- 696 entrées d'arbre, 646 blobs.
- 347 fichiers Java : 209 sous app/src, 136 sous tests, 2 sous engine (un core, un harness).
- 0 fichier Kotlin ; 17 XML ; 151 scripts shell/Python.
- engine/src/main/java contient un seul fichier : EngineConfig.java.
- Harness : engine/harness/src/io/nuvia/harness/Main.java.

L'inventaire couvre l'arbre Git complet. Le contenu a été inspecté de façon ciblée, pas ligne par ligne sur les 209 sources applicatives.

Fichiers inspectés et chiffres :
- engine/src/main/java/io/nuvia/engine/EngineConfig.java : contrat Java pur, zéro import Android et zéro dépendance package/écran Nuvia ; imports Java standard. Contient Theme, Shape, Tokens, BlurPlan, BlurAdapter, Item et navigation.
- engine/harness/src/io/nuvia/harness/Main.java : consommateur Java autonome, importe EngineConfig et Java standard ; génère deux SVG dark/light et measurements.txt. Le runner tools/test-engine-harness.sh compile seulement EngineConfig.java et Main.java avec javac, puis exécute le harness.
- app/src/io/nuvia/tv/ScreenBlur.java : 71 lignes, 6 imports Android, 1 import EngineConfig ; utilise Activity, ActivityManager, Bitmap, Handler, DisplayMetrics, PixelCopy et BlurRule.
- app/src/io/nuvia/tv/QuickPanelActivity.java : 886 lignes, 33 imports Android, 1 import EngineConfig ; dépend aussi de HomeData, ProfileStore, Ui, NuviaGraphics, Spring et MotionRule.
- app/src/io/nuvia/tv/NuviaGraphics.java : 566 lignes, zéro import Android ; classe package-private dans io.nuvia.tv, donc non réutilisable telle quelle par un client externe.
- app/src/io/nuvia/tv/BlurRule.java : 69 lignes, zéro import Android ; algorithme pur mais référence NuviaGraphics.LEGACY_PX_PER_DP.
- app/src/io/nuvia/tv/HomeView.java : 6 943 lignes, 69 imports Android ; ViewGroup qui mêle rendu, événements, accès système et interfaces de services applicatifs.
- app/src/io/nuvia/tv/SettingsActivity.java : 4 037 lignes, 36 imports Android ; Activity liée aux profils, préférences et UI client.
- app/src/io/nuvia/tv/Ui.java : 1 174 lignes, 19 imports Android ; couche graphique et ressources/traductions Nuvia, dépend de Prefs, AccessibilityRule et NuviaGraphics.
- build.sh : 714 lignes ; compile conjointement app/src, engine/src/main/java et sources générées dans le même APK.

Graphe de dépendances observé :
- build.sh compile le code applicatif et engine/src dans le même produit.
- QuickPanelActivity → EngineConfig ; NuviaGraphics ; HomeData ; ProfileStore ; Ui ; Spring/MotionRule ; APIs Android.
- ScreenBlur → EngineConfig ; BlurRule ; APIs Android PixelCopy/Activity/Bitmap/Handler.
- BlurRule → NuviaGraphics.LEGACY_PX_PER_DP.
- Harness Main → EngineConfig + Java standard library.
Deux consommateurs applicatifs directs d'EngineConfig ont été identifiés dans les fichiers inspectés. Ce sont des dépendances entrantes client → moteur ; aucune dépendance du contrat EngineConfig vers les packages Nuvia n'a été observée dans son fichier.

Classification :
Transposable après extraction/stabilisation : EngineConfig (tokens, thèmes, formes, plan/adaptateur blur, navigation) ; algorithmes purs de BlurRule après suppression de la référence à NuviaGraphics ; valeurs géométriques réellement génériques de NuviaGraphics après tri.
À conserver côté client : Activities, Views, HomeView, QuickPanelActivity, SettingsActivity, modèles, HomeData, ProfileStore, Prefs, profils, catalogue, fournisseurs, intégrations réseau, ressources, branding, permissions et orchestration. ScreenBlur reste un adaptateur Android PixelCopy ; seul le contrat de décision d'effet peut être générique.

Lacunes :
- Le comptage exhaustif des imports et références métier sur les 209 fichiers, le tri AST des littéraux visuels et les dépendances entrantes de chaque classe restent à produire par un scan reproductible exécuté sur le SHA exact 8edeb0f.
- docs/engine-boundary-audit.md décrit un état antérieur et affirme que le contrat n'est pas branché aux écrans. Ce point est dépassé : ScreenBlur et QuickPanelActivity importent actuellement EngineConfig.
- EngineConfig.java porte l'en-tête SPDX-License-Identifier: MIT alors que la règle de propriété du projet moteur est propriétaire. C'est un conflit d'étiquetage à signaler à Imad ; aucune licence n'a été modifiée.
- Aucun fichier du dépôt client n'a été modifié et aucune migration n'a commencé.

Verdict provisoire :
EngineConfig est un noyau Java pur consommé à la fois par un harness autonome et par deux classes du client observées. La frontière reste incomplète : l'adaptateur blur est Android, BlurRule dépend de NuviaGraphics, et les consommateurs UI restent couplés au launcher. Cette première passe ne clôt pas LOT 2 ; le scan exhaustif et la classification des références sur le SHA exact restent ouverts.

## Garde-fous Git

Avant ce rapport, Nuvia Design feat/core-contracts-prototype était à 812c9fa2c2a19b6666e023d423673cc95b6bcc76. Nuvia Design main était à 812255faeb2f6c3832fbbb051b122ea5e5fe00b2. PR #3 ouverte, brouillon, non fusionnée. Le dépôt client Nuvia est resté en lecture seule.
