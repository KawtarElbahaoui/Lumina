package com.lumina.backend.service;

import at.favre.lib.crypto.bcrypt.BCrypt;
import com.lumina.backend.dto.LoginRequest;
import com.lumina.backend.dto.RegisterRequest;
import com.lumina.backend.entity.Patiente;
import com.lumina.backend.entity.ProfilPatiente;
import com.lumina.backend.entity.TokenAuth;
import com.lumina.backend.exception.ApiException;
import com.lumina.backend.security.JwtService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.*;

@ApplicationScoped
public class AuthService {
    private static final int MAX_ECHECS = 5;
    private static final int BLOCAGE_MINUTES = 15;
    private static final int REFRESH_JOURS = 7;

    @PersistenceContext(unitName = "luminaPU")
    EntityManager em;

    @Inject
    JwtService jwt;

    @Inject
    CourrielService courriel;

    @Transactional
    public Map<String, Object> inscrire(RegisterRequest r) {
        String email = r.email.trim().toLowerCase(Locale.ROOT);
        if (chercher(email) != null) {
            throw new ApiException(409, "Un compte existe deja avec cet email");
        }
        if (r.motDePasse.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(400, "Mot de passe trop long");
        }
        Patiente p = new Patiente();
        p.email = email;
        p.motDePasseHash = BCrypt.withDefaults().hashToString(12, r.motDePasse.toCharArray());
        // Sans serveur de courriel configure (SMTP_HOST), la verification est impossible : le compte est alors actif tout de suite.
        p.emailVerifie = !courriel.disponible();
        em.persist(p);
        em.flush();

        ProfilPatiente profil = em.find(ProfilPatiente.class, p.id);
        profil.prenom = r.prenom;
        profil.nom = r.nom;

        consentement(p.id, "cgu");
        consentement(p.id, "donnees_sante");
        audit(p.id, "INSCRIPTION");
        Map<String, Object> dto = new LinkedHashMap<>(profil(p.id));
        dto.put("verificationRequise", !p.emailVerifie);
        return dto;
    }

    private static final int VERIFICATION_HEURES = 24;
    private static final int RENVOI_MINUTES = 2;

    /** Cree un nouveau lien de verification (les anciens deviennent inutilisables) et renvoie sa valeur en clair, a envoyer par courriel. */
    @Transactional
    public String nouveauJetonVerification(Long patienteId) {
        em.createNativeQuery("UPDATE token_auth SET used_at = now() WHERE patiente_id = ?1 AND type = 'verify_email' AND used_at IS NULL")
                .setParameter(1, patienteId).executeUpdate();
        byte[] alea = new byte[32];
        new SecureRandom().nextBytes(alea);
        String jeton = Base64.getUrlEncoder().withoutPadding().encodeToString(alea);
        TokenAuth t = new TokenAuth();
        t.patienteId = patienteId;
        t.type = "verify_email";
        t.tokenHash = sha256(jeton);
        t.expiresAt = OffsetDateTime.now().plusHours(VERIFICATION_HEURES);
        em.persist(t);
        return jeton;
    }

    /** Confirme l'adresse e-mail grace au lien recu. Un lien ne sert qu'une fois et expire apres 24 h. */
    @Transactional
    public void verifierEmail(String jeton) {
        TokenAuth t = em.createQuery("SELECT t FROM TokenAuth t WHERE t.tokenHash = :h AND t.type = 'verify_email'", TokenAuth.class)
                .setParameter("h", sha256(jeton)).getResultStream().findFirst().orElse(null);
        if (t == null || t.usedAt != null || t.expiresAt.isBefore(OffsetDateTime.now())) {
            throw new ApiException(400, "Lien invalide ou expire : demandez un nouvel e-mail de confirmation");
        }
        int n = em.createQuery("UPDATE TokenAuth t SET t.usedAt = :now WHERE t.id = :id AND t.usedAt IS NULL")
                .setParameter("now", OffsetDateTime.now()).setParameter("id", t.id).executeUpdate();
        if (n != 1) {
            throw new ApiException(400, "Lien invalide ou expire : demandez un nouvel e-mail de confirmation");
        }
        em.createQuery("UPDATE Patiente p SET p.emailVerifie = true WHERE p.id = :id").setParameter("id", t.patienteId).executeUpdate();
        audit(t.patienteId, "EMAIL_VERIFIE");
    }

    /**
     * Prepare le renvoi du lien : renvoie {email, prenom, jeton}, ou null s'il n'y a rien a envoyer
     * (compte inconnu, deja verifie, ou dernier envoi il y a moins de 2 minutes). L'appelant repond toujours
     * la meme chose pour ne pas reveler si une adresse a un compte.
     */
    @Transactional
    public String[] preparerRenvoi(String emailBrut) {
        Patiente p = chercher(emailBrut.trim().toLowerCase(Locale.ROOT));
        if (p == null || !"actif".equals(p.statut) || p.emailVerifie) {
            return null;
        }
        Number recents = (Number) em.createNativeQuery(
                "SELECT count(*) FROM token_auth WHERE patiente_id = ?1 AND type = 'verify_email' AND created_at > now() - make_interval(mins => ?2)")
                .setParameter(1, p.id).setParameter(2, RENVOI_MINUTES).getSingleResult();
        if (recents.intValue() > 0) {
            return null;
        }
        ProfilPatiente profil = em.find(ProfilPatiente.class, p.id);
        return new String[] {p.email, profil == null ? "" : profil.prenom, nouveauJetonVerification(p.id)};
    }

    /** dontRollbackOn : le compteur d'echecs doit etre enregistre meme quand on refuse. */
    @Transactional(dontRollbackOn = ApiException.class)
    public Map<String, Object> connecter(LoginRequest r) {
        Patiente p = chercher(r.email.trim().toLowerCase(Locale.ROOT));
        if (p == null || !"actif".equals(p.statut)) {
            audit(null, "LOGIN_ECHEC");
            throw refus();
        }
        if (p.tentativesEchec >= MAX_ECHECS) {
            Number recents = (Number) em.createNativeQuery(
                    "SELECT count(*) FROM journal_audit WHERE patiente_id = ?1 AND action = 'LOGIN_ECHEC' "
                    + "AND created_at > now() - make_interval(mins => ?2)")
                    .setParameter(1, p.id).setParameter(2, BLOCAGE_MINUTES).getSingleResult();
            if (recents.intValue() > 0) {
                audit(p.id, "LOGIN_BLOQUE");
                throw new ApiException(429, "Compte bloque, reessayez dans 15 minutes");
            }
            p.tentativesEchec = 0;
        }
        if (!BCrypt.verifyer().verify(r.motDePasse.toCharArray(), p.motDePasseHash).verified) {
            p.tentativesEchec++;
            audit(p.id, "LOGIN_ECHEC");
            throw refus();
        }
        p.tentativesEchec = 0;
        if (!p.emailVerifie) {
            audit(p.id, "LOGIN_EMAIL_NON_VERIFIE");
            throw new ApiException(403, "Adresse e-mail non confirmee : ouvrez le lien recu par e-mail");
        }
        p.derniereConnexion = OffsetDateTime.now();
        audit(p.id, "LOGIN");
        return jetons(p.id);
    }

    /** Un jeton de rafraichissement ne sert qu'une fois. */
    @Transactional
    public Map<String, Object> rafraichir(String refreshToken) {
        Long id = consommer(refreshToken);
        if (id == null || !"actif".equals(em.find(Patiente.class, id).statut)) {
            throw new ApiException(401, "Jeton de rafraichissement invalide");
        }
        return jetons(id);
    }

    @Transactional
    public void deconnecter(String refreshToken) {
        Long id = consommer(refreshToken);
        if (id != null) {
            audit(id, "LOGOUT");
        }
    }

    @Transactional
    public Map<String, Object> profil(Long id) {
        Patiente p = em.find(Patiente.class, id);
        if (p == null || !"actif".equals(p.statut)) {
            throw new ApiException(401, "Compte indisponible");
        }
        ProfilPatiente profil = em.find(ProfilPatiente.class, id);
        Map<String, Object> dto = new LinkedHashMap<>();
        dto.put("id", p.id);
        dto.put("email", p.email);
        dto.put("prenom", profil.prenom);
        dto.put("nom", profil.nom);
        dto.put("langue", profil.langue);
        return dto;
    }

    private ApiException refus() {
        return new ApiException(401, "Email ou mot de passe incorrect");
    }

    private Patiente chercher(String email) {
        return em.createQuery("SELECT p FROM Patiente p WHERE lower(p.email) = :email", Patiente.class)
                .setParameter("email", email)
                .getResultStream().findFirst().orElse(null);
    }

    private Map<String, Object> jetons(Long id) {
        byte[] alea = new byte[32];
        new SecureRandom().nextBytes(alea);
        String refresh = Base64.getUrlEncoder().withoutPadding().encodeToString(alea);

        TokenAuth t = new TokenAuth();
        t.patienteId = id;
        t.type = "refresh";
        t.tokenHash = sha256(refresh);
        t.expiresAt = OffsetDateTime.now().plusDays(REFRESH_JOURS);
        em.persist(t);

        Map<String, Object> dto = new LinkedHashMap<>();
        dto.put("accessToken", jwt.creer(id));
        dto.put("refreshToken", refresh);
        dto.put("expiresIn", JwtService.DUREE_SECONDES);
        return dto;
    }

    private Long consommer(String refreshToken) {
        TokenAuth t = em.createQuery(
                "SELECT t FROM TokenAuth t WHERE t.tokenHash = :hash AND t.type = 'refresh'", TokenAuth.class)
                .setParameter("hash", sha256(refreshToken))
                .getResultStream().findFirst().orElse(null);
        if (t == null || t.usedAt != null || t.expiresAt.isBefore(OffsetDateTime.now())) {
            return null;
        }
        // mise a jour atomique : deux requetes simultanees ne peuvent pas utiliser le meme jeton
        int n = em.createQuery("UPDATE TokenAuth t SET t.usedAt = :now WHERE t.id = :id AND t.usedAt IS NULL")
                .setParameter("now", OffsetDateTime.now()).setParameter("id", t.id).executeUpdate();
        return n == 1 ? t.patienteId : null;
    }

    private void consentement(Long id, String type) {
        em.createNativeQuery(
                "INSERT INTO consentement (patiente_id, type, accorde, version_texte) VALUES (?1, ?2, TRUE, 'v1')")
                .setParameter(1, id).setParameter(2, type).executeUpdate();
    }

    private void audit(Long id, String action) {
        if (id == null) {
            em.createNativeQuery("INSERT INTO journal_audit (action) VALUES (?1)")
                    .setParameter(1, action).executeUpdate();
        } else {
            em.createNativeQuery("INSERT INTO journal_audit (patiente_id, action) VALUES (?1, ?2)")
                    .setParameter(1, id).setParameter(2, action).executeUpdate();
        }
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
