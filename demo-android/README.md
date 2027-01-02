# Démo Android indépendante

Application Android autonome consommant uniquement le module engine-core.
Elle ne dépend pas de Nuvia TV, de ses écrans, ressources, services ou règles métier.

## Exécuter

    gradle :demo-android:installDebug

L'application démarre en paysage et expose les tokens configurables, les thèmes
et la sélection d'onglet au focus D-pad.

## Mesures

Le workflow construit l'APK, démarre la démo sur un émulateur Android API 35,
puis archive une capture d'écran, le temps de démarrage, dumpsys meminfo et
les statistiques de rendu gfxinfo.

Ces chiffres caractérisent uniquement l'émulateur CI. Ils ne remplacent pas
les mesures Release sur une box réelle de 1,5 Go.
