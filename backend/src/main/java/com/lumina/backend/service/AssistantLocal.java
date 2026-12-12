package com.lumina.backend.service;

import jakarta.enterprise.context.ApplicationScoped;
import java.text.Normalizer;
import java.util.regex.Pattern;

/**
 * Reponses de secours de l'assistant, calculees par regles (aucun service externe, aucune cle).
 * Utilisees quand le service externe est absent ou en erreur : l'assistant repond toujours, mais reste limite a
 * l'orientation dans l'application, a l'ecoute et a la preparation des questions pour l'equipe soignante.
 * Jamais de diagnostic, de pronostic, de traitement ni de dose (ces demandes sont refusees avant, voir AssistantService).
 */
@ApplicationScoped
public class AssistantLocal {
    private static final Pattern ARABE = Pattern.compile("[\\u0600-\\u06FF]");

    private static final Pattern URGENCE = Pattern.compile(
            "douleur (intense|forte|insupportable)|fievre|difficulte a respirer|du mal a respirer|saignement|evanou|malaise|"
                    + "poitrine|urgence|حمى|نزيف|ألم شديد|صعوبة في التنفس|إغماء");
    private static final Pattern SALUT = Pattern.compile("^(bonjour|bonsoir|salut|coucou|hello|hi|hey|salam|slt)\\b|مرحبا|السلام|أهلا|اهلا");
    private static final Pattern MERCI = Pattern.compile("\\bmerci\\b|thanks|شكرا");
    private static final Pattern MALAISE = Pattern.compile(
            "pas bien|mal |fatigu|epuis|douleur|nausee|vomi|peur|angoiss|anxie|stress|triste|decourag|deprim|seule|inquiet|"
                    + "dormir|sommeil|insomnie|tete|ventre|sein|tensions?|تعب|ألم|خوف|قلق|حزين|أرق|غثيان");
    private static final Pattern QUESTIONS = Pattern.compile(
            "question|poser|preparer|prepare|demander (au|a mon|a l')|que (dire|demander)|^(oui|ok|d'accord|dacord|volontiers|bien sur|oui merci)\\b|نعم|أسئلة|اسئلة|أطرح|اطرح");
    private static final Pattern RDV = Pattern.compile("rendez[- ]?vous|consultation|rdv|medecin|docteur|oncolog|question.*(equipe|medecin)|موعد|طبيب|استشارة");
    private static final Pattern MEDIC = Pattern.compile("medicament|rappel|pilule|comprime|prise|ordonnance|دواء|تذكير");
    private static final Pattern DOC = Pattern.compile("document|compte rendu|analyse|ordonnance|scanner|irm|pdf|وثيقة|تحليل|ملف");
    private static final Pattern PARCOURS = Pattern.compile("parcours|etape|chirurgie|chimio|radio|traitement prevu|مسار|مرحلة");
    private static final Pattern EVENEMENT = Pattern.compile("evenement|association|atelier|conference|groupe de parole|octobre rose|recommandation|فعالية|جمعية|ورشة");
    private static final Pattern SUIVI = Pattern.compile("suivi|symptome|declarer|noter|journal|carte corporelle|متابعة|أعراض");
    private static final Pattern NOTIF = Pattern.compile("notification|alerte|rappel recu|إشعار");
    private static final Pattern AIDE = Pattern.compile("aide|aider|que peux[- ]tu|que sais[- ]tu|comment ca marche|comment utiliser|مساعدة|ماذا تستطيع");

    public String repondre(String message, String contexte) {
        boolean ar = ARABE.matcher(message).find();
        String t = Normalizer.normalize(message.toLowerCase(), Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .replace('’', '\'').trim();
        String partage = resumeContexte(contexte, ar);
        String corps;
        if (URGENCE.matcher(t).find() || URGENCE.matcher(message).find()) {
            corps = ar
                    ? "ما تصفينه قد يحتاج إلى متابعة سريعة. اتصلي بفريقك الطبي أو بالمستعجلات الآن، ولا تنتظري. بعد ذلك يمكنك تسجيل ما حدث في «متابعتي» لتطلعي الفريق عليه."
                    : "Ce que vous décrivez peut demander un avis rapide. Contactez dès maintenant votre équipe soignante ou les urgences, sans attendre. Ensuite, vous pourrez noter ce qui s'est passé dans « Mon suivi » pour le montrer à l'équipe.";
        } else if (SALUT.matcher(t).find() || SALUT.matcher(message).find()) {
            corps = ar
                    ? "مرحبا! أنا هنا لأساعدك على تنظيم معلوماتك وتحضير أسئلتك لفريقك الطبي. كيف تشعرين اليوم؟"
                    : "Bonjour ! Je suis là pour vous aider à organiser vos informations et à préparer vos questions pour votre équipe soignante. Comment vous sentez-vous aujourd'hui ?";
        } else if (MERCI.matcher(t).find() || MERCI.matcher(message).find()) {
            corps = ar ? "على الرحب والسعة. أنا هنا متى احتجتِ." : "Avec plaisir. Je reste là si vous avez besoin.";
        } else if (MALAISE.matcher(t).find() || MALAISE.matcher(message).find()) {
            corps = ar
                    ? "أنا آسف لأنك لا تشعرين بخير. يمكنك تسجيل ما تحسّينه في «متابعتي» (الشدة، المكان، منذ متى)، فهذا يساعد فريقك الطبي. وإن زاد الأمر أو أقلقك، اتصلي بفريقك مباشرة. هل تريدين أن نحضّر معًا السؤال الذي ستطرحينه عليهم؟"
                    : "Je suis désolé que vous ne vous sentiez pas bien. Vous pouvez noter ce que vous ressentez dans « Mon suivi » (intensité, endroit, depuis quand) : cela aide votre équipe soignante. Si cela s'aggrave ou vous inquiète, contactez-la directement. Voulez-vous que nous préparions ensemble la question à lui poser ?";
        } else if (QUESTIONS.matcher(t).find() || QUESTIONS.matcher(message).find()) {
            corps = ar
                    ? "إليك أسئلة عامة يمكنك طرحها على فريقك الطبي، عدّليها حسب حالتك:\n"
                    + "• ما الأعراض التي يجب أن أخبركم بها فورًا، ومتى أتصل بكم؟\n"
                    + "• هل ما أشعر به (الأعراض التي دوّنتها) متوقع في مرحلتي الحالية؟\n"
                    + "• ما هي الخطوة القادمة في مساري، ومتى؟\n"
                    + "• كيف أستعد لموعدي أو فحصي القادم؟\n"
                    + "• من أتصل به خارج أوقات الموعد، وبأي وسيلة؟\n"
                    + "• هل توجد جمعيات أو مجموعات دعم يمكنني التواصل معها؟\n"
                    + "دوّني الإجابات في «استشاراتي». هل تريدين إضافة سؤال يخص أعراضك؟"
                    : "Voici des questions générales à poser à votre équipe soignante, à adapter à votre situation :\n"
                    + "• Quels signes dois-je vous signaler tout de suite, et quand vous appeler ?\n"
                    + "• Ce que je ressens (les symptômes que j'ai notés) est-il attendu à ce stade ?\n"
                    + "• Quelle est la prochaine étape de mon parcours, et quand ?\n"
                    + "• Comment bien préparer mon prochain rendez-vous ou examen ?\n"
                    + "• Qui puis-je contacter en dehors des rendez-vous, et comment ?\n"
                    + "• Existe-t-il des associations ou des groupes de soutien près de chez moi ?\n"
                    + "Notez les réponses dans « Mes consultations ». Voulez-vous ajouter une question sur vos symptômes ?";
        } else if (RDV.matcher(t).find() || RDV.matcher(message).find()) {
            corps = ar
                    ? "تجدين مواعيدك في «استشاراتي»، ويمكنك إضافة موعد وتحميله في التقويم. لتحضير الموعد، دوّني أعراضك الأخيرة وأسئلتك. هل نكتب قائمة الأسئلة معًا؟"
                    : "Vos rendez-vous sont dans « Mes consultations » : vous pouvez en ajouter un et l'exporter vers votre agenda. Pour bien le préparer, notez vos symptômes récents et vos questions. Voulez-vous que nous rédigions la liste de questions ensemble ?";
        } else if (MEDIC.matcher(t).find() || MEDIC.matcher(message).find()) {
            corps = ar
                    ? "يمكنك ضبط تذكيرات الأدوية في «تذكيرات الأدوية» (الاسم، الأيام، الساعات). لا يمكنني تقديم رأي حول الجرعات أو تغيير العلاج، فهذا لفريقك الطبي."
                    : "Vous pouvez régler vos rappels dans « Rappels de médicaments » (nom, jours, heures). Je ne peux pas donner d'avis sur une dose ni sur un changement de traitement : cela relève de votre équipe soignante.";
        } else if (EVENEMENT.matcher(t).find() || EVENEMENT.matcher(message).find()) {
            corps = ar
                    ? "في «التوصيات» ستجدين فعاليات وجمعيات وأطباء مختصين، مرتبة حسب مدينتك ثم جهتك. تحققي دائمًا من التاريخ والمكان والرابط الرسمي."
                    : "Dans « Recommandations », vous trouverez des événements, des associations et des médecins spécialistes, classés d'abord selon votre ville puis votre région. Vérifiez toujours la date, le lieu et le lien officiel.";
        } else if (DOC.matcher(t).find() || DOC.matcher(message).find()) {
            corps = ar
                    ? "يمكنك حفظ وثائقك في «وثائقي» وتصنيفها. لا يمكنني تفسير نتائج التحاليل، لكن يمكنني مساعدتك في تحضير أسئلة لفريقك حولها."
                    : "Vous pouvez ranger vos documents dans « Mes documents » et les classer par type. Je ne peux pas interpréter des résultats, mais je peux vous aider à préparer vos questions à ce sujet pour votre équipe.";
        } else if (PARCOURS.matcher(t).find() || PARCOURS.matcher(message).find()) {
            corps = ar
                    ? "«مساري» يعرض مراحل علاجك بترتيب زمني والخطوة القادمة. يمكنك إضافة مرحلة أو تعديلها بنفسك."
                    : "« Mon parcours » présente vos étapes dans l'ordre, avec la prochaine à venir. Vous pouvez en ajouter ou les modifier vous-même.";
        } else if (SUIVI.matcher(t).find() || SUIVI.matcher(message).find()) {
            corps = ar
                    ? "في «متابعتي» يمكنك تسجيل الأعراض كتابةً أو صوتًا، وتحديد مكانها على الخريطة الجسدية، ثم مراجعة الرسوم البيانية. أنا لا أفسّر الأعراض، لكنني أساعدك على تنظيمها."
                    : "Dans « Mon suivi », vous pouvez noter vos symptômes à l'écrit ou à la voix, les placer sur la carte du corps et consulter les graphiques. Je ne les interprète pas, mais je vous aide à les organiser.";
        } else if (NOTIF.matcher(t).find() || NOTIF.matcher(message).find()) {
            corps = ar ? "تجدين إشعاراتك في صفحة «الإشعارات»، ويمكنك ضبط أنواعها من «الإعدادات»."
                    : "Vos notifications sont dans la page « Notifications » ; vous réglez leurs types dans « Paramètres ».";
        } else if (AIDE.matcher(t).find() || AIDE.matcher(message).find()) {
            corps = ar
                    ? "يمكنني: توجيهك داخل التطبيق، الإنصات إليك، تلخيص ما تشاركينه معي، وتحضير أسئلتك لفريقك الطبي. لا أقدّم تشخيصًا ولا علاجًا."
                    : "Je peux : vous orienter dans l'application, vous écouter, résumer ce que vous partagez avec moi et préparer vos questions pour l'équipe soignante. Je ne fais ni diagnostic ni conseil de traitement.";
        } else {
            corps = ar
                    ? "لم أفهم تمامًا. هل تريدين التحدث عن أعراضك، مواعيدك، أدويتك، أم تحضير أسئلة لفريقك الطبي؟ يمكنك أيضًا تحديد المعلومات التي تشاركينها معي أسفل الرسالة."
                    : "Je n'ai pas bien compris. Voulez-vous parler de vos symptômes, de vos rendez-vous, de vos rappels, ou préparer des questions pour votre équipe soignante ? Vous pouvez aussi cocher sous le message ce que vous partagez avec moi.";
        }
        return partage.isEmpty() ? corps : corps + "\n\n" + partage;
    }

    /** Reprend, sans l'interpreter, ce que la patiente a coche de partager (quelques lignes). */
    private static String resumeContexte(String contexte, boolean ar) {
        if (contexte == null || contexte.isBlank()) {
            return "";
        }
        String[] lignes = contexte.strip().split("\n");
        StringBuilder sb = new StringBuilder(ar ? "ما شاركتِه معي:" : "Ce que vous avez partagé :");
        int n = 0;
        for (String l : lignes) {
            if (l.isBlank()) {
                continue;
            }
            if (++n > 12) {
                sb.append("\n…");
                break;
            }
            sb.append('\n').append(l.strip());
        }
        return sb.toString();
    }
}
