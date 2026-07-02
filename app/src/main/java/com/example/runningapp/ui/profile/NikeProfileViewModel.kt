package com.example.runningapp.ui.profile

import android.app.Application
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.runningapp.RunningApp
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class NikeProfileViewModel(application: Application) : AndroidViewModel(application) {
    private val app       = application as RunningApp
    private val dataStore = app.tokenDataStore
    private val pretty    = GsonBuilder().setPrettyPrinting().create()
    private val gson      = Gson()

    sealed class State {
        object Loading : State()
        data class Success(val json: String) : State()
        data class Error(val message: String) : State()
    }

    private val _state = MutableStateFlow<State>(State.Loading)
    val state: StateFlow<State> = _state.asStateFlow()

    init { load() }

    fun load() {
        viewModelScope.launch {
            _state.value = State.Loading

            val token  = dataStore.getAccessToken()
            val claims = token?.let { decodeJwtPayload(it) }

            if (claims == null) {
                _state.value = State.Error("No token stored — please log in again")
                return@launch
            }

            // Build a clean identity object from the JWT claims.
            // Nike's profile API endpoints are only reachable with mobile-app tokens
            // (sub = NRC app). Web-session tokens (sub = nikedotcom.web) return 503.
            // The prn claim IS the unique Nike user UUID — sufficient as a primary key.
            val identity = JsonObject().apply {
                // ── Key identity fields ──────────────────────────────────────
                addProperty("nike_user_id",   claims.get("prn")?.asString ?: "unknown")
                addProperty("token_type",     claims.get("sub")?.asString ?: "unknown")
                addProperty("scopes_granted", claims.get("lrscp")?.asString ?: "unknown")
                addProperty("issuer",         claims.get("lriss")?.asString ?: "unknown")

                // ── Token validity ───────────────────────────────────────────
                val iat = claims.get("iat")?.asLong
                val exp = claims.get("exp")?.asLong
                if (iat != null) addProperty("issued_at_epoch",  iat)
                if (exp != null) addProperty("expires_at_epoch", exp)

                // ── Email note ───────────────────────────────────────────────
                addProperty(
                    "_email_note",
                    "Email is not accessible via web-session tokens. " +
                    "Use nike_user_id (prn) as the unique identifier, " +
                    "or ask the user to enter their email on first launch."
                )

                // ── Full raw claims for reference ────────────────────────────
                add("_raw_token_claims", claims)
            }

            _state.value = State.Success(pretty.toJson(identity))
        }
    }

    private fun decodeJwtPayload(jwt: String): JsonObject? = try {
        val payload = jwt.split(".").getOrNull(1) ?: return null
        val padded  = payload.padEnd(payload.length + (4 - payload.length % 4) % 4, '=')
        val decoded = Base64.decode(padded, Base64.URL_SAFE or Base64.NO_PADDING)
        gson.fromJson(String(decoded, Charsets.UTF_8), JsonObject::class.java)
    } catch (e: Exception) {
        null
    }
}
