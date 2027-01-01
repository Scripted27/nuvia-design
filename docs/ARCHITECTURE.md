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
- La licence du moteur reste à confirmer par le propriétaire avant publication d'une première version.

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

Les profils de référence transmis par Imad/Lumo sont des données de projet à conserver, sans extrapolation vers d'autres références :
- TDSystems K58DLJ12US : Realtek, Android 9 AOSP non certifié, lanceur Zeasn ; fonctions live pilotées par les services Realtek HDMI/AV/TNT/analogique. Les paquets MediaTek, Homwee, Changhong, dangni et dundas cités pour d'autres téléviseurs ne sont pas des dépendances de ce profil.
- Xiaomi TV Box S, 3e génération : Android 14 / Google TV. Le problème observé concerne la touche HOME : le lanceur Google conserve la priorité même lorsque Nuvia détient le rôle HOME. Le rôle HOME ne constitue donc pas une preuve de réception effective de la touche HOME. Aucune désactivation de composants système n'est une solution acceptable.
- Fire TV : modèle et version Fire OS non établis. Compatibilité et interception HOME restent `UNKNOWN` ; aucune promesse ne doit être faite avant identification et test.

Ces déclarations appareil sont des entrées de configuration du projet ; les groupes de sources du rapport Gemini n'ont pas tous été audités individuellement. Elles ne doivent pas être présentées comme une validation indépendante de chaque service fournisseur.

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
