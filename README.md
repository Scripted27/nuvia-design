![Nuvia Design — Moteur graphique Compose](docs/showcase/cover.svg)

<p align="center"><strong>Une même bibliothèque pour le toucher et la télécommande.</strong></p>

<p align="center"><a href="#navigation">Navigation TV</a> · <a href="#rendu">Effets visuels</a> · <a href="#architecture">Architecture</a> · <a href="#exemples">Exemples</a></p>

Nuvia Design est le moteur graphique de [Nuvia TV](https://github.com/Scripted27/nuvia-tv). Ses composants Kotlin et Jetpack Compose permettent à une application Android de personnaliser ses écrans tout en conservant une navigation cohérente au fil des changements de disposition.

![Démo Android TV avec une bannière et l’onglet Bibliothèque sélectionné](docs/showcase/tv-demo.jpg)

*Les six captures de cette page proviennent des deux applications de démonstration exécutées sur [émulateurs Android et Android TV](https://github.com/Scripted27/nuvia-design/actions/runs/53216788942).*

<a id="navigation"></a>
## À la télécommande, garder le fil

Le contour turquoise indique où se trouve le focus. Dans la démo TV, la barre de navigation peut passer au-dessus du contenu ou se ranger sur un côté. Dans les deux exemples ci-dessous, le même onglet **Bibliothèque** reste identifiable.

| Menu à gauche | Menu à droite |
| :---: | :---: |
| ![Navigation à gauche](docs/showcase/tv-rail-start.jpg) | ![Navigation à droite](docs/showcase/tv-rail-end.jpg) |

L’application choisit si le déplacement du focus suffit pour changer d’onglet ou si l’utilisateur doit appuyer sur **OK**. Lorsqu’un dialogue se ferme, le moteur peut rendre le focus au bouton qui l’a ouvert.

<a id="rendu"></a>
## Adapter les effets à l’appareil

Lorsqu’Android permet de flouter l’arrière-plan, le menu peut se détacher du contenu par un effet de profondeur. Si cet effet est indisponible, le moteur propose une surface de remplacement qui conserve le contraste des commandes.

| Flou natif | Rendu de remplacement |
| :---: | :---: |
| ![Menu devant un arrière-plan flouté](docs/showcase/tv-backdrop-native.jpg) | ![Menu sans flou avec panneau de contraste](docs/showcase/tv-backdrop-fallback.jpg) |

### Sur un écran tactile

La démo Android permet d’ajuster la taille des icônes, l’arrondi des panneaux et le thème. Le résultat apparaît dans le même écran, à côté des réglages.

![Démo Android avec les curseurs de personnalisation et le choix du thème](docs/showcase/compose-demo.jpg)

<a id="architecture"></a>
## Comment le moteur s’intègre

![Les démos Android et Android TV partagent les composants Compose et les contrats Kotlin](docs/showcase/architecture.svg)

**engine-core** définit les états, les paramètres visuels et les règles de navigation en Kotlin pur. **engine-ui** les traduit en composants Compose. L’application hôte fournit les données, les actions et les sources multimédias. Elle reste responsable du cycle de vie de ses lecteurs et de ses autorisations Android.

<a id="exemples"></a>
## Explorer les exemples

| Pour commencer | Code de démonstration |
| --- | --- |
| Composer un premier écran | [Thème, onglets et bannière](https://github.com/Scripted27/nuvia-design/blob/c2844bfb19af45a062dd8113f55ad7544b4efbc6/demo-tv/src/main/kotlin/io/nuvia/design/tv/MinimalIntegrationExample.kt) |
| Rétablir le focus après une action | [Dialogue et télécommande](https://github.com/Scripted27/nuvia-design/blob/c2844bfb19af45a062dd8113f55ad7544b4efbc6/demo-tv/src/main/kotlin/io/nuvia/design/tv/DialogIntegrationExample.kt) |
| Accueillir une surface vidéo | [Cadre média](https://github.com/Scripted27/nuvia-design/blob/c2844bfb19af45a062dd8113f55ad7544b4efbc6/demo-tv/src/main/kotlin/io/nuvia/design/tv/MediaIntegrationExample.kt) |

**En développement.** La [validation de la révision `c2844bf`](https://github.com/Scripted27/nuvia-design/actions/runs/53216788942) a réussi sur Android 35 et Android TV 36 en émulation. Les performances sur appareil physique restent à mesurer. Aucune version officielle du moteur n’est publiée.

[Sources et compilation](https://github.com/Scripted27/nuvia-design/blob/c2844bfb19af45a062dd8113f55ad7544b4efbc6/README.md) · [Architecture](https://github.com/Scripted27/nuvia-design/blob/c2844bfb19af45a062dd8113f55ad7544b4efbc6/docs/ARCHITECTURE.md) · [Licence propriétaire](LICENSE) · [Notices tierces](NOTICE)

## Propriété intellectuelle et sécurité

Copyright © 2026–2027 Belkacem BENSMAÏNE. Tous droits réservés. Dépôt public consultable, non open source. Voir la [licence propriétaire](LICENSE), les [notices tierces](NOTICE), les [conditions de contribution](CONTRIBUTING.md) et la [politique de sécurité](SECURITY.md). Les droits des tiers, les conditions GitHub et les exceptions légales applicables restent préservés.
