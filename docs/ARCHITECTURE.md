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
