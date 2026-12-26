package com.example.data

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.gms.tasks.Task
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class UserProfile(
    val uid: String,
    val email: String,
    val displayName: String,
    val loginProvider: String // "GOOGLE" ou "EMAIL"
)

/** Falha de autenticação já traduzida para mostrar na tela. */
class AuthFailure(message: String) : Exception(message)

/** Exclusão de conta exige login recente: a tela pede a confirmação de novo. */
class RecentLoginRequired(val provider: String) : Exception("login recente necessário")

/**
 * Login de verdade com Firebase Auth (Google via Credential Manager e
 * e-mail/senha). O estado da conta vem do FirebaseAuth, nunca de
 * SharedPreferences. Sem internet/Firebase, devolve erro claro — nunca
 * finge que entrou.
 */
class AuthManager(private val appContext: Context) {

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()

    val currentUserProfile: UserProfile?
        get() = auth.currentUser?.toProfile()

    val isLoggedIn: Boolean get() = auth.currentUser != null

    /** Estado da conta em tempo real, direto do FirebaseAuth. */
    fun authStateFlow(): Flow<UserProfile?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser?.toProfile())
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    // ---------------------------------------------------------------- Google

    /**
     * Abre a tela de escolher conta do Google (Credential Manager, sempre
     * mostrando a escolha) e troca o ID token por credencial do Firebase.
     * [activityContext] precisa ser o contexto da Activity para a tela abrir.
     */
    suspend fun loginWithGoogle(activityContext: Context): Result<UserProfile> {
        return try {
            val idToken = requestGoogleIdToken(activityContext)
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val result = auth.signInWithCredential(credential).awaitTask()
            val user = result.user ?: throw AuthFailure("Não foi possível entrar com o Google. Tente de novo.")
            Result.success(user.toProfile())
        } catch (e: Exception) {
            Result.failure(mapGoogleError(e))
        }
    }

    private suspend fun requestGoogleIdToken(activityContext: Context): String {
        // Fluxo de botão ("Continuar com o Google"): abre o seletor de
        // contas do Google com opção de adicionar outra conta. O fluxo
        // GetGoogleIdOption (folha inferior/One Tap) respondia
        // NoCredentialException mesmo com conta no aparelho, sem abrir
        // tela nenhuma — foi o defeito relatado em 2026-12-25.
        val signInOption = GetSignInWithGoogleOption.Builder(webClientId())
            .setNonce(java.util.UUID.randomUUID().toString())
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
        val response = CredentialManager.create(activityContext)
            .getCredential(activityContext, request)
        val credential = response.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            return GoogleIdTokenCredential.createFrom(credential.data).idToken
        }
        throw AuthFailure("Não foi possível entrar com o Google. Tente de novo.")
    }

    private fun webClientId(): String {
        // R.string.default_web_client_id é gerado pelo plugin google-services.
        // A busca em tempo de execução evita quebrar a compilação se o recurso
        // não existir; nesse caso usa o ID do cliente Web do projeto.
        val resId = appContext.resources.getIdentifier(
            "default_web_client_id", "string", appContext.packageName
        )
        if (resId != 0) {
            val fromResource = appContext.getString(resId)
            if (fromResource.isNotBlank()) return fromResource
        }
        return FALLBACK_WEB_CLIENT_ID
    }

    // ------------------------------------------------------------ E-mail/senha

    suspend fun loginWithEmail(emailRaw: String, password: String): Result<UserProfile> {
        val email = emailRaw.trim().lowercase()
        validateEmail(email)?.let { return Result.failure(AuthFailure(it)) }
        if (password.isEmpty()) {
            return Result.failure(AuthFailure("Informe sua senha."))
        }
        return try {
            val result = auth.signInWithEmailAndPassword(email, password).awaitTask()
            val user = result.user ?: throw AuthFailure("Não foi possível entrar. Tente de novo.")
            Result.success(user.toProfile())
        } catch (e: FirebaseAuthInvalidUserException) {
            // E-mail não cadastrado (quando a proteção de enumeração permite saber).
            Result.failure(AuthFailure(MSG_NO_ACCOUNT))
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            // Pode ser senha errada OU e-mail sem conta. Tenta distinguir:
            Result.failure(AuthFailure(distinguishLoginError(email)))
        } catch (e: Exception) {
            Result.failure(mapCommonError(e))
        }
    }

    /**
     * Com a proteção de enumeração do Firebase ligada, senha errada e e-mail
     * sem conta voltam como o mesmo erro e fetchSignInMethodsForEmail volta
     * vazio; nesse caso a mensagem é honesta sobre as duas possibilidades.
     */
    private suspend fun distinguishLoginError(email: String): String {
        return try {
            val methods = auth.fetchSignInMethodsForEmail(email).awaitTask().signInMethods
            when {
                methods.isNullOrEmpty() -> MSG_AMBIGUOUS_LOGIN
                methods.contains(EmailAuthProvider.EMAIL_PASSWORD_SIGN_IN_METHOD) ->
                    "Senha incorreta. Confira a senha e tente de novo."
                methods.contains(GoogleAuthProvider.GOOGLE_SIGN_IN_METHOD) ->
                    "Este e-mail entra pelo Google. Toque em \"Continuar com o Google\"."
                else -> MSG_AMBIGUOUS_LOGIN
            }
        } catch (_: Exception) {
            MSG_AMBIGUOUS_LOGIN
        }
    }

    suspend fun createAccount(
        nameRaw: String,
        emailRaw: String,
        password: String
    ): Result<UserProfile> {
        val name = nameRaw.trim()
        val email = emailRaw.trim().lowercase()
        if (name.isBlank()) return Result.failure(AuthFailure("Informe seu nome."))
        validateEmail(email)?.let { return Result.failure(AuthFailure(it)) }
        if (password.length < 6) {
            return Result.failure(AuthFailure("A senha deve ter no mínimo 6 caracteres."))
        }
        return try {
            val result = auth.createUserWithEmailAndPassword(email, password).awaitTask()
            val user = result.user ?: throw AuthFailure("Não foi possível criar a conta. Tente de novo.")
            try {
                val profileUpdate = UserProfileChangeRequest.Builder()
                    .setDisplayName(name)
                    .build()
                user.updateProfile(profileUpdate).awaitTask()
            } catch (_: Exception) {
                // Conta criada; o nome pode ser ajustado depois. Não falha o cadastro.
            }
            Result.success(user.toProfile(fallbackName = name))
        } catch (e: FirebaseAuthUserCollisionException) {
            Result.failure(
                AuthFailure("Já existe uma conta com esse e-mail. Volte e toque em Entrar.")
            )
        } catch (e: FirebaseAuthWeakPasswordException) {
            Result.failure(AuthFailure("Senha fraca demais. Use no mínimo 6 caracteres."))
        } catch (e: Exception) {
            Result.failure(mapCommonError(e))
        }
    }

    suspend fun sendPasswordReset(emailRaw: String): Result<Unit> {
        val email = emailRaw.trim().lowercase()
        validateEmail(email)?.let { return Result.failure(AuthFailure(it)) }
        return try {
            auth.sendPasswordResetEmail(email).awaitTask()
            Result.success(Unit)
        } catch (e: FirebaseAuthInvalidUserException) {
            // Sucesso genérico: a recuperação não revela se a conta
            // existe (proteção de enumeração mantida).
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(mapCommonError(e))
        }
    }

    fun logout() {
        auth.signOut()
    }

    // --------------------------------------------------------- Excluir conta

    /**
     * Apaga o documento do usuário no Firestore (usuarios/{uid}, se existir).
     * Falha de permissão/ausência não trava a exclusão da conta.
     */
    suspend fun deleteFirestoreUserData() {
        val uid = auth.currentUser?.uid ?: return
        try {
            FirebaseFirestore.getInstance()
                .collection("usuarios").document(uid)
                .delete().awaitTask()
        } catch (_: Exception) {
            // Documento pode não existir ou as regras podem negar; segue a exclusão.
        }
    }

    /**
     * Apaga a conta no Firebase Auth. Se exigir login recente, lança
     * [RecentLoginRequired] para a tela pedir a confirmação (senha ou Google)
     * e depois chamar a reautenticação correspondente.
     */
    suspend fun deleteAuthAccount() {
        val user = auth.currentUser ?: throw AuthFailure("Você não está conectado.")
        try {
            user.delete().awaitTask()
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            throw RecentLoginRequired(user.toProfile().loginProvider)
        } catch (e: Exception) {
            throw mapCommonError(e)
        }
    }

    /** Reautentica com senha (conta de e-mail) e conclui a exclusão. */
    suspend fun reauthenticateWithPasswordAndDelete(password: String) {
        val user = auth.currentUser ?: throw AuthFailure("Você não está conectado.")
        val email = user.email ?: throw AuthFailure("Conta sem e-mail para confirmar a senha.")
        try {
            user.reauthenticate(EmailAuthProvider.getCredential(email, password)).awaitTask()
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            throw AuthFailure("Senha incorreta. A conta não foi excluída.")
        } catch (e: Exception) {
            throw mapCommonError(e)
        }
        deleteAuthAccount()
    }

    /** Reautentica com o Google (tela de escolha de conta) e conclui a exclusão. */
    suspend fun reauthenticateWithGoogleAndDelete(activityContext: Context) {
        val user = auth.currentUser ?: throw AuthFailure("Você não está conectado.")
        try {
            val idToken = requestGoogleIdToken(activityContext)
            user.reauthenticate(GoogleAuthProvider.getCredential(idToken, null)).awaitTask()
        } catch (e: AuthFailure) {
            throw e
        } catch (e: Exception) {
            throw mapGoogleError(e)
        }
        deleteAuthAccount()
    }

    // ----------------------------------------------------------------- Erros

    private fun validateEmail(email: String): String? = when {
        email.isBlank() -> "Informe seu e-mail."
        !email.contains("@") || !email.substringAfter("@").contains(".") ->
            "E-mail inválido. Confira o endereço digitado."
        else -> null
    }

    private fun mapGoogleError(e: Exception): AuthFailure = when (e) {
        is AuthFailure -> e
        is GetCredentialCancellationException ->
            AuthFailure("Login com o Google cancelado.")
        is NoCredentialException ->
            AuthFailure("Não foi possível abrir o seletor de contas do Google. Confira a internet, atualize os serviços do Google e tente de novo.")
        is FirebaseNetworkException -> AuthFailure(MSG_NO_INTERNET)
        is GetCredentialException ->
            AuthFailure("Não foi possível abrir a tela do Google. Confira a internet e tente de novo.")
        is FirebaseAuthException -> mapCommonError(e)
        else -> AuthFailure("Não foi possível entrar com o Google. Confira a internet e tente de novo.")
    }

    private fun mapCommonError(e: Exception): AuthFailure = when (e) {
        is AuthFailure -> e
        is FirebaseNetworkException -> AuthFailure(MSG_NO_INTERNET)
        is FirebaseAuthException -> when (e.errorCode) {
            "ERROR_INVALID_EMAIL" -> AuthFailure("E-mail inválido. Confira o endereço digitado.")
            "ERROR_USER_DISABLED" -> AuthFailure("Esta conta foi desativada.")
            "ERROR_TOO_MANY_REQUESTS" ->
                AuthFailure("Muitas tentativas. Espere um pouco e tente de novo.")
            "ERROR_OPERATION_NOT_ALLOWED" ->
                AuthFailure("Este tipo de login não está ativado. Avise o suporte do app.")
            "ERROR_NETWORK_REQUEST_FAILED" -> AuthFailure(MSG_NO_INTERNET)
            else -> AuthFailure("Não foi possível concluir. Confira a internet e tente de novo.")
        }
        else -> AuthFailure("Não foi possível concluir. Confira a internet e tente de novo.")
    }

    private fun FirebaseUser.toProfile(fallbackName: String? = null): UserProfile {
        val provider = if (providerData.any { it.providerId == GoogleAuthProvider.PROVIDER_ID }) {
            "GOOGLE"
        } else {
            "EMAIL"
        }
        val name = displayName?.takeIf { it.isNotBlank() }
            ?: fallbackName
            ?: email?.substringBefore("@")?.replaceFirstChar { it.uppercase() }
            ?: "Eletricista"
        return UserProfile(
            uid = uid,
            email = email ?: "",
            displayName = name,
            loginProvider = provider
        )
    }

    companion object {
        private const val FALLBACK_WEB_CLIENT_ID =
            "774906946730-7kcmn33pa20fpgit3a4kg7ggki1qro1m.apps.googleusercontent.com"
        private const val MSG_NO_ACCOUNT =
            "Não existe conta com esse e-mail. Toque em \"Criar uma\" para criar sua conta."
        private const val MSG_AMBIGUOUS_LOGIN =
            "E-mail ou senha incorretos. Se ainda não tem conta, toque em Criar uma."
        private const val MSG_NO_INTERNET =
            "Sem internet ou serviço indisponível. Confira a conexão e tente de novo."
    }
}

/** Espera uma Task do Firebase sem precisar de dependência extra. */
internal suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
    addOnCompleteListener { task ->
        if (task.isSuccessful) {
            cont.resume(task.result)
        } else {
            cont.resumeWithException(
                task.exception ?: IllegalStateException("Operação do Firebase falhou.")
            )
        }
    }
}
