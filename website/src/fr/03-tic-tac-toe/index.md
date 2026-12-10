---
title: Un premier jeu
description: Un morpion avec le moteur, construit classe par classe.
source: 60471883f7f0
---

# ![](/icons/tictactoe.svg) Un premier jeu : le morpion

C'est le moment de mettre les bases ensemble. Dans ce chapitre, vous construisez un morpion complet pour deux joueurs sur un seul ordinateur :

- un plateau dessiné avec des sprites, et un curseur déplacé au clavier ou à la souris ;
- les règles dans une petite classe que vous pouvez tester sans fenêtre ;
- un son quand une marque est posée, et un autre quand un joueur gagne ou que la partie est nulle ;
- un message qui indique à qui est le tour, qui a gagné ou que la partie est nulle, et une nouvelle manche avec Entrée ou un clic.

Le jeu est découpé en petites classes, et chaque page en explique une, dans l'ordre où vous les écririez :

| Page | Classe | Rôle |
|---|---|---|
| Les règles | `Mark`, `Board` | l'état d'une manche et ses règles, sans aucun type du moteur |
| Dessiner le plateau | `BoardView` | la disposition, les sprites et le texte |
| Lire les entrées | `BoardInput` | les liaisons, le clavier et la souris |
| Jouer les sons | `GameSounds` | des sons courts chargés puis joués |
| La scène | `TicTacToeScene` | le cycle de vie qui relie le tout |
| Ouvrir la fenêtre et jouer | `TicTacToeDesktop` | la fenêtre, la boucle et un test sans écran |

Le code complet est un exemple du moteur : il compile donc toujours.
