# Gestion de Cabinet Médical (v2) — JavaFX + SQLite

## Lancer dans Eclipse
1. File → Import → Maven → Existing Maven Projects → dossier `cabinet-medical-v2`.
2. Deux points d'entrée (clic droit → Run As → Java Application) :
   - `com.cabinet.LauncherMinistere` : **espace du ministère** (seul l'administrateur peut s'y connecter).
   - `com.cabinet.Launcher` : **application remise aux médecins, secrétaires et patients** (le rôle Administrateur n'existe pas).
3. Les deux utilisent le même fichier `cabinet.db` (la « base nationale » simulée).

Compte du ministère par défaut : `admin` / `admin123` (changement obligatoire à la première connexion).
Si vous avez une ancienne `cabinet.db` (v2), elle est mise à niveau automatiquement ; le plus simple reste de la supprimer.

## Qui fait quoi (v4)
| Acteur | Crée / gère | Voit |
|---|---|---|
| Ministère (admin) | médecins ; comptes **médecin** et **secrétaire** (mot de passe généré, affiché une fois) | médecins, comptes du personnel, statistiques anonymes — jamais les patients |
| Médecin | ses patients ; leurs rendez-vous ; le **compte de ses patients** (identifiant = téléphone, mot de passe généré) | ses patients et ses rendez-vous |
| Secrétaire | comme le médecin auquel elle est rattachée (choisi par le ministère à la création du compte) | idem |
| Patient | rien (lecture seule) | ses rendez-vous, **la durée de ses visites**, les médecins qui le suivent |

- Tout mot de passe remis par un tiers est **temporaire** : changement obligatoire à la première connexion ; bouton « Changer le mot de passe » dans le menu.
- Un médecin peut réinitialiser le mot de passe d'un de ses patients ; le ministère celui d'un médecin / d'une secrétaire.
- Un patient peut être suivi par plusieurs médecins (table `suivi`) : si le numéro existe déjà, il est rattaché au médecin à condition que la date de naissance corresponde.
- **Durée de visite** : choisie à la création du rendez-vous (15 à 90 min), ajustable à la modification (ex. durée réelle). Affichée dans la liste, l'agenda et le tableau de bord (durée moyenne ; graphique des dernières visites côté patient).
- Un médecin ne peut pas avoir deux rendez-vous qui se **chevauchent** (durée prise en compte).

## Ordonnances, pharmacies et coordination entre médecins (v5)
- **Pharmacies** : annuaire géré par le ministère (code, nom, adresse, téléphone, de garde), consultable par les médecins et les patients ; les pharmacies de garde sont en tête.
- **Comptes pharmacien** : créés par le ministère et rattachés à une pharmacie (même mot de passe temporaire que pour les médecins).
- **Ordonnances** : le médecin les émet pour un de ses patients (un médicament par ligne), avec ou sans pharmacie.
  Le patient choisit (ou change) la pharmacie tant que l'ordonnance n'est pas prête. Le pharmacien voit uniquement les ordonnances de sa pharmacie :
  *Envoyée → Prête → Délivrée*, avec une note pour le médecin et le patient (rupture de stock, remplacement). Le médecin peut annuler.
  Le tableau de bord du patient signale les ordonnances prêtes ; celui du pharmacien liste celles à préparer.
- **Coordination** (médecins) : messages entre confrères et **orientation d'un patient** vers un confrère ; ouvrir un message le marque « Lu » ;
  le confrère accepte (le patient rejoint sa liste) ou refuse. Le nombre de messages non lus apparaît sur le tableau de bord.
- **Image du médecin** : placez `png.jpg` dans `src/main/resources/com/cabinet/` **ou** à la racine du projet (dossier de lancement).
- Une ancienne `cabinet.db` est mise à niveau automatiquement (nouvelles tables, rôle pharmacien, index).

## Correspondance avec le sujet
| Sujet | Où |
|---|---|
| Médecin : matricule, nom, prénom, spécialité, téléphone | `model/Medecin`, onglet *Médecins* |
| Ajouter / modifier / supprimer / afficher médecins | `MedecinsPane` + `MedecinDao` |
| Rechercher médecin par matricule, nom ou spécialité | barre « Rechercher par » |
| Patient : téléphone (identifiant), nom, prénom, date de naissance | `model/Patient`, onglet *Patients* |
| Ajouter / modifier / supprimer / afficher patients | `PatientsPane` + `PatientDao` |
| Rechercher patient par nom, prénom ou téléphone | barre « Rechercher par » |
| Rendez-vous : matricule, téléphone patient, date/heure, statut | `model/RendezVous`, `Statut` |
| Enregistrer un rendez-vous, modifier statut ou date | `RendezVousPane` + `RendezVousDao` |
| Liste des rendez-vous en cours avec infos médecin + patient | filtre « En cours (planifiés) » |
| Accès sécurisé par authentification | `LoginView`, `CompteDao`, `Securite` (mots de passe hachés) |

## Droits par rôle
| Rôle | Onglets |
|---|---|
| Administrateur (ministère) | Tableau de bord, Médecins, Pharmacies, Comptes |
| Secrétaire | Tableau de bord, Rendez-vous, Patients |
| Médecin | Tableau de bord, Mes rendez-vous, Mes patients, Ordonnances, Coordination, Pharmacies |
| Patient | Tableau de bord, Mes rendez-vous, Mes médecins, Mes ordonnances, Pharmacies |
| Pharmacien | Tableau de bord, Ordonnances reçues |

## Règles
- Matricule et téléphone patient sont des identifiants : non modifiables après création.
- Un rendez-vous planifié doit être dans le futur.
- Supprimer un médecin supprime ses rendez-vous et ses comptes. Retirer un patient de sa liste supprime ses rendez-vous avec ce médecin ; sans autre médecin, le patient et son compte sont supprimés.

## Interface (v3)
- Thème dans `src/main/resources/com/cabinet/styles.css` (menu latéral, cartes, pastilles de statut).
- **Image du médecin** : placer le fichier `png.jpg` dans `src/main/resources/com/cabinet/`
  (sans l'image, des initiales « CM » s'affichent à la place).
- **Nouvelle section : Tableau de bord** (`TableauDeBordPane`) : chiffres clés, agenda du jour,
  activité des 7 prochains jours et répartition des statuts. S'adapte au rôle connecté.
