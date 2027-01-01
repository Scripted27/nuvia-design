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

### Intégration du rapport Gemini/Lumo — statut des affirmations

Le corps du rapport a été lu par Lumo, mais ses 42 groupes de sources repliés n'ont pas été audités individuellement. Les corrections spécifiques d'appareils ci-dessous sont donc conservées comme données de projet transmises par Imad/Lumo, pas comme validation indépendante de chaque service fournisseur.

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
