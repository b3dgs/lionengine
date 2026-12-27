---
marp: true
theme: lionengine
size: 16:9
paginate: true
lang: fr
title: Le développement agentique sur LionEngine
description: Comment LionEngine v11 est spécifié, construit, vérifié et fusionné avec des agents de développement
header: '![](../docs/logo/lionengine-badge.svg)'
footer: LionEngine v11 - développement agentique
---

<!-- _class: lead -->
<!-- _paginate: false -->

![w:480](../docs/logo/lionengine-vector.svg)

# Le développement agentique sur LionEngine

Spécifications, barrières d'acceptation, lots, CI et plusieurs agents
sur un moteur de jeu Java

<!--
[0:00 - 1 min]
Bonjour. Je vais vous montrer comment j'ai mis en place le développement agentique sur LionEngine,
mon moteur de jeu 2D en Java.
Ce n'est pas une présentation sur un outil ou sur un modèle. Elle porte sur le processus autour des agents :
comment j'écris ce que je veux, comment le travail est découpé, ce qui décide qu'un changement est accepté,
et comment plusieurs agents travaillent en même temps sans se marcher dessus.
Tout ce que je montre est dans le dépôt, sur sa branche par défaut, main.
-->

---

# Le projet et le pari

- **LionEngine** : un moteur de jeu 2D en Java, bureau et Android
- **Version 11** : une réécriture depuis une branche vide, aujourd'hui la branche par défaut `main`
- Un propriétaire, qui **décide** ; des agents qui **proposent, écrivent et vérifient**

| Au 15 décembre 2026, après environ trois semaines et demie | |
|---|---|
| Exigences (`REQ-*`) | environ 350 |
| Décisions d'architecture (ADR) | environ 380 |
| Pages de fonctionnalité (lots) | 58 |
| Modules Maven | environ 50 |
| Fichiers Java / classes de test | environ 3300 / plus de 1000 |
| Jeux de démonstration | 6, plus une démo de profondeur |

<!--
[1:00 - 1 min]
Le contexte. LionEngine existe depuis des années ; la version 11 est une réécriture complète,
commencée sur une branche vide. La première décision est datée du 21 novembre 2026.
Trois semaines et demie plus tard, le dépôt contient environ 350 exigences, 380 décisions,
une cinquantaine de modules, plus de mille classes de test et huit petits jeux complets.
Je n'ai pas tapé ce code. Mon métier a changé : je décide, je relis, et j'entretiens le processus.
Le pari : un dépôt bien spécifié permet aux agents de produire, à ce rythme, du code auquel je peux faire confiance.
-->

---

# Ce qui rate quand on se contente d'un prompt

- L'agent **oublie** : une conversation n'est pas une mémoire
- Il **invente** : une API d'un autre moteur, une valeur par défaut que personne n'a choisie
- Il **décide en silence** : une ambiguïté devient un choix d'architecture implicite
- Il **rapporte avec optimisme** : « les tests passent » pour des tests jamais lancés
- Il **coûte** : les mêmes documents relus à chaque session
- Deux agents **se percutent** : même fichier, même numéro d'ADR

> Chaque élément du dispositif répond à l'un de ces six échecs.

<!--
[2:00 - 1 min]
Avant la solution, les problèmes. Je les ai tous rencontrés.
Un agent oublie, parce qu'un historique de conversation n'est ni partagé ni durable.
Il invente une API plausible, souvent tirée d'une ancienne version de LionEngine.
Il cache une décision : le document ne dit rien, alors il choisit une valeur et continue.
Il écrit un beau rapport qui dit que tout est vert alors que la commande n'a jamais été lancée.
Il brûle des jetons à relire toute la documentation à chaque fois.
Et quand je lance deux agents, ils modifient le même tableau et prennent le même numéro d'ADR.
Gardez ces six points en tête : chaque diapositive qui suit répond à l'un d'eux.
-->

---

# Principe 1 : le dépôt est la mémoire partagée

- Aucun agent ne s'appuie sur un historique de conversation
- Tout ce dont un agent a besoin est **dans le dépôt** :
  `AGENTS.md`, exigences, ADR, questions ouvertes, pages de fonctionnalité, index d'API, exemples
- Un passage de relais est **un commit plus un prompt de lot**, jamais un résumé de discussion
- Les mêmes règles pour tous les agents et tous les outils

```text
AGENTS.md            les règles de travail, toujours en contexte
docs/requirements.md ce qui doit être vérifiable        (REQ-*)
docs/decisions/      pourquoi, et ce qui a été choisi   (ADR-NNNN)
docs/open-questions  ce qui n'est pas encore décidé     (OQ-NNN)
docs/features/       tout ce qu'un lot doit implémenter
docs/api-index.md    comment utiliser le moteur, par tâche
lionengine-examples  compilés et exécutés par le build
```

<!--
[3:00 - 1 min]
Premier principe, et le plus important : le dépôt est la mémoire.
Quand une session s'arrête et qu'une autre commence, éventuellement avec un autre outil ou un autre modèle,
elle trouve tout dans des fichiers : les règles, les exigences, les décisions, les questions ouvertes,
et la page de la fonctionnalité à implémenter.
Le relais entre deux agents, c'est un commit et un prompt de trente lignes qui liste les fichiers exacts à lire.
Cela répond au premier échec : l'agent oublie, le dépôt non.
-->

---

# `AGENTS.md` : un seul point d'entrée, tous les outils

- **Codex** lit `AGENTS.md` ; **Claude Code** lit `CLAUDE.md`, qui ne fait que l'importer
- Dix sections courtes : langue, source de vérité, interdictions, procédure, règles Java, tests, commits, fin de tâche, écrire un jeu, changer l'architecture
- Des fichiers imbriqués pour ce qui ne concerne qu'un dossier : `lionengine-showcase/AGENTS.md`, `website/AGENTS.md`
- **Budget en jetons des instructions**
  - une règle utile à toute tâche : une phrase dans `AGENTS.md`
  - une étape d'un type de tâche : sa **compétence** (skill)
  - une leçon rencontrée une fois : le fichier de pièges de sa plateforme

<!--
[4:00 - 1 min]
Le point d'entrée est un seul fichier, AGENTS.md. Codex le lit directement, Claude Code lit CLAUDE.md,
une ligne qui l'importe. Le contrat est donc le même quel que soit l'outil.
Il contient des interdictions comme : ne pas inventer d'API, ne pas cacher une ambiguïté,
ne pas prendre une compilation réussie pour une validation fonctionnelle,
ne jamais affirmer qu'un test a été lancé s'il ne l'a pas été.
Ce fichier est dans le contexte de chaque session et de chaque sous-agent : chaque ligne a un coût.
La règle : ce dont tout le monde a besoin va ici en une phrase, le reste va dans une compétence
ou un fichier de pièges, lu seulement par la tâche concernée.
-->

---

# Écrire la spécification

<div class="cols">
<div>

**Un propriétaire par fait**

| Fait | Propriétaire |
|---|---|
| Le pourquoi d'un choix | l'ADR |
| Ce qui doit être vérifiable | `requirements.md` |
| Les règles en vigueur | la page de fonctionnalité |
| Vue d'ensemble | `how-the-engine-works.md` |

En cas de conflit : **le code et son test tranchent** ; on corrige le document. Pas encore construit : **exigence, puis page de fonctionnalité, puis contrats**.

</div>
<div>

**Des identifiants stables**

- `REQ-AUDIO-004`, `ADR-0218`, `OQ-170`
- jamais réutilisés
- une matrice de traçabilité : exigence, décision, test
- commits et pull requests portent un pied `Refs:`

</div>
</div>

<!--
[5:00 - 1 min 15]
La spécification maintenant. Elle est en couches, et chaque fait a exactement un propriétaire.
L'ADR porte le pourquoi d'un choix ; on l'ouvre par son numéro, seulement quand on a besoin d'une raison. Le fichier des exigences porte ce qui doit être vérifiable.
La page de fonctionnalité porte les règles en vigueur, au présent : comportements, valeurs par défaut, limites,
ordre des opérations. L'historique reste dans git : aucun document ne raconte ce que le moteur faisait avant.
Les autres documents résument et renvoient.
Quand un document contredit le code et le test qui le prouve, c'est le document qui a tort, et on le corrige.
Seule exception : une exigence. C'est mon contrat ; l'agent signale l'écart et je dis de quel côté est l'erreur.
Là où rien n'est encore construit, l'ordre est fixé : exigence, page de fonctionnalité, contrats.
Tout a un identifiant stable, et une matrice de traçabilité relie chaque exigence à sa décision et à ses tests.
C'est ce qui permet à un agent, et à moi, de vérifier la cohérence sans tout relire.
-->

---

# Les statuts : qui a le droit de décider

| Statut | Sens pour un agent |
|---|---|
| `VALIDATED` / `ACCEPTED` | contractuel : implémenter tel qu'écrit |
| `PROPOSED` | une hypothèse de travail, **pas** une autorisation |
| `TO BE DEFINED` | **s'arrêter et demander** ; sans personne : noter une question ouverte, énoncer l'hypothèse, rester réversible |

- Un agent propose, **le propriétaire décide**, l'ADR l'enregistre
- Le corps d'un ADR accepté n'est jamais modifié : un nouvel ADR le remplace
- Aucune valeur par défaut choisie par un agent : une valeur manquante est un **manque à signaler**

<!--
[6:15 - 1 min]
Le deuxième échec était la décision silencieuse. La réponse : un statut sur chaque document.
Validé veut dire contractuel. Proposé veut dire : c'est une idée, ne construis pas dessus comme sur un fait.
À définir veut dire : arrête-toi et demande-moi. S'il n'y a personne, parce que l'agent tourne la nuit,
il écrit la question dans les questions ouvertes, énonce son hypothèse dans son rapport,
et garde le travail réversible.
Une décision acceptée n'est jamais réécrite : une nouvelle la remplace, l'historique des choix reste lisible.
Et un agent ne choisit jamais une valeur par défaut tout seul. C'est strict ; c'est ce qui fait que
ces 380 décisions restent les miennes.
-->

---

# De l'idée à la décision : le dossier de décision

1. **Discuter** dans un chat avec un contexte minimal : options, compromis, impacts
2. **Écrire un dossier de décision** : options, recommandation, exigences modifiées, fichiers attendus
3. **Décider** : je réponds en une ligne, `1B 2A 3ok`
4. **Propager** : un agent qui a tout le dépôt modifie chaque fichier concerné et lance les vérifications

- Ce qui n'est pas déclaré comme décidé reste une proposition
- Fonctionne **depuis un téléphone** : le dossier est une issue GitHub, les étiquettes `claude-plan` puis `claude-apply` lancent le workflow

<!--
[7:15 - 1 min 15]
Comment une idée devient-elle une décision sans que j'écrive les ADR à la main ?
Je discute dans un simple chat, avec seulement les quelques fichiers utiles : c'est peu coûteux.
Le chat produit un dossier de décision : des décisions numérotées, chacune avec ses options et une recommandation.
Je réponds en une ligne : un B, deux A, trois ok.
Ensuite un agent qui a tout le dépôt l'applique : exigences, ADR, traçabilité, questions ouvertes,
et lance la vérification de la documentation.
Je peux faire toute la boucle depuis mon téléphone : le dossier est une issue, une étiquette demande le plan,
une autre l'applique.
Une décision est facile à prendre et coûteuse à oublier : le processus la rend facile à enregistrer.
-->

---

# Pages de fonctionnalité et lots

- Une **page de fonctionnalité** (`docs/features/`) contient chaque règle et valeur par défaut en vigueur d'un domaine
- Le travail est découpé en **lots** : un lot = un ensemble de changements relisible, planifié dans son prompt
  - un module, un contrat, ses tests
  - son exemple compilé et sa ligne d'index d'API
  - sa documentation, mise à jour par ses sources
- L'en-tête de la page donne son état, sa section « Not done » ce qui reste : ni journal, ni date
- La page indique son **impact sur l'éditeur** : un changement du moteur qui casse l'éditeur fait échouer le build

> Ce sont les petits lots qui rendent efficace un modèle plus petit, ou un contexte plus petit.

<!--
[8:30 - 1 min]
L'unité de travail est le lot. Une page de fonctionnalité décrit un domaine, par exemple l'audio
ou la carte de tuiles, et énonce ses règles telles qu'elles sont. Le travail est découpé en lots. Un lot, c'est un module, un contrat, ses tests,
son exemple et sa documentation. Il doit pouvoir être relu dans une seule pull request.
L'en-tête de chaque page donne son état, et sa dernière section ce qui n'est pas fait ;
le tableau d'état global est généré à partir de ces en-têtes, personne ne tient un état à la main.
La taille compte : un lot doit tenir dans le contexte du modèle qui l'implémente, avec de la marge pour travailler.
-->

---

# Le prompt de lot : trente lignes, rien d'implicite

```text
Model: <model>. Effort: <level> (<one reason>).
Implement <title of the batch> of docs/features/<feature>.md ...
Depends on: <batch or pull request | nothing>.
Files you may edit:      lionengine-<module>/**, docs/features/<feature>.md ...
Reserved IDs:            ADR-<NNNN> to ADR-<NNNN>; OQ-<NNN> ...
Build tier:              standard | full (reason)
Files to read (exact):   sections, closest classes, one example
Points to ask me first:  in one round, recommended option first
Scope / Tests / Acceptance: observable results
```

- Chaque rapport de lot **se termine par le prompt du lot suivant**
- Les règles permanentes ne sont pas répétées : elles vivent dans la compétence

<!--
[9:30 - 1 min]
Chaque lot démarre par un prompt qui suit un modèle, écrit en anglais comme tout le dépôt.
Il nomme le modèle et l'effort de raisonnement. Il déclare les fichiers que le lot peut modifier
et les identifiants qu'il peut prendre ; j'y reviens pour le travail en parallèle.
Il liste les fichiers exacts à lire, avec les sections, et non « la documentation ».
Il liste les points à me demander d'abord, en un seul tour, l'option recommandée en premier.
Et il donne l'acceptation sous forme de résultats observables : un nom de test, une valeur mesurée,
une vérification qui affiche OK.
Le plus agréable : chaque lot termine son rapport en écrivant le prompt du suivant. La chaîne s'alimente seule.
-->

---

# Les compétences : une liste de contrôle par tâche

| Compétence | Pour |
|---|---|
| `project-orchestration` | transformer une demande simple en lots, les coordonner |
| `engine-batch` | un changement du moteur : ordre du travail, boucle de build, séquence avant push |
| `showcase-creation` | un jeu jouable à partir d'une idée informelle |
| `graphics-improvement` | sprites, animation, rendu, vérifiés par captures d'écran |
| `ci-improvement` | diagnostiquer un échec, réduire le temps de build |

- Un seul texte dans `.claude/skills/`, une entrée qui y renvoie dans `.agents/skills/` : même nom dans les deux outils
- Une compétence ne coûte que sa description tant qu'elle n'est pas utilisée
- **Fichiers de pièges** : chaque leçon d'un lot précédent, lue seulement par le lot concerné

<!--
[10:30 - 1 min]
Les compétences, les skills, sont les listes de contrôle. Il y en a cinq, une par type de tâche.
La plus utilisée est engine-batch : l'ordre du travail, la boucle de build rapide, la séquence avant un push,
et des liens vers des fichiers de pièges : barrières de qualité Java, Android, bureau, mise en place de l'environnement.
Chaque fois qu'un agent perd une heure sur quelque chose, la leçon va dans un fichier de pièges,
dans la même pull request. L'agent suivant ne la paie pas une seconde fois.
Une compétence coûte une ligne de description dans le contexte tant qu'elle n'est pas chargée :
je peux avoir des listes détaillées sans les payer à chaque session.
Une vérification échoue si une compétence n'existe que pour un seul outil.
-->

---

# Barrière d'acceptation 1 : avant le push

Une compilation n'est **pas** une validation. Chaque changement passe, en local :

- `mvn -B verify` : tests, checkstyle b3dgs, `-Xlint:all -Werror`, doclint sur les API publiques
- Vérifications structurelles, scripts Python sans dépendance :
  - `check-modules.py` : frontières des modules, aucun type de frontend dans une API du cœur
  - `check-api-index.py` : chaque API publique est indexée, avec un exemple
  - `check-provenance.py` : origine et licence de chaque ressource
  - `check-docs.py` : liens, orphelins, identifiants, statuts, régions générées
- `check-sonar.py` : une analyse SonarCloud du dernier commit, **avant** le premier push

> « Ne jamais affirmer qu'un test a été lancé s'il ne l'a pas été. Rapporter chaque commande et son résultat. »

<!--
[11:30 - 1 min 15]
La barrière d'acceptation maintenant, à deux niveaux. Le premier est local, avant le push.
Le build est strict : les avertissements sont des erreurs, la Javadoc est vérifiée sur chaque membre public,
checkstyle tourne.
Puis des scripts vérifient ce qu'un compilateur ne peut pas vérifier : qu'aucun module du cœur ne dépend
d'AWT ou d'OpenGL, que chaque API publique a sa ligne dans l'index et un exemple compilé,
que chaque sprite et chaque son a une origine et une licence enregistrées,
et que la documentation est cohérente : pas de lien cassé, pas d'exigence indéfinie, pas de tableau généré périmé.
Sonar tourne avant le premier push : la pull request ne découvre pas quarante problèmes.
Et le rapport doit lister chaque commande et son vrai résultat. Jamais d'option pour sauter une étape.
-->

---

# Barrière d'acceptation 2 : la CI décide, pas l'agent

- Le rapport de l'agent n'est **pas** l'acceptation : ce sont les vérifications de la pull request

| Niveau | Quand | Jobs |
|---|---|---|
| Documentation seule | seul du Markdown change | `docs-check` |
| **Standard** | tout autre changement | `linux`, `desktop (windows)`, vérifications Android planifiées |
| **Complet** | un chemin de `full-build-paths.txt`, ou l'étiquette `full-build` | toutes les suites, Android complet, macOS, JDK 25, une architecture (les quatre dans la barrière quotidienne) |

- Une vérification donne le résultat : `required (standard)` ou `required (full)`
- `build-tier.py` donne le niveau d'une liste de chemins modifiés
- Tests sélectionnés selon l'impact ; cible : une médiane de dix minutes en standard

<!--
[12:45 - 1 min 15]
Deuxième niveau : la CI. La règle est écrite : ce sont les résultats de la CI qui décident
qu'un lot est accepté, pas le rapport de l'agent. C'est la réponse au rapport optimiste.
Mais avec des dizaines de pull requests par jour, tout lancer partout est trop lent et trop cher.
Il y a donc des niveaux. Un changement de documentation ne lance que la vérification de la documentation.
Un changement normal lance le build standard : Linux, Windows, et les vérifications Android
que ses fichiers demandent.
Un changement sur un chemin sensible à la plateforme, ou étiqueté full-build, lance tout :
macOS, JDK 25, Windows 32 bits, ARM64, le passage Android complet sur émulateur.
Une seule vérification requise résume le niveau : la règle de fusion reste simple.
-->

---

# La barrière quotidienne et la règle de publication

- Chaque jour à 02:23 UTC : le **build complet** de `main`, s'il y a de nouveaux commits
- Une barrière rouge ouvre l'issue `Full build gate failed on main`
- Tant qu'elle est ouverte, **sa correction passe avant tout autre lot**
- **Une version n'est publiée que depuis un commit dont la barrière est verte**

Entre deux barrières, la branche n'est prouvée que sur Linux x64, Windows x64 et Android : un risque énoncé et accepté. Un job du build complet **sans runner** (macOS, Windows ARM64) passe avec un avertissement ; un job lancé et en échec bloque.

Jamais, pour obtenir du vert :

- sauter, désactiver ou mettre en quarantaine un test
- retirer un chemin de la liste du build complet
- fusionner malgré une vérification rouge ou manquante

<!--
[14:00 - 1 min]
Les niveaux ont un prix : entre deux builds complets, la branche n'est prouvée que sur trois plateformes.
Donc chaque nuit le build complet tourne sur la branche principale. S'il échoue, il ouvre une issue
automatiquement, avec les jobs en échec et les commits depuis le dernier passage vert.
Et la règle pour les agents est dans AGENTS.md : tant que cette issue est ouverte,
la corriger passe avant tout autre lot. Une publication exige une barrière verte sur son commit exact.
C'est un compromis assumé : de la vitesse sur chaque pull request, la preuve complète une fois par jour.
Un détail pratique : GitHub n'a souvent pas de runner macOS ou Windows ARM64. Un job qui n'a jamais lancé
son build passe avec un avertissement, la fusion n'attend donc pas une machine ; un job lancé et en échec bloque toujours.
Et une courte liste de choses qu'on ne fait jamais pour obtenir du vert.
-->

---

# Fusion automatique : le propriétaire n'est pas le goulot

- Éligibles : branches `claude/*`, `codex/*`, `packet/*`, `ccr-*` d'un auteur autorisé
- **Chaque commit signé** ; fusion en squash uniquement, donc GitHub signe le résultat
- Fusion par un workflow dès que la vérification requise passe **sur le résultat de la fusion**
- Le code de la pull request tourne dans un job en lecture seule, sans secret ; seul le job de fusion détient le jeton d'écriture
- En retard ou en conflit : `update-agent-branches.yml` fusionne la base, régénère les documents et relance le build
- Branches d'agents locaux `local/*` : fusionnées seulement après une revue cloud qui pose `cloud-reviewed` ; tout push retire l'étiquette

**Seul le propriétaire valide les décisions. Les machines valident le code.**

<!--
[15:00 - 1 min 15]
Si je devais cliquer sur « fusionner » pour chaque pull request, je serais le goulot d'étranglement.
Donc, pendant cette phase de mise au point, les pull requests des agents se fusionnent seules
quand leurs vérifications passent.
La sécurité est dans les conditions : une liste d'auteurs autorisés, des préfixes de branche connus,
chaque commit signé, et des vérifications lancées sur le résultat de la fusion, pas sur la branche seule.
Le code de la pull request ne voit jamais un jeton d'écriture.
Quand une pull request prend du retard, un workflow la met à jour et la reconstruit.
Le partage est net : les décisions, c'est moi qui les valide, par les statuts ; le code, ce sont les machines.
Et le travail d'un modèle local demande une étape de plus : une revue par un modèle cloud ou par moi.
-->

---

# Le déroulement d'une mission

```text
demande ──> plan ──> lot 1 ──> lot 2 ──> ... ──> avant push ──> 1 PR ──> CI ──> fusion
          questions    │ build + tests │          vérifications        suivi    build de la
          en un tour   └ 1 commit signé par lot ┘                    + correctifs  fusion vérifié
```

- Une branche depuis `origin/main`, un **commit signé par lot**, chacun construit et testé avant le suivant
- Un push avant la fin est une sauvegarde : il n'ouvre rien
- **Une seule pull request**, ouverte prête à relire, quand tous les lots sont faits et que les vérifications locales passent
- L'agent suit les vérifications, corrige un échec sur la même branche, et s'assure de la fusion
- Une demande de plan ou de discussion ne modifie aucun fichier

<!--
[16:15 - 1 min]
Mis bout à bout, une mission ressemble à ceci, et c'est pareil pour tous les agents et tous les outils.
Je décris ce que l'utilisateur doit pouvoir faire, ce qui ne doit pas changer, et à quoi ressemble un bon résultat.
L'agent planifie, me pose ses points ouverts en un seul tour, puis implémente lot après lot sur une branche,
un commit signé par lot, chacun construit et testé.
Une pull request à la fin, quand tout passe en local. Ensuite il surveille la CI, corrige ce qui échoue,
et vérifie le build du commit de fusion.
Je reçois une seule chose à relire, avec un commit par lot et un rapport par lot.
-->

---

# Optimiser : les documents générés

**Problème** : chaque lot modifiait les mêmes tableaux partagés, donc deux pull requests étaient toujours en conflit.

**ADR-0218** : un lot modifie de petits **fichiers sources** ; les tableaux partagés sont **générés**.

| Région générée | Source |
|---|---|
| tableau d'état de `features/README.md` | l'en-tête de chaque page |
| listes des décisions | un fichier par décision, `decisions/index/NNNN.txt` |
| questions « ouvertes maintenant » | un fichier par question |
| index d'API par tâche | un fichier par partie de module |
| matrice de traçabilité | un fichier par domaine d'exigences |

`generate-docs.py` les écrit, `check-docs.py` échoue tant qu'une région est périmée, un pilote de fusion git les résout.

<!--
[17:15 - 1 min]
Les optimisations maintenant ; elles sont nées de la douleur.
La première : les documents partagés. La liste des décisions, l'index d'API, la matrice de traçabilité,
le tableau d'état : chaque lot ajoutait une ligne à la fin des mêmes fichiers.
Deux pull requests, un conflit, à chaque fois.
Le correctif : chaque lot écrit un petit fichier source à lui, et un script génère les tableaux partagés.
La vérification échoue quand une région générée est périmée ou modifiée à la main,
et un pilote de fusion git régénère au lieu de créer un conflit.
Un seul endroit par fait, c'est aussi une économie de jetons : un détail est écrit une fois et lié, jamais copié.
-->

---

# Optimiser : le bon modèle, le bon effort

| Niveau de modèle | Travail |
|---|---|
| Petit (Haiku) | corrections de documentation, balayages, lancer les vérifications, lire les journaux de CI |
| Moyen (Sonnet) | un lot sur un contrat validé, des tests, des correctifs Sonar |
| Grand (Opus) | premier lot ou nouvelle API publique, ADR, inter-modules, performance, Android/DEX |
| Le plus grand | la revue intégrée, les passages sans surveillance sur plusieurs sujets |

- Chaque prompt nomme son **modèle et son effort** (`low` à `max`), choisis d'après le lot
- Les sous-agents portent les leurs : `docs-checker` (petit, faible), `test-writer` (moyen, moyen)
- Une tâche plus dure que son niveau **s'arrête et monte d'un niveau** au lieu d'être forcée
- Périmètre de lecture : la vitrine (environ 900 fichiers) et le site sont exclus sauf si la tâche les nomme

<!--
[18:15 - 1 min 15]
Deuxième optimisation : le coût. Toutes les tâches n'ont pas besoin du modèle le plus fort.
Un balayage de mentions périmées ou la lecture d'un journal de CI va au plus petit modèle.
Un lot qui applique un contrat validé, avec un lot précédent à copier, va au modèle moyen.
Le grand modèle sert à la première API publique d'un module, aux décisions et au travail inter-modules.
Le plus grand est réservé à la revue intégrée et aux longs passages sans surveillance, pas à un lot isolé.
Le prompt de chaque lot porte cette recommandation, avec une raison.
Et une tâche qui se révèle plus dure que prévu s'arrête et remonte, plutôt que d'être forcée.
Enfin, on dit aux agents ce qu'il ne faut pas lire : la vitrine, c'est neuf cents fichiers
dont aucune tâche du moteur n'a besoin.
-->

---

# Multi-agents 1 : des lots en parallèle

- **Fichiers déclarés** : chaque prompt liste les fichiers que son lot peut modifier
- **Règle de répartition** : deux lots tournent ensemble seulement si leurs ensembles sont **disjoints**
- **Identifiants réservés** : chaque prompt réserve ses numéros d'ADR et d'`OQ-*`, au-dessus du plus haut numéro pris
- `dispatch-check.py <prompts>` : échoue si des ensembles ou des plages se chevauchent, avant le départ des lots
- `dispatch-check.py --changed <prompt>` : compare une branche à son propre prompt avant le push
- `update-branch.py` : fusionne la base, régénère, relance les vérifications ; on ne résout à la main qu'un vrai conflit

<!--
[19:30 - 1 min 15]
Plusieurs agents maintenant. Première forme : des sessions indépendantes en parallèle, chacune sur son lot.
Le dernier échec était la collision. La réponse tient en trois parties.
Chaque prompt déclare les fichiers que le lot peut modifier : un dossier de module, une section d'un document partagé.
Deux lots ne démarrent ensemble que si ces ensembles sont disjoints ; un script le vérifie à partir des prompts.
Et chaque prompt réserve ses numéros d'ADR et de questions ouvertes : deux agents n'écrivent jamais deux fois l'ADR 0398.
Avant le push, le même script compare ce que la branche a réellement modifié à ce qu'elle avait déclaré.
Avec les documents générés par-dessus, les pull requests parallèles se fusionnent sans que je résolve quoi que ce soit.
-->

---

# Multi-agents 2 : une session, plusieurs sous-agents

**ADR-0309**, pour une liste de demandes liées traitées sans surveillance :

- **Un orchestrateur, une branche, une pull request**
- Il découpe la demande en lots et lance chacun comme **sous-agent local**, sur le plus petit modèle qui convient
- `Mode: sequential`, ou `Mode: parallel (max N)` avec un **worktree git** par sous-agent
- Les sous-agents **committent, ne poussent jamais** ; chacun rend un court rapport
- L'orchestrateur fusionne dans un ordre fixe, reconstruit, fait la passe finale, ouvre la pull request
- Un **journal des jetons** par lot dans la description de la pull request

Compromis : un seul passage de CI et pas de mises à jour de branche en chaîne, contre une pull request plus grosse à relire.

<!--
[20:45 - 1 min]
Deuxième forme : une session qui orchestre des sous-agents. C'est ce que j'utilise le plus aujourd'hui.
Je donne une liste de demandes liées. L'orchestrateur, sur un modèle fort, planifie et découpe.
Chaque lot est exécuté par un sous-agent sur un modèle moins cher, l'un après l'autre,
ou en parallèle dans des worktrees séparés quand les fichiers déclarés sont disjoints.
Les sous-agents committent et rendent compte ; seul l'orchestrateur pousse et ouvre l'unique pull request.
Il note les jetons de chaque lot : je vois ce que chaque partie a coûté.
Le gain : un passage de CI et une vérification avant push au lieu de dix.
Le prix : une pull request plus grosse, qui reste lisible parce qu'elle a un commit par lot.
-->

---

# Multi-agents 3 : des modèles locaux chez moi

- Trois PC Windows, cartes graphiques de 8 à 16 Go de VRAM, modèles à poids ouverts
- **Ce qui est délégué** : exemples, lignes d'index d'API, Javadoc d'une API déjà en place ; plus tard, des lots bornés
- **Critères** : un contrat décrit, chaque valeur par défaut énoncée, un module, une acceptation qui est une liste de commandes
- **Relais** : un fichier de tâche en entrée, une branche `local/` et un rapport en sortie
- **Escalade** : un point `TO BE DEFINED` arrête l'agent ; il ne décide jamais
- **Barrière de fusion** : un modèle cloud ou le propriétaire relit, puis l'étiquette `cloud-reviewed`

État actuel : dispositif et règles validés ; le banc d'essai des modèles (`OQ-170`) sera le premier passage local.

<!--
[21:45 - 1 min]
Troisième forme : des modèles locaux sur mes propres machines. Les agents cloud raisonnent bien
mais coûtent des jetons ; mes trois PC ont des cartes graphiques qui dorment.
L'idée : leur donner le travail gourmand en jetons et bien spécifié : exemples, Javadoc, lignes d'index.
Les règles sont plus strictes : un périmètre fermé, chaque valeur énoncée, une acceptation qu'une machine peut lancer.
Le résultat revient sur une branche préfixée local, et il n'est jamais fusionné sans une revue
par un modèle cloud ou par moi.
Je suis honnête sur l'état : le processus, les fichiers de tâche et la barrière de fusion sont en place et validés ;
le banc d'essai qui dira quel modèle local est assez bon est encore une question ouverte.
-->

---

# Exemples et index d'API : contre les API inventées

- `lionengine-examples` : **un exemple compilé par capacité**, construit et exécuté par le build
- `docs/api-index.md` : comment faire une tâche, avec la classe et son exemple
- Un changement d'API publique n'est **pas terminé** sans son exemple et sa ligne d'index
- Règles pour écrire un jeu avec le moteur :
  - utiliser **uniquement** ce qui est dans le code, la Javadoc ou l'index d'API
  - ne jamais s'appuyer sur d'autres moteurs ni sur d'anciennes versions de LionEngine
  - « Une méthode qui ne compile pas n'existe pas : chercher la bonne »
  - il manque quelque chose au moteur : ouvrir une **demande de changement du moteur**, jamais de contournement dans le jeu

<!--
[22:45 - 45 s]
Le problème de l'invention. Les modèles connaissent d'anciennes versions de LionEngine et d'autres moteurs ;
leurs API diffèrent.
La réponse est l'exemple compilé. Chaque capacité en a un, petit, construit et exécuté avec les tests.
L'index d'API est organisé par tâche : jouer un son, dessiner une carte de tuiles ;
il pointe vers la classe et l'exemple.
Un agent qui écrit un jeu copie l'exemple le plus proche.
Et la boucle de compilation après chaque changement est le détecteur de méthodes inventées le moins cher qui soit.
-->

---

# La vitrine : huit jeux comme preuve

<div class="shots">

![](../docs/images/showcase-bog-and-bone.png) ![](../docs/images/showcase-grim-hollow.png) ![](../docs/images/showcase-fox-hop.png)
![](../docs/images/showcase-star-moth.png) ![](../docs/images/showcase-pearl-puff.png) ![](../docs/images/showcase-neon-rally.png)

</div>

Stratégie en temps réel, hack and slash, plateforme, tir, labyrinthe, jeu de balle,
course sur route, duel :
tous sur la seule **API publique**, sur bureau et Android avec le même code.

<!--
[23:30 - 45 s]
Les tests unitaires prouvent des modules. Ils ne prouvent pas que le moteur est utilisable.
La vitrine, le showcase, contient donc huit petits jeux complets de huit genres, écrits par des agents
sur la seule API publique : Bog and Bone, Grim Hollow, Fox Hop, Star Moth, Pearl Puff, Neon Rally,
Copper Coast, Crimson Fell.
Ils ont des menus, de la musique, des réglages, six langues, le tactile et la manette,
et ils tournent sur Android avec le même code.
Aucun module du moteur n'en dépend, mais le build complet les compile : un changement du moteur
qui casse un jeu échoue.
Quand un jeu a besoin de quelque chose qui manque, cela devient une demande de changement du moteur.
Ce sont les jeux qui tirent le moteur.
-->

---

# Des agents qui regardent le jeu

- `scripts/screenshot-game.sh <game> <out.png> key:Return wait:4 down:Right ...`
  lance un jeu sur un écran virtuel, joue des touches, enregistre des captures ; l'agent **lit les images**
- Une référence avant le changement, la même séquence après : un contrôle, pas un test
- Chaque texte vu par le joueur est dans des fichiers de chaînes, en **six langues**, écrits dans le même changement
- Sprites, tuiles et sons sont **générés par des scripts Python** gardés dans le dépôt : reproductibles, relisibles comme un diff, origine et licence enregistrées pour chaque ressource
- Empaquetage sans Java ni IDE : des workflows manuels produisent un paquet bureau ou Android
- L'éditeur : chaque fichier de données des exemples et de la vitrine fait l'aller-retour par lui

<!--
[24:15 - 45 s]
Pour le travail visuel, les tests ne suffisent pas non plus. Un script lance le jeu sur un écran virtuel,
appuie sur des touches, et enregistre des captures que l'agent regarde ensuite.
Il prend une référence avant son changement et compare après.
C'est ainsi que les sprites, les animations et les menus sont relus par l'agent lui-même avant que je les voie.
Un choix compte beaucoup ici : l'agent ne me livre pas des fichiers image. Il écrit un script Python qui dessine
les sprites et les tuiles et synthétise les sons, de façon déterministe. On le relance, on obtient les mêmes fichiers.
Une ressource est donc reproductible, un changement de sprite est un diff de code lisible,
et l'origine et la licence sont claires.
Les autres règles des jeux sont des barrières du même genre, comme tout le texte du joueur en six langues
dans le même changement.
-->

---

# Le site de tutoriels

- Pour **les personnes**, pas un contrat : `docs/` reste la source de vérité
- VitePress, quatre chapitres : le moteur, les bases, un morpion, un jeu de plateforme
- Anglais et français, mêmes chemins ; déployé sur GitHub Pages par un workflow
- **Aucun code écrit à la main** : chaque extrait est un bloc `// #region` d'un exemple compilé
- `check-website.py` : un changement du moteur qui renomme une région ou un exemple signale les pages à corriger
- Son propre `website/AGENTS.md` : lecteur, ton, plan d'une page ; lu seulement pour une tâche du site

<!--
[25:00 - 45 s]
Dernière pièce : le site, le tutoriel pour les humains.
Il est lui aussi écrit par des agents, avec son propre fichier d'instructions sur le lecteur et le ton.
Le choix de conception important : aucun code n'est tapé dans une page.
Chaque extrait est une région nommée d'un exemple compilé.
Le tutoriel ne peut donc pas montrer du code qui ne compile pas, et une vérification dit quelles pages
mettre à jour quand un exemple change.
C'est le seul endroit du dépôt où le français est permis, comme traduction de la page anglaise.
-->

---

# Ce que je garderais, sur n'importe quel projet

1. **Écrire les décisions**, avec des statuts : un agent peut tout proposer, ne rien décider
2. **De petits lots à l'acceptation observable** : un nom de test, une valeur mesurée
3. **Les machines acceptent le code** : barrières locales, puis CI ; jamais le rapport
4. **Des exemples qui compilent** valent mieux que n'importe quelle quantité de prose
5. **Chaque leçon devient un fichier** : une règle, une étape ou un piège
6. **Concevoir pour le parallèle** : fichiers déclarés, identifiants réservés, documents générés
7. **Dépenser là où ça compte** : le modèle et l'effort suivent la tâche
8. **Garder une revue intégrée** : une passe en lecture seule par le modèle le plus fort

<!--
[25:45 - 1 min]
Pour conclure, ce que j'emporterais sur n'importe quel projet.
Écrire les décisions et leur donner un statut. Découper le travail en petits lots,
avec une acceptation qu'une machine peut observer. Laisser les machines accepter le code.
Investir dans des exemples compilés. Transformer chaque leçon en un fichier que le prochain agent lira.
Concevoir pour le travail en parallèle dès le début. Choisir le modèle selon la tâche.
Et de temps en temps, lancer une revue complète en lecture seule avec le modèle le plus fort :
le premier décembre, un tel passage de nuit a relu toute la branche et écrit un rapport
avec des constats classés par gravité, qui sont devenus des lots de suivi.
Le processus est lui-même un produit : il est versionné, relu, et il s'améliore dans les mêmes pull requests que le code.
-->

---

<!-- _class: lead -->
<!-- _paginate: false -->

# Questions ?

`github.com/b3dgs/lionengine`, branche `main`

Commencer par `AGENTS.md`, puis `docs/agent-workflow.md` et `docs/change-process.md`

<!--
[26:45]
Merci. Tout est public dans le dépôt. S'il ne fallait lire que trois fichiers : AGENTS.md,
docs/agent-workflow.md et docs/change-process.md.
Je réponds volontiers à vos questions.
-->
