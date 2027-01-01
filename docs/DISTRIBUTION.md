# Distribution du moteur — préparation (NUV-PIS-003)

Rien n'est publié dans ce lot. Ce document prépare les trois voies
arbitrées par l'architecte : composite d'abord, AAR ensuite, Maven plus tard.

## État actuel mesuré

- Modules `:engine-core` (Kotlin/JVM pur) et `:engine-ui` (Android/Compose),
  groupe racine `io.nuvia`, aucune publication, aucune coordonnée Maven.
- `engine-ui` expose en `api` : `:engine-core`, Compose foundation,
  material3, ui. En `implementation` : lifecycle-runtime-compose.
  Le BOM Compose 2026.12.00 est en `implementation(platform(...))` :
  un consommateur AAR devra donc déclarer son propre BOM/versions Compose.
- Compile SDK 37.1, minSdk 24, Java 17, Kotlin/Compose 2.5.0, AGP 9.4.1.

## Voie 1 — build composite à révision exacte (immédiate)

Le client récupère les deux dépôts à des SHA explicites dans le même
workspace CI, puis dans son `settings.gradle.kts` :

```kotlin
includeBuild("../nuvia-design") {
    dependencySubstitution {
        substitute(module("io.nuvia:engine-core")).using(project(":engine-core"))
        substitute(module("io.nuvia:engine-ui")).using(project(":engine-ui"))
    }
}
```

et dépend de `io.nuvia:engine-ui` sans version. Aucune branche mouvante,
aucune copie manuelle de sources ; le SHA moteur est journalisé en CI.

## Voie 2 — AAR versionnée (à préparer, ne pas publier sans accord)

- Coordonnées proposées : `io.nuvia:engine-core:<semver>` (JAR) et
  `io.nuvia:engine-ui:<semver>` (AAR), version unique alignée.
- Plugin `maven-publish` par module, publication locale d'abord
  (`publishToMavenLocal`) pour vérifier POM, métadonnées Gradle module,
  dépendances transitives et notices de licences tierces (Apache 2.0).
- Le BOM Compose et lifecycle doivent passer en contraintes explicites
  du POM ou être documentés comme prérequis client ; trancher avant 1.0.
- Politique : semver, changelog par version, aucune rupture de signature
  publique sans version majeure, façades dépréciées une version minimum.

## Voie 3 — Maven hébergé (ultérieur)

Aucun service payant imposé. Choisir le dépôt (GitHub Packages ou autre)
avec le propriétaire ; identifiants de publication hors dépôt, jamais
dans l'application cliente.

## Vérifications avant première publication

1. `publishToMavenLocal` des deux modules, inspection POM/GMM.
2. Application cliente minimale consommant l'AAR seule (pas le composite).
3. R8/minification cliente, règles consumer ProGuard si nécessaires.
4. Notices licences, taille AAR mesurée, compatibilité minSdk/compileSdk.

## Audit propagation BOM Compose (NUV-PIS-004)

Vérifié dans `engine-ui/build.gradle.kts` à la tête de ce lot :
`implementation(platform("androidx.compose:compose-bom:2026.12.00"))` et
`androidTestImplementation(platform(...))`. Une plateforme en
`implementation` ne se propage pas aux consommateurs d'une AAR : le POM
publié ne porterait pas le BOM, et les dépendances `api` Compose
(foundation, material3, ui) arriveraient sans versions alignées par le
moteur. Avant première publication, choisir et appliquer l'une des voies :
1. passer le BOM en `api(platform(...))` pour le propager comme
   contrainte aux consommateurs, ou
2. publier des versions explicites par artefact Compose dans le POM.
Coordonnées retenues, inchangées : `io.nuvia:engine-core` (JAR) et
`io.nuvia:engine-ui` (AAR), version unique alignée. Aucune publication
dans ce lot ; `publishToMavenLocal` + client AAR seule restent les
vérifications préalables listées plus haut.
