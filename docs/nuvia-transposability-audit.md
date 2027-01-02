# Audit de transposabilité Nuvia — lecture seule

Date de contrôle : 31 décembre 2026 (CET). Aucun fichier du dépôt client
`Scripted27/nuvia` n'a été modifié pendant cet audit.

## Références vérifiées

- Dépôt client : `Scripted27/nuvia`
- Branche auditée : la branche historique d'audit HOME
- HEAD : `3a72472d0886efa1ad69f440d7cd4281614508a2`
- `main` client : `a502e69fd2ed491b7570b05f55498d6d8df75f89`
- PR client #128 : ouverte, draft, non fusionnée, base `integration/prochaine-version`
- Depuis le contrôle 39a291c, huit commits client ont ajouté les lots 0b à 5 :
reseed des goldens tabs-content/tabs-library après capture revue, audit
géométrique, hint 40→60 %, correction ShellCheck, compteurs Continuer,
diagnostic HOME trois états, normalisation IANA et résumé de cause CI.
Les six sources Java modifiées ou ajoutées ont été relues : aucune n'ajoute
d'import du moteur universel ni de Compose. Aucun fichier du dépôt client
n'a été modifié par le présent audit.

## Résultat de l'analyse statique

Le tree courant est complet (`truncated=false`) et contient 640 blobs,
dont 209 sources Java sous `app/src/` et deux sources Java sous `engine/`.
Un balayage des 209 sources Java applicatives a trouvé :

- **0 import** de `io.nuvia.design.core` ou `dev.nuvia.design` ;
- **0 import Compose** (`androidx.compose`) et aucune annotation `@Composable` ;
- **3 fichiers** qui importent le contrat local `io.nuvia.engine.EngineConfig` :
  `AndroidBlurAdapter.java:7`, `QuickPanelActivity.java:39`,
  `ScreenBlur.java:10` ;
- aucun fichier Gradle, wrapper Gradle ou catalogue de versions dans le dépôt
  client (pas de `build.gradle`, `settings.gradle`, `gradlew` ou
  `libs.versions.toml`).

Le `build.sh` client compile explicitement
`app/src` **et** `engine/src/main/java` dans le même build APK. Le moteur
local client est donc inclus dans Nuvia ; il n'est pas consommé comme
dépendance externe versionnée du dépôt `nuvia-design`.

## Deux moteurs distincts — ne pas confondre

Le client possède `engine/src/main/java/io/nuvia/engine/EngineConfig.java`,
un contrat Java pur de 118 lignes, et
`engine/harness/src/io/nuvia/harness/Main.java`, un consommateur Java
autonome de ce contrat. Le harness est exécuté par
`tools/test-engine-harness.sh` et intégré à `tools/check.sh`.

Le dépôt moteur universel expose actuellement le package Kotlin
`io.nuvia.design.core`. Aucun import de ce package n'a été trouvé dans les
209 sources Java du client. Le `EngineConfig` local n'est donc pas une preuve
d'intégration du dépôt universel : c'est une implémentation distincte, locale
au dépôt client.

Le `SPDX-License-Identifier: MIT` de `EngineConfig.java` et du harness
correspond au fichier `LICENSE` MIT du dépôt client. Il ne modifie pas la
licence propriétaire de `Scripted27/nuvia-design` ; les deux dépôts restent
juridiquement et techniquement séparés.

## Vérification CI client

Sur le HEAD 39a291c :

- Check run `52895037991` sur le HEAD 3a72472 : SUCCESS ;
- `EngineHarness 16 checks OK` ;
- `BlurThemeTest: 20 checks OK` ;
- audit automatisé : `engine_java_files=1`,
  `forbidden_nuvia_dependencies=0` ;
- inventaire lexical : 732 candidats numériques visuels dans 21 fichiers.
  Ce nombre est un triage conservateur par motifs, **pas** 732 violations
  prouvées ni une analyse AST ;
- budget APK : `Nuvia.apk = 1 555 276 octets`, plafond
  `4 194 304 octets` respecté ;
- Emulator run `52895038024` sur le HEAD 3a72472 : SUCCESS sur les six matrices
  (Mobile API 34/36, TV API 34/36, TV 720p API 34, TV 4K API 34). Le lot
  0b a reseed les captures tabs-content/tabs-library après revue des captures ;
  les seuils RMSE/SSIM/MAE/PSNR n'ont pas été relevés. Aucun golden n'a été
  modifié par le présent audit.

## Limites et écarts à traiter avant toute migration d'écran

1. `tools/audit-engine-boundary.py` vérifie les dépendances sortantes du
   noyau local et inventorie trois candidats historiques
   (`NuviaGraphics`, `BlurRule`, `ScreenBlur`). Il ne couvre pas
   `AndroidBlurAdapter` ni `QuickPanelActivity`, et ne vérifie pas à lui
   seul la consommation inverse du dépôt universel. Le balayage présent des
   209 sources Java complète ce point pour les imports de packages.
2. Le harness client mesure `menu.heightDp=1000`, tandis que le démonstrateur
   TV autonome du dépôt universel utilise `MenuTokens(heightDp=720)`.
   Ce contrat doit être arbitré et harmonisé avant de prétendre à une
   transposition valeur pour valeur.
3. `NuviaGraphics` reste dans le package `io.nuvia.tv` et `BlurRule`
   dépend de `NuviaGraphics.LEGACY_PX_PER_DP`. `ScreenBlur` et
   `AndroidBlurAdapter` sont des adaptateurs Android, pas du noyau portable.
4. Le dépôt client ne déclare aucune dépendance Gradle vers le moteur
   universel ; aucune consommation AAR/Maven n'est prouvée.
5. Le run Emulator client n'est pas entièrement vert. Les goldens restent
   bloquants selon les critères existants.

## État de livraison client au HEAD 3a72472

- PR #128 reste ouverte en draft, base `integration/prochaine-version` ;
  `main` reste `a502e69fd2ed491b7570b05f55498d6d8df75f89`.
- Dernière release publiée : v2.0, `Nuvia.apk` = 2 264 093 octets ;
  aucune v2.0.1 n'est publiée à ce contrôle.
- Les six jobs Emulator et le Check sont verts sur 3a72472. Cela ne constitue
  pas encore une validation sur la Xiaomi TV Box physique.

## Verdict

- **Indépendance du noyau Kotlin universel vis-à-vis de Nuvia : prouvée par la
  séparation des dépôts, le package et la CI du moteur.**
- **Transposabilité réelle du code Nuvia vers le moteur universel : non
  démontrée.** Le client embarque un contrat Java local distinct et ne
  consomme pas `io.nuvia.design.core`.
- **Migration d'écran Nuvia : interdite à ce stade**, jusqu'à validation du
  démonstrateur indépendant, des mesures matérielles TV, de la taille release
  intégrée, de la politique des tokens et des goldens. Aucun écran n'a été
  modifié pendant cet audit.
