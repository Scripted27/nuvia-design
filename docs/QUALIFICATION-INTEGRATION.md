# Qualification d'intégration moteur (NUV-PIS-007)

Références vérifiées le 2027-01-01 : moteur candidat `632f379` (PR #10,
empilée sur PR #9 `f1311d8`), Nuvia TV intégré `850a323`, AMA-005 PR #18
`9fa59b5` (lecture seule côté moteur).

## Contrats consommés par Nuvia TV

`EngineTheme`, `EngineText`, `EngineButton`, `EngineCard`, `EngineBadge`,
`EnginePanel`, `EngineMaterialSurface`, `EngineBackdrop`, `EngineFocusFrame`,
`EngineAnimatedVisibility`, `EngineMediaFrame`, `EngineCustomizationPanel`,
`EngineThemePreview`, `HeroBannerState`, états
chargement/vide/erreur/indisponible, `rememberEngineRenderCapabilities` ;
tokens profil/matériau/fond/focus avancé/transition/thème/typographie/
présentation, `RenderCapabilities.resolve`, contrats Hero et média.
Aucune signature PIS-005/PIS-006 consommée n'est modifiée par cette
qualification ; les ajouts PIS-006 (scopes d'annulation, compteurs) sont
additifs et pas encore consommés par Nuvia TV.

## Adaptations hôte requises

- Le build composite Nuvia TV lit le checkout frère `../nuvia-design` sans
  SHA épinglé dans le dépôt : l'hôte doit placer ce checkout exactement au
  SHA recommandé avant de compiler, sinon le moteur compilé n'est pas celui
  qualifié.
- Un `PrefetchScope` par écran/grille/rangée, fermé à la disparition de
  l'écran ; clés préfixées par écran pour `cancelMatching`. Ne jamais
  réutiliser un scope fermé (`isClosed`) : en Compose, créer le scope par
  jeu de clés (`remember(uris, largeur, hauteur)`), sinon le changement de
  liste ferme le scope mémorisé et annule toutes les nouvelles demandes
  (exemple corrigé `demo-tv/ImageCancellationExample.kt`).
- Raccordement launcher, chargement dédupliqué partagé : un seul écran
  propriétaire du scope pour une clé donnée, ou clés distinctes par écran ;
  sinon la fermeture d'un écran annule l'image de l'autre.
- Clé partagée entre écrans : annulation partagée (déduplication), pas de
  comptage de références. Re-demander la clé après annulation repart
  proprement. Si un écran doit survivre à la fermeture d'un autre, utiliser
  des clés distinctes par écran ou demander un arbitrage avant refcount.
- Fond fourni par l'hôte (`HOST_CONTENT`), profil équilibré par défaut,
  animations de focus désactivées respectées (`animationDurationMs = 0`,
  mouvement réduit) : le focus reste visible sans animation.

## Mesures : ce qu'elles sont et ne sont pas

`EngineRenderMetricsInstrumentedTest` : échauffement exclu, 5 répétitions
par profil (réduit/équilibré/enrichi/personnalisé) et résolution logique
(1280/1920/3840 px), médiane/min/max publiés en lignes
`ENGINE_RENDER_METRIC` dans les logs CI et `artifacts/render-metrics.txt`.
Le temps mesuré est recomposition + attente d'inactivité sur émulateur
Android TV SwiftShader : ce n'est ni un temps de frame, ni du jank, ni une
mesure MiBox. Le delta de heap inclut le ramasse-miettes : ce n'est pas une
preuve de fuite. Aucun seuil n'est appliqué ; comparer uniquement des runs
de même émulateur, même configuration, même scénario.
