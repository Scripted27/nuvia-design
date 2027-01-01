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
