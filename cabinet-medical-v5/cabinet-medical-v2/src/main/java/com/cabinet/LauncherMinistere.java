package com.cabinet;

import com.cabinet.db.CompteDao;

/**
 * Point d'entrée RÉSERVÉ AU MINISTÈRE : seul l'administrateur peut s'y connecter
 * (création des médecins et des comptes médecin / secrétaire).
 * L'application remise aux médecins, secrétaires et patients se lance avec {@link Launcher}.
 */
public class LauncherMinistere {
    public static void main(String[] args) {
        CompteDao.autoriserAdmin(true);
        App.main(args);
    }
}
