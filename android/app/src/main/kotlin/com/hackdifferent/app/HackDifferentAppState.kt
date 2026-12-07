package com.hackdifferent.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.audiencekit.Admission
import com.audiencekit.AppleWebSignIn
import com.audiencekit.AudienceKitClient
import com.audiencekit.DeleteAccountCopy
import com.audiencekit.AudienceKitEnvironment
import com.audiencekit.AudienceKitException
import com.audiencekit.AudienceLocale
import com.audiencekit.Branding
import com.audiencekit.ConnectedDiscord
import com.audiencekit.ConnectedGitHub
import com.audiencekit.DiscordConnection
import com.audiencekit.GitHubCommunity
import com.audiencekit.GitHubConnection
import com.audiencekit.GitHubProject
import com.audiencekit.GitHubProjectItem
import com.audiencekit.gitHubCommunity
import com.audiencekit.gitHubProject
import com.audiencekit.myGitHubItems
import com.audiencekit.CableConnection
import com.audiencekit.CableSocket
import com.audiencekit.CableSocketFactory
import com.audiencekit.Coordinate
import com.audiencekit.Coordinates
import com.audiencekit.DeviceDescription
import com.audiencekit.RSVPState
import com.audiencekit.SelfUser
import com.audiencekit.SessionEvent
import com.audiencekit.Venue
import com.audiencekit.android.KeystoreTokenStore
import com.audiencekit.android.current
import com.hackdifferent.core.AppConfig
import com.hackdifferent.core.ChatRoomTarget
import com.hackdifferent.core.ConferenceEvent
import com.hackdifferent.core.HackDifferentApi
import com.hackdifferent.core.SpaceDetail
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

enum class AuthState {
    RESTORING,
    SIGNED_OUT,
    SIGNING_IN,
    SIGNED_IN,
}

enum class AppTab(val label: String) {
    EVENTS("Events"),
    SPACES("Spaces"),
    PASSES("Passes"),
    CHAT("Chat"),
    GITHUB("Projects"),
    PROFILE("Profile"),
}

class HackDifferentAppState(
    context: Context,
    val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) {
    private val appContext = context.applicationContext
    private val applePrefs = appContext.getSharedPreferences("com.hackdifferent.app.apple_signin", Context.MODE_PRIVATE)
    private val discordPrefs = appContext.getSharedPreferences("com.hackdifferent.app.discord_connect", Context.MODE_PRIVATE)
    private val gitHubPrefs = appContext.getSharedPreferences("com.hackdifferent.app.github_connect", Context.MODE_PRIVATE)
    private val okHttpClient = OkHttpClient()

    val config = AppConfig(
        baseUrl = BuildConfig.API_BASE_URL,
        host = BuildConfig.AUDIENCE_HOST,
        audienceId = BuildConfig.AUDIENCE_ID,
        facebookAppId = BuildConfig.FACEBOOK_APP_ID,
        appleServicesId = BuildConfig.APPLE_SERVICES_ID,
        environment = if (BuildConfig.AUDIENCEKIT_ENVIRONMENT == "staging") {
            AudienceKitEnvironment.STAGING
        } else {
            AudienceKitEnvironment.PRODUCTION
        },
        versionName = BuildConfig.VERSION_NAME,
        versionCode = BuildConfig.VERSION_CODE.toString(),
    )

    val client = AudienceKitClient(
        configuration = config.audienceKitConfiguration,
        tokenStore = KeystoreTokenStore(
            context = appContext,
            preferencesName = "com.hackdifferent.app.session",
            keyAlias = "com.hackdifferent.app.session",
        ),
    )

    val api = HackDifferentApi(client = client, config = config)

    val cable: CableConnection = CableConnection(
        configuration = config.audienceKitConfiguration,
        token = { client.sessionToken() },
        socketFactory = okHttpSocketFactory(okHttpClient),
    ).also { connection ->
        connection.onUnauthorized = { token ->
            client.sessionRejected(token)
        }
    }

    var authState by mutableStateOf(AuthState.RESTORING)
        private set
    var currentUser by mutableStateOf<SelfUser?>(null)
        private set
    var branding by mutableStateOf<Branding?>(null)
        private set
    var errorMessage by mutableStateOf<String?>(null)

    /** The Discord account connected to theirs (Profile's Connect Discord); null when none or not loaded yet. */
    var connectedDiscord by mutableStateOf<ConnectedDiscord?>(null)
    var isConnectingDiscord by mutableStateOf(false)
    var discordError by mutableStateOf<String?>(null)

    /** The ways Hack Different lets people sign in (GET /v1/token/methods); all four until the API says otherwise. */
    var signInMethods by mutableStateOf(listOf("apple", "google", "discord", "github"))

    /** The GitHub account connected to theirs (Connect GitHub on Profile and Projects); null when none or not loaded. */
    var connectedGitHub by mutableStateOf<ConnectedGitHub?>(null)
    var isConnectingGitHub by mutableStateOf(false)
    var gitHubError by mutableStateOf<String?>(null)
        private set
    var sessionEndedBanner by mutableStateOf<String?>(null)
        private set
    var isReviewSignInAvailable by mutableStateOf(false)
        private set

    var selectedTab by mutableStateOf(AppTab.EVENTS)
    var activeChatRoom by mutableStateOf<ChatRoomTarget?>(null)

    var venues by mutableStateOf<List<Venue>>(emptyList())
        private set
    var locales by mutableStateOf<List<AudienceLocale>>(emptyList())
        private set
    var events by mutableStateOf<List<ConferenceEvent>>(emptyList())
        private set
    var admissions by mutableStateOf<List<Admission>>(emptyList())

    /** The community's GitHub organization, repositories and projects; null until the audience has a GitHub App. */
    var gitHub by mutableStateOf<GitHubCommunity?>(null)
    var myGitHubItems by mutableStateOf<List<GitHubProjectItem>>(emptyList())
        private set
    var isLoadingDirectory by mutableStateOf(false)
        private set
    var hasLocationOptIn by mutableStateOf(hasGrantedLocationPermission(appContext))
        private set
    var userCoordinate by mutableStateOf<Coordinate?>(null)
        private set
    var closestLocale by mutableStateOf<AudienceLocale?>(null)
        private set

    val audienceName: String
        get() = branding?.audience?.name ?: "Hack Different"

    val tagline: String
        get() = branding?.theme?.tagline ?: "Hackerspaces, Conferences & Community"

    init {
        scope.launch {
            client.sessionEvents.collect { event ->
                when (event) {
                    SessionEvent.SIGNED_IN -> {
                        sessionEndedBanner = null
                        authState = AuthState.SIGNED_IN
                        refreshAll()
                    }
                    SessionEvent.SIGNED_OUT -> {
                        cable.disconnect()
                        currentUser = null
                        authState = AuthState.SIGNED_OUT
                    }
                    SessionEvent.SESSION_ENDED -> {
                        cable.disconnect()
                        currentUser = null
                        sessionEndedBanner = "Your session ended. Please sign in again."
                        authState = AuthState.SIGNED_OUT
                    }
                }
            }
        }
    }

    fun start() {
        scope.launch {
            launch {
                runCatching { client.branding() }.onSuccess { branding = it }
            }
            launch {
                isReviewSignInAvailable = api.isReviewSignInEnabled()
            }
            restoreSession()
        }
    }

    suspend fun restoreSession() {
        if (!client.isSignedIn) {
            authState = AuthState.SIGNED_OUT
            return
        }
        try {
            currentUser = client.me()
            authState = AuthState.SIGNED_IN
            errorMessage = null
            refreshAll()
        } catch (_: AudienceKitException.Unauthorized) {
            currentUser = null
            authState = AuthState.SIGNED_OUT
            sessionEndedBanner = "Your session expired. Please sign in again."
        } catch (_: Exception) {
            authState = AuthState.SIGNED_IN
            refreshAll()
        }
    }

    fun refreshAll() {
        scope.launch {
            isLoadingDirectory = true
            refreshLocationIfPermitted()
            val venuesJob = launch {
                runCatching { client.venues() }.onSuccess { venues = it }
            }
            val localesJob = launch {
                runCatching { client.locales() }.onSuccess { locales = it }
            }
            val eventsJob = launch {
                runCatching { api.upcomingEvents() }.onSuccess { events = it }
            }
            val admissionsJob = launch {
                runCatching { api.admissions() }.onSuccess { admissions = it }
            }
            val meJob = launch {
                runCatching { client.me() }.onSuccess { if (it != null) currentUser = it }
            }
            val gitHubJob = launch {
                runCatching { client.gitHubCommunity() }.onSuccess { gitHub = it }
            }
            venuesJob.join()
            localesJob.join()
            eventsJob.join()
            admissionsJob.join()
            meJob.join()
            gitHubJob.join()
            if (locales.isEmpty()) {
                val derived = LinkedHashMap<String, AudienceLocale>()
                venues.forEach { derived.putIfAbsent(it.locale.id, it.locale) }
                events.mapNotNull { it.locale }.forEach { derived.putIfAbsent(it.id, it) }
                if (derived.isNotEmpty()) {
                    locales = derived.values.toList()
                }
            }
            isLoadingDirectory = false
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshLocationIfPermitted() {
        val granted = hasGrantedLocationPermission(appContext)
        hasLocationOptIn = granted
        if (!granted) return

        val locationManager = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return
        val lastKnown: Location? = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
        ).mapNotNull { provider ->
            runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }

        if (lastKnown != null) {
            val coord = Coordinate(latitude = lastKnown.latitude, longitude = lastKnown.longitude)
            userCoordinate = coord
            scope.launch {
                val resolved = runCatching {
                    client.closestLocale(Coordinates(latitude = coord.latitude, longitude = coord.longitude))
                }.getOrNull()
                if (resolved != null) {
                    closestLocale = resolved
                }
            }
        }
    }

    fun isEventNearby(event: ConferenceEvent): Boolean {
        if (!hasLocationOptIn) return false
        val targetLocaleId = closestLocale?.id
        if (targetLocaleId != null && event.locale?.id == targetLocaleId) return true
        val coord = userCoordinate ?: return false
        val eventCoord: Coordinate? = event.venue?.coordinate ?: venues.firstOrNull { it.id == event.venue?.id }?.location?.coordinate
        if (eventCoord == null) return false
        val results = FloatArray(1)
        Location.distanceBetween(coord.latitude, coord.longitude, eventCoord.latitude, eventCoord.longitude, results)
        return results[0] <= 80_000f
    }

    /** Whether a space is in the closest locale or within 80 km (the Spaces tab's Near Me, like iOS's Near You). */
    fun isVenueNearby(venue: Venue): Boolean {
        if (!hasLocationOptIn) return false
        val targetLocaleId = closestLocale?.id
        if (targetLocaleId != null && venue.locale.id == targetLocaleId) return true
        val coord = userCoordinate ?: return false
        val venueCoord = venue.location?.coordinate ?: return false
        val results = FloatArray(1)
        Location.distanceBetween(coord.latitude, coord.longitude, venueCoord.latitude, venueCoord.longitude, results)
        return results[0] <= 80_000f
    }

    private fun hasGrantedLocationPermission(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun startAppleSignIn(activityContext: Context) {
        errorMessage = null
        sessionEndedBanner = null
        val signIn = AppleWebSignIn(
            servicesId = config.appleServicesId,
            redirectUri = AppleWebSignIn.callbackUrl(config.baseUrl),
            packageName = appContext.packageName,
        )
        applePrefs.edit()
            .putString("state", signIn.state)
            .putString("nonce", signIn.nonce)
            .apply()

        val customTabs = CustomTabsIntent.Builder().build()
        customTabs.launchUrl(activityContext, Uri.parse(signIn.authorizationUrl()))
    }

    /** Loads which Discord account is connected, for Profile. */
    fun dismissDiscordError() {
        discordError = null
    }

    fun refreshConnectedDiscord() {
        scope.launch { connectedDiscord = runCatching { client.connectedDiscord() }.getOrNull() }
    }

    /**
     * Connect Discord, for people who signed in with Apple: Discord's sign-in opens in a Custom Tab, and the API hands
     * the answer back on audiencekit-discord://callback (handleIncomingIntent). The Discord bridge then knows them as
     * the same person and shows them the server's channels as themselves.
     */
    fun startDiscordConnect(activityContext: Context) {
        discordError = null
        val connection = DiscordConnection(config.baseUrl, appContext.packageName)
        discordPrefs.edit().putString("verifier", connection.verifier).apply()
        CustomTabsIntent.Builder().build().launchUrl(activityContext, Uri.parse(connection.authorizationUrl()))
    }

    private fun handleDiscordCallback(url: String) {
        val verifier = discordPrefs.getString("verifier", null)
        if (verifier == null) {
            if (authState == AuthState.SIGNED_IN) discordError = "Connecting Discord took too long. Please try again."
            else errorMessage = "Signing in with Discord took too long. Please try again."
            return
        }
        val signingIn = discordPrefs.getBoolean("signIn", false)
        discordPrefs.edit().remove("verifier").remove("signIn").apply()
        val connection = DiscordConnection(config.baseUrl, appContext.packageName, verifier)
        if (signingIn) return ticketSignIn("Discord") { client.signInWithDiscord(connection.result(url), connection, it) }
        isConnectingDiscord = true
        scope.launch {
            try {
                if (client.connectDiscord(connection.result(url), connection, DeviceDescription.current(appContext)) != null) {
                    connectedDiscord = client.connectedDiscord() ?: ConnectedDiscord(null)
                    currentUser = runCatching { client.me() }.getOrNull() ?: currentUser
                }
            } catch (e: Exception) {
                discordError = e.localizedMessage ?: "Discord didn't connect. Try again."
            } finally {
                isConnectingDiscord = false
            }
        }
    }

    fun dismissGitHubError() {
        gitHubError = null
    }

    fun refreshConnectedGitHub() {
        scope.launch { connectedGitHub = runCatching { client.connectedGitHub() }.getOrNull() }
    }

    fun refreshSignInMethods() {
        scope.launch { client.signInMethods()?.let { signInMethods = it } }
    }

    /** Sign in with Discord: the same hand-back as Connect Discord, remembered as a sign-in (handleDiscordCallback). */
    fun startDiscordSignIn(activityContext: Context) {
        errorMessage = null
        val connection = DiscordConnection(config.baseUrl, appContext.packageName)
        discordPrefs.edit().putString("verifier", connection.verifier).putBoolean("signIn", true).apply()
        CustomTabsIntent.Builder().build().launchUrl(activityContext, Uri.parse(connection.authorizationUrl()))
    }

    /** Sign in with GitHub: the same hand-back as Connect GitHub, remembered as a sign-in (handleGitHubCallback). */
    fun startGitHubSignIn(activityContext: Context) {
        errorMessage = null
        val connection = GitHubConnection(config.baseUrl, appContext.packageName)
        gitHubPrefs.edit().putString("verifier", connection.verifier).putBoolean("signIn", true).apply()
        CustomTabsIntent.Builder().build().launchUrl(activityContext, Uri.parse(connection.authorizationUrl()))
    }

    /** Sign in with Google: Credential Manager's account sheet, then the ID token to AudienceKit. */
    fun signInWithGoogle(activityContext: Context) {
        errorMessage = null
        authState = AuthState.SIGNING_IN
        scope.launch {
            try {
                val option = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(BuildConfig.GOOGLE_SERVER_CLIENT_ID)
                    .setAutoSelectEnabled(false)
                    .build()
                val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
                val credential = CredentialManager.create(activityContext).getCredential(activityContext, request).credential
                if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    throw IllegalStateException("Google didn't return an account.")
                }
                val google = GoogleIdTokenCredential.createFrom(credential.data)
                client.signInWithGoogle(google.idToken, DeviceDescription.current(appContext), name = google.displayName)
                finishSignIn()
            } catch (e: GetCredentialCancellationException) {
                authState = AuthState.SIGNED_OUT
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.message ?: "Google sign-in failed."
                authState = AuthState.SIGNED_OUT
            }
        }
    }

    private suspend fun finishSignIn() {
        currentUser = runCatching { client.me() }.getOrNull()
        authState = AuthState.SIGNED_IN
    }

    /** Signs in with a Discord or GitHub hand-back; [signIn] is the SDK call for that one. */
    private fun ticketSignIn(name: String, signIn: suspend (DeviceDescription) -> Any?) {
        authState = AuthState.SIGNING_IN
        scope.launch {
            try {
                if (signIn(DeviceDescription.current(appContext)) != null) finishSignIn() else authState = AuthState.SIGNED_OUT
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.message ?: "$name sign-in failed."
                authState = AuthState.SIGNED_OUT
            }
        }
    }

    /**
     * Connect GitHub: the audience's GitHub App (hack-different-bot) asks in a Custom Tab, and the API hands the answer
     * back on audiencekit-github://callback (handleIncomingIntent). Projects then shows what's assigned to them.
     */
    fun startGitHubConnect(activityContext: Context) {
        gitHubError = null
        val connection = GitHubConnection(config.baseUrl, appContext.packageName)
        gitHubPrefs.edit().putString("verifier", connection.verifier).apply()
        CustomTabsIntent.Builder().build().launchUrl(activityContext, Uri.parse(connection.authorizationUrl()))
    }

    private fun handleGitHubCallback(url: String) {
        val verifier = gitHubPrefs.getString("verifier", null)
        if (verifier == null) {
            if (authState == AuthState.SIGNED_IN) gitHubError = "Connecting GitHub took too long. Please try again."
            else errorMessage = "Signing in with GitHub took too long. Please try again."
            return
        }
        val signingIn = gitHubPrefs.getBoolean("signIn", false)
        gitHubPrefs.edit().remove("verifier").remove("signIn").apply()
        val connection = GitHubConnection(config.baseUrl, appContext.packageName, verifier)
        if (signingIn) return ticketSignIn("GitHub") { client.signInWithGitHub(connection.result(url), connection, it) }
        isConnectingGitHub = true
        scope.launch {
            try {
                if (client.connectGitHub(connection.result(url), connection, DeviceDescription.current(appContext)) != null) {
                    connectedGitHub = client.connectedGitHub() ?: ConnectedGitHub(null)
                    currentUser = runCatching { client.me() }.getOrNull() ?: currentUser
                    refreshGitHub()
                }
            } catch (e: Exception) {
                gitHubError = e.localizedMessage ?: "GitHub didn't connect. Try again."
            } finally {
                isConnectingGitHub = false
            }
        }
    }

    fun handleIncomingIntent(intent: Intent?) {
        val url = intent?.data?.toString() ?: return
        if (DiscordConnection.isCallbackUrl(url)) return handleDiscordCallback(url)
        if (GitHubConnection.isCallbackUrl(url)) return handleGitHubCallback(url)
        if (!AppleWebSignIn.isCallbackUrl(url)) return

        val savedState = applePrefs.getString("state", null)
        val savedNonce = applePrefs.getString("nonce", null)
        if (savedState == null || savedNonce == null) {
            errorMessage = "Sign in with Apple session expired. Please try again."
            return
        }

        val signIn = AppleWebSignIn(
            servicesId = config.appleServicesId,
            redirectUri = AppleWebSignIn.callbackUrl(config.baseUrl),
            packageName = appContext.packageName,
            state = savedState,
            nonce = savedNonce,
        )

        when (val result = signIn.result(url)) {
            is AppleWebSignIn.Result.Credential -> {
                authState = AuthState.SIGNING_IN
                scope.launch {
                    try {
                        val device = DeviceDescription.current(appContext)
                        client.signInWithApple(result, signIn, device)
                        currentUser = runCatching { client.me() }.getOrNull()
                        authState = AuthState.SIGNED_IN
                    } catch (e: AudienceKitException) {
                        errorMessage = e.message ?: "Apple sign-in failed."
                        authState = AuthState.SIGNED_OUT
                    } catch (e: Exception) {
                        errorMessage = e.localizedMessage ?: "Apple sign-in failed."
                        authState = AuthState.SIGNED_OUT
                    }
                }
            }
            AppleWebSignIn.Result.Cancelled -> {
                authState = AuthState.SIGNED_OUT
            }
            is AppleWebSignIn.Result.Failed -> {
                errorMessage = result.reason
                authState = AuthState.SIGNED_OUT
            }
        }
    }

    fun signInWithReviewCode(code: String) {
        val trimmed = code.trim()
        if (trimmed.isEmpty()) return
        errorMessage = null
        sessionEndedBanner = null
        authState = AuthState.SIGNING_IN

        scope.launch {
            try {
                val device = DeviceDescription.current(appContext)
                api.signInWithReviewCode(trimmed, device)
                currentUser = runCatching { client.me() }.getOrNull()
                authState = AuthState.SIGNED_IN
            } catch (e: AudienceKitException) {
                errorMessage = e.message ?: "Review code sign-in failed."
                authState = AuthState.SIGNED_OUT
            } catch (e: Exception) {
                errorMessage = e.localizedMessage ?: "Review code sign-in failed."
                authState = AuthState.SIGNED_OUT
            }
        }
    }

    fun updateEventRsvp(eventId: String, state: RSVPState, onComplete: (RSVPState?) -> Unit = {}) {
        scope.launch {
            val updated = runCatching { api.setRsvp(state, eventId) }.getOrNull()
            if (updated != null) {
                events = events.map { evt ->
                    if (evt.id == eventId) evt.copy(rsvpState = updated) else evt
                }
            }
            onComplete(updated)
        }
    }

    suspend fun loadVenueDetail(venueId: String): SpaceDetail? =
        runCatching { api.venueDetail(venueId) }.getOrNull()

    fun openChatRoom(room: ChatRoomTarget) {
        activeChatRoom = room
        selectedTab = AppTab.CHAT
    }

    fun signOut() {
        client.signOut()
    }

    /**
     * Deletes the account for good (Google Play's account deletion rule, App Store 5.1.1(v)). On success the SDK
     * sends SIGNED_OUT, which shows sign-in again. Returns null when it worked, or what to tell the person.
     */
    suspend fun deleteAccount(): String? =
        try {
            if (client.deleteAccount()) null else DeleteAccountCopy.NOT_DELETED
        } catch (e: Exception) {
            e.localizedMessage ?: DeleteAccountCopy.NOT_DELETED
        }

    /** Reloads the GitHub tab: the community and what's assigned to the signed-in person. */
    /** True while the Projects tab reloads (its pull-to-refresh). */
    var isRefreshingGitHub by mutableStateOf(false)
        private set

    fun refreshGitHub() {
        scope.launch {
            isRefreshingGitHub = true
            try {
                runCatching { client.gitHubCommunity() }.onSuccess { if (it != null) gitHub = it }
                runCatching { client.myGitHubItems() }.onSuccess { myGitHubItems = it }
            } finally {
                isRefreshingGitHub = false
            }
        }
    }

    suspend fun loadGitHubProject(number: Int): GitHubProject? = runCatching { client.gitHubProject(number) }.getOrNull()

    fun openExternalUrl(context: Context, url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    private fun okHttpSocketFactory(httpClient: OkHttpClient): CableSocketFactory =
        CableSocketFactory { url, headers, listener ->
            val requestBuilder = Request.Builder().url(url)
            headers.forEach { (k, v) -> requestBuilder.header(k, v) }
            val webSocket = httpClient.newWebSocket(
                requestBuilder.build(),
                object : WebSocketListener() {
                    override fun onMessage(webSocket: WebSocket, text: String) {
                        listener.onMessage(text)
                    }

                    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                        listener.onClosed(reason.ifBlank { null })
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        listener.onFailure(t.message)
                    }
                },
            )
            object : CableSocket {
                override fun send(text: String): Boolean = webSocket.send(text)
                override fun close(code: Int, reason: String?) {
                    webSocket.close(code, reason)
                }
            }
        }
}
