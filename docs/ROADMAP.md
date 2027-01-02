# Feuille de route V1

L'ordre ci-dessous privilégie les frontières vérifiables et la preuve d'indépendance avant l'ajout massif de fonctionnalités.

## Phase 0 — Contrats et gouvernance (en cours)

- [x] Dépôt indépendant créé.
- [x] Issue de suivi créée.
- [x] Direction Kotlin + Compose / Compose TV documentée.
- [x] Frontières moteur / application cliente documentées.
- [ ] Confirmer la licence du projet.
- [ ] Définir la matrice Kotlin / JDK / Gradle / AGP / Compose / TV.
- [ ] Établir la convention de packages, API publiques et versionnement.

**Sortie attendue :** contrats validés et choix d'outils reproductibles.

## Phase 1 — Socle minimal compilable

- [ ] Projet Gradle Kotlin DSL reproductible.
- [ ] Module core sans dépendance Android UI.
- [ ] Module tokens avec dimensions, espacements, formes et motion tokens.
- [ ] Module theme avec palette claire/sombre et surcharge cliente.
- [ ] Tests unitaires des contrats.
- [ ] CI gratuite sur GitHub Actions, sans secret ni service payant requis.

**Sortie attendue :** build propre et tests verts sur une installation neuve.

## Phase 2 — Premier rendu réutilisable

- [ ] Composants de base : texte, bouton, carte, onglet, rangée, grille.
- [ ] Adaptateur Compose Android.
- [ ] Adaptateur Compose for TV.
- [ ] États focus/selected/pressed/disabled/loading.
- [ ] Démo indépendante de Nuvia.
- [ ] Tests de rendu et de sémantique.

**Sortie attendue :** la démo assemble plusieurs écrans uniquement avec les API du moteur.

## Phase 3 — Navigation instantanée et préchargement

- [ ] Politique de sélection au focus TV, sans OK.
- [ ] Politique tactile mobile par défaut.
- [ ] Restauration du focus et du scroll par onglet.
- [ ] Contrat de chargeur client et états loading/ready/empty/error/offline.
- [ ] Préchargement des métadonnées des onglets adjacents.
- [ ] Préchargement d'images à la taille cible.
- [ ] Annulation, déduplication, cache borné et éviction.
- [ ] Tests de course et de changement rapide d'onglet.

**Sortie attendue :** transitions logiques immédiates, sans rendre toutes les pages simultanément.

## Phase 4 — Personnalisation et robustesse

- [ ] Préférences persistantes et versionnées.
- [ ] Éditeur de profils de thème.
- [ ] Icônes, typographie et tailles configurables.
- [ ] Animations configurables et réduction du mouvement.
- [ ] Accessibilité et contrastes.
- [ ] Effets avancés avec repli léger.

## Phase 5 — Validation matériel et publication

- [ ] Harness Android TV 1,5 Go / Low-RAM.
- [ ] Harness TV standard et haute résolution.
- [ ] Harness Android Mobile.
- [ ] Mesures Release : mémoire PSS/RSS, démarrage, frames janky, latence de changement d'onglet, coût du cache.
- [ ] Tests de non-régression multi-résolutions.
- [ ] Audit des licences transitives.
- [ ] Documentation d'intégration et premier artefact AAR si nécessaire.

## Critères de qualité transversaux

- Pas de commit direct sur main.
- Chaque PR contient un périmètre limité, les tests exécutés et les limites connues.
- CI verte et revue avant fusion.
- Pas de désactivation ou d'affaiblissement d'un test pour obtenir artificiellement le vert.
- Pas de seuil de performance inventé : les budgets sont établis à partir d'une baseline reproductible.
- Le moteur ne doit pas dépendre de Nuvia ; la démo doit rester autonome.
- Toute fonctionnalité facultative doit pouvoir être omise par une application cliente.


## File d'attente transversale — compatibilité launcher et sources TV

Cette file s'ajoute aux phases existantes ; elle ne remplace ni les preuves UI/D-pad déjà en cours, ni les validations matérielles. Les nouveaux contrats restent dans les modules existants tant qu'une frontière testable ne justifie pas un module interne supplémentaire.

1. **Profil de capacités immuable** — définir les états `SUPPORTED / UNAVAILABLE / UNKNOWN`, provenance, portée, classification de plateforme et surcharge manuelle versionnée. Ajouter tests unitaires garantissant qu'une capacité inconnue n'active rien et qu'une surcharge ne détruit pas la preuve détectée.
2. **Diagnostic au premier lancement** — afficher plateforme, version/build, capacités prouvées/absentes/inconnues, preuves et anomalies HOME avant d'exécuter la logique TV. Détection paquet en présélection seulement ; sélection du type d'entrée physique par l'utilisateur.
3. **Matrice TV confirmée** — TDSystems K58DLJ12US Realtek/Android 9 AOSP/Zeasn ; Xiaomi TV Box S 3e génération Android 14/Google TV avec test HOME dédié ; Fire TV reste inconnue jusqu'à identification. Ne pas importer les paquets d'autres constructeurs.
4. **Contrats Live facultatifs** — séparer entrées HDMI/AV, tuners TNT/analogiques et flux réseau ; formaliser un propriétaire unique et un bail/session exclusif avec accusé de libération vérifiable sur plein écran, changement d'onglet, HOME, pause/arrêt et reprise. L'implémentation lecteur et les services fournisseurs restent dans l'application hôte.
5. **Visibilité UI conditionnelle** — masquer totalement Live tant qu'aucune source n'est réellement validée ; tester les cas zéro source, source inconnue, source déclarée mais non ouvrable et source disponible.
6. **Canevas et zones de sécurité** — introduire le canevas logique 960 × 540 dp et des tokens de marges de sécurité ; établir les valeurs par captures et mesures d'insets/overscan sur chaque cible.
7. **Budget APK et dépendances** — mesurer l'APK universel complet contre la cible d'environ 4 Mo ; n'ajouter aucune dépendance non vérifiée dans son dépôt officiel. N'appliquer les contraintes AAB/Play ou 16 Ko que si le canal de distribution ou une bibliothèque native les rend pertinentes.
8. **Validation matérielle** — Xiaomi physique selon `docs/MIBOX-VALIDATION.md` ; TDSystems seulement avec les services Realtek réellement disponibles et autorisés ; Fire TV après identification. Séparer toujours émulateur SwiftShader, AOSP physique et appareil certifié.

**Critères de sortie :** aucun `UNKNOWN` ne rend une fonction visible ; aucune session Live concurrente ; preuve de libération avant chaque transition ; aucun paquet fournisseur non confirmé ; aucune modification de composant système ; un seul APK ; tests et seuils existants inchangés.


## File de livraison — profils TV / box / projecteur et Live

Ce lot est une exigence de conception à livrer, pas une simple piste. Il s'ajoute à la file compatibilité TV précédente. Il ne modifie pas l'ordre des preuves UI/D-pad déjà en cours et ne crée pas de nouveau module Gradle avant d'avoir des contrats et tests qui justifient cette frontière.

### Lot A — Profil appareil et choix utilisateur (premier incrément code)

- [x] Dans `engine-core`, contrats Kotlin purs initiaux : `PhysicalDeviceKind`, `PhysicalDeviceSelection` (AUTOMATIC/BOX_OR_HDMI_STICK/TELEVISION/OPERATOR_STB/PROJECTOR), `PhysicalDeviceDetection`, classification de plateforme, provenance et portée, profil immuable/versionné. L'état détecté exact reste UNKNOWN sans preuve fournisseur ou essai physique.
- [x] Persistance hôte du choix premier lancement/réglages dans les deux démos, format versionné et schéma inconnu conservé ; preuves API35/API36 de trois révisions et préservation de fixtures bibliothèque/historique. La migration des données réelles de l'application finale reste non prouvée. Le mode AUTOMATIC ne convertit pas un indice en type exact.
- [x] Tests JVM initiaux : UNKNOWN ne choisit aucun type ; les indices package/API ne prouvent pas la famille physique ; choix utilisateur versionné séparément ; effacement du choix revient à la détection sans la détruire.
- [x] Tests JVM complémentaires : expiration d'un choix explicite sans effacer la preuve détectée ; changement/effacement de sélection sans perte de plateforme ni de capacités détectées.
- [x] Contrat Kotlin et tests de matrice UI PROVEN/ABSENT/UNKNOWN selon pertinence sémantique, expiration, masquage Live BOX/UNKNOWN et source utilisable validée (double CI du SHA 5952a21 validée).
- [x] Profils fixtures synthétiques JVM : TDSystems K58DLJ12US (Realtek / Android 9 AOSP non certifié / Zeasn), Xiaomi TV Box S 3e gen (Android 14 / Google TV), projecteur générique sans capacités supposées, Fire TV non identifiée. Aucune preuve physique (double CI du SHA 5952a21 validée).

### Lot B — Diagnostic et bootstrap

- [x] Diagnostic local et gate de bootstrap : type choisi/effectif, plateforme, preuves/UNKNOWN, version/build, HOME, entrées énumérées sans autorisation supposée, menus OEM UNKNOWN. Confirmation versionnée et diagnostic accessible dans Réglages (double CI à confirmer).
- [x] Manifest `<queries>` limité à ACTION_MAIN/CATEGORY_HOME pour la résolution HOME ; Leanback facultatif. Aucun paquet OEM non vérifié, aucune exploration générale. Les futurs indices de paquet sont présélection seulement (double CI à confirmer).
- [x] Tests JVM du gate (préparation/confirmation exacte, invalidation, Live masqué sans preuve) et probe UI d'ordre/confirmation persistante ; permissions ou services manquants = UNKNOWN/UNAVAILABLE (double CI à confirmer).

### Lot C — BOX

- [ ] Profil BOX : pas d'entrées physiques ; option, item et raccourci Live entièrement absents (pas grisés) ; aucune option TNT/HDMI/AV.
- [ ] Héros éditorial classique ; diagnostic HOME MiBox distinguant rôle HOME et réception/priorité réelle de la touche.
- [ ] Tests UI de non-présence des options Live et TV input sur box.

### Lot D — PROJECTEUR

- [ ] Contrat extensible `ProjectorControlAdapter` avec capacités indépendantes : focus/autofocus, keystone manuel/auto, zoom, alignement, couleur du mur, mode jeu/faible latence, EDID, 3D, protection oculaire, batterie.
- [ ] Adapter par constructeur uniquement après vérification API/intent/documentation du modèle ; repli vers réglages Android publics si accès direct non prouvé ; action optique masquée si ni API ni réglage accessible.
- [ ] Projecteur Live seulement si entrée réelle prouvée ; aucun réglage TNT par défaut.
- [ ] Tests unitaires de capacité facultative, d'adaptateur absent, d'erreur OEM et de fallback. Pas de validation matérielle projecteur avant essai réel.

### Lot E — TELEVISION

- [ ] Découverte runtime des entrées via TV Input Framework accessible et/ou adaptateur OEM autorisé ; conserver IDs, noms natifs, types déclarés, disponibilité, signal, CEC si réellement exposé ; modèle extensible sans liste codée en dur.
- [ ] Menus TV : registry d'actions de télécommande et raccourcis vers menus système/OEM uniquement accessibles ; routage de touches explicite, sans interception de touches réservées.
- [ ] Adaptateur TDSystems strictement Realtek : services HDMI/AV/TNT/analogique confirmés ; HDMI-CEC/noms CEC et autres entrées seulement si renvoyés par le firmware/API ; aucun paquet MediaTek/Homwee/Changhong.
- [ ] Tests avec fausses sources TV : HDMI, tuner, AV, VGA et types inconnus sont affichés par données reçues, pas par enum figée ; CEC absent reste absent ; touche non mappée transmise.

### Lot F — Lecteur Live double moteur et session

- [ ] Interface de lecture physique pilotant le service TV public/OEM ; ne pas décoder soi-même HDMI/AV/TNT.
- [ ] Interface réseau séparée qui décode les flux réseau ; contrat de présentation commun sans confondre les moteurs.
- [ ] Session exclusive, propriétaire unique, ACK de libération vérifiable avant plein écran, changement onglet, HOME, pause/arrêt et reprise ; gestion génération/timeout sans démarrage concurrent.
- [ ] Persister uniquement dernière entrée/chaîne validées ; restaurer au démarrage ; absence/débranchement/sans signal/non autorisé => héros éditorial + badge ; jamais de capture noire comme aperçu.
- [ ] Tests de concurrence, cycle de vie, restauration, perte de signal, libération, absence de surface et absence de source.

### Lot G — Héros, menus et visibilité

- [ ] Accueil TV : héros Live en fenêtre à la place du héros éditorial, uniquement sur choix explicite et source valide ; bascule de retour éditorial.
- [ ] Autres onglets : héros éditorial adapté à films/séries/autres catégories, sans être remplacé par Live.
- [ ] BOX : Live absent de toute l'interface ; PROJECTEUR : Live uniquement si entrée réelle prouvée ; TV : option de réglages seulement si source réelle exploitable.
- [ ] UI sans entrée / UNKNOWN / débranchée / sans signal / autorisation refusée ; aucun écran noir ni contrôle grisé trompeur.

### Lot H — Géométrie, validation et distribution

- [ ] Canevas 960×540 dp et safe-area tokens, avec mesures/insets/overscan sur chaque appareil ; ne pas inventer les marges.
- [ ] Compilation/tests unitaires et UI ; APK universel unique ; taille mesurée sur APK complet, cible ~4 Mo ; aucune APK par constructeur.
- [ ] Preuves distinctes : tests JVM, tests Android/émulateur (API, renderer et logs), APK/artefact avec taille+SHA-256, appareil physique (modèle/build, capture, log et mesures).
- [ ] MiBox physique : BOX, options Live totalement absentes, comportement HOME ; TDSystems physique : TV, menus/remote, entrées et aperçu Live si l'API Realtek le permet ; projecteur : aucune validation revendiquée avant modèle réel.
- [ ] Les mesures SwiftShader ne sont jamais présentées comme performances GPU matérielles.

**Ordre de réalisation :** A → B → C → D → E → F → G → H, en conservant la validation D-pad et les autres lots en cours. Les lots C/D/E sont des profils et adaptateurs conditionnels dans le même APK universel. Aucun commit sur `main`, aucune fusion sans accord, aucun test supprimé/affaibli ou seuil relevé.


### Lot A2 — Signaux publics, cache et règles UI (à réaliser après stabilisation du contrat physique)

- [x] Modèle Kotlin de signal de connexion écran : INTEGRATED / DIRECT / TRANSITIVE / UNKNOWN, nom et digest EDID facultatifs ; lecture Android de DeviceProductInfo API31+ si disponible, sinon UNKNOWN. Signal indicatif, jamais classification physique (double CI bbaf78a validée).
- [x] Contrat Kotlin de provenance et de limite de preuve distinct pour CDD/Leanback, connexion/nom/EDID écran, TV Input Framework, CEC et indices package (double CI bbaf78a validée).
- [x] Cache JVM générationnel avec invalidation globale et rejet des résultats obsolètes ; listeners publics Android hôtes pour écran, entrée TV et sortie audio. Enregistrement et lecture de signaux testés par le probe, hotplug physique non prouvé (double CI bbaf78a validée).
- [x] Politique UI à trois états validée par les tests JVM du Lot A (SHA 5952a21), branchement effectif aux futurs menus lors des lots C à G. BOX masque toujours Live.
- [x] Tests JVM d'événements d'invalidation, de déduplication, d'expiration et de rejet des résultats tardifs. Vérification réelle de hotplug à faire sur matériel (double CI bbaf78a validée).

### Lots transversaux à réintégrer dans la planification globale

- [ ] Mise à jour intégrée à l'application, avec vérification version/canal, intégrité cryptographique et flux d'installation Android autorisé, sans dépendance Play Store obligatoire.
- [ ] Profil enfant contrôlé par l'application hôte, restrictions vérifiables et tests de contournement ; stockage/persistance hors engine-core.
- [ ] Mode hors ligne : navigation et données locales restent utilisables ; réseau indisponible n'empêche pas l'accueil local.
- [ ] Réglages continus flou/transparence, fallback opaque explicite lorsque le flou n'est pas réellement disponible.
- [ ] Budgets de performance mesurés par appareil et renderer : startup, PSS/RSS, jank/frame time, latence D-pad, préchargement/cache et décodage. Séparer SwiftShader des appareils physiques.
- [ ] APK universel complet mesuré contre la cible d'environ 4 Mo ; les artefacts actuels sont des démos et ne prouvent pas encore cette cible de distribution.

