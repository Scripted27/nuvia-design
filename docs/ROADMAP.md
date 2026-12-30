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
