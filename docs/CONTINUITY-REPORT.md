# Rapport maître de continuité — Nuvia Design Engine

Dernière vérification GitHub : 2027-01-01.

## Gouvernance et état exact

- Dépôt : `Scripted27/nuvia-design`.
- Branche : `feat/core-contracts-prototype`.
- PR #3 : ouverte, draft, non fusionnée.
- Tête vérifiée au début de cette mise à jour : `c207ed0c647860aad1384d43d3ceabd1287e770f` (les commits documentaires ci-dessous la prolongent sur la même branche).
- `main` intacte : `812255faeb2f6c3832fbbb051b122ea5e5fe00b2`.
- Aucun commit direct sur main, aucune fusion, aucun achat.
- Aucun seuil relevé, aucun test supprimé ou affaibli.

## Lots images et Hero déjà exécutés

- `1523e9d961806dbe145d41df7269a2543290dec3` : pipeline bitmap Android relié au `PrefetchCoordinator` unique, budget borné et annulation. Push `53063590984` SUCCESS ; PR `53063596468` SUCCESS.
- `2b97a91fcf13f23e002a047650a6ec3efe7d038e` : fixture PNG TV remplacée. Push `53066467463` SUCCESS ; PR `53066471557` SUCCESS.
- La preuve TV du pipeline image : `image_pipeline_ready width=320;height=180;decoded_bytes=230400`.
- La preuve de rotation Hero précédente : `hero-feature-2, hero-feature-3, hero-feature-1`, intervalle 5 000 ms, crossfade 700 ms.

## LOT menu flou natif et contraste — CI exacte

- `b43110ccb9da4994954377f590be293ac5fce29b` : premier ajout du dialogue de flou natif ; première CI a révélé deux imports manquants.
- `e7f1a5529a2c76a1cc6765cef7bb5da74daf0d08` : correction des imports/unités.
- Push `53075951385`, job `164354260918` SUCCESS.
- PR `53075957291`, job `164354385225` SUCCESS.
- Artefact push `18375927892`, 28 354 946 octets, SHA-256 `869b663776fb7e1e2be1faf961e3514c0d59665256c3f2991790d3e785197f3d`.
- Artefact PR `18376915904`, 28 343 408 octets, SHA-256 `5379e3e1dbcc16f399030c69d15e22b847bd093f4c623442f37b4910e233ea42`.
- APK TV non signé : 1 041 939 octets ; SHA-256 `e42f04f16aebfe0442d7216ac5d778c2994e21ecd16ec53e7b3661d030777e8f`.
- Le dialogue `EngineBackdropMenuDialog` utilise `FLAG_BLUR_BEHIND` et `Window.setBackgroundBlurRadius` sur Android 12+ ; le fallback demandé en flou devient une surface opaque. Le composant est maintenant intégré à la démo TV et mobile.
- `EngineMenuContrastText` corrige le contraste à partir d'une couleur finale opaque fournie explicitement. Les surfaces translucides sur un fond arbitraire ne peuvent pas promettre un ratio universel sans connaître la composition réelle.

## LOT présentation + contrôles interactifs

Commits :
- `185749815276f49c725761358158c3c5f01423d9` : dialogue menu, test contraste/repli, intégration initiale des surfaces d'onglets TV/mobile et rapport de continuité. Les runs de ce SHA ont tous deux SUCCESS.
- `16b3b7665820ebd4728be04a2b4e52f3f57274c8` : première version du panneau de personnalisation ; CI a identifié l'import `dp` manquant.
- `cb52d90a4539279fc943877ff9ab7cc77c3b217b` : correction exacte de l'import, aucun changement de test/seuil.
- `13784b17b57c7042d7f5e9718a2d55131c87bd0e` : panneau interactif branché sur les démos Android et Android TV.

Le panneau `EngineCustomizationPanel` expose :
- six curseurs continus : flou, opacité/matérialité, luminosité, contraste, intensité couleur, balance clair/sombre ;
- sélection de chacun des neuf rôles de couleurs sémantiques et saisie ARGB libre ;
- famille de police (catalogue système), couleur de texte, graisse et taille ;
- position/fond/opacité des onglets ;
- placement, matériau, opacité, rayon de flou et couleur de surface des menus.
Les callbacks laissent la persistance des thèmes nommés à l'application hôte, pas à engine-core.

## CI exacte du SHA 13784b17

- Push `53081325167`, job `164371508763` : SUCCESS.
- Pull request `53081330094`, job `164371523448` : SUCCESS.
- Étapes vertes : audits Nuvia read-only, audit d'indépendance, tests core/UI + compilation Compose, taille APK, runtime API35, smoke TV API36/D-pad et upload artefact.
- Artefact push `18378947064`, 28 389 140 octets, SHA-256 ZIP `98ef9ce480adaf566744571dc53827f9e77cb4d901ab113c834f3f014de10575`.
- Artefact PR `18378083410`, 28 484 513 octets, SHA-256 ZIP `f4e069770b6a9099811b0724e174d48bdef07e36072e7602f94aed2c45cd683a`.
- APK TV release non signé : 1 317 099 octets ; SHA-256 `6915cef765329ee7dbe659b40a947a758644961397a035f8b06789e28007db18`.
- Capture TV : 1920×1080, 585 479 octets. Capture mobile : 257 173 octets.
- Mobile API35 : startup 3 073 ms ; PSS 81 761 KB ; RSS 204 896 KB.
- TV API36 : startup host monotonic 5 741.21 ms ; PSS 76 520 KB ; RSS 113 120 KB.
- TV smoke : D-pad droite focus/sélectionne Library ; viewport rétabli `library-item-13`, index 12, offset 214 px.
- Indépendance : engine-core 24 sources, engine-ui 17, demo-android 2, demo-tv 4 ; 0 finding ; engine-core sans Android/AndroidX/Compose/Nuvia.
- Benchmark émulateur SwiftShader uniquement : 480 événements D-pad espacés de 300 ms, 169.6 s, 1 670 frames, 1 656 janky (99.16 %), p50/p90/p95 89/150/150 ms ; percentiles GPU invalides (bucket overflow 4950 ms). Ce n'est pas une mesure de box physique.

## Limites et prochaine action

1. Le dialogue de flou natif est intégré mais le smoke automatisé ne l'ouvre pas encore : aucune capture ne prouve visuellement le flou derrière le dialogue. Ajouter un probe UI qui l'ouvre, vérifie le contenu et capture le fond flouté sur API36 ; vérifier également le fallback opaque sur capacité absente.
2. La surface d'onglets est intégrée aux deux démos et son token de position est relié au panneau ; toutefois les captures actuelles montrent surtout le mode horizontal supérieur. La position START/END doit passer à une vraie disposition verticale et les cinq placements doivent être validés sur écran complet, pas seulement dans une boîte de 64–68 dp.
3. Les contrôles interactifs sont visibles et reliés aux états des deux démos ; la capture TV actuelle montre l'interface et l'état du panneau, mais ne constitue pas un test de chaque curseur/entrée couleur. Ajouter des tests de parcours Compose qui changent chaque contrôle et vérifient le rendu résultant.
4. Le dialogue flouté ne doit pas être décrit comme physiquement validé : CI API36 émulateur uniquement. Xiaomi TV Box S physique non exécutée ; suivre `docs/MIBOX-VALIDATION.md`.
5. Ajouter un protocole de persistance hôte pour enregistrer/renommer/dupliquer/restaurer les thèmes, sans déplacer stockage profil dans engine-core.

Ne jamais fusionner PR #3 sans approbation explicite. Poursuivre par commits courts, vérifier push et pull_request du SHA exact, garder les tests et seuils intacts.


## LOT onglets verticaux — vérification au 2027-01-01

- Point de départ vérifié : `9a4abf40625b99fb86add65e6cf3318c1700eb1c`; `main` intacte à `812255faeb2f6c3832fbbb051b122ea5e5fe00b2`.
- `308813025834f9d8015aaa0f1cb8d7e3daece76d` : première implémentation d'un layout vertical/horizontal orienté par `TabBarPlacement`. Les deux workflows ont échoué sur une incompatibilité API Compose : `Constraints.constrainWidth/constrainHeight` non résolus.
- `3f2ea7a9fd90b69a8139a84c7b3cdac8d050b451` : correction de mesure via bornes `minWidth/maxWidth/minHeight/maxHeight`, sans changer les tests ni seuils.
- Push `53090958697`, job `164402137297` : SUCCESS.
- Pull request `53090963354`, job `164402152577` : SUCCESS.
- Artefact push `18381359860`, 28 592 121 octets, SHA-256 `63c0f553ca06c8fc5d20922a48ce55256dea828f9f6b167cc4e0114f8cf0c216`.
- Artefact PR `18382802063`, 28 487 147 octets, SHA-256 `95d00df4bb6d21aa13436578dec9ec0256687a0243f00f5fbd32b81a6c477362`.
- APK TV release non signé : 1 317 099 octets ; SHA-256 `4b4f55efb0571668f89455219a4eafa4ec8983d3a81498ad6f4d36ab6f5ecfd1`.
- Captures : TV 1920×1080, 585 479 octets ; mobile 1280×720, 256 955 octets.
- Startup : mobile API35 3 931 ms ; TV API36 `am start -W` TotalTime 7 545 ms (host readiness measurement 8 092.4 ms).
- Mémoire snapshot : mobile PSS 81 718 KB / RSS 204 548 KB ; TV PSS 78 856 KB / RSS 125 856 KB (swap PSS 34 525 KB).
- D-pad TV API36 : RIGHT focus/sélectionne Library. Restauration viewport `library-item-13`, index 12, offset 214 px. Hero rotation distincte confirmée, 5 000 ms, fondu 700 ms. Pipeline image locale : 320×180, 230 400 octets.
- Indépendance : engine-core 24 sources, engine-ui 17, demo-android 2, demo-tv 4 ; 0 finding.
- Benchmark SwiftShader : 480 événements/300 ms, 177.8 s, 1 604 frames valides, 1 602 janky (99.88 %), p50/p90/p95 105/150/150 ms ; latence d'entrée élevée sur 2 frames ; percentiles GPU invalides (bucket overflow 4950 ms). Ce résultat est mauvais et doit rester visible ; émulateur logiciel uniquement, pas de conclusion physique.

### Limites du lot

- Le composant `EngineTabBar` dispose maintenant d'un layout vertical et de navigation Haut/Bas pour les placements START/END. Les workflows compilent et les tests existants passent.
- Le smoke test D-pad CI valide toujours le placement horizontal TOP ; il ne valide pas encore les placements START/END, BOTTOM et FLOATING à l'écran. Ne pas annoncer les cinq placements comme visuellement démontrés.
- Le composant `EngineTabPresentationSurface` place la surface dans sa boîte parent ; l'intégration des rails latéraux dans la structure globale des deux démos et les captures correspondantes restent à faire.
- Pas de test Compose interactif dédié pour les contrôles du panneau de personnalisation à ce stade.
- Le flou de fenêtre natif et son fallback sont compilés et intégrés ; un test visuel automatisé ouvrant le dialogue et capturant le fond reste à ajouter.
- Xiaomi TV Box S physique : protocole uniquement, aucun essai réel.

### Gouvernance à la tête 3f2ea7a

- PR #3 ouverte, draft, non fusionnée ; main inchangée à `812255faeb2f6c3832fbbb051b122ea5e5fe00b2`.
- Aucun seuil relevé, aucun test supprimé/affaibli, aucun achat.


## Mise à jour du 1er janvier 2027 — D-pad END, flou et compatibilité TV

### État CI exact avant la présente mise à jour documentaire

- HEAD vérifiée : `c207ed0c647860aad1384d43d3ceabd1287e770f`.
- Push `53111349864` : SUCCESS ; job `164465864855`, étapes 1–13 vertes, dont l'étape 12 Android TV API 36/D-pad.
- Pull request `53111354570` : SUCCESS ; job `164465803583`, étapes 1–13 vertes, dont l'étape 12 Android TV API 36/D-pad.
- Artefacts : push `18390942246` (30 450 682 octets, SHA-256 ZIP `d53b77779ff41dd2fd29a2afb4a5badedc9d3ce7edf3801721eb14713246e7a4`) ; PR `18390063174` (30 464 044 octets, SHA-256 ZIP `2ce88ce794e9336cc87bf0fd5b83f0f4478a361ce35090b517b49e936f2823c8`).
- Étape D-pad END : `test_tab_placement requested=END;effective=END`, `vertical_rail_content_focus_request ... registered=true;accepted=true`, puis focus jusqu'à `library-item-13`, `row=12`. Le probe prouve le transfert de focus et la descente jusqu'à la ligne 13 sur l'émulateur TV API36.
- Retour au benchmark : le log montre le retour au placement TOP, focus Library par D-pad RIGHT, puis `library-item-13`, `row=12`.
- Flou API36 : `window_available=true`, `hardware_accelerated=true`, `cross_window_blur_enabled=true`, `effective=BLURRED_PREVIEW`, rayon 22 dp. Le scénario forcé indisponible prouve `effective=OPAQUE`, rayon 0 dp ; ce scénario forcé ne prouve pas que le système avait désactivé le flou.
- APK TV release de démonstration non signé : 1 317 099 octets ; SHA-256 `129838d7dc89be7871ce4bd92dfdff83be6527c6a25cf0a84ba7b33c78e56eab`. C'est l'APK de démo, pas encore l'APK universel final soumis au budget 4 Mo.
- Indépendance : engine-core 24 sources, engine-ui 17, demo-android 2, demo-tv 4 ; 0 finding ; les deux démos consomment les deux modules du moteur.
- Benchmark CI SwiftShader : 480 événements D-pad espacés de 300 ms sur 170,9 s ; 1 690 frames, 1 680 janky (99,41 %), p50 93 ms, p90/p95 150 ms, 11 frames de haute latence d'entrée. Percentiles GPU invalides : 1 690 frames dans le bucket sentinelle 4 950 ms. Ce résultat est mauvais et doit rester visible ; il mesure le rendu logiciel de l'émulateur, pas les performances d'une box physique.
- L'émulateur TV était configuré en 1920×1080, densité 320, soit 960×540 dp. Cela justifie le canevas logique de référence pour ce profil d'affichage, pas une hypothèse sur toutes les télévisions.

### Intégration du rapport étude externe — statut des affirmations

Le corps du rapport a été lu par équipe qualité, mais ses 42 groupes de sources repliés n'ont pas été audités individuellement. Les corrections spécifiques d'appareils ci-dessous sont donc conservées comme données de projet transmises par le propriétaire du projet, pas comme validation indépendante de chaque service fournisseur.

- **Intégré :** capacités prouvées/absentes/inconnues, profil immuable, provenance, surcharge manuelle versionnée et diagnostic préalable à la logique TV.
- **Intégré :** classification distincte Android TV certifié, AOSP non certifié, Fire OS, TV opérateur et UNKNOWN ; aucun classement par simple nom de produit ou présence de Leanback.
- **Intégré :** TDSystems K58DLJ12US déclarée Realtek, Android 9 AOSP non certifié, lanceur Zeasn ; services Realtek HDMI/AV/TNT/analogique. Les paquets MediaTek, Homwee, Changhong, dangni et dundas sont explicitement exclus de ce profil.
- **Intégré :** Xiaomi TV Box S 3e génération Android 14/Google TV ; le problème HOME est traité comme conflit/ordre de priorité du lanceur malgré le rôle HOME, et non comme preuve qu'une déclaration de rôle garantit la touche. Validation physique toujours à faire.
- **Inconnu maintenu :** modèle et version Fire OS de la Fire TV ; aucune promesse de remplacement ou d'interception HOME.
- **Intégré :** séparation entrées physiques HDMI/AV, tuners TNT/analogiques et flux réseau ; un seul propriétaire/session Live ; preuve de libération avant plein écran, changement d'onglet, HOME et reprise.
- **Intégré :** Live entièrement masqué sans source réellement validée ; sélection utilisateur au premier lancement, détection paquet en présélection uniquement, manifeste limité à des `<queries>` précises.
- **Intégré :** canevas 960×540 dp et marges de sécurité tokenisées, dont les valeurs restent à mesurer par appareil.
- **Intégré :** un seul APK universel ; budget cible ~4 Mo ; contraintes AAB/Play et pages 16 Ko non importées comme obligations abstraites pour l'APK sideloadé.
- **Contesté/limité :** la présence d'un paquet fournisseur ne prouve ni un tuner ni une entrée ouvrable ; la certification ne se déduit pas de Leanback ; le rôle HOME ne prouve pas la priorité de la touche ; les mesures SwiftShader (99,41 % janky) ne peuvent pas servir de verdict matériel.
- **Aucune nouvelle bibliothèque ou version n'a été épinglée.** Toute future version devra être vérifiée dans le dépôt officiel avant ajout.

### Emplacement de la suite dans la file

La conception détaillée est ajoutée à `docs/ARCHITECTURE.md` §11 ; les lots et critères sont ajoutés à `docs/ROADMAP.md`, file transversale « compatibilité launcher et sources TV ». Aucun module Gradle n'est créé à ce stade. Le premier incrément de code après les preuves UI/D-pad en cours sera le contrat Kotlin pur du profil immuable et ses tests ; ensuite seulement diagnostic, sélection source, contrat de session exclusive, adaptateurs Live facultatifs et validation physique.

### Gouvernance

PR #3 reste draft et non fusionnée. `main` reste `812255faeb2f6c3832fbbb051b122ea5e5fe00b2`. Aucun test/seuil n'est supprimé ou affaibli ; aucun achat ni changement de licence.


## Mise à jour du 1er janvier 2027 — profils physiques TV / box / projecteur et Live

### État CI immédiatement avant cette mise à jour documentaire

- HEAD validée par les deux événements : `154898452345783cc48e15809452b102d3c65815`.
- Push `53113056515` : SUCCESS ; job `164472755748`, étapes 1–13 vertes, dont l'étape 12 Android TV API 36 / D-pad.
- Pull request `53113060564` : SUCCESS ; job `164471106753`, étapes 1–13 vertes, dont l'étape 12 Android TV API 36 / D-pad.
- Les deux événements valident le commit documentaire précédent et la correction de l'étape émulateur ; ils ne constituent pas une preuve de compatibilité physique MiBox, TDSystems ou projecteur.
- PR #3 toujours draft/non fusionnée ; main reste `812255faeb2f6c3832fbbb051b122ea5e5fe00b2`.

### Exigence d'Imad intégrée point par point

- **Séparation forme physique / plateforme :** profil distinct TV, box, projecteur, inconnu ; plateforme Android TV certifié, AOSP non certifié, Fire OS, opérateur, inconnu. Aucun signal insuffisant ne force une étiquette.
- **Choix utilisateur :** type physique choisi au premier lancement ; détection en présélection uniquement ; changement ultérieur dans réglages sans réinstallation ni perte de données.
- **Box :** aucun menu, raccourci ou option Live/HDMI/TNT/AV, même grisé ; héros éditorial classique ; diagnostic HOME MiBox conservé.
- **Projecteur :** contrat d'adaptateur extensible pour focus/autofocus, keystone manuel/auto, zoom, alignement, couleur du mur, mode jeu/faible latence, EDID, 3D, protection oculaire et batterie ; menus directs seulement si prouvés, sinon repli système ou masquage.
- **TV :** menus et routage des touches selon actions accessibles ; découverte runtime des entrées et de leurs noms ; métadonnées CEC seulement si l'API/firmware les expose ; pas de liste d'entrées codée en dur.
- **TDSystems :** adaptateur Realtek uniquement, services HDMI/AV/TNT/analogique confirmés ; pas de paquets MediaTek, Homwee ou Changhong.
- **Live :** double moteur (service TV physique piloté, flux réseau décodé par lecteur réseau) ; session unique/propriétaire unique ; ACK de libération avant chaque transition ; persistance uniquement des sources/chaînes validées ; repli héros éditorial + badge si absent/débranché/sans signal ; jamais d'aperçu noir.
- **Héros :** TV accueil peut substituer un aperçu Live fenêtré au héros éditorial sur choix utilisateur ; les autres onglets gardent leur héros éditorial ; option Live totalement absente sur box, conditionnée par entrée prouvée sur TV/projecteur.
- **Diagnostic :** avant logique conditionnelle, expose type choisi, plateforme, preuves/UNKNOWN, HOME, entrées et menus réellement accessibles.
- **Géométrie :** canevas 960×540 dp et tokens de safe-area ; marges exactes à mesurer sur les appareils.

### Fichiers et ordre d'implémentation

- `docs/ARCHITECTURE.md` §12 : contrats conceptuels, séparation des axes, profils box/projecteur/TV, adaptateurs, découverte des entrées, Live double moteur, session exclusive, diagnostic et canevas.
- `docs/ROADMAP.md` : lots A à H, avec ordre A → B → C → D → E → F → G → H et critères de preuve.
- Prochain incrément code : Lot A dans `engine-core` (types purs, profil immuable, provenance, surcharge versionnée) et tests JVM. Puis Lot B diagnostic/bootstrap ; C box ; D adaptateur projecteur ; E découverte/menus TV ; F session/lecteurs Live ; G UI héros/visibilité ; H validation APK et matérielle.
- Aucun nouveau module Gradle ni aucune bibliothèque ajoutée dans cette mise à jour. Pas de dépendance constructeur avant vérification officielle de son API et de sa version.

### Ce qui reste explicitement non prouvé

- **MiBox physique :** la cible et Android 14 sont identifiés, mais l'absence effective de Live dans tous les menus, le HOME et les tests de profil BOX nécessitent captures/logs physiques.
- **TDSystems physique :** profil Realtek/Android 9 AOSP/Zeasn fourni par Imad ; accès tiers aux menus, liste exacte d'entrées, noms CEC, service TV Input et aperçu Live restent à mesurer sur l'appareil. La simple déclaration de services Realtek ne prouve pas l'accès par une application tierce.
- **Projecteur :** aucun modèle physique testé ; toutes les commandes optiques restent inconnues jusqu'à preuve sur matériel réel.
- **Fire TV :** modèle/version Fire OS non fournis ; aucun comportement HOME promis.
- **Live HDMI/TNT :** aucun accès tiers, surface d'aperçu ou libération de session n'est revendiqué tant que l'API réelle n'a pas été démontrée.
- **Performances matérielles :** les chiffres SwiftShader restent des mesures d'émulateur et ne valident pas une box/TV/projecteur.

Aucune validation matérielle n'est inventée. Aucun test ou seuil n'est retiré/affaibli. Aucun changement de licence, achat, commit main ou fusion PR.


## Mise à jour maître — 1er janvier 2027, après intégration de la recherche profonde d'Imad

### État GitHub exact du code validé avant cette mise à jour documentaire

- Dépôt : `Scripted27/nuvia-design`.
- Branche : `feat/core-contracts-prototype`.
- Commit de code et de conception vérifié : `86db21524cdc6aae804ba08525fe6cee4496244a`.
- PR #3 : ouverte, draft, non fusionnée.
- `main` : `812255faeb2f6c3832fbbb051b122ea5e5fe00b2`, inchangée.
- Push run `53117290049` : SUCCESS ; job `164484444602`, étapes 1–13 vertes.
- Pull request run `53117294616` : SUCCESS ; job `164484359133`, étapes 1–13 vertes.
- Étape 9 core/UI/Compose, étape 10 APK release, étape 11 AOSP API 35, étape 12 Android TV API 36/D-pad et étape 13 upload artefacts : SUCCESS dans les deux événements.
- Un run PR intermédiaire `53116898282` avait échoué au test `physicalFamilyDetectionRequiresProviderOrPhysicalTestEvidence` : son fixture attendait l'expiration sans date d'expiration. Le correctif `86db215` donne explicitement `validUntil=1_500 ms` au fixture. Aucune assertion, aucun test et aucun seuil n'ont été supprimés ou assouplis. Les deux runs du SHA final sont verts.
- Fichiers de code du lot A : `engine-core/src/main/kotlin/io/nuvia/design/core/DeviceCapabilityProfile.kt`, `engine-core/src/test/kotlin/io/nuvia/design/core/DeviceCapabilityProfileTest.kt`.
- Fichiers de conception : `docs/ARCHITECTURE.md` §12.9–12.11 et `docs/ROADMAP.md` lots A/A2 et transversaux.
- Audit d'indépendance dans l'artefact : engine-core 26 sources, engine-ui 17, demo-android 2, demo-tv 4 ; dépendances engine-core=[], engine-ui→engine-core, chaque démo→engine-core+engine-ui ; 0 finding ; aucun namespace Nuvia dans le moteur/démos.

### Artefacts et APK mesurés sur le SHA 86db215

- Push artefact `compose-demo-evidence` : ID `18393248122`, 30 495 172 octets (≈29,06 MiB).
- PR artefact `compose-demo-evidence` : ID `18393376026`, 30 583 976 octets (≈29,14 MiB).
- APK `demo-tv-release-unsigned.apk` : 1 317 099 octets (≈1,26 MiB), SHA-256 push `a93e572c1d9cc27d88f62fbfc73e524a5c555892040d1fa510286fc34d769ef8`. APK de démonstration non signé, pas l'APK universel de distribution ; il ne valide donc pas encore le budget final ~4 Mo.
- APK debug démo Android : 13 278 285 octets ; APK debug démo TV : 13 181 793 octets.
- Captures : mobile 1280×720, 247 160 octets ; TV 1920×1080, 585 479 octets.
- Démarrage démo mobile API 35 : 2 307 ms ; PSS 78 403 KB ; RSS 200 368 KB.
- Démarrage démo TV API 36 : 4 866,58 ms ; PSS 77 536 KB ; RSS 112 880 KB ; SwapPss 36 633 KB.
- Preuve D-pad : placement START, rail à x=184 ; END, rail à x=1488 ; dans les deux cas focus/descente jusqu'à `library-item-13`, index 12, offset 591 dans le proof rail ; restauration de viewport séparée `first_visible_index=12`, offset 214 px, `away_and_back=true`, `focus_and_scroll_restored=true`.
- Renderer benchmark : Android TV API 36 emulator, SwiftShader logiciel. Push : 480 événements D-pad / 167,9 s, 1 782 frames, 1 733 janky (97,25 %), p50/p90/p95 73/109/133 ms, 73 frames de haute latence d'entrée. PR : 480 événements / 161,8 s, 2 138 frames, 2 060 janky (96,35 %), p50/p90/p95 65/101/117 ms, 125 frames de haute latence. Percentiles GPU invalides (bucket overflow 4 950 ms). Ce benchmark est **très mauvais** malgré le succès du smoke D-pad ; il reste un défaut prioritaire, pas un résultat de performance acceptable et pas une mesure GPU matérielle.

### Lot A réellement codé sur ce SHA

Dans `DeviceCapabilityProfile.kt` :
- `PhysicalDeviceKind` : BOX_OR_HDMI_STICK, TELEVISION, OPERATOR_STB, PROJECTOR, UNKNOWN.
- `PhysicalDeviceSelection` : AUTOMATIC, BOX_OR_HDMI_STICK, TELEVISION, OPERATOR_STB, PROJECTOR.
- `PhysicalDeviceDetection` n'accepte un type exact que si la provenance est PROVIDER_CONFIRMED ou PHYSICAL_TEST. Les signaux SYSTEM_API, PACKAGE_HINT ou Leanback ne suffisent donc pas à établir une famille physique exacte.
- Le choix utilisateur est stocké séparément de la détection ; il est versionné, peut être modifié dans les réglages par nouvel instantané et peut être effacé pour revenir à la détection sans écraser sa preuve.
- En AUTOMATIC, l'absence de preuve exacte reste UNKNOWN.
- Les tests JVM couvrent le non-classement par indices, les sources de preuve autorisées, la sélection explicite, le changement de sélection et le retour en automatique.
- La persistance réelle de ce choix dans le stockage de l'application hôte, l'écran premier lancement et le parcours de réglages restent à implémenter.

### Précisions normatives issues de la recherche profonde d'Imad

- Aucun API Android public général ne distingue exactement box/clé HDMI, téléviseur intégré, STB opérateur et projecteur. Le CDD caractérise la catégorie Android TV, pas cette famille physique exacte.
- Les états de connexion écran INTEGRATED/DIRECT/TRANSITIVE/UNKNOWN, le nom et l'EDID sont des indices de topologie seulement ; ils peuvent manquer, être inconnus ou décrire un intermédiaire. Ils ne prouvent pas TV contre projecteur ou box contre STB.
- HDMI-CEC est privilégié ; son rôle source/écran ne doit pas être supposé accessible à un lanceur tiers.
- TV Input Framework prouve uniquement les entrées/capacités réellement exposées ; il ne prouve pas la famille physique. Tuner complet, scan chaînes, EPG complet, accès conditionnel opérateur, réglages panneau et réglages optiques exigent API publique/autorisation OEM ou opérateur vérifiée.
- Cache de capacités à invalider sur changement d'écran/topologie, d'entrées TV et de sorties audio. L'observation Android appartient à l'hôte ; engine-core demeure Kotlin/JVM pur.
- UI : capacité prouvée = action disponible ; capacité demandée mais inconnue/absente et pertinente = explication d'indisponibilité ; fonction sans pertinence pour le type choisi = masquée complètement. Live reste absent de toute l'interface BOX.
- Choix physique au premier lancement parmi BOX_OR_HDMI_STICK, TELEVISION, OPERATOR_STB, PROJECTOR ou AUTOMATIC ; choix modifiable ensuite sans réinstallation ni perte de données.
- Plateforme logicielle indépendante : Android TV/Google TV certifié, AOSP non certifié, fork Fire OS, niveau opérateur, UNKNOWN. Fire TV non identifiée ; aucune promesse HOME.
- TDSystems K58DLJ12US : Realtek, Android 9 AOSP non certifié, lanceur Zeasn, services HDMI/AV/TNT/analogique rapportés par Imad ; la carte de 101 paquets ne doit pas être traitée comme preuve d'accès API tiers. Aucun paquet MediaTek, Homwee, Changhong, dangni ou dundas pour cette télévision.
- MiBox : Xiaomi TV Box S 3e génération Android 14/Google TV ; le problème HOME demeure distinct du rôle HOME déclaré.
- Projecteur : adaptateur extensible focus/autofocus, keystone manuel/auto, zoom, alignement, couleur du mur, mode jeu/faible latence, EDID, 3D, protection oculaire, batterie ; aucun accès optique promis sans API constructeur prouvée ; aucun projecteur réel testé.
- Live : moteur d'entrée physique pilotant le service public/OEM, moteur réseau décodant les flux IP ; jamais de décodage applicatif direct du signal HDMI/AV/TNT. Entrées dynamiques, noms natifs et noms CEC uniquement s'ils sont exposés. Session unique/propriétaire unique ; ACK de libération vérifiable avant plein écran, changement onglet, HOME et reprise ; dernière entrée/chaîne seulement après validation ; perte de signal/absence/débranchement = héros éditorial + badge, jamais aperçu noir.
- Héros Live fenêtré remplace le héros de l'accueil TV uniquement sur choix explicite ; les autres onglets gardent leur Hero éditorial films/séries/autres. Sur projecteur, Live uniquement si entrée réelle prouvée ; sur BOX, option complètement absente.
- Leanback reste facultatif dans le manifeste pour ne pas exclure AOSP non certifié ; un seul APK universel avec profils/modules internes ; queries package précises, jamais accès large aux applications.
- Mise à jour automatique intégrée, profil enfant, hors ligne, flou/transparence continus et budgets de performance mesurés sont des exigences transversales ajoutées à la file.
- Versions de bibliothèques vérifiées dans les dépôts officiels avant épinglage. Pas de contraintes Play Store/AAB ou pages mémoire 16 Ko importées sans pertinence concrète pour notre APK universel sideloadé ~4 Mo.

### Ordre de reprise révisé

0. Conserver les preuves D-pad START/END vertes, mais traiter le benchmark SwiftShader 96–97 % janky comme défaut de performance à diagnostiquer sans seuil relevé.
1. Terminer Lot A : tests complémentaires, persistance hôte de la sélection, changement de type sans perte de bibliothèque/historique, migration et expiration.
2. Lot A2 : contrat d'indice DisplayConnection/EDID sans classification abusive ; invalidation cache écran/entrée/audio ; politique UI PROVEN/ABSENT/UNKNOWN.
3. Lot B : écran diagnostic/bootstrap avant toute logique conditionnelle ; manifest queries précis ; Leanback facultatif.
4. Lot C BOX : MiBox, Live et menus physiques complètement absents ; héros éditorial ; HOME diagnostiqué séparément.
5. Lot D PROJECTEUR : ProjectorControlAdapter et fallbacks ; pas de validation matérielle avant appareil réel.
6. Lot E TV : discovery runtime, entrées/noms/CEC, menus accessibles, routage télécommande ; TDSystems Realtek uniquement.
7. Lot F Live : moteurs physique/réseau, session exclusive, libération prouvée, persistance et repli.
8. Lot G : héros Live d'accueil TV, héros éditorial des autres onglets et visibilité sémantique.
9. Lots transversaux : update in-app, profil enfant, offline, thème/typo, flou/transparence, cache et budgets.
10. Lot H : canevas 960×540 dp/safe areas mesurés, APK universel ≤ cible ~4 Mo, tests, captures, mesures et validation physique MiBox/TDSystems ; projecteur et Fire TV restent non prouvés jusqu'aux appareils réels.

### Défauts et états non résolus à conserver

- Benchmark SwiftShader : 96,35–97,25 % janky, latence D-pad élevée, percentiles GPU invalides ; aucune optimisation ne peut être dite réussie sur la seule compilation.
- Démarrage TV émulateur : 3,89–4,87 s dans ces deux runs ; mémoire TV PSS ~77,5–79,8 MB, RSS ~112,9–119,1 MB et SwapPss ~35–36,6 MB. Baseline émulateur uniquement.
- Les preuves de rail START/END et de restauration viewport existent ; les cinq placements TOP/BOTTOM/START/END/FLOATING ne sont pas tous validés par captures/parcours complets.
- Contrôles du panneau de personnalisation : tous les parcours interactifs de chaque curseur et champ n'ont pas encore leur preuve de test UI.
- Flou natif/fallback : intégration et probes API36 déjà documentés ; validation visuelle matérielle absente.
- Thème persistant nommé (enregistrer/renommer/dupliquer/restaurer) reste contrat côté hôte.
- Aucun APK universel final de distribution n'est prouvé ; l'APK mesuré ici est une démo TV non signée.
- MiBox physique : aucun essai réel du profil BOX, masquage Live et priorité HOME.
- TDSystems physique : la cible est identifiée, mais l'accès tiers réel aux menus, fonctions de télécommande, entrées exactes, CEC, TV Input Framework et preview Live reste à sonder.
- Projecteur : pas d'appareil réel, toutes capacités optiques inconnues.
- Fire TV : modèle/version Fire OS inconnus ; aucune compatibilité HOME promise.
- Live matériel HDMI/TNT : aucun accès tiers, aperçu, chaîne ou libération session n'est déclaré prouvé.
- Les 42 groupes de sources externes n'ont pas été audités individuellement ; la recherche profonde d'Imad est intégrée comme spécification de conception, les API OEM restant à démontrer sur les appareils.

### Gouvernance

PR #3 reste draft/non fusionnée. Main demeure `812255faeb2f6c3832fbbb051b122ea5e5fe00b2`. Pas de commit main, pas de force-push, pas de licence modifiée, pas d'achat, pas de seuil relevé, pas de test supprimé/affaibli, pas de validation physique inventée.


## Reprise Business — 1er janvier 2027 : Lot A, incrément stockage hôte

- Point de reprise confirmé sur GitHub : `f45dab7dd6504288416a4c9c737098f9a2189863`.
- Push `53122105842`, job `164499505085` ; pull_request `53122110289`, job `164499518701` : SUCCESS, étapes 1–13 vérifiées individuellement.
- PR #3 ouverte, draft, non fusionnée ; sa base réelle est `docs/engine-foundation-v1` (non modifiée). Main reste `812255faeb2f6c3832fbbb051b122ea5e5fe00b2`.
- Le SHA de reprise avait déjà ajouté les tests d'expiration et de conservation des observations du profil ; ils ne sont pas répétés ni affaiblis.
- Le nouvel incrément ajoute un format versionné de préférence physique (Kotlin pur), des tests de round-trip, de rejet des schémas inconnus et de changement non destructif du profil, ainsi qu'un stockage SharedPreferences privé dans chacun des deux hôtes de démonstration. Une sélection AUTOMATIC confirmée se distingue d'un premier lancement sans choix. Un format inconnu/corrompu est conservé sans écrasement.
- Le stockage est séparé des données de bibliothèque/historique. Il reste à brancher les deux contrôleurs UI, puis à prouver le parcours premier lancement/réglages/redémarrage et la conservation des données hôte en exécution. Le Lot A n'est pas déclaré terminé.
- La CI du nouvel incrément doit être vérifiée pour les deux événements du SHA exact avant toute suite. Aucune validation physique revendiquée.

### Validation exacte du premier incrément stockage

- SHA `7cfc71e1d064f216f3019573abf3e8256b0c726c` : push `53137033977` (job `164546122004`) et pull_request `53137038614` (job `164546135370`) SUCCESS ; étapes 1–13 vérifiées une par une.
- Artefacts compose-demo-evidence : push `18401301480` (30,514166 Mo, SHA-256 `aa707cad47ae0bdaee0446ec5a673fd33b683e7e0bb5e2aa5b9e95117a209f9e`), PR `18401570570` (30,508474 Mo, SHA-256 `3df312d926b3b819c01d8b12e92c76dfae7f136d576f5ebfa28f613f4fb371d1`). Tailles décimales (1 Mo = 1 000 000 octets). Pas encore d'audit du contenu des ZIP de ce SHA.
- Le stockage est compilé et les nouveaux tests JVM passent. Aucune mémoire de bibliothèque/historique réelle de l'application finale n'est prétendue validée.

### Incrément suivant : choix premier lancement et réglages

- Chacun des deux hôtes présente un dialogue de sélection explicite au premier lancement, puis un bouton dans Réglages pour modifier le choix. AUTOMATIC confirmé est persistant et ne transforme aucun indice en famille physique ; un schéma illisible reste intact.
- Probe additionnel des deux smokes : sélection BOX, redémarrage, modification PROJECTEUR, redémarrage, retour AUTOMATIC/UNKNOWN, redémarrage. Vérification du record effectivement écrit et de deux fichiers fixtures indépendants (bibliothèque et historique). Le probe ne vide pas les données de l'application et ne contourne pas l'UI.
- Le benchmark existant reste inchangé ; la mesure de démarrage à froid du processus intervient après le nouveau parcours d'onboarding, ce qui doit être signalé dans les comparaisons de startup.
- Le probe doit réussir en CI API35 et API36 avant toute validation de ce parcours. Les fixtures ne sont pas la bibliothèque réelle de l'application de distribution. Aucun essai physique n'est revendiqué.

### Résultat exact de l'incrément UI et correctif de visibilité TV

- SHA `9362f1b2bd413b73f855ad71916cdd0ffaa0092e` : push `53138698271` (job `164551317845`) et pull_request `53138704866` (job `164551337113`), tous deux FAILURE à l'étape 12. Étapes 1–11 et 13 vertes dans les deux événements.
- Assertion exacte : `Visible UI text not found: 'Type physique : Box ou clé HDMI'`. Compilation et probe mobile réussis. Le fichier `artifacts/physical-selection-proof.txt` de l'artefact push prouve les révisions 1/2/3, les trois redémarrages et la préservation des deux fixtures.
- Artefacts d'échec : push `18400929407` (27,026320 Mo ; SHA-256 `a070586cb5ea1ee508091a6e2ff9b3e0c77520ea8c139d3360f2811db450cd40`, ZIP téléchargé et empreinte vérifiée), PR `18401581937` (27,024559 Mo ; SHA-256 `cc02097a00802573e59d2964f9d299882ebd0795b0e7312c9151ec14891b4877`).
- La hiérarchie TV d'échec confirme que le panneau inférieur est coupé : en 1920×1080, seule son entête CONTRATS MOTEUR est visible au voisinage de y=944–992. Le bouton de choix n'est pas présent dans la zone accessible. Correctif : placer l'action du profil physique dans l'en-tête visible de l'onglet Réglages sur TV, sans changer le placement mobile ni le probe.
- Aucun test retiré/affaibli ; aucune modification des seuils. Attente du double résultat du SHA correctif avant de poursuivre.

### Jalon de persistance hôte validé — SHA 433ee39

- HEAD de code `433ee39de1ce1e78d404f0611d99569f1d564130` ; push `53140022421` job `164555427793` et pull_request `53140026092` job `164555438273` SUCCESS, étapes 1–13 vérifiées une par une.
- Artefacts téléchargés, empreintes vérifiées : push `18401758263` (30,273157 Mo, SHA-256 `9da68646e56178c4c5874a5eead0801162c7a4819a862ef5893002dcb4bc1366`) ; PR `18402572631` (30,352893 Mo, SHA-256 `150f9112b752fe202e141594c99251de9c93d8a1a4ec298050f364b73475084f`).
- Les quatre fichiers preuves mobile/TV (deux événements) contiennent : BOX confirmé au premier lancement, redémarrage, PROJECTOR dans réglages, redémarrage, AUTOMATIC dans réglages, redémarrage, révisions 1/2/3, AUTOMATIC effectif UNKNOWN, fixtures bibliothèque et historique préservées. Les probes ont utilisé des taps UI automatisés, pas un parcours D-pad de ce dialogue ; smoke D-pad historique vert séparément.
- APK TV release de démo non signé : 1,317099 Mo, SHA-256 push `fc722947043a99ad54dde854662c16f4680b0bedc3c7ed676350b835238165fc`, PR `36c70a3ea82c254660c73b8afdb1fda01de716ddd3c456256b0b3d27f672b8a0`. Pas l'APK universel final.
- Startup post-onboarding à froid du processus : mobile push 1 449 ms / PR 1 121 ms ; TV push 2 075,75 ms / PR 2 076,87 ms. Comparabilité limitée avec avant onboarding. PSS mobile push/PR 78 464/78 533 KB, RSS 200 608/200 380 KB ; TV PSS 92 969/92 937 KB, RSS 183 220/183 264 KB, SwapPss 441/442 KB. Émulateurs uniquement.
- Indépendance : engine-core 28 sources, engine-ui 17, demo-android 3, demo-tv 5 ; 0 finding.
- Benchmark SwiftShader : push 480 événements/166,9 s, 1 790 frames, 1 746 janky (97,54 %), p50/p90/p95 73/105/133 ms, haute latence 64 frames ; PR 480/162,2 s, 2 043 frames, 1 967 janky (96,28 %), p50/p90/p95 65/105/125 ms, haute latence 120 frames. Percentiles GPU invalides. Ces résultats restent très mauvais, sans verdict sur matériel réel.
- L'audit ultérieur des deux ZIP du SHA `7cfc71e` a confirmé 0 finding, APK TV démo 1,317099 Mo, benchmark push 98,23 % janky (1 723/1 754), PR 98,28 % (1 714/1 744), p95 150 ms dans les deux et percentiles GPU invalides. Startup mobile 2 575/2 422 ms, TV 5 118,47/5 641,20 ms.

### Fin du Lot A — matrice et fixtures (incrément à valider)

- Contrat Kotlin `DeviceCapabilityUiPolicy` : disponibilité uniquement selon preuve effective et pertinence ; demande pertinente sans preuve = explication ; fonction non pertinente masquée. Live reste caché sur BOX/UNKNOWN, et sur les profils pertinents tant qu'aucune source réellement utilisable n'est validée par l'hôte. Aucun adaptateur OEM ajouté.
- Tests JVM : matrice des statuts, expiration, non-pertinence des entrées BOX/UNKNOWN, projecteur sans tuner par défaut, Live strict ; fixtures synthétiques TDSystems et Xiaomi conformes aux informations de projet, projecteur générique et Fire TV non identifiée conservés sans preuve de capacité.
- Tous les modèles de fixture sont exclusivement dans les tests, jamais des profils matériels auto-détectés. Pas de classification par fabricant ni de validation matérielle. Ce commit attend sa double CI avant déclaration de clôture du Lot A côté moteur/démos et reprise A2 (signaux et invalidation).

### Lot A clôturé pour le moteur et les démonstrateurs — SHA 5952a21

- HEAD `5952a2136f15de9f43eb7250dace3851e7d7f3c3` : push `53141690467` job `164560690332`, pull_request `53141695134` job `164560705405` SUCCESS ; étapes 1–13 vérifiées individuellement. Les 8 tests de matrice/fixtures sont intégrés aux tests JVM de l'étape 9.
- ZIP téléchargés et SHA-256 vérifiés : push `18403671944` (30,201105 Mo, `8d7c4e34559b178ad4bcc4058369c8f987a27bec07c7980fd31a1ddb6789669e`), PR `18402148733` (30,289495 Mo, `10806719cfc294140a0de7e82ad644913f41edbbd3f5a9107ac7fb2f335c7623`). Les quatre preuves de persistance mobile/TV restent identiques : révisions 1/2/3, AUTOMATIC effectif UNKNOWN, fixtures bibliothèque/historique préservées.
- APK TV release de démo non signé 1,317099 Mo, SHA-256 push `781b976a9c5419cedc504a854fc3388e7eb19a0b5a3387a1b1e88fb1fb6fee66`, PR `e883cee7beac4465b546a8fb420a96ed68e128bd4a14dbf944a60ba93e2db553`. Toujours pas l'APK universel final.
- Indépendance : engine-core 31 sources, engine-ui 17, demo-android 3, demo-tv 5 ; 0 finding.
- Startup post-onboarding mobile push/PR 1 520/1 467 ms, TV 2 850,38/2 181,27 ms. PSS/RSS mobile 78 363/200 216 KB (push), 78 323/200 308 KB (PR) ; TV 94 608/183 084 KB, SwapPss 439 KB (push), 92 618/182 948 KB, SwapPss 444 KB (PR).
- Benchmark SwiftShader : push 480 événements/171,7 s, 1 671 frames, 1 668 janky (99,82 %), p50/p90/p95 97/150/150 ms, 3 frames haute latence ; PR 480/166,7 s, 1 832 frames, 1 794 janky (97,93 %), p50/p90/p95 69/109/133 ms, 61 frames haute latence. Percentiles GPU invalides. Défaut très grave et toujours ouvert ; émulateur logiciel uniquement.
- Limites : la migration de données réelles de l'application finale, le D-pad du dialogue de premier lancement (probe par taps automatisés), les actions matérielles et les capacités OEM ne sont pas prouvés. Le Lot A est clôturé pour les contrats et démonstrateurs, pas pour le produit final sur les appareils.

### Lot A2 — signaux publics et cache générationnel (incrément à valider)

- Contrats Kotlin `DisplayConnectionHint`, `DeviceSignalProvenance`, `CapabilityObservationCache` : topologie et digest EDID facultatif ne classent jamais une famille physique exacte. CDD/Leanback n'établit pas à lui seul la certification ; TIF limite sa preuve aux fonctions exposées ; CEC/paquet ne confèrent pas d'accès.
- Cache dynamique de session : invalidation globale conservatrice sur DISPLAY/TV_INPUT/AUDIO_OUTPUT ; déduplication par séquence de domaine, tickets liés à la génération et à la dernière requête, rejet des complétions tardives ou étrangères, expiration des observations. Le choix utilisateur persistant reste séparé.
- Hôtes Android/API24+ : `DisplayManager.DisplayListener`, `AudioDeviceCallback`, `TvInputManager.TvInputCallback` enregistrés et désenregistrés dans le cycle d'activité ; services manquants/accès refusés n'établissent aucune capacité. Lecture `Display.getDeviceProductInfo()` et connexion à partir d'API31, sinon UNKNOWN ; aucun EDID fabriqué, aucun identifiant sensible journalisé. Références officielles : https://developer.android.com/reference/android/hardware/display/DisplayManager.DisplayListener ; https://developer.android.com/reference/android/hardware/display/DeviceProductInfo ; https://developer.android.com/reference/android/media/AudioDeviceCallback ; https://developer.android.com/reference/android/media/tv/TvInputManager.TvInputCallback .
- Sept nouveaux tests JVM (topologie/provenance, invalidation/déduplication, tickets et expiration). Probe runtime enrichi : enregistrement écran/audio et journal d'état TIF, lecture de signaux écran. Les tests de hotplug utilisent des événements synthétiques ; aucune preuve de changement physique réelle.
- Aucun nouveau SDK externe, aucune permission nouvelle, aucun accès OEM supposé, aucune modification de licence, seuil ou test existant. Double CI du SHA exact attendue avant Lot B (diagnostic/bootstrap).

### Lot A2 clôturé pour contrats et démonstrateurs — SHA bbaf78a

- HEAD `bbaf78ad4ef4e1fd170737a4dc9b8465f6071b5b` : push `53143783872` job `164567241869`, pull_request `53143787889` job `164567254201` SUCCESS ; étapes 1–13 vérifiées une par une.
- ZIP téléchargés et SHA-256 vérifiés : push `18403368844` (30,252184 Mo, `e39af31588e124642ec9933fee00f4abe5f96426da312dccad2136ebc2493038`), PR `18404112126` (30,262054 Mo, `1dd6209ca5d6621809064044347378163634aa37a5019141edb811bc679bbc0d`).
- Preuves : mobile API35, display=true/audio=true/tv_input=false, connexion écran UNKNOWN ; TV API36, display=true/audio=true/tv_input=true, connexion écran INTEGRATED. Dans les deux cas, famille physique détectée UNKNOWN ; observation initiale audio produit `topology_invalidated domain=AUDIO_OUTPUT;generation=1`. Une notification initiale audio n'est pas un test de débranchement/rebranchement physique. Les quatre probes de persistance et conservation des fixtures passent.
- Indépendance : engine-core 35 sources, engine-ui 17, demo-android 4, demo-tv 6 ; 0 finding.
- APK TV release de démo 1,333483 Mo, SHA-256 push `89191c7c296dd276144b22673a8a9960884fc10de58e31a98535e449818271bc`, PR `4e6900c81867e70d29eb86b771399db934c3c199e1b3b769bb33b4640008c557` ; APK non signé de démo, pas l'universel final.
- Startup post-onboarding mobile push/PR 1 917/1 546 ms, TV 3 098,82/2 239,16 ms. PSS/RSS mobile 78 976/202 568 KB (push) et 79 232/202 880 KB (PR) ; TV 91 953/185 548 KB, SwapPss 452 KB (push) et 93 640/185 436 KB, SwapPss 444 KB (PR).
- Benchmark SwiftShader : push 480 événements/178,8 s, 1 570 frames dont 1 569 janky (99,94 %), p50/p90/p95 105/150/150 ms, 1 frame haute latence ; PR 480/173,6 s, 1 676 frames dont 1 668 janky (99,52 %), p50/p90/p95 93/150/150 ms, 9 frames haute latence. Percentiles GPU invalides. Aucun gain de performance revendiqué ; défaut à traiter.
- Reste à tester le hotplug physique, les topologies réelles, les callbacks TV input et les permissions OEM réelles. Aucun EDID supposé.

### Lot B — diagnostic et bootstrap (incrément à valider)

- Contrats `DeviceDiagnosticReport`, `DeviceBootstrapGate` : jeton de révision/génération/observation ; aucun menu spécifique autorisé avant diagnostic préparé et confirmé. Une ancienne génération ou confirmation d'une ancienne révision ne peut ouvrir une option.
- Hôtes : diagnostic au premier choix physique et à chaque changement, confirmation persistée séparément ; au redémarrage, nouvelle collecte avant activation de la gate pour une révision déjà confirmée. Diagnostic détaillé accessible en Réglages. Menus OEM UNKNOWN, TIF énuméré sans présumer accès/lecture, HOME rôle/résolution séparés de livraison/priorité qui restent UNKNOWN. Aucun changement de rôle ni interception.
- Manifest : seule requête d'intent HOME ciblée, sans inventaire général, aucune nouvelle permission, Leanback facultatif pour TV. Aucun paquet constructeur ajouté faute de vérification indépendante des intégrations. Références publiques : https://developer.android.com/reference/android/app/role/RoleManager ; https://developer.android.com/training/package-visibility/declaring ; https://developer.android.com/reference/android/media/tv/TvInputManager .
- Quatre tests JVM complémentaires et probe UI enrichi : ordre préparation/présentation/confirmation, nouvelle révision, réouverture depuis réglages et preuve persistée. Les futurs menus C à G devront employer les décisions de la gate. Les preuves UI restent sur émulateur et par taps automatisés.
- CI du SHA exact attendue avant Lot C. Aucun test retiré/affaibli, aucun seuil relevé, aucun achat, aucune modification de licence, aucun commit main, aucune fusion PR.
