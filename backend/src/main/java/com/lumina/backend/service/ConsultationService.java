package com.lumina.backend.service;

import com.lumina.backend.dto.ConsultationDto;
import com.lumina.backend.dto.ConsultationResumeDto;
import com.lumina.backend.dto.QuestionDto;
import com.lumina.backend.dto.QuestionRequest;
import com.lumina.backend.dto.RdvDto;
import com.lumina.backend.dto.SymptomeDto;
import com.lumina.backend.entity.PreparationConsultation;
import com.lumina.backend.entity.QuestionConsultation;
import com.lumina.backend.entity.RendezVous;
import com.lumina.backend.entity.Symptome;
import com.lumina.backend.exception.ApiException;
import com.lumina.backend.util.Outils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Preparation d'un rendez-vous : notes personnelles et questions a poser.
 * Les questions viennent uniquement de la patiente (origine \"patiente\") ; Lumina n'en suggere aucune ici.
 */
@ApplicationScoped
public class ConsultationService {
    private static final int QUESTIONS_MAX = 50;
    private static final int JOURS_SYMPTOMES = 30;

    @PersistenceContext(unitName = "luminaPU")
    EntityManager em;

    /** Les rendez-vous de la patiente, avec l'avancement de leur preparation. A venir d'abord, puis les passes. */
    @Transactional
    public List<ConsultationResumeDto> lister(Long pid, int limit, int offset) {
        Outils.verifierPagination(limit, offset);
        List<RendezVous> rdvs = em.createQuery("SELECT r FROM RendezVous r WHERE r.patienteId = :pid "
                + "ORDER BY r.dateHeure DESC, r.id DESC", RendezVous.class)
                .setParameter("pid", pid).setFirstResult(offset).setMaxResults(limit).getResultList();

        Map<Long, PreparationConsultation> preparations = new HashMap<>();
        for (PreparationConsultation p : em.createQuery("SELECT p FROM PreparationConsultation p WHERE p.patienteId = :pid",
                PreparationConsultation.class).setParameter("pid", pid).getResultList()) {
            preparations.put(p.rendezVousId, p);
        }
        Map<Long, Long> nbQuestions = new HashMap<>();
        for (Object[] l : em.createQuery("SELECT q.preparationId, count(q) FROM QuestionConsultation q "
                + "WHERE q.patienteId = :pid GROUP BY q.preparationId", Object[].class).setParameter("pid", pid).getResultList()) {
            nbQuestions.put(((Number) l[0]).longValue(), ((Number) l[1]).longValue());
        }
        return rdvs.stream().map(r -> {
            ConsultationResumeDto d = new ConsultationResumeDto();
            d.rendezVous = RdvDto.de(r);
            PreparationConsultation p = preparations.get(r.id);
            d.nbQuestions = p == null ? 0 : nbQuestions.getOrDefault(p.id, 0L);
            d.notesPresentes = p != null && p.notesPersonnelles != null && !p.notesPersonnelles.isBlank();
            return d;
        }).toList();
    }

    @Transactional
    public ConsultationDto lire(Long pid, Long rdvId) {
        RendezVous rdv = rendezVous(pid, rdvId);
        PreparationConsultation p = preparation(pid, rdvId);
        ConsultationDto d = new ConsultationDto();
        d.rendezVous = RdvDto.de(rdv);
        d.notesPersonnelles = p == null ? null : p.notesPersonnelles;
        d.questions = p == null ? List.of() : questions(pid, p.id).stream().map(QuestionDto::de).toList();
        d.joursSymptomes = JOURS_SYMPTOMES;
        OffsetDateTime depuis = OffsetDateTime.now().minusDays(JOURS_SYMPTOMES);
        d.symptomesRecents = em.createQuery("SELECT s FROM Symptome s WHERE s.patienteId = :pid AND s.dateObservation >= :depuis "
                + "ORDER BY s.dateObservation DESC, s.id DESC", Symptome.class)
                .setParameter("pid", pid).setParameter("depuis", depuis).setMaxResults(50)
                .getResultList().stream().map(SymptomeDto::de).toList();
        return d;
    }

    @Transactional
    public ConsultationDto enregistrerNotes(Long pid, Long rdvId, String notes) {
        rendezVous(pid, rdvId);
        obtenirOuCreer(pid, rdvId).notesPersonnelles = Outils.nettoyer(notes);
        em.flush();
        return lire(pid, rdvId);
    }

    @Transactional
    public QuestionDto ajouterQuestion(Long pid, Long rdvId, QuestionRequest r) {
        rendezVous(pid, rdvId);
        String texte = Outils.nettoyer(r.texte);
        if (texte == null) {
            throw new ApiException(400, "texte : la question ne peut pas etre vide");
        }
        PreparationConsultation p = obtenirOuCreer(pid, rdvId);
        List<QuestionConsultation> existantes = questions(pid, p.id);
        if (existantes.size() >= QUESTIONS_MAX) {
            throw new ApiException(400, "Maximum " + QUESTIONS_MAX + " questions par rendez-vous");
        }
        QuestionConsultation q = new QuestionConsultation();
        q.patienteId = pid;
        q.preparationId = p.id;
        q.texte = texte;
        q.ordre = (short) (existantes.isEmpty() ? 0 : existantes.get(existantes.size() - 1).ordre + 1);
        q.abordee = r.abordee != null && r.abordee;
        em.persist(q);
        em.flush();
        return QuestionDto.de(q);
    }

    @Transactional
    public QuestionDto modifierQuestion(Long pid, Long rdvId, Long questionId, QuestionRequest r) {
        QuestionConsultation q = question(pid, rdvId, questionId);
        if (r.texte != null) {
            String texte = Outils.nettoyer(r.texte);
            if (texte == null) {
                throw new ApiException(400, "texte : la question ne peut pas etre vide");
            }
            q.texte = texte;
        }
        if (r.abordee != null) {
            q.abordee = r.abordee;
        }
        if (r.ordre != null) {
            q.ordre = r.ordre.shortValue();
        }
        return QuestionDto.de(q);
    }

    @Transactional
    public void supprimerQuestion(Long pid, Long rdvId, Long questionId) {
        em.remove(question(pid, rdvId, questionId));
    }

    private RendezVous rendezVous(Long pid, Long rdvId) {
        RendezVous r = em.find(RendezVous.class, rdvId);
        if (r == null || !r.patienteId.equals(pid)) {
            throw new ApiException(404, "Rendez-vous introuvable");
        }
        return r;
    }

    private PreparationConsultation preparation(Long pid, Long rdvId) {
        return em.createQuery("SELECT p FROM PreparationConsultation p WHERE p.patienteId = :pid AND p.rendezVousId = :rdv",
                PreparationConsultation.class).setParameter("pid", pid).setParameter("rdv", rdvId)
                .getResultStream().findFirst().orElse(null);
    }

    private PreparationConsultation obtenirOuCreer(Long pid, Long rdvId) {
        PreparationConsultation p = preparation(pid, rdvId);
        if (p == null) {
            p = new PreparationConsultation();
            p.patienteId = pid;
            p.rendezVousId = rdvId;
            em.persist(p);
            em.flush();
        }
        return p;
    }

    private List<QuestionConsultation> questions(Long pid, Long preparationId) {
        return em.createQuery("SELECT q FROM QuestionConsultation q WHERE q.patienteId = :pid AND q.preparationId = :prep "
                + "ORDER BY q.ordre ASC, q.id ASC", QuestionConsultation.class)
                .setParameter("pid", pid).setParameter("prep", preparationId).getResultList();
    }

    /** La question doit appartenir a la patiente ET a la preparation de ce rendez-vous, sinon 404. */
    private QuestionConsultation question(Long pid, Long rdvId, Long questionId) {
        rendezVous(pid, rdvId);
        QuestionConsultation q = em.find(QuestionConsultation.class, questionId);
        PreparationConsultation p = preparation(pid, rdvId);
        if (q == null || p == null || !q.patienteId.equals(pid) || !q.preparationId.equals(p.id)) {
            throw new ApiException(404, "Question introuvable");
        }
        return q;
    }
}
