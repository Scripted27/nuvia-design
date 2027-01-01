# Résilience graphique et cycle de vie (NUV-PIS-008)

Base qualifiée : `a00b4c9` (tête PR11, NUV-PIS-007). Aucune signature
publique modifiée ; trois défauts réels corrigés, prouvés par
`EngineLifecycleResilienceInstrumentedTest` (émulateur TV CI, aucune
prétention matérielle, aucun seuil inventé).

## Défauts corrigés

1. **Contenu média résiduel** — `EngineMediaFrame` composait le slot hôte
   dans tous les états, y compris `IDLE`/`ERROR`/`UNAVAILABLE`, simplement
   masqué par un overlay opaque : une surface AndroidView/TvView/lecteur
   restait vivante (image résiduelle, audio, ressources) derrière le repli.
   Désormais le slot n'est composé que pour `PRESENTING`, `LOADING`,
   `BUFFERING`, `PAUSED` ; les états indisponibles le **disposent**, le
   retour à un état actif compose un slot neuf. Le focus reste sur le cadre.
   Conséquence hôte (couches interface et plateforme) : recréer la surface au retour à un
   état actif ; ne pas compter sur sa survie pendant l'indisponibilité.
   La libération réelle TvView/TIF/audio reste côté couche plateforme.
2. **Focus initial perdu** — un composant monté désactivé (écran de
   chargement) ne recevait jamais son focus initial une fois activé :
   l'effet ne dépendait que de `requestInitialFocus`. Il dépend maintenant
   aussi de `enabled`/`focusable` (`EngineButton`, `EngineCard`,
   `EngineMediaFrame`).
3. **Mouvement réduit contournable** — `EngineAnimatedVisibility` avec des
   tokens explicites ignorait `reduceMotion` du profil. La résolution
   s'applique désormais toujours, comme `EngineFocusFrame`.

## Allocations et libération (audit)

- Aucune allocation graphique persistante propre au moteur : pas de bitmap,
  pas de `RenderEffect` retenu ; le flou est un modificateur de la couche
  décorative, libéré avec la composition. Les `Brush`/formes sont recréés
  par recomposition et collectés ; aucun cache statique de surfaces.
- Images : cache LRU borné par octets réels (`allocationByteCount`),
  annulation par scope (PIS-006/007) ; décodage coopératif non
  interruptible, résultat descarté après annulation.
- Cycles répétés profil/résolution/densité/thème : testés (12 cycles),
  chaque fond hôte sauf l'instance vivante est disposé, contenu lisible
  en dégradation totale (ni flou ni transparence : repli solide honnête,
  `usedFallback`).
- Dégradation maîtrisée : sans flou/transparence/animations, focus halo +
  contour + échelle restent visibles à durée 0 ; aucun profil matériel ni
  seuil arbitraire, la dégradation suit les capacités déclarées.

## Risques non couverts

- Validation MiBox réel : 0 % (protocole appareil couche plateforme, signature APK).
- Surface protégée (HDCP/DRM) et TvView : comportement de composition/
  clipping à valider sur appareil par couche plateforme ; le moteur ne capture rien.
- Contraste du matériau translucide sur fond hôte inconnu : la couleur de
  contenu adaptative est calculée sur la couleur de conteneur, pas sur le
  fond composé final ; l'hôte fournit le scrim du backdrop.
- Heap/frame/jank : non mesurés ici (PIS-007 qualifie la composition
  émulateur ; pas de reproduction sans justification).
