# Nuvia Design — clôture LOT 2 et validation LOT 3 (31 décembre 2026)

## Référence Git

- Dépôt : `Scripted27/nuvia-design`.
- Branche : `feat/core-contracts-prototype`.
- SHA audité et testé : `2aa01a0e661d4209787f0bac92c5ce77093dcee4`.
- PR #3 : ouverte, brouillon, non fusionnée.
- `main` vérifiée pendant ce jalon : `812255faeb2f6c3832fbbb051b122ea5e5fe00b2`.
- Dépôt client `Scripted27/nuvia` : lecture seule ; aucun fichier client modifié.
- SHA client épinglé par le workflow et vérifié avant scan : `0ff85d450ab7daa24e02ad5e55d9be95009f9e9f`.

## LOT 2 — Audit de transposabilité étendu

### Exécution reproductible

Le workflow `engine-core` exécute, avant compilation :
1. clonage du dépôt client à un SHA fixe ;
2. vérification stricte du SHA ;
3. cinq tests du scanner ;
4. génération JSON, Markdown et graphe DOT ;
5. cinq tests du garde-fou d'indépendance du moteur.

Sur le SHA moteur `2aa01a0e661d4209787f0bac92c5ce77093dcee4` :
- Push run `52998326284` : SUCCESS, étapes 1–13 vertes.
- Pull request run `52998331705` : SUCCESS, étapes 1–13 vertes.
- Tests scanner : 5/5 PASS dans chaque run.
- Tests d'indépendance : 5/5 PASS dans chaque run.

Artefacts :
- Push : `18343588005`, 27 695 452 octets, digest GitHub `sha256:5c0a1b81f9efbac84688d5084e825f3d8d342f9c42867c9b103b2bf0b1b75ecb`.
- PR : `18343674727`, 27 629 709 octets, digest GitHub `sha256:2f4199940f1ea00db1610736b05dedb2628e8368d25ecc3ec993d44325ce0981`.
- Les deux archives ont été téléchargées et inspectées. Les JSON d'audit sont identiques, SHA-256 `23bce08b31755d1d2709dfbb35a2f55666cb36c8aebe4bc4929a62500682a652`. Les rapports Markdown et DOT sont également identiques.

### Inventaire client

Sur le SHA client exact :
- 647 fichiers Git suivis ; 578 fichiers texte/source scannés ; 69 ressources binaires non interprétées par le scanner.
- 347 fichiers Java : 209 dans `app/src`, 136 dans `tests`, 2 dans l'arborescence engine/harness.
- 0 fichier Kotlin ; 17 XML ; 154 fichiers de build/outils.
- Le scanner n'a donc pas trouvé de source Kotlin dans cette révision client.

### Imports et graphe

- Imports classés : 750 `android.*`, 782 `java.*`, 5 imports internes `io.nuvia.*`, 27 imports `org.*`.
- 5 arêtes d'import internes confirmées :
  - 3 consommateurs applicatifs vers `engine/src/main/java/io/nuvia/engine/EngineConfig.java` :
    `AndroidBlurAdapter.java`, `QuickPanelActivity.java`, `ScreenBlur.java`.
  - 1 harness vers `EngineConfig.java`.
  - 1 test vers `EngineConfig.java`.
- 1 553 références candidates entre symboles de même package ; ce sont des candidats lexicaux, pas 1 553 dépendances sémantiques prouvées.
- Le fichier moteur Java inspecté par le scanner n'importe ni Android/AndroidX ni les packages du client.

### XML, manifeste et build

- 64 références XML à des ressources ; 38 définitions détectées ; 1 référence non résolue signalée : `@xml/network_security_config` dans le manifeste. À traiter comme anomalie candidate à vérifier, pas comme preuve d'un plantage.
- Manifeste : 22 composants, 21 permissions, 5 features, 1 bibliothèque optionnelle, 1 entrée metadata, 73 packages interrogés et 15 actions interrogées.
- 0 candidat de custom View détecté.
- 0 dépendance de projet Gradle, 0 include Gradle, 0 déclaration de dépendance externe Gradle détectée ; le dépôt client utilise son script de build shell.
- 618 références de build/source candidates détectées par le scanner.

### Candidats métier et visuels

Les occurrences suivantes sont des correspondances lexicales de noms, pas des dépendances métier sémantiquement confirmées :
- Catalog 1 ; Channel 22 ; HomeData 74 ; Playback 3 ; Prefs 565 ; Profile 170 ; ProfileStore 121 ; Provider 2 ; Series 9 ; Session 2 ; Stream 7 ; TMDB 4 ; User 16 ; Watchlist 1.
- Total : 997 occurrences candidates.
- 846 lignes candidates de littéraux numériques en contexte visuel/layout.

### Conclusion LOT 2

L'audit demandé — inventaire, comptages, arêtes d'import, consommateurs entrants d'EngineConfig, manifeste/XML, build et candidats métier/visuels — est maintenant exécuté sur un SHA client épinglé et archivé. **LOT 2 est clôturé pour ce périmètre statique et lexical.**

Limites explicites : pas d'AST, de résolution sémantique complète, de graphe bytecode/call graph, de reflection, de code généré, de dépendances Gradle résolues transitives ni de trace runtime. Les 1 553 références same-package, les 997 occurrences métier et les 846 lignes visuelles ne doivent pas être présentées comme des dépendances confirmées. Les 69 ressources binaires sont inventoriées mais non analysées comme du code. Aucune modification du client n'a été effectuée.

## LOT 3 — Démonstrateur Android TV indépendant

### Indépendance structurelle

Le démonstrateur existe dans le dépôt moteur, sous le module autonome `:demo-tv`, et ne dépend pas du dépôt client :
- `settings.gradle.kts` inclut `:engine-core`, `:engine-ui`, `:demo-android`, `:demo-tv`.
- `:demo-tv` dépend uniquement de `:engine-core` et `:engine-ui` côté projet.
- `:engine-core` utilise le plugin Kotlin/JVM et n'a aucune dépendance Android.
- Le scanner d'indépendance a inspecté 11 fichiers `engine-core`, 3 `engine-ui`, 2 `demo-android`, 3 `demo-tv` : 0 finding.
- Le build CI compile les démos Android et TV, assemble les APK debug mobile/TV et l'APK release TV.
- Le démonstrateur TV a été installé et lancé sur l'émulateur Android TV API 36 ; Leanback est présent, la catégorie `LEANBACK_LAUNCHER` est déclarée et le D-pad sélectionne l'onglet Library sans touche OK.
- La preuve viewport restaure `library-item-13`, index visible 12, offset 73 px, après navigation aller-retour.

### Artefacts et mesures CI

APK TV release non signé :
- Nom : `demo-tv-release-unsigned.apk`.
- Taille : 980 671 octets sur les deux runs.
- SHA-256 push : `e6e5d8393bf8c91736b14552cda29c9792f9b80d45b64c17e1db2d0830d48099`.
- SHA-256 PR : `18c1150b7b9ae2805af29b4af5c49126099d0be196d5df2e718d4dc9c8a07d04`.
- Les deux hashes diffèrent ; aucune identité binaire n'est revendiquée.

Capture TV :
- `tv-demo.png`, 1920×1080, 423 530 octets.
- SHA-256 identique push/PR : `739a05ffa80f1802a44b6241435aaf4a3ccead44de4cd03d97c8d1f6d4fdae86`.
- Capture extraite et inspectée visuellement.

Mesures mobile API 35 :
- Démarrage monotone hôte : 2 815 ms push ; 2 484 ms PR.
- PSS/RSS : 74 556/194 912 KB push ; 74 570/194 720 KB PR.

Mesures Android TV API 36 :
- Démarrage monotone hôte jusqu'au processus + activité reprise + fenêtre focalisée : 3 713,6 ms push ; 5 172,0 ms PR.
- PSS/RSS : 78 632/135 712 KB push ; 73 886/135 188 KB PR.
- Gfxinfo après smoke : push 146 frames, 137 janky (93,84 %), p50/p90/p95/p99 77/117/133/1 000 ms ; PR 111 frames, 111 janky (100 %), p50/p90/p95/p99 105/200/400/1 750 ms.

Benchmark D-pad soutenu :
- 480 événements à 300 ms ; durée 154,6 s push et 164,8 s PR.
- Push : 1 836 frames valides, 1 568 janky (85,40 %), p50/p90/p95 gfxinfo 48/69/73 ms ; latence de complétion p50/p90/p95 67,529/100,131/100,231 ms.
- PR : 1 507 frames valides, 1 447 janky (96,02 %), p50/p90/p95 gfxinfo 65/105/117 ms ; latence de complétion p50/p90/p95 86,478/133,788/143,764 ms.
- Percentiles GPU invalides : bucket sentinelle 4 950 ms. Renderer `ro.hardware.egl=emulation`, `debug.hwui.renderer=skiagl`.

### Conclusion LOT 3

**LOT 3 est validé pour l'indépendance de compilation, l'installation, le lancement TV, la navigation D-pad et la collecte de preuves sur émulateur.** Ce démonstrateur est externe au dépôt client Nuvia et ne référence aucun namespace client selon le scanner exécuté.

Cette validation n'est pas une validation de performance : le jank reste très élevé sous SwiftShader et la MiBox physique n'a pas été mesurée. Le démonstrateur actuel valide les contrats UI/focus/viewport existants ; il ne constitue pas encore le démonstrateur Hero. Le Hero reste prévu au LOT 8, avec preuves dédiées au LOT 9 et mesures physiques au LOT 10.

## Garde-fous

- Aucun seuil n'a été relevé.
- Aucun test n'a été supprimé ou affaibli.
- Aucun fichier du dépôt client n'a été modifié.
- Aucune fusion n'a été effectuée.
- `main` reste inchangée à `812255faeb2f6c3832fbbb051b122ea5e5fe00b2` au contrôle de ce jalon.
