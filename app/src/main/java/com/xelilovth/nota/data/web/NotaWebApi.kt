package com.xelilovth.nota.data.web

/** Endpoints on the Nota website (Vercel functions in the NotaWeb repo, `api/`). */
object NotaWebApi {
    const val BASE_URL = "https://nota-web-xi.vercel.app"
    const val PING_URL = "$BASE_URL/api/ping"
    const val FEEDBACK_URL = "$BASE_URL/api/feedback"
    const val PRIVACY_URL = "$BASE_URL/privacy"
}
