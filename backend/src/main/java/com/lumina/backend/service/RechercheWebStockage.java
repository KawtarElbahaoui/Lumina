package com.lumina.backend.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.time.LocalDate;
import java.util.List;

/** Acces base de la recherche web : reservation d'une requete (1 par jour) et enregistrement des evenements. */
@ApplicationScoped
public class RechercheWebStockage {

    /** Un evenement trouve sur le web, deja nettoye. */
    public record Trouve(String titre, String extrait, String lien, String domaine, String ville, String region, LocalDate date, String categorie, String image) {
        public Trouve avecImage(String nouvelle) {
            return new Trouve(titre, extrait, lien, domaine, ville, region, date, categorie, nouvelle);
        }
    }

    @PersistenceContext(unitName = "luminaPU")
    EntityManager em;

    /**
     * Reserve la requete si elle n'a pas ete lancee depuis 24 h (operation atomique : deux visiteuses
     * simultanees ne declenchent qu'une seule recherche). Nettoie aussi les vieux resultats.
     */
    @Transactional
    public boolean reserver(String requete) {
        em.createNativeQuery("DELETE FROM evenement_web WHERE date_trouve < now() - interval '120 days'").executeUpdate();
        int n = em.createNativeQuery(
                "INSERT INTO recherche_web (requete, derniere) VALUES (?1, now()) "
                        + "ON CONFLICT (requete) DO UPDATE SET derniere = now() "
                        + "WHERE recherche_web.derniere < now() - interval '24 hours'")
                .setParameter(1, requete).executeUpdate();
        return n > 0;
    }

    /** Apres un echec : on pourra reessayer dans 1 heure au lieu d'attendre 24 h. */
    @Transactional
    public void liberer(String requete) {
        em.createNativeQuery("UPDATE recherche_web SET derniere = now() - interval '23 hours' WHERE requete = ?1")
                .setParameter(1, requete).executeUpdate();
    }

    /** Enregistre les evenements (un meme lien n'est jamais en double) ; renvoie le nombre de nouveaux. */
    @Transactional
    public int enregistrer(List<Trouve> trouves) {
        int nouveaux = 0;
        for (Trouve t : trouves) {
            // "xmax = 0" : vrai seulement pour une ligne qui vient d'etre inseree (et non mise a jour)
            Object insere = em.createNativeQuery(
                    "INSERT INTO evenement_web (titre, extrait, lien, domaine, ville, region, date_evenement, categorie, image_url) "
                            + "VALUES (?1, ?2, ?3, ?4, ?5, ?6, CAST(?7 AS date), ?8, ?9) "
                            + "ON CONFLICT (lien) DO UPDATE SET titre = EXCLUDED.titre, extrait = EXCLUDED.extrait, "
                            + "ville = COALESCE(EXCLUDED.ville, evenement_web.ville), "
                            + "region = COALESCE(EXCLUDED.region, evenement_web.region), "
                            + "date_evenement = COALESCE(EXCLUDED.date_evenement, evenement_web.date_evenement), "
                            + "image_url = COALESCE(evenement_web.image_url, EXCLUDED.image_url) "
                            + "RETURNING (xmax = 0)")
                    .setParameter(1, t.titre()).setParameter(2, t.extrait()).setParameter(3, t.lien())
                    .setParameter(4, t.domaine()).setParameter(5, t.ville()).setParameter(6, t.region())
                    .setParameter(7, t.date() == null ? null : t.date().toString()).setParameter(8, t.categorie()).setParameter(9, t.image())
                    .getSingleResult();
            if (Boolean.TRUE.equals(insere)) {
                nouveaux++;
            }
        }
        return nouveaux;
    }

    /** Parmi ces liens, ceux qui ont deja une image enregistree (inutile d'aller la rechercher a nouveau). */
    @Transactional
    @SuppressWarnings("unchecked")
    public java.util.Set<String> liensAvecImage(List<String> liens) {
        java.util.Set<String> sortie = new java.util.HashSet<>();
        if (liens.isEmpty()) {
            return sortie;
        }
        for (String lien : liens) {
            List<?> l = em.createNativeQuery("SELECT 1 FROM evenement_web WHERE image_url IS NOT NULL AND lien = ?1")
                    .setParameter(1, lien).setMaxResults(1).getResultList();
            if (!l.isEmpty()) {
                sortie.add(lien);
            }
        }
        return sortie;
    }

    /** Ville et region du profil de la patiente (vides si non renseignees). */
    @Transactional
    @SuppressWarnings("unchecked")
    public String[] zoneDe(long patienteId) {
        List<Object[]> l = em.createNativeQuery("SELECT coalesce(ville, ''), coalesce(region, '') FROM profil_patiente WHERE patiente_id = ?1")
                .setParameter(1, patienteId).getResultList();
        return l.isEmpty() ? new String[] {"", ""} : new String[] {(String) l.get(0)[0], (String) l.get(0)[1]};
    }

}
