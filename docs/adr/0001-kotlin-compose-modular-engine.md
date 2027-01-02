# ADR 0001 — Kotlin et Compose pour un moteur UI modulaire Android

- Statut : accepté comme direction initiale, à confirmer par le premier prototype mesuré
- Date : 2026-12-30

## Contexte

Le moteur doit servir plusieurs applications Android mobile et Android TV, offrir une personnalisation centralisée et rester utilisable sur des appareils TV modestes, y compris des box annoncées à 1,5 Go de RAM. Il doit pouvoir être construit et utilisé sans frais de licence ou service payant obligatoire.

## Décision

- Kotlin est le langage principal.
- Jetpack Compose est la technologie UI Android de référence.
- Compose for TV est l'adaptateur UI pour les expériences TV, notamment les composants et interactions D-pad.
- Le cœur des contrats et politiques reste indépendant des écrans et du domaine métier des applications.
- Les modules purement communs ne reçoivent pas de dépendance Android UI.
- Kotlin Multiplatform reste une option pour les contrats/logiques réellement partageables ; il ne justifie pas de forcer une abstraction multiplateforme prématurée.

## Conséquences positives

- API déclarative adaptée aux composants et thèmes réutilisables.
- Interopérabilité avec l'écosystème Android et ses outils.
- Possibilité de partager des contrats et politiques.
- Une voie officielle Compose existe pour Android TV.

## Risques et mesures

- Compose et les images peuvent consommer une part significative du budget mémoire : mesurer en Release sur appareils représentatifs.
- Les composants Material mobile et TV ne doivent pas être mélangés sans stratégie de thème claire.
- Le préchargement peut saturer mémoire, réseau ou CPU : quotas, annulation, cache borné et instrumentation obligatoires.
- Les versions Kotlin, AGP, Gradle, JDK, Compose BOM et bibliothèques TV doivent être verrouillées ensemble dans une matrice testée avant le premier build de production.
- Aucun chiffre de performance ou de RAM ne sera présenté comme garanti avant mesure comparative.

## Options non retenues comme base principale

- Flutter : pas retenu pour cette cible Android TV native ; réévaluation possible si le périmètre multiplateforme devient prioritaire.
- React Native : pas retenu comme socle principal TV.
- Java : reste interopérable et utilisable pour intégrer des API existantes, mais Kotlin est choisi pour le nouveau code.

## Références officielles

- Android UI / Compose : https://developer.android.com/develop/ui
- Compose for TV : https://developer.android.com/training/tv/playback/compose
- Kotlin Multiplatform Android : https://developer.android.com/kotlin/multiplatform
