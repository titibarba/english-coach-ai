package com.englishcoachai.core.ai.offline

import com.englishcoachai.core.ai.AiResult
import com.englishcoachai.core.ai.ConversationalAiProvider
import com.englishcoachai.core.ai.ReplySource
import com.englishcoachai.core.ai.TutorReply
import com.englishcoachai.core.ai.TutorRequest
import com.englishcoachai.core.model.MessageRole
import com.englishcoachai.core.model.TutorMode
import javax.inject.Inject

/**
 * Mode dégradé : professeur scripté, sans réseau. Il pose une question à la fois selon le mode
 * et ne prétend pas analyser la réponse (aucune correction inventée).
 */
class OfflineTutorProvider @Inject constructor() : ConversationalAiProvider {
    override val id = "offline"

    override suspend fun reply(request: TutorRequest): AiResult<TutorReply> {
        val questions = SCRIPTS.getValue(request.context.mode)
        val asked = request.history.count { it.role == MessageRole.TUTOR }
        val message = if (asked < questions.size) questions[asked]
        else "Great work today! That's the end of this offline practice. Try another mode, or connect the AI tutor for personalised feedback."
        return AiResult.Success(TutorReply(message = message, source = ReplySource.OFFLINE_FALLBACK))
    }

    companion object {
        fun opening(mode: TutorMode): String = SCRIPTS.getValue(mode).first()

        private val SCRIPTS: Map<TutorMode, List<String>> = mapOf(
            TutorMode.FREE to listOf(
                "Hi! I'm your English coach. How are you today?",
                "What did you do last weekend?",
                "What is something you'd like to improve in your English?",
                "Can you describe your favourite place in Quebec?",
                "If you could travel anywhere next year, where would you go and why?",
            ),
            TutorMode.EVERYDAY to listOf(
                "Let's practise everyday English. Can you introduce yourself in two or three sentences?",
                "What does a typical weekday look like for you?",
                "Imagine you're at a restaurant in Toronto. How would you order your meal?",
                "How would you ask a stranger for directions to the train station?",
                "Tell me about your family or the people you live with.",
            ),
            TutorMode.PROFESSIONAL to listOf(
                "Let's talk about work. Could you describe your current role?",
                "What are your main responsibilities on a typical day?",
                "How would you open a phone call with a new English-speaking client?",
                "Tell me about a challenge you solved at work recently.",
                "How would you politely ask a colleague to send you a document by Friday?",
            ),
            TutorMode.MORTGAGE_CLIENT to listOf(
                "Hello, I'm looking to buy my first home and I was told you could help me with a mortgage. Where do we start?",
                "I've saved about forty thousand dollars. Is that enough for a down payment?",
                "What's the difference between a fixed and a variable rate, in simple terms?",
                "How do you decide how much I can borrow?",
                "What documents will you need from me?",
            ),
            TutorMode.MEETING to listOf(
                "Good morning everyone. Let's start the weekly pipeline meeting. Could you give us a quick update on your files?",
                "Thanks. Are there any files at risk of missing their closing date?",
                "What do you need from the underwriting team to move forward?",
                "Could you summarise the next steps and who is responsible for each one?",
            ),
            TutorMode.FINANCE_DISCUSSION to listOf(
                "Let's discuss the housing market. How would you describe current interest rates to a client?",
                "Why might a client choose a shorter amortization period?",
                "Can you explain what the stress test is and why it exists?",
                "How would you explain the benefits of a First Home Savings Account?",
            ),
            TutorMode.LISTENING to listOf(
                "Listen carefully: \"The client wants to renew early because her term ends in four months.\" When does her term end?",
                "Next one: \"We can lock in the rate for one hundred and twenty days.\" How long can the rate be held?",
                "Last one: \"His gross debt service ratio is too high, so he needs a co-signer.\" What does he need?",
            ),
        )
    }
}
