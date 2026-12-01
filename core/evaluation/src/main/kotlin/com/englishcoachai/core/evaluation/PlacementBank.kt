package com.englishcoachai.core.evaluation

import com.englishcoachai.core.model.CefrLevel.A1
import com.englishcoachai.core.model.CefrLevel.A2
import com.englishcoachai.core.model.CefrLevel.B1
import com.englishcoachai.core.model.CefrLevel.B2
import com.englishcoachai.core.model.CefrLevel.C1
import com.englishcoachai.core.model.Skill.FLUENCY
import com.englishcoachai.core.model.Skill.GRAMMAR
import com.englishcoachai.core.model.Skill.LISTENING
import com.englishcoachai.core.model.Skill.PRONUNCIATION
import com.englishcoachai.core.model.Skill.READING
import com.englishcoachai.core.model.Skill.SPEAKING
import com.englishcoachai.core.model.Skill.VOCABULARY
import com.englishcoachai.core.model.Skill.WRITING

/**
 * Banque de questions originale du test de positionnement (contenu rédigé pour l'application).
 * 3 questions par niveau et par compétence (2 pour la compréhension orale), 4 choix chacune.
 */
object PlacementBank {

    val grammar = listOf(
        PlacementItem("G-A1-1", GRAMMAR, A1, "My sister ___ two children.", listOf("have", "has", "having", "is have"), 1, "Present simple"),
        PlacementItem("G-A1-2", GRAMMAR, A1, "___ you speak French?", listOf("Are", "Does", "Do", "Is"), 2, "Present simple"),
        PlacementItem("G-A1-3", GRAMMAR, A1, "There ___ a bank near my house.", listOf("is", "are", "be", "am"), 0, "Construction des phrases"),
        PlacementItem("G-A2-1", GRAMMAR, A2, "Yesterday I ___ to the bank to open an account.", listOf("go", "gone", "have gone", "went"), 3, "Past simple"),
        PlacementItem("G-A2-2", GRAMMAR, A2, "This house is ___ than the other one.", listOf("more big", "bigger", "biggest", "the bigger"), 1, "Construction des phrases"),
        PlacementItem("G-A2-3", GRAMMAR, A2, "I can't talk now. I ___ my manager.", listOf("meet", "am meeting", "met", "meets"), 1, "Present continuous"),
        PlacementItem("G-B1-1", GRAMMAR, B1, "I ___ in this company since 2018.", listOf("work", "am working", "have worked", "worked"), 2, "Present perfect"),
        PlacementItem("G-B1-2", GRAMMAR, B1, "If the rate goes down, we ___ refinance.", listOf("will", "would", "would have", "are"), 0, "Conditionals"),
        PlacementItem("G-B1-3", GRAMMAR, B1, "The documents ___ by the notary last week.", listOf("signed", "have signed", "were signed", "are signing"), 2, "Construction des phrases"),
        PlacementItem("G-B2-1", GRAMMAR, B2, "If I ___ about the penalty, I would have waited.", listOf("knew", "have known", "would know", "had known"), 3, "Conditionals"),
        PlacementItem("G-B2-2", GRAMMAR, B2, "She suggested ___ a shorter term.", listOf("to choose", "choosing", "choose", "chose"), 1, "Construction des phrases"),
        PlacementItem("G-B2-3", GRAMMAR, B2, "By the time the client arrived, we ___ the file.", listOf("had already reviewed", "already reviewed", "have already reviewed", "were already review"), 0, "Past simple"),
        PlacementItem("G-C1-1", GRAMMAR, C1, "___ had the rates risen than clients started calling.", listOf("Hardly", "As soon as", "No sooner", "Barely"), 2, "Construction des phrases"),
        PlacementItem("G-C1-2", GRAMMAR, C1, "Were the lender ___ the conditions, we could close on Friday.", listOf("accepting", "accepted", "accept", "to accept"), 3, "Conditionals"),
        PlacementItem("G-C1-3", GRAMMAR, C1, "It's high time we ___ our pricing strategy.", listOf("reviewed", "review", "will review", "are reviewing"), 0, "Construction des phrases"),
    )

    val vocabulary = listOf(
        PlacementItem("V-A1-1", VOCABULARY, A1, "« expensive » signifie…", listOf("facile", "cher", "grand", "lent"), 1, "Quotidien"),
        PlacementItem("V-A1-2", VOCABULARY, A1, "« to buy » signifie…", listOf("acheter", "vendre", "payer", "chercher"), 0, "Quotidien"),
        PlacementItem("V-A1-3", VOCABULARY, A1, "« tired » signifie…", listOf("triste", "content", "pressé", "fatigué"), 3, "Quotidien"),
        PlacementItem("V-A2-1", VOCABULARY, A2, "« to borrow » signifie…", listOf("prêter", "rembourser", "emprunter", "dépenser"), 2, "Finance"),
        PlacementItem("V-A2-2", VOCABULARY, A2, "« a receipt » est…", listOf("une recette", "un reçu", "un rendez-vous", "un retard"), 1, "Quotidien"),
        PlacementItem("V-A2-3", VOCABULARY, A2, "« to rent » signifie…", listOf("louer", "rendre", "réparer", "rentrer"), 0, "Quotidien"),
        PlacementItem("V-B1-1", VOCABULARY, B1, "« I can't afford it » signifie…", listOf("je ne peux pas l'offrir", "je ne peux pas l'affronter", "je n'en ai pas les moyens", "je ne peux pas l'accorder"), 2, "Finance"),
        PlacementItem("V-B1-2", VOCABULARY, B1, "« actually » signifie…", listOf("actuellement", "activement", "aussitôt", "en fait"), 3, "Faux amis"),
        PlacementItem("V-B1-3", VOCABULARY, B1, "« eventually » signifie…", listOf("finalement", "éventuellement", "évidemment", "également"), 0, "Faux amis"),
        PlacementItem("V-B2-1", VOCABULARY, B2, "« reluctant » signifie…", listOf("ravi", "réticent", "fiable", "pressé"), 1, "Professionnel"),
        PlacementItem("V-B2-2", VOCABULARY, B2, "« to sue » signifie…", listOf("suivre", "suggérer", "poursuivre en justice", "transpirer"), 2, "Professionnel"),
        PlacementItem("V-B2-3", VOCABULARY, B2, "« arrears » désigne…", listOf("des arriérés de paiement", "des intérêts courus", "des frais de dossier", "des remboursements anticipés"), 0, "Finance"),
        PlacementItem("V-C1-1", VOCABULARY, C1, "« a shortfall » désigne…", listOf("une échéance", "une baisse de taux", "une marge", "un manque, un déficit"), 3, "Finance"),
        PlacementItem("V-C1-2", VOCABULARY, C1, "« to hedge against a risk » signifie…", listOf("ignorer un risque", "se couvrir contre un risque", "évaluer un risque", "provoquer un risque"), 1, "Finance"),
        PlacementItem("V-C1-3", VOCABULARY, C1, "« contingent on » signifie…", listOf("subordonné à", "contraire à", "contigu à", "indépendant de"), 0, "Professionnel"),
    )

    val stimuli = listOf(
        Stimulus("R-A1", READING, A1, "Hi, I'm Marc. I live in Laval with my wife and two children. I work in a bank. I start work at 8:30 and I finish at 5:00. On Saturdays, I play hockey with my friends."),
        Stimulus("R-A2", READING, A2, "Hi Julie,\nThanks for your message. Unfortunately, I can't come to the meeting on Tuesday because I have a doctor's appointment. Could we meet on Wednesday morning instead? I'm free from 9 to 11.\nBest,\nTom"),
        Stimulus("R-B1", READING, B1, "Your mortgage term will end on June 30. To renew, you can sign the attached offer, which includes a five-year fixed rate. If you prefer to compare other options, please contact your advisor at least 30 days before the end of your term. If we receive no answer, your mortgage will automatically renew for a six-month open term."),
        Stimulus("R-B2", READING, B2, "Although variable-rate mortgages typically start with lower rates than fixed-rate products, borrowers bear the risk of rising rates over the term. Some lenders offer variable-rate mortgages with fixed payments: when rates rise, a larger share of each payment goes to interest, and the amortization period may lengthen. Borrowers who value a predictable budget often prefer a fixed rate, even at a premium."),
        Stimulus("R-C1", READING, C1, "While the committee acknowledged the merits of expanding into the self-employed segment, it stopped short of approving the proposal outright. Members expressed reservations about income verification, noting that stated-income files had historically shown higher arrears. Approval is therefore contingent on a pilot limited to borrowers with at least two years of filed tax returns and a loan-to-value ratio not exceeding 65%."),
        Stimulus("L-A1", LISTENING, A1, "Hello, my name is Sarah. I'm from Toronto. I have a dog and a cat.", 0.8f),
        Stimulus("L-A2", LISTENING, A2, "Excuse me, the meeting room is on the third floor. Take the elevator and turn left. The meeting starts at ten.", 0.85f),
        Stimulus("L-B1", LISTENING, B1, "Hi, it's Kevin from the bank. I'm calling about your mortgage application. We still need your two most recent pay stubs and a letter from your employer. Could you send them by Friday?", 0.95f),
        Stimulus("L-B2", LISTENING, B2, "We looked at both options. The five-year fixed gives you stability, but the penalty to break it early can be significant. Since you mentioned you might sell in two or three years, a variable rate or a shorter term could make more sense.", 1.05f),
        Stimulus("L-C1", LISTENING, C1, "Frankly, the numbers don't quite add up. Their GDS is fine, but once you factor in the car lease and the line of credit, the TDS is well over the limit. Unless they pay down some of that debt before closing, I can't see underwriting signing off on it.", 1.15f),
    )

    val reading = listOf(
        PlacementItem("R-A1-1", READING, A1, "Where does Marc work?", listOf("In a school", "In a bank", "In a store", "At home"), 1, "Lecture", "R-A1"),
        PlacementItem("R-A1-2", READING, A1, "When does he finish work?", listOf("At 8:30", "At 4:30", "At 5:00", "At 6:00"), 2, "Lecture", "R-A1"),
        PlacementItem("R-A1-3", READING, A1, "What does he do on Saturdays?", listOf("He plays hockey", "He works at the bank", "He visits his parents", "He goes shopping"), 0, "Lecture", "R-A1"),
        PlacementItem("R-A2-1", READING, A2, "Why can't Tom come on Tuesday?", listOf("He is on vacation", "He has another meeting", "He is sick", "He has a doctor's appointment"), 3, "Lecture", "R-A2"),
        PlacementItem("R-A2-2", READING, A2, "What does Tom suggest?", listOf("Meeting on Wednesday morning", "Meeting on Tuesday afternoon", "Cancelling the meeting", "Meeting by phone"), 0, "Lecture", "R-A2"),
        PlacementItem("R-A2-3", READING, A2, "Who sent a message first?", listOf("Tom", "Julie", "The doctor", "We don't know"), 1, "Lecture", "R-A2"),
        PlacementItem("R-B1-1", READING, B1, "What happens if the client does not answer?", listOf("The mortgage is cancelled", "The bank calls the advisor", "It renews for a six-month open term", "It renews for a five-year fixed term"), 2, "Lecture", "R-B1"),
        PlacementItem("R-B1-2", READING, B1, "When should the client contact the advisor to compare options?", listOf("On June 30", "At least 30 days before the term ends", "After signing the offer", "Within six months"), 1, "Lecture", "R-B1"),
        PlacementItem("R-B1-3", READING, B1, "What does the attached offer include?", listOf("A five-year fixed rate", "A variable rate", "A six-month open term", "A lower penalty"), 0, "Lecture", "R-B1"),
        PlacementItem("R-B2-1", READING, B2, "With a fixed-payment variable mortgage, what can happen when rates rise?", listOf("Payments increase immediately", "The lender cancels the mortgage", "The rate becomes fixed", "More of each payment goes to interest and amortization may lengthen"), 3, "Lecture", "R-B2"),
        PlacementItem("R-B2-2", READING, B2, "Why do some borrowers choose a fixed rate?", listOf("It is always cheaper", "It makes their budget predictable", "It has no penalty", "It shortens the amortization"), 1, "Lecture", "R-B2"),
        PlacementItem("R-B2-3", READING, B2, "In the last sentence, « at a premium » means…", listOf("at a higher cost", "with a bonus", "for the best clients", "with insurance"), 0, "Lecture", "R-B2"),
        PlacementItem("R-C1-1", READING, C1, "What did the committee decide?", listOf("It rejected the proposal", "It approved the proposal without conditions", "It approved only a limited pilot under conditions", "It postponed its decision"), 2, "Lecture", "R-C1"),
        PlacementItem("R-C1-2", READING, C1, "Why were members concerned?", listOf("Stated-income files had shown more late payments", "The segment was too small", "Interest rates were too high", "Self-employed borrowers had no tax returns"), 0, "Lecture", "R-C1"),
        PlacementItem("R-C1-3", READING, C1, "« stopped short of approving » means the committee…", listOf("approved it quickly", "nearly rejected it", "did not fully approve it", "approved it for a short time"), 2, "Lecture", "R-C1"),
    )

    val listening = listOf(
        PlacementItem("L-A1-1", LISTENING, A1, "Where is Sarah from?", listOf("Montreal", "Toronto", "Vancouver", "Ottawa"), 1, "Écoute", "L-A1"),
        PlacementItem("L-A1-2", LISTENING, A1, "What pets does she have?", listOf("Two dogs", "A cat", "A dog and a cat", "No pets"), 2, "Écoute", "L-A1"),
        PlacementItem("L-A2-1", LISTENING, A2, "Where is the meeting room?", listOf("On the third floor", "On the first floor", "On the second floor", "On the fourth floor"), 0, "Écoute", "L-A2"),
        PlacementItem("L-A2-2", LISTENING, A2, "What time does the meeting start?", listOf("At two", "At nine", "At eleven", "At ten"), 3, "Écoute", "L-A2"),
        PlacementItem("L-B1-1", LISTENING, B1, "Which documents are still needed?", listOf("A credit report and a bank statement", "Pay stubs and a letter from the employer", "A tax return and a lease", "An appraisal and an ID"), 1, "Écoute", "L-B1"),
        PlacementItem("L-B1-2", LISTENING, B1, "When are the documents needed?", listOf("By Monday", "Today", "By Friday", "Next week"), 2, "Écoute", "L-B1"),
        PlacementItem("L-B2-1", LISTENING, B2, "Why is the advisor hesitant about the five-year fixed rate?", listOf("The client may sell soon and could pay a penalty", "The rate is too high", "The client does not qualify", "The lender does not offer it"), 0, "Écoute", "L-B2"),
        PlacementItem("L-B2-2", LISTENING, B2, "What does the advisor suggest?", listOf("A ten-year fixed rate", "Waiting before buying", "Paying cash", "A variable rate or a shorter term"), 3, "Écoute", "L-B2"),
        PlacementItem("L-C1-1", LISTENING, C1, "What is the problem with the file?", listOf("The GDS ratio is too high", "The TDS ratio is too high because of other debts", "The appraisal is too low", "The credit score is too low"), 1, "Écoute", "L-C1"),
        PlacementItem("L-C1-2", LISTENING, C1, "What would allow underwriting to approve it?", listOf("A longer amortization", "A new appraisal", "Paying down some debt before closing", "A co-signer"), 2, "Écoute", "L-C1"),
    )

    val canDo = listOf(
        CanDoStatement("S-A1-1", SPEAKING, A1, "Je peux me présenter et répondre à des questions simples sur moi (nom, travail, famille)."),
        CanDoStatement("S-A1-2", SPEAKING, A1, "Je peux demander et donner des renseignements simples si l'on me parle lentement."),
        CanDoStatement("S-A2-1", SPEAKING, A2, "Je peux décrire ma journée de travail et mes activités avec des phrases simples."),
        CanDoStatement("S-A2-2", SPEAKING, A2, "Je peux gérer des échanges courts et courants (commander, prendre un rendez-vous)."),
        CanDoStatement("S-B1-1", SPEAKING, B1, "Je peux participer sans préparation à une conversation sur un sujet familier."),
        CanDoStatement("S-B1-2", SPEAKING, B1, "Je peux expliquer brièvement un problème ou donner mon opinion à un collègue."),
        CanDoStatement("S-B2-1", SPEAKING, B2, "Je peux expliquer à un client les avantages et les inconvénients de deux options."),
        CanDoStatement("S-B2-2", SPEAKING, B2, "Je peux suivre une réunion à vitesse normale et y intervenir activement."),
        CanDoStatement("S-C1-1", SPEAKING, C1, "Je peux argumenter et négocier avec aisance, sans chercher mes mots."),
        CanDoStatement("S-C1-2", SPEAKING, C1, "J'adapte naturellement mon registre selon l'interlocuteur (client, gestionnaire, collègue)."),
        CanDoStatement("W-A1-1", WRITING, A1, "Je peux écrire un message très court (remerciement, confirmation)."),
        CanDoStatement("W-A1-2", WRITING, A1, "Je peux remplir un formulaire avec mes coordonnées."),
        CanDoStatement("W-A2-1", WRITING, A2, "Je peux écrire un courriel simple pour demander ou confirmer un rendez-vous."),
        CanDoStatement("W-A2-2", WRITING, A2, "Je peux décrire en quelques phrases simples mon travail ou mon expérience."),
        CanDoStatement("W-B1-1", WRITING, B1, "Je peux écrire un courriel clair qui explique une situation et les prochaines étapes."),
        CanDoStatement("W-B1-2", WRITING, B1, "Je peux résumer une conversation ou une réunion en quelques paragraphes."),
        CanDoStatement("W-B2-1", WRITING, B2, "Je peux rédiger un courriel professionnel détaillé qui présente une recommandation argumentée."),
        CanDoStatement("W-B2-2", WRITING, B2, "J'écris sans que mes erreurs gênent la compréhension du lecteur."),
        CanDoStatement("W-C1-1", WRITING, C1, "Je peux rédiger des textes complexes et nuancés (rapport, analyse) bien structurés."),
        CanDoStatement("W-C1-2", WRITING, C1, "Je peux reformuler un contenu technique avec précision pour un public non spécialiste."),
        CanDoStatement("P-A1-1", PRONUNCIATION, A1, "On comprend mes mots et phrases simples, avec un certain effort."),
        CanDoStatement("P-A2-1", PRONUNCIATION, A2, "On me comprend généralement, même si on doit parfois me faire répéter."),
        CanDoStatement("P-B1-1", PRONUNCIATION, B1, "Ma prononciation est claire dans l'ensemble ; on me demande rarement de répéter."),
        CanDoStatement("P-B2-1", PRONUNCIATION, B2, "Je place correctement l'accent des mots et mon intonation est naturelle la plupart du temps."),
        CanDoStatement("P-C1-1", PRONUNCIATION, C1, "Je varie l'intonation et l'accent de phrase pour nuancer mon message."),
        CanDoStatement("F-A1-1", FLUENCY, A1, "Je peux produire des phrases isolées, avec beaucoup de pauses."),
        CanDoStatement("F-A2-1", FLUENCY, A2, "Je me fais comprendre malgré des pauses et des reformulations fréquentes."),
        CanDoStatement("F-B1-1", FLUENCY, B1, "Je peux parler un certain temps de façon compréhensible, malgré des pauses pour chercher mes mots."),
        CanDoStatement("F-B2-1", FLUENCY, B2, "Je parle à un rythme assez régulier ; les longues pauses sont rares."),
        CanDoStatement("F-C1-1", FLUENCY, C1, "Je m'exprime spontanément et couramment, presque sans effort."),
    )

    const val WRITING_PROMPT =
        "Write a short email (60–120 words) to a client to confirm a meeting next Tuesday at 10 a.m. and list two documents they should bring."

    fun objectiveItems(skill: com.englishcoachai.core.model.Skill): List<PlacementItem> = when (skill) {
        GRAMMAR -> grammar
        VOCABULARY -> vocabulary
        READING -> reading
        LISTENING -> listening
        else -> emptyList()
    }

    fun stimulus(id: String): Stimulus? = stimuli.firstOrNull { it.id == id }
}
