# Annulation des chargements d'images et mesure du rendu premium (NUV-PIS-006)

Arbitrages appliqués : profil **équilibré** par défaut, fond fourni par
l'hôte (`HOST_CONTENT`), désactivation des animations de focus respectée
(durée résolue à 0, halo toujours visible).

## Audit de l'existant (avant ce lot)

Déjà présents : `ImageLoader`, `AndroidBitmapImageLoader` (annulation
coopérative entre lectures, cache LRU borné), `AndroidImagePipeline` sur
`PrefetchCoordinator` (déduplication par clé, annulation par clé/tout,
résultat tardif jamais mis en cache). Manquaient : annulation par
écran/grille, compteurs, interruption du réseau bloqué (déconnexion/fermeture
de flux), token d'annulation constructible par l'hôte pour les chargements
directs, et remontée des mesures premium dans les logs/artefacts CI
(défaut PIS-005 : journalisées sur l'appareil, jamais capturées).

## Signatures ajoutées (aucune signature existante cassée)

```kotlin
// engine-core
class PrefetchCancellation {
    val isCancelled: Boolean
    fun onCancel(listener: () -> Unit): Boolean // false = déjà annulé, listener exécuté
    fun cancel(): Boolean                        // true une seule fois
    fun throwIfCancelled()
}
data class PrefetchCounters(
    val started: Long, val cacheHits: Long, val completedReady: Long,
    val completedEmpty: Long, val completedOffline: Long,
    val failed: Long, val cancelled: Long,
) { val terminated: Long }

class PrefetchScope : Closeable {
    fun <V : Any> track(handle: PrefetchHandle<V>): PrefetchHandle<V>
    fun activeCount(): Int
    fun cancelAll(): Int
    override fun close() // annule tout ; tout track ultérieur est annulé aussitôt
}

// PrefetchCoordinator : ajouts
fun cancelMatching(predicate: (K) -> Boolean): Int
fun counters(): PrefetchCounters

// engine-ui : AndroidImagePipeline, ajouts
fun request(key: ImageCacheKey, scope: PrefetchScope,
            networkPolicy: ImageNetworkPolicy = ALLOW): PrefetchHandle<Bitmap>
fun newScope(): PrefetchScope
fun cancelMatching(predicate: (ImageCacheKey) -> Boolean): Int
fun counters(): PrefetchCounters
```

## Sémantique d'annulation

- **Par requête** : `handle.cancel()` ; **par clé** : `pipeline.cancel(key)` ;
  **par écran/grille/rangée** : un `PrefetchScope` fermé à la sortie ;
  **par préfixe** : `cancelMatching { it.uri.startsWith(...) }`.
- Annulation avant démarrage : le décodeur ne tourne jamais. Pendant :
  le réseau bloqué est interrompu (déconnexion HTTP, fermeture de flux),
  le décodage vérifie le token entre étapes. Après achèvement : aucun effet,
  le cache survit.
- Aucun résultat livré après annulation, aucune entrée partielle/périmée en
  cache, bitmap annulé recyclé côté adaptateur.
- Clé partagée entre deux écrans : l'annulation annule le chargement
  partagé (contrat de déduplication) ; re-demander la clé repart proprement.
- Compteurs : chaque état terminal publié est compté exactement une fois ;
  `started == terminated` quand tout est terminé.

Exemple compilable : `demo-tv/.../ImageCancellationExample.kt`
(`rememberImageCancellationExample`).

## Mesure du rendu premium

Le test instrumenté `EngineRenderMetricsInstrumentedTest` mesure, par profil
(REDUCED/BALANCED/ENRICHED/CUSTOM) et taille logique (720p/1080p/4K) :
temps de composition, delta heap, fond hôte, focus sans animation. Chaque
mesure émet une ligne `ENGINE_RENDER_METRIC ... emulator=swiftshader`
capturée par le workflow CI dans les logs **et** dans
`artifacts/render-metrics.txt` de l'artefact `compose-demo-evidence` ; la CI
échoue si aucune ligne n'est capturée. Ces chiffres sont ceux de l'émulateur
logiciel SwiftShader : ils prouvent le fonctionnement et comparent les
profils entre eux, ils ne disent rien de la fluidité MiBox. Aucun seuil
arbitraire n'est appliqué.

Lecture : comparer `compositionMs` entre profils à taille égale ; un écart
ENRICHED/BALANCED sur émulateur signale un coût d'effet à re-mesurer sur
boîtier réel, pas un verdict.

## Protocole MiBox premium (à exécuter, couche plateforme appareil)

Sur la tête exacte testée, relever modèle/Android/SHA/conditions, puis :
profils réduit/équilibré/enrichi, fond hôte réel, focus animation activée
puis désactivée, défilement rapide grille avec annulation par scope
(compteurs avant/après), frame p50/p90/p95/p99, jank, PSS/RSS, coût flou
vs repli opaque, cache hits/misses, températures. Aucun résultat physique
n'est revendiqué avant cette exécution.
