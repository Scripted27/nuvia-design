# Architecture du moteur universel

## 1. Mission et périmètre

Nuvia Design Engine fournit des primitives d'interface et des comportements transposables à plusieurs applications Android. Il ne fournit pas le métier de ces applications.

Il doit permettre à une application cliente de composer son interface à partir de tokens, thèmes, composants, règles de disposition, navigation, animations et préférences, sans que le moteur connaisse le domaine fonctionnel du client.

### Hors périmètre du moteur

- Écrans, activités, fragments ou ressources propres à Nuvia ou à une autre application.
- Règles métier (catalogue, lecture vidéo, comptes, recommandations, sources TV, etc.).
- Accès direct à un backend spécifique ou à un fournisseur de contenu.
- Contrôle des fonctions système protégées que l'application n'a pas le droit d'exécuter.
- Chargement arbitraire de code natif ou de plugins non approuvés à l'exécution en V1.

## 2. Principes structurants

1. Dépendances vers l'intérieur : les contrats centraux ne dépendent ni d'Android UI, ni d'une application cliente.
2. Pas de fuite métier : aucune référence aux packages, ressources, écrans ou modèles métier d'une application consommatrice.
3. Composition par capacités : les clients n'intègrent que les modules nécessaires.
4. Personnalisation déclarative : les applications fournissent une configuration typée ; le moteur applique les tokens et composants.
5. Dégradation élégante : un effet coûteux ou indisponible possède une solution de repli.
6. Mesure avant optimisation : les budgets mémoire, temps de transition et performances sont mesurés en Release.
7. Compatibilité explicite : chaque module documente minSdk, dépendances et plateformes supportées.
8. Pas de promesse universelle non testée : universel signifie architecture indépendante et contrats portables, pas fonctionnement garanti sur tout appareil.

## 3. Couches proposées

    Applications clientes (Nuvia, démo indépendante, futures apps)
                         |
               API d'intégration cliente
                         |
          Adaptateurs de plateforme Android / TV
                         |
       UI Compose Android       UI Compose for TV
                         |
      Tokens / thèmes / composants / layout / animation
                         |
       Navigation / focus / état / préchargement / cache
                         |
              Contrats Kotlin purs

Le schéma décrit les dépendances logiques. Il ne préjuge pas du découpage Gradle final : les modules ne seront séparés que si cela apporte une frontière testable ou une dépendance optionnelle réelle.

## 4. Modules candidats

| Module logique | Responsabilité | Dépendances interdites |
|---|---|---|
| engine-core | contrats communs, capacités, résultats, diagnostics | Android UI, app cliente |
| engine-tokens | dimensions, espacements, formes, élévations, motion tokens | écrans clients |
| engine-theme | palettes, typographie, thèmes et surcharge utilisateur | règles métier |
| engine-components | composants réutilisables et états visuels | navigation métier |
| engine-layout | grilles, rangées, colonnes et adaptations de fenêtre | ressources client |
| engine-animation | transitions et motion spec configurables | effets obligatoires coûteux |
| engine-navigation | contrat d'onglets, état de navigation et politique par plateforme | destination métier codée en dur |
| engine-focus-tv | focus, D-pad, retour et contrats de télécommande | hypothèses tactiles |
| engine-prefetch | politique de préchargement, priorités, annulation et budgets | API de fournisseur spécifique |
| engine-preferences | persistance des préférences moteur | stockage métier client |
| engine-accessibility | sémantique, contraste, tailles et réduction des animations | neutralisation de l'accessibilité système |
| platform-android | intégration Compose et APIs Android communes | domaine Nuvia |
| platform-tv | intégration Compose for TV et interactions TV | domaine Nuvia |
| demo-app | application indépendante servant de harness d'intégration | code/ressources Nuvia |

Les noms sont provisoires. Ne pas créer un module Gradle pour chaque ligne avant d'avoir validé les contrats et les dépendances réelles.

## 5. Contrats graphiques

- Les valeurs visuelles viennent de tokens typés et d'un thème résolu.
- Les composants ne contiennent pas de valeurs arbitraires dispersées ; les valeurs par défaut résident dans les tokens.
- Les applications peuvent fournir une extension de thème sans modifier le moteur.
- Les unités et leur signification sont explicites : dp pour les dimensions UI, sp pour la typographie.
- Les préférences utilisateur sont validées, versionnées et migrables.
- Une réinitialisation peut cibler une catégorie ou un profil, sans effacer les autres préférences.

## 6. Navigation TV et mobile

### TV

- Le focus D-pad est un événement de navigation de premier ordre.
- Par défaut, le focus d'un onglet peut sélectionner cet onglet et afficher son contenu sans pression sur OK.
- OK reste réservé à l'activation d'une action ou d'un élément de contenu.
- La politique est configurable par application et par composant : focus-select, activate-only ou hybrid.
- Le focus doit rester visible, déterministe et restauré après retour d'une fiche.
- Les transitions ne doivent pas retarder la mise à jour logique du contenu ; l'animation est annulable et peut être réduite ou désactivée.

### Mobile

- Le toucher sélectionne les onglets par défaut.
- Les gestes sont facultatifs et déclarés par le client.
- Le comportement TV ne doit pas être imposé au mobile.

## 7. Préchargement prédictif

Le moteur fournit une politique et des contrats, pas un fournisseur de données universel.

L'application cliente fournit des chargeurs typés pour ses données. Le moteur orchestre leur priorité, leur annulation et leur cache.

Principes V1 :
- Précharger d'abord les métadonnées légères des destinations adjacentes ou probables.
- Précharger les images à la taille réellement affichée, avec limite de concurrence.
- Ne pas composer/rendre toutes les pages en arrière-plan pour simuler l'instantanéité.
- Garder l'écran actif et un petit voisinage ; le nombre dépend du budget mémoire.
- Annuler ou déprioriser les requêtes devenues inutiles.
- Éviter les doublons via des clés stables et des requêtes dédupliquées.
- Utiliser un cache borné (taille/poids et durée), avec éviction et invalidation explicites.
- En mode Low-RAM, réduire le voisinage, la résolution des images et la concurrence.
- Afficher immédiatement un état utilisable (contenu en cache, squelette léger ou état vide) sans bloquer le focus.

Le préchargement n'est jamais une garantie que tout contenu réseau sera prêt instantanément : le contrat doit exposer les états loading, ready, empty, error et offline.

## 8. Profils de ressources

Les profils LIGHT / STANDARD / PREMIUM sont des politiques adaptatives, pas des classes basées uniquement sur la RAM déclarée.

Le moteur doit prendre en compte au minimum :
- ActivityManager.isLowRamDevice() et mémoire disponible observée ;
- taille des surfaces et densité ;
- capacité graphique et coût des effets ;
- pression mémoire et événements système ;
- préférences d'accessibilité.

Chaque profil peut limiter les images en cache, la concurrence, les pages préparées et les effets. Les seuils chiffrés seront fixés après mesures, pas inventés au stade de l'architecture.

## 9. Compatibilité et distribution

- Kotlin est le langage principal.
- Jetpack Compose est la base UI Android.
- Compose for TV est utilisé pour les composants et interactions spécifiques TV ; éviter de mélanger sans nécessité les systèmes de thème Material mobile et TV.
- Les dépendances sont publiques, gratuites et auditées ; aucune souscription ou service propriétaire n'est obligatoire pour compiler, tester et distribuer le moteur.
- La publication éventuelle d'artefacts AAR est séparée de la compilation locale ; un dépôt Maven payant n'est pas une exigence.
- Le moteur relève de la [licence propriétaire](../LICENSE). Les [notices tierces](../NOTICE) accompagnent le dépôt.

## 10. Stratégie de validation

La preuve d'indépendance est une application demo-app distincte qui consomme le moteur sans importer aucun package, ressource ou règle métier Nuvia.

Les tests couvrent :
- contrats et valeurs de tokens ;
- rendu et états des composants ;
- navigation clavier/D-pad et tactile ;
- sélection d'onglet au focus ;
- restauration du focus et du scroll ;
- annulation, déduplication et limites du préchargement ;
- cache, invalidation et éviction ;
- accessibilité et réduction des animations ;
- consommation mémoire et temps de transition en build Release.

Le résultat d'un test est associé au commit, à l'API, à la résolution, au profil matériel et à la version des outils.


## 11. Profils de capacités et compatibilité des plateformes TV

### 11.1 Profil immuable et preuves explicites

L'application hôte construit un instantané immuable `DeviceCapabilityProfile`. Le moteur UI ne détecte pas lui-même des capacités au hasard et ne déduit jamais une fonction d'un nom commercial, d'un fabricant, d'une version Android ou de la simple présence d'un paquet.

Chaque capacité possède au minimum :
- un état `SUPPORTED`, `UNAVAILABLE` ou `UNKNOWN` ;
- une preuve/provenance (sonde exécutée, API système, déclaration fournisseur confirmée, test réel, sélection utilisateur ou surcharge manuelle) ;
- la portée et la date de validité de cette preuve ;
- éventuellement une référence à l'appareil/build sur lequel elle a été observée.

Le profil exposé aux composants est immuable. Une surcharge manuelle validée produit un nouvel instantané versionné, conserve la valeur détectée et la raison de la surcharge, et peut être réinitialisée. Une capacité `UNKNOWN` n'active aucune fonctionnalité facultative.

La classification de plateforme distingue `ANDROID_TV_CERTIFIED`, `AOSP_NON_CERTIFIED`, `FIRE_OS`, `OPERATOR_TV` et `UNKNOWN`. La présence de Leanback, d'un lanceur ou d'un paquet tiers ne prouve pas à elle seule une certification. Si les signaux fiables sont insuffisants, le résultat reste inconnu et peut être confirmé par l'utilisateur.

### 11.2 Compatibilité TV et preuves propres aux appareils

Les profils de référence transmis par le propriétaire du projet sont des données de projet à conserver, sans extrapolation vers d'autres références :
- TDSystems K58DLJ12US : Realtek, Android 9 AOSP non certifié, lanceur Zeasn ; fonctions live pilotées par les services Realtek HDMI/AV/TNT/analogique. Les paquets MediaTek, Homwee, Changhong, dangni et dundas cités pour d'autres téléviseurs ne sont pas des dépendances de ce profil.
- Xiaomi TV Box S, 3e génération : Android 14 / Google TV. Le problème observé concerne la touche HOME : le lanceur Google conserve la priorité même lorsque Nuvia détient le rôle HOME. Le rôle HOME ne constitue donc pas une preuve de réception effective de la touche HOME. Aucune désactivation de composants système n'est une solution acceptable.
- Fire TV : modèle et version Fire OS non établis. Compatibilité et interception HOME restent `UNKNOWN` ; aucune promesse ne doit être faite avant identification et test.

Ces déclarations appareil sont des entrées de configuration du projet ; les groupes de sources du rapport externe n'ont pas tous été audités individuellement. Elles ne doivent pas être présentées comme une validation indépendante de chaque service fournisseur.

### 11.3 Détection et choix utilisateur

La détection par paquets sert uniquement à présélectionner des possibilités. Elle ne prouve ni l'existence d'une entrée utilisable, ni l'autorisation de l'ouvrir, ni la capacité de lecture. Les déclarations de manifeste doivent utiliser des requêtes `<queries>` explicites et limitées aux paquets fournisseur confirmés pour un profil donné ; aucune permission `QUERY_ALL_PACKAGES` ou exploration large de toutes les applications.

Au premier lancement, l'utilisateur choisit le type physique de source à configurer. Les détections fiables peuvent proposer une présélection, jamais imposer le type. Les entrées HDMI/AV (pass-through) sont distinctes des tuners TNT/DVB et analogiques ; elles ne sont pas interchangeables dans le modèle de capacités.

### 11.4 Frontière Live : deux familles d'adaptateurs, une session exclusive

Le modèle de sources Live distingue :
1. entrées physiques et tuners, accessibles uniquement via un adaptateur fournisseur/plateforme explicitement pris en charge ;
2. flux réseau, accessibles via un adaptateur de flux indépendant.

Une seule session Live peut exister à la fois et possède un propriétaire unique. Toute transition vers plein écran, changement d'onglet, retour HOME, pause/arrêt ou reprise doit suivre une machine d'état qui attend et journalise la libération effective de la session/du bail avant d'autoriser la transition. Une simple demande de libération ne vaut pas preuve de libération. La reprise ne recrée pas une seconde session tant que l'état précédent n'est pas résolu.

Le moteur ne doit pas embarquer les services Realtek ni la logique métier des sources. La première étape est de définir des contrats neutres de capacité, d'adaptateur et de bail exclusif ; l'implémentation des lecteurs reste dans des adaptateurs facultatifs de l'application hôte. Le découpage en modules Gradle supplémentaires attend une frontière réellement testable. Tous les profils et adaptateurs restent dans un seul APK universel, sans APK par fabricant.

L'entrée Live est entièrement absente de l'interface tant qu'aucune source physique ou réseau réellement validée n'est disponible. Une source seulement détectée ou inconnue ne suffit pas à afficher le raccourci.

### 11.5 Géométrie TV de référence

Le canevas logique de conception TV est de 960 × 540 dp. Les marges de sécurité sont des tokens configurables et appliqués avant le placement des composants ; leur valeur exacte doit être établie par mesures d'insets/overscan et captures sur les appareils cibles, pas inventée. La géométrie réelle de la fenêtre reste l'autorité : le canevas de référence ne doit pas forcer une résolution ou une densité système.

### 11.6 HOME et limites système

Le rôle HOME déclaré, l'activité HOME résolue, la distribution de la touche HOME et le comportement du lanceur système sont des observations distinctes dans le profil. Le moteur peut diagnostiquer et documenter ces états, mais ne promet pas de remplacer un lanceur lorsque le système conserve la priorité. Il ne désactive ni ne masque des composants système pour contourner cette limite.

### 11.7 Budget de distribution

La cible de conception reste un APK universel léger d'environ 4 Mo maximum, à mesurer sur l'artefact complet réellement distribué. Les contraintes propres à une publication Play Store (AAB/bundle) ne sont pas importées dans le chemin APK sideloadé. Les exigences de pages mémoire 16 Ko ne sont pas ajoutées comme règle abstraite : elles sont évaluées si une bibliothèque native `.so`, une cible Android concernée ou un canal de distribution qui l'exige entre réellement dans le périmètre. Toute nouvelle bibliothèque doit avoir sa version vérifiée dans son dépôt officiel avant épinglage ; aucun ajout de dépendance n'est requis par cette décision.


## 12. Profils physiques TV / box / projecteur et expériences adaptées

### 12.1 Deux axes indépendants : forme physique et plateforme logicielle

Le profil distingue impérativement :
- **forme physique** : `TELEVISION`, `ANDROID_BOX`, `ANDROID_PROJECTOR`, `UNKNOWN` ;
- **plateforme** : `ANDROID_TV_CERTIFIED`, `AOSP_NON_CERTIFIED`, `FIRE_OS`, `OPERATOR_TV`, `UNKNOWN`.

La plateforme peut être détectée à partir de signaux système vérifiables ; la forme physique ne doit jamais être déduite d'un seul nom de fabricant, d'une résolution, de Leanback ou d'un paquet. Au premier lancement, l'utilisateur choisit TV, box ou projecteur. La détection fournit uniquement une présélection explicable. Le choix reste modifiable dans les réglages à tout moment, sans réinstallation ni perte de préférences, de bibliothèques, de profils ou d'historique. Une correction utilisateur produit un nouveau profil versionné et conserve la provenance de la détection initiale.

Chaque champ possède les états `PROVEN`, `ABSENT` ou `UNKNOWN` (alignés sur `SUPPORTED / UNAVAILABLE / UNKNOWN` du contrat de capacité). Aucune fonctionnalité ne devient visible ou exécutable sur la base de `UNKNOWN`. Les faits déclarés pour un appareil de référence ne deviennent pas des règles globales.

### 12.2 Profil BOX

Une box Android telle que la Xiaomi TV Box S 3e génération (Android 14 / Google TV) n'est pas modélisée comme un téléviseur simplement parce qu'elle se connecte à un écran. Elle n'a pas d'entrées TV physiques à gérer dans le lanceur :
- aucun item Live, aucun réglage Live, aucune option TNT/HDMI/AV, ni élément grisé : l'ensemble est absent de l'interface ;
- héros éditorial classique pour l'accueil et les onglets ;
- le flux réseau peut être proposé uniquement si une source réseau est réellement configurée et disponible, sans créer une fausse entrée physique ;
- le diagnostic HOME distingue rôle déclaré, activité HOME résolue, réception de la touche et priorité réelle du lanceur système.

La MiBox est le profil de preuve physique prioritaire pour ce comportement. Les limites de priorité HOME observées restent une contrainte système à tester ; aucune désactivation de composants Google n'est autorisée.

### 12.3 Profil PROJECTEUR et adaptateur extensible

Le projecteur est une forme physique distincte de la box, avec un accès aux commandes spécifiques uniquement si elles sont exposées et prouvées sur le modèle. Le contrat extensible `ProjectorControlAdapter` peut décrire indépendamment les capacités suivantes :
- focus et autofocus ;
- correction trapézoïdale manuelle et automatique ;
- zoom et alignement ;
- couleur du mur ;
- mode jeu et faible latence ;
- EDID ;
- 3D ;
- protection oculaire ;
- batterie et état d'alimentation.

Chaque capacité est facultative et porte état, provenance, action disponible, éventuel lien/intent système, et résultat de la dernière sonde. L'adaptateur constructeur peut ouvrir un panneau propriétaire seulement si son API/intent est documenté et vérifié pour ce modèle. En l'absence d'accès direct prouvé, le moteur propose un repli vers les réglages Android accessibles ou masque l'action ; il ne fabrique pas un panneau optique générique et ne promet jamais une fonction absente. La liste de capacités n'implique pas que tous les projecteurs les possèdent.

Le profil projecteur reste `UNKNOWN` au niveau de la validation matérielle jusqu'à l'essai sur un projecteur Android réel. Les tests unitaires peuvent valider les contrats et replis, pas la compatibilité constructeur.

### 12.4 Profil TELEVISION : menus, télécommande et découverte des entrées

Le profil TV peut exposer des raccourcis vers les menus système/fournisseur réellement accessibles pour les fonctions de la télécommande. Le routage des touches doit être explicite : chaque touche est mappée vers une action documentée et disponible, les touches inconnues ou réservées au système sont transmises au comportement hôte/système sans interception abusive. Le moteur ne prétend pas pouvoir remplacer les réglages privilégiés d'un firmware AOSP non certifié.

La découverte des entrées interroge à l'exécution les sources réellement exposées par la plateforme ou l'adaptateur fournisseur. Le modèle d'entrée est ouvert et extensible : identifiant stable, type déclaré par la source, nom d'affichage fourni par l'appareil, disponibilité, état de signal, capacité de sélection, provenance et éventuelles métadonnées CEC. Il ne contient pas une énumération codée en dur limitée à HDMI/TNT/VGA. Les entrées HDMI, HDMI-CEC, AV, TNT/DVB, câble, VGA et tout autre type n'apparaissent que si elles sont renvoyées par l'API ou l'adaptateur réel. Les noms CEC sont lus lorsqu'une interface autorisée les expose ; ils ne sont ni synthétisés ni déduits.

Sur Android, l'adaptateur neutre peut interroger les API publiques TV Input Framework (par ex. liste d'entrées et métadonnées de `TvInputInfo`) quand elles existent et sont accessibles à l'application. Les fonctions matérielles/CEC ou menus fournisseur qui exigent des permissions système, une signature OEM ou une API privée restent `UNKNOWN/UNAVAILABLE` pour une application tierce jusqu'à preuve d'un accès autorisé. L'adaptateur Realtek de la TDSystems ne doit utiliser que les services Realtek HDMI/AV/TNT/analogique confirmés pour ce modèle. Aucun paquet MediaTek, Homwee ou Changhong ne sera ajouté à ce profil.

### 12.5 Live TV : sources physiques, flux réseau et héros d'accueil

Le moteur Live a deux chemins de lecture distincts :
1. **Entrée physique / tuner TV** : l'application tierce ne décode pas elle-même le flux matériel HDMI, AV ou TNT. Elle demande au service TV public ou à l'adaptateur OEM pris en charge de sélectionner et présenter l'entrée ; l'aperçu n'est possible que si le service fournit une surface/flux d'aperçu autorisé. Le moteur ne prétend pas extraire le signal HDMI ni contourner les protections.
2. **Flux réseau** : le moteur réseau lit et décode le flux avec son lecteur logiciel et les codecs autorisés.

Ces deux chemins convergent vers un contrat de présentation commun mais conservent leurs sessions, erreurs et preuves propres. Le contrat de source doit pouvoir répondre à `AVAILABLE`, `NO_SIGNAL`, `DISCONNECTED`, `UNAUTHORIZED`, `UNSUPPORTED` et `UNKNOWN`. Un écran noir, une surface vide ou une capture noire ne constitue jamais une preuve d'aperçu valide.

Sur TV seulement, si une source physique réelle est découverte et sélectionnable, l'utilisateur peut activer l'option Live dans les réglages. L'option est complètement absente pour une box. Sur un projecteur, elle n'existe que si une entrée réelle est prouvée ; aucune option TNT ne peut être affichée par analogie. Si l'option est activée, l'accueil peut remplacer son héros éditorial par un aperçu de la dernière entrée réellement utilisée, dans une fenêtre dédiée. L'utilisateur peut désactiver ce remplacement. Les autres onglets conservent leur héros éditorial adapté au contenu (films, séries ou autre type d'onglet) ; le héros Live de l'accueil et les héros éditoriaux des autres onglets coexistent.

L'identifiant de la dernière entrée et celui de la dernière chaîne ne sont persistés qu'après sélection et validation réelles. Au démarrage, le moteur tente de restaurer cette source via son adaptateur ; si elle est absente, débranchée, sans signal, non autorisée ou indisponible, il revient immédiatement au héros éditorial avec un badge d'état explicite. Aucun aperçu noir n'est présenté comme un contenu live.

### 12.6 Session Live exclusive et cycle de vie

Il existe au maximum une session Live active, avec un propriétaire unique (par ex. accueil en aperçu ou lecteur plein écran). Les transitions sont sérialisées et portent un identifiant de session/génération afin qu'une réponse tardive ne puisse pas ressusciter une session libérée. Avant plein écran, changement d'onglet, retour HOME, pause/arrêt ou reprise, le propriétaire courant doit demander la libération et attendre un accusé vérifiable `RELEASED` du lecteur/service ; `release()` appelé ou timeout seul ne vaut pas preuve. En l'absence de preuve, la nouvelle session ne démarre pas et l'UI revient au repli éditorial. La reprise ne lance jamais une seconde session tant que l'ancienne n'est pas résolue.

Tests obligatoires : propriétaire unique sous concurrence ; transitions répétées et rapides ; libération avant chaque transition ; réponse tardive après annulation ; restauration de la dernière entrée/chaîne ; absence/débranchement/perte de signal ; repli avec badge ; aucune image noire acceptée ; aucune entrée physique sur BOX ; projecteur sans tuner n'affichant pas TNT.

### 12.7 Ordre de lancement et diagnostic

Avant d'exécuter la logique spécifique TV/box/projecteur, l'écran de diagnostic présente la forme physique choisie, la plateforme détectée, les capacités prouvées/absentes/inconnues, leur provenance, les entrées découvertes, les limites d'accès aux menus et le diagnostic HOME. Il reste accessible ensuite dans les réglages. Les données de diagnostic sont minimisées et locales ; aucune donnée personnelle n'est requise.

### 12.8 Canevas, zones de sécurité et géométrie

Le canevas logique de référence TV reste 960 × 540 dp. Les marges de sécurité (safe areas) sont des tokens distincts du padding de composant, configurables et mesurés sur les cibles réelles. La box, la TV et le projecteur peuvent fournir des insets/overscan différents ; aucune valeur n'est inventée. Les tests couvrent canevas, focus, héros éditorial, fenêtre Live et menus projecteur aux géométries mesurées. Le canevas ne force jamais la résolution ou la densité système.


### 12.9 Limites normatives de détection physique (précision de la recherche d'Imad)

Cette sous-section précise et prévaut sur toute formulation antérieure qui pourrait laisser entendre qu'une API Android publique identifie la famille physique exacte.

- Le CDD Android établit une catégorie de compatibilité **télévision Android** (notamment les caractéristiques Leanback et le type matériel TV) ; il ne fournit pas une taxonomie publique fiable permettant de distinguer box/clé HDMI, téléviseur intégré, STB opérateur et projecteur.
- Les informations de connexion d'écran telles que `INTEGRATED`, `DIRECT`, `TRANSITIVE` ou `UNKNOWN`, avec nom/EDID éventuels, sont des indices de topologie. Elles peuvent manquer, être inconnues ou décrire un intermédiaire. Elles ne prouvent jamais à elles seules TV contre projecteur, box contre STB ou certification commerciale.
- Le rôle HDMI-CEC qui distinguerait source et écran est privilégié et ne doit pas être supposé accessible à un lanceur tiers.
- Les entrées TV Input Framework prouvent uniquement les sources/capacités réellement exposées (tuner, HDMI, composite, DisplayPort, etc.), pas la forme physique du produit. Le tuner complet, le scan des chaînes, l'EPG complet, l'accès conditionnel, les réglages de dalle et les réglages optiques relèvent du système/OEM/opérateur sauf API publique ou accord spécifique démontré.
- Le statut STB opérateur est une catégorie commerciale/de certification, pas une inférence de nom de paquet ou de fabricant. Aucun API public générique ne prouve la famille projecteur.

En conséquence, le profil sépare trois données qui ne doivent jamais être confondues :
1. `detectedPlatform` : famille logicielle prouvée ou UNKNOWN ;
2. `detectedPhysicalDevice` : classification physique prouvée uniquement par confirmation fournisseur ou essai physique reproductible ; sinon UNKNOWN ;
3. `physicalDeviceSelection` : préférence utilisateur parmi `AUTOMATIC`, `BOX_OR_HDMI_STICK`, `TELEVISION`, `OPERATOR_STB`, `PROJECTOR`.

En mode AUTOMATIC, UNKNOWN reste UNKNOWN. Les signaux de connexion d'écran, EDID, CDD/Leanback, résolution, paquet ou TV input peuvent alimenter une présélection explicable, jamais transformer seuls une suggestion en classification physique. Le premier lancement demande le choix de l'utilisateur ; la modification ultérieure incrémente le profil et ne touche ni bibliothèque, ni historique, ni autres données hôte.

### 12.10 États UI et invalidation du cache de capacités

Les capacités restent un snapshot immuable/versionné, mais le cache hôte doit être invalidé et les sondes pertinentes relancées lors de chacun de ces événements :
- changement d'écran connecté/déconnecté ou de sa topologie ;
- ajout, retrait ou changement d'état d'une entrée TV ;
- changement de sortie audio / route audio.

La couche hôte écoute les événements Android disponibles, puis reconstruit un nouveau snapshot ; engine-core ne dépend pas des API Android ni d'un mécanisme d'observation système.

Règle normative de présentation :
- **PROVEN / SUPPORTED** : afficher la fonction et permettre l'action si ses préconditions sont encore valides ;
- **ABSENT / UNAVAILABLE ou UNKNOWN**, si l'utilisateur a explicitement demandé cette fonction et qu'elle a du sens pour le type choisi : afficher une explication d'indisponibilité et la preuve manquante, sans prétendre qu'elle fonctionne ;
- fonction sans pertinence sémantique pour le type choisi : masquer entièrement l'entrée et ses réglages (ex. Live/HDMI/TNT sur BOX).

L'état inconnu ne devient jamais une activation. Une préférence utilisateur n'est pas une preuve de capacité : elle peut demander l'affichage explicatif, pas rendre disponible le matériel.

### 12.11 Manifeste, mises à jour et fonctions transversales

- Un APK universel unique contient les profils et modules internes. Les caractéristiques Leanback sont facultatives et ne doivent pas exclure un AOSP non certifié. Aucun split APK par constructeur.
- Toute détection de paquet utilise des déclarations `<queries>` minimales et précises correspondant aux intégrations réellement utilisées ; aucun accès large à toutes les applications et aucune collecte d'inventaire général.
- La mise à jour automatique intégrée à l'application est une exigence transversale distincte du système de profils : canal/version vérifiés, téléchargement intègre, vérification cryptographique, consentement et installation via le mécanisme Android autorisé. Elle doit fonctionner sans supposer Play Store et ne doit jamais contourner l'autorisation système.
- Le profil enfant doit être un profil local contrôlé par l'hôte, avec restrictions explicites et tests de contournement/focus ; aucun profil enfant ni contrôle parental n'est réputé livré par le simple contrat d'appareil.
- Le mode hors ligne doit préserver navigation, bibliothèque et données déjà disponibles sans requérir réseau ; les fonctions réseau/Live réseau signalent clairement leur indisponibilité sans casser l'expérience locale.
- Les réglages de flou et de transparence restent continus et configurables ; le fallback de flou indisponible doit être visuellement sûr (surface opaque) et ne doit pas simuler un flou matériel.
- Les budgets de performance sont définis à partir de mesures reproductibles par appareil et renderer (démarrage, PSS/RSS, frame time, jank, latence D-pad, mémoire/cache et décodage image). Les données SwiftShader ne deviennent jamais un budget matériel ; aucun seuil existant n'est relevé pour faire passer un lot.
