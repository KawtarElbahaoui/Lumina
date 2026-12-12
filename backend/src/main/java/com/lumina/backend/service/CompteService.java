package com.lumina.backend.service;

import at.favre.lib.crypto.bcrypt.BCrypt;
import com.lumina.backend.entity.Patiente;
import com.lumina.backend.exception.ApiException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;

/** Compte de la patiente : changement de mot de passe et export de toutes ses donnees (droit d'acces). */
@ApplicationScoped
public class CompteService {
    @PersistenceContext(unitName = "luminaPU")
    EntityManager em;

    @Inject
    ProfilService profils;

    @Inject
    ConsentementService consentements;

    @Inject
    SymptomeService symptomes;

    @Inject
    EvenementService evenements;

    @Inject
    RendezVousService rendezVous;

    @Inject
    RappelService rappels;

    @Inject
    AuditService audit;

    /**
     * Verifie l'ancien mot de passe, enregistre le nouveau, puis ferme toutes les sessions (les jetons de
     * rafraichissement sont marques utilises) : il faut se reconnecter partout.
     */
    @Transactional
    public void changerMotDePasse(Long pid, String ancien, String nouveau) {
        Patiente p = em.find(Patiente.class, pid);
        if (p == null) {
            throw new ApiException(404, "Compte introuvable");
        }
        if (!BCrypt.verifyer().verify(ancien.toCharArray(), p.motDePasseHash).verified) {
            throw new ApiException(400, "Le mot de passe actuel est incorrect");
        }
        if (nouveau.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(400, "Mot de passe trop long");
        }
        if (ancien.equals(nouveau)) {
            throw new ApiException(400, "Le nouveau mot de passe doit etre different de l'ancien");
        }
        p.motDePasseHash = BCrypt.withDefaults().hashToString(12, nouveau.toCharArray());
        em.createQuery("UPDATE TokenAuth t SET t.usedAt = :now WHERE t.patienteId = :pid AND t.usedAt IS NULL")
                .setParameter("now", OffsetDateTime.now()).setParameter("pid", pid).executeUpdate();
        audit.noter(pid, "MOT_DE_PASSE_CHANGE", "patiente", pid);
    }

    /** Toutes les donnees structurees de la patiente (jamais le hash du mot de passe, jamais les donnees d'une autre). */
    @Transactional
    public Map<String, Object> exporter(Long pid) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("exporteLe", OffsetDateTime.now().toString());
        m.put("profil", profils.lire(pid));
        m.put("consentements", consentements.etat(pid));
        m.put("symptomes", tout(o -> symptomes.lister(pid, null, null, null, 200, o)));
        m.put("evenementsParcours", tout(o -> evenements.lister(pid, null, null, null, null, 200, o)));
        m.put("rendezVous", tout(o -> rendezVous.lister(pid, null, null, null, false, 200, o)));
        m.put("rappelsMedicaments", rappels.lister(pid));
        audit.noter(pid, "EXPORT_DONNEES", "patiente", pid);
        return m;
    }

    private static <T> List<T> tout(IntFunction<List<T>> page) {
        List<T> tout = new ArrayList<>();
        for (int offset = 0; offset < 20_000; offset += 200) {
            List<T> l = page.apply(offset);
            tout.addAll(l);
            if (l.size() < 200) {
                break;
            }
        }
        return tout;
    }
}
