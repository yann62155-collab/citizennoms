# Citizen Noms

Mod **serveur** NeoForge 21.1.215 (Minecraft 1.21.1, Java 21) pour le serveur RP Citizen.
Les admins changent le nom affiché d'un joueur : **chat**, **liste Tab** et **nom au-dessus de la tête**.
Rien à installer chez les joueurs : marche pour les joueurs PC et console (Geyser).

## Commandes (OP niveau 2 minimum)

| Commande | Effet |
|---|---|
| `/nom changer <joueur> <nouveau nom>` | change le nom affiché (immédiat si le joueur est connecté, sinon à sa prochaine connexion) |
| `/nom retirer <joueur>` | rend le vrai pseudo |
| `/nom voir <joueur>` | montre le vrai pseudo derrière un nom (et quel admin l'a donné) |
| `/nom liste` | tous les joueurs renommés (● connecté / ○ hors ligne) |

`<joueur>` accepte le vrai pseudo **ou** le nom actuel ; mets des guillemets s'il y a des espaces :
`/nom retirer "Jean Dupont"`.

## Règles

- 32 caractères max : lettres (accents compris), chiffres, espaces, `' - _ .`
- Au-dessus de la tête, Minecraft limite à 16 caractères : le nom est coupé, mais il reste complet dans le chat et le Tab.
- Deux joueurs ne peuvent pas avoir le même nom ; impossible de prendre le vrai pseudo d'un autre joueur connecté.
- Le skin est conservé.
- Chaque changement est écrit dans le log du serveur (qui, quand, ancien → nouveau nom).
- Sauvegarde : `world/data/citizennoms.dat`.

## À savoir

- Les commandes vanilla (`/tp`, `/give`…) attendent toujours le **vrai pseudo**. Cliquer sur un nom dans le chat pré-remplit `/tell <vrai pseudo>`, et `/nom liste` donne les correspondances.

## Compilation

GitHub Actions compile le JAR à chaque push et le publie dans les Releases (`citizennoms-1.0.0.jar`).
