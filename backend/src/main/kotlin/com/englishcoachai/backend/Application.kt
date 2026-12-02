package com.englishcoachai.backend

import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import kotlinx.serialization.json.Json

fun Application.coachModule(service: CoachService, access: AccessControl, quotas: QuotaManager? = null) {
    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true; explicitNulls = false; encodeDefaults = true }) }
    install(StatusPages) {
        exception<ApiException> { call, e -> call.respond(HttpStatusCode.fromValue(e.status), ErrorResponse(e.code, e.message)) }
        exception<IllegalArgumentException> { call, e -> call.respond(HttpStatusCode.BadRequest, ErrorResponse("invalid_request", e.message ?: "Requête invalide")) }
        exception<BadRequestException> { call, _ -> call.respond(HttpStatusCode.BadRequest, ErrorResponse("invalid_request", "Corps de requête invalide")) }
        exception<Throwable> { call, _ -> call.respond(HttpStatusCode.InternalServerError, ErrorResponse("internal", "Erreur interne")) }
    }
    routing {
        get("/health") { call.respond(mapOf("status" to "ok")) }
        // Vérifie le code d'accès sans appeler le modèle (bouton « Tester la connexion » de l'application).
        get("/v1/me") {
            val caller = call.caller(access)
            call.respond(MeResponse(ok = true, usedTokensToday = quotas?.usedToday(caller) ?: 0, dailyTokenBudget = quotas?.dailyBudget ?: 0))
        }
        post("/v1/tutor/reply") { call.respond(service.reply(call.caller(access), call.receive())) }
        post("/v1/tutor/evaluate") { call.respond(service.evaluateSession(call.caller(access), call.receive())) }
        post("/v1/writing/evaluate") { call.respond(service.evaluateWriting(call.caller(access), call.receive())) }
    }
}

private fun ApplicationCall.caller(access: AccessControl): String =
    access.authenticate(request.headers["Authorization"]) ?: throw ApiException(401, "unauthorized", "Code d'accès invalide.")
