package com.lumina.backend.service;

import com.lumina.backend.dto.ProfilDto;
import com.lumina.backend.dto.ProfilRequest;
import com.lumina.backend.entity.Patiente;
import com.lumina.backend.entity.ProfilPatiente;
import com.lumina.backend.exception.ApiException;
import com.lumina.backend.util.Outils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.time.DateTimeException;
import java.time.ZoneId;

@ApplicationScoped
public class ProfilService {

    @PersistenceContext(unitName = "luminaPU")
    EntityManager em;

    @Transactional
    public ProfilDto lire(Long patienteId) {
        return ProfilDto.de(compte(patienteId), profil(patienteId));
    }

    @Transactional
    public ProfilDto modifier(Long patienteId, ProfilRequest r) {
        Patiente p = compte(patienteId);
        ProfilPatiente pr = profil(patienteId);

        if ((r.latitude == null) != (r.longitude == null)) {
            throw new ApiException(400, "latitude et longitude vont ensemble : indiquez les deux ou aucune");
        }
        String fuseau = Outils.nettoyer(r.fuseauHoraire);
        if (fuseau != null) {
            try {
                ZoneId.of(fuseau);
            } catch (DateTimeException e) {
                throw new ApiException(400, "fuseauHoraire inconnu (exemple : Africa/Casablanca)");
            }
            pr.fuseauHoraire = fuseau;
        }
        if (r.langue != null) {
            pr.langue = r.langue;
        }
        pr.prenom = Outils.nettoyer(r.prenom);
        pr.nom = Outils.nettoyer(r.nom);
        pr.dateNaissance = r.dateNaissance;
        pr.telephone = Outils.nettoyer(r.telephone);
        pr.ville = Outils.nettoyer(r.ville);
        pr.region = Outils.nettoyer(r.region);
        pr.latitude = r.latitude;
        pr.longitude = r.longitude;
        return ProfilDto.de(p, pr);
    }

    /** Fuseau horaire de la patiente (sert a decider ce qui est "aujourd'hui" pour elle). */
    @Transactional
    public ZoneId zoneDe(Long patienteId) {
        ProfilPatiente pr = em.find(ProfilPatiente.class, patienteId);
        return Outils.zone(pr == null ? null : pr.fuseauHoraire);
    }

    private Patiente compte(Long id) {
        Patiente p = em.find(Patiente.class, id);
        if (p == null || !"actif".equals(p.statut)) {
            throw new ApiException(401, "Compte indisponible");
        }
        return p;
    }

    private ProfilPatiente profil(Long id) {
        ProfilPatiente pr = em.find(ProfilPatiente.class, id);
        if (pr == null) {
            throw new ApiException(404, "Profil introuvable");
        }
        return pr;
    }
}
