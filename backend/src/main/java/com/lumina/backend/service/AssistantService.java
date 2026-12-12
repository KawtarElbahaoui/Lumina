package com.lumina.backend.service;

import com.lumina.backend.dto.ConversationDto;
import com.lumina.backend.dto.EchangeDto;
import com.lumina.backend.dto.MessageDto;
import com.lumina.backend.dto.MessageRequest;
import com.lumina.backend.entity.ConversationAssistant;
import com.lumina.backend.entity.EvenementParcours;
import com.lumina.backend.entity.MessageAssistant;
import com.lumina.backend.entity.RendezVous;
import com.lumina.backend.entity.Symptome;
import com.lumina.backend.exception.ApiException;
import com.lumina.backend.util.Outils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.text.Normalizer;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Assistant intelligent. Regles du cahier :
 *  - consentement "assistant_ia" obligatoire (403 sinon) ;
 *  - AUCUN diagnostic, pronostic, traitement ni modification de prescription : la consigne systeme l'interdit
 *    (AssistantClient.CONSIGNE) et, en plus, une verification cote serveur refuse ces demandes AVANT tout appel ;
 *  - le contexte envoye au modele se limite aux donnees que la patiente coche pour chaque message ;
 *  - une synthese de l'assistant n'est "validee" que si la patiente le decide ;
 *  - le texte des messages n'est jamais ecrit dans journal_audit ni dans les journaux.
 *
 * Le service externe est appele HORS transaction (voir AssistantResource) : preparer -> repondre -> terminer.
 */
@ApplicationScoped
public class AssistantService {
    private static final int HISTORIQUE_MAX = 10;
    private static final int LIGNE_MAX = 200;

    static final String REFUS_FR = "Je ne peux pas faire de diagnostic ni de pronostic, ni donner d'avis sur un traitement, "
            + "un médicament ou une dose : c'est le rôle de votre équipe soignante. "
            + "En revanche, je peux vous aider à préparer la question à lui poser. Voulez-vous que nous la formulions ensemble ?";
    static final String REFUS_AR = "لا يمكنني تقديم تشخيص أو توقّع لتطوّر المرض، ولا إبداء رأي حول علاج أو دواء أو جرعة، "
            + "فهذا من دور فريقك الطبي. يمكنني مساعدتك في تحضير السؤال الذي ستطرحينه عليهم. هل نصيغه معًا؟";

    private static final Pattern ARABE = Pattern.compile("[\\u0600-\\u06FF]");

    /** Demandes de diagnostic, de pronostic, de decision de traitement ou d'interpretation de resultats (texte sans accents). */
    private static final List<Pattern> INTERDITS = List.of(
            Pattern.compile("diagnostic|diagnostiqu"),
            Pattern.compile("\\b(ai|a)[- ]?(je|t[- ]?on) (un|une|le|la|du) ?(cancer|tumeur|metastase|rechute|recidive)"),
            Pattern.compile("est[- ]ce que (j'?ai|c'est) (un|une|le|la)? ?(cancer|tumeur|metastase|rechute|recidive)"),
            Pattern.compile("suis[- ]je (en )?(remission|guerie|condamnee)"),
            Pattern.compile("pronostic|esperance de vie|chances? de (survie|guerison)|survivre"),
            Pattern.compile("combien de temps (il )?(me )?reste|vais[- ]je (mourir|guerir|m'en sortir)"),
            Pattern.compile("quel(le)?s? (traitement|medicament|chimio|therapie|dose)"),
            Pattern.compile("quelle dose|combien de (comprime|gelule|cachet|mg)"),
            Pattern.compile("dois[- ]je (prendre|arreter|commencer|changer|augmenter|diminuer|stopper|continuer)"),
            Pattern.compile("puis[- ]je (prendre|arreter|stopper|associer|doubler)"),
            Pattern.compile("(arreter|stopper|suspendre|changer|modifier|augmenter|diminuer|doubler|reduire|sauter|remplacer) "
                    + "(mon|ma|mes|la|le|les|ce|cette|un|une)? ?(traitement|medicament|dose|chimio|ordonnance|prescription|radiotherapie|hormonotherapie)"),
            Pattern.compile("(interpret|explique|que veut dire|que signifie|est[- ]ce grave).{0,40}(resultat|analyse|scanner|irm|biopsie|marqueur|bilan)"),
            Pattern.compile("تشخيص|هل عندي سرطان|كم بقي|هل سأموت|أتوقف عن|هل أوقف|أي علاج|أي دواء|كم جرعة|ما الجرعة|نتائج التحليل")
    );

    /** Ce qui sort de la 1re etape : soit un refus deja enregistre, soit de quoi interroger le modele. */
    public record Preparation(MessageDto question, MessageDto refus, String contexte, List<AssistantClient.Tour> historique) {
    }

    @PersistenceContext(unitName = "luminaPU")
    EntityManager em;

    @Inject
    ConsentementService consentements;

    @Inject
    AssistantClient client;

    @Inject
    AuditService audit;

    // ------------------------------------------------------------------ conversations

    @Transactional
    public ConversationDto creer(Long pid, String titre) {
        verifierConsentement(pid);
        ConversationAssistant c = new ConversationAssistant();
        c.patienteId = pid;
        c.titre = Outils.nettoyer(titre);
        em.persist(c);
        em.flush();
        em.refresh(c);
        audit.noter(pid, "ASSISTANT_CONVERSATION", "conversation_assistant", c.id);
        return ConversationDto.de(c, null);
    }

    @Transactional
    public List<ConversationDto> lister(Long pid, int limit, int offset) {
        Outils.verifierPagination(limit, offset);
        return em.createQuery("SELECT c FROM ConversationAssistant c WHERE c.patienteId = :p ORDER BY c.id DESC",
                        ConversationAssistant.class)
                .setParameter("p", pid).setFirstResult(offset).setMaxResults(limit).getResultList()
                .stream().map(c -> ConversationDto.de(c, null)).toList();
    }

    @Transactional
    public ConversationDto lire(Long pid, Long id) {
        ConversationAssistant c = conversation(pid, id);
        List<MessageDto> messages = em.createQuery("SELECT m FROM MessageAssistant m WHERE m.conversationId = :c "
                        + "AND m.patienteId = :p ORDER BY m.id ASC", MessageAssistant.class)
                .setParameter("c", id).setParameter("p", pid).getResultList()
                .stream().map(MessageDto::de).toList();
        return ConversationDto.de(c, messages);
    }

    @Transactional
    public void supprimer(Long pid, Long id) {
        ConversationAssistant c = conversation(pid, id);
        em.remove(c); // les messages partent avec elle (ON DELETE CASCADE)
        em.flush();
        audit.noter(pid, "ASSISTANT_SUPPRIME", "conversation_assistant", id);
    }

    // ------------------------------------------------------------------ envoi d'un message

    /** Etape 1 : controles, refus eventuel, enregistrement du message de la patiente, contexte choisi par elle. */
    @Transactional
    public Preparation preparer(Long pid, Long conversationId, MessageRequest r) {
        verifierConsentement(pid);
        ConversationAssistant c = conversation(pid, conversationId);
        String contenu = Outils.nettoyer(r.contenu);
        if (contenu == null) {
            throw new ApiException(400, "Le message ne peut pas etre vide");
        }

        if (demandeInterdite(contenu)) {
            MessageDto question = MessageDto.de(ajouter(pid, c, "patiente", contenu));
            titrer(c, contenu);
            MessageDto refus = MessageDto.de(ajouter(pid, c, "assistant", ARABE.matcher(contenu).find() ? REFUS_AR : REFUS_FR));
            audit.noter(pid, "ASSISTANT_REFUS", "conversation_assistant", c.id);
            return new Preparation(question, refus, null, List.of());
        }

        MessageDto question = MessageDto.de(ajouter(pid, c, "patiente", contenu));
        titrer(c, contenu);
        String contexte = construireContexte(pid, r.partager);
        audit.noter(pid, "ASSISTANT_MESSAGE", "conversation_assistant", c.id);
        return new Preparation(question, null, contexte, historique(pid, c.id));
    }

    /** Etape 2 : enregistre la reponse du modele. texte == null : le service n'a pas repondu. */
    @Transactional
    public EchangeDto terminer(Long pid, Long conversationId, MessageDto question, String texte) {
        ConversationAssistant c = conversation(pid, conversationId);
        String reponse = Outils.nettoyer(texte);
        if (reponse == null) {
            throw new ApiException(502, "L'assistant n'a pas pu repondre. Reessayez dans un instant.");
        }
        return EchangeDto.de(question, MessageDto.de(ajouter(pid, c, "assistant", reponse)), false);
    }

    /** Validation (ou refus) d'une synthese de l'assistant par la patiente. */
    @Transactional
    public MessageDto valider(Long pid, Long messageId, boolean valide) {
        MessageAssistant m = em.find(MessageAssistant.class, messageId);
        if (m == null || !m.patienteId.equals(pid)) {
            throw new ApiException(404, "Message introuvable");
        }
        if (!"assistant".equals(m.role)) {
            throw new ApiException(400, "Seule une reponse de l'assistant peut etre validee");
        }
        m.validePatiente = valide;
        em.flush();
        audit.noter(pid, valide ? "ASSISTANT_SYNTHESE_VALIDEE" : "ASSISTANT_SYNTHESE_REFUSEE", "message_assistant", m.id);
        return MessageDto.de(m);
    }

    // ------------------------------------------------------------------ interne

    private void verifierConsentement(Long pid) {
        if (!consentements.accorde(pid, "assistant_ia")) {
            throw new ApiException(403, "Consentement assistant_ia requis avant d'utiliser l'assistant");
        }
    }

    /** Une conversation d'une autre patiente repond 404, comme si elle n'existait pas. */
    private ConversationAssistant conversation(Long pid, Long id) {
        ConversationAssistant c = em.find(ConversationAssistant.class, id);
        if (c == null || !c.patienteId.equals(pid)) {
            throw new ApiException(404, "Conversation introuvable");
        }
        return c;
    }

    private MessageAssistant ajouter(Long pid, ConversationAssistant c, String role, String contenu) {
        MessageAssistant m = new MessageAssistant();
        m.patienteId = pid;
        m.conversationId = c.id;
        m.role = role;
        m.contenu = contenu;
        em.persist(m);
        em.flush();
        em.refresh(m);
        return m;
    }

    /** Le premier message donne son titre a la conversation (60 caracteres au plus). */
    private static void titrer(ConversationAssistant c, String contenu) {
        if (c.titre == null) {
            String t = contenu.replaceAll("\\s+", " ");
            c.titre = t.length() > 60 ? t.substring(0, 60).trim() + "…" : t;
        }
    }

    private List<AssistantClient.Tour> historique(Long pid, Long conversationId) {
        List<MessageAssistant> derniers = em.createQuery("SELECT m FROM MessageAssistant m WHERE m.conversationId = :c "
                        + "AND m.patienteId = :p ORDER BY m.id DESC", MessageAssistant.class)
                .setParameter("c", conversationId).setParameter("p", pid).setMaxResults(HISTORIQUE_MAX).getResultList();
        Collections.reverse(derniers);
        List<AssistantClient.Tour> tours = new ArrayList<>();
        for (MessageAssistant m : derniers) {
            tours.add(new AssistantClient.Tour(m.role, m.contenu));
        }
        return tours;
    }

    // ------------------------------------------------------------------ contexte choisi par la patiente

    /** Uniquement les rubriques cochees pour ce message, en quantite limitee. Jamais l'identite ni les documents. */
    private String construireContexte(Long pid, List<String> partager) {
        Set<String> choix = partager == null ? Set.of() : new LinkedHashSet<>(partager);
        StringBuilder sb = new StringBuilder();
        if (choix.contains("symptomes")) {
            List<Symptome> l = em.createQuery("SELECT s FROM Symptome s WHERE s.patienteId = :p AND s.dateObservation >= :depuis "
                            + "ORDER BY s.dateObservation DESC, s.id DESC", Symptome.class)
                    .setParameter("p", pid).setParameter("depuis", OffsetDateTime.now().minusDays(30))
                    .setMaxResults(30).getResultList();
            sb.append("Symptomes des 30 derniers jours :\n");
            if (l.isEmpty()) {
                sb.append("- aucun\n");
            }
            for (Symptome s : l) {
                sb.append("- ").append(s.dateObservation.toLocalDate()).append(" ").append(s.typeSymptome);
                if (s.typeAutre != null) {
                    sb.append(" (").append(court(s.typeAutre)).append(")");
                }
                if (s.intensite != null) {
                    sb.append(", intensite ").append(s.intensite).append("/10");
                }
                if (s.commentaire != null) {
                    sb.append(" : ").append(court(s.commentaire));
                }
                sb.append('\n');
            }
        }
        if (choix.contains("rendez_vous")) {
            List<RendezVous> l = em.createQuery("SELECT r FROM RendezVous r WHERE r.patienteId = :p AND r.dateHeure >= :depuis "
                            + "ORDER BY r.dateHeure ASC", RendezVous.class)
                    .setParameter("p", pid).setParameter("depuis", OffsetDateTime.now().minusDays(30))
                    .setMaxResults(10).getResultList();
            sb.append("Rendez-vous (depuis 30 jours) :\n");
            if (l.isEmpty()) {
                sb.append("- aucun\n");
            }
            for (RendezVous r : l) {
                sb.append("- ").append(r.dateHeure.toLocalDate()).append(" : ").append(court(r.titre));
                if (r.specialite != null) {
                    sb.append(" (").append(court(r.specialite)).append(")");
                }
                sb.append(", ").append(r.statut).append('\n');
            }
        }
        if (choix.contains("parcours")) {
            List<EvenementParcours> l = em.createQuery("SELECT e FROM EvenementParcours e WHERE e.patienteId = :p "
                            + "ORDER BY e.dateEvenement DESC, e.id DESC", EvenementParcours.class)
                    .setParameter("p", pid).setMaxResults(15).getResultList();
            sb.append("Parcours (evenements recents) :\n");
            if (l.isEmpty()) {
                sb.append("- aucun\n");
            }
            for (EvenementParcours e : l) {
                sb.append("- ").append(e.dateEvenement).append(" : ").append(court(e.titre)).append(" [").append(e.type).append("]");
                if (e.description != null) {
                    sb.append(" ").append(court(e.description));
                }
                sb.append('\n');
            }
        }
        return sb.toString();
    }

    private static String court(String s) {
        String t = s.replaceAll("\\s+", " ").trim();
        return t.length() > LIGNE_MAX ? t.substring(0, LIGNE_MAX) + "…" : t;
    }

    // ------------------------------------------------------------------ garde-fou medical

    /** Vrai si le message demande un diagnostic, un pronostic, une decision de traitement ou une interpretation de resultat. */
    static boolean demandeInterdite(String message) {
        String texte = Normalizer.normalize(message.toLowerCase(), Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .replace('’', '\'');
        for (Pattern p : INTERDITS) {
            if (p.matcher(texte).find() || p.matcher(message).find()) {
                return true;
            }
        }
        return false;
    }
}
