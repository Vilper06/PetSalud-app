package com.petsalud.app.data.nube

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.petsalud.app.contenedor
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/** Eliminar una cuenta exige haber entrado hace poco; este margen es una elección conservadora. */
private const val SESION_RECIENTE_S = 5 * 60L
private const val ESPERA_BORRADO_MS = 20_000L
private const val VUELVE_A_ENTRAR = "Por seguridad, cierra sesión, vuelve a entrar y repite la eliminación."

fun sesionReciente(entradaSegundos: Long, ahoraSegundos: Long): Boolean = ahoraSegundos - entradaSegundos <= SESION_RECIENTE_S

/** Cuenta con correo o Google (Firebase Authentication). Nunca se guarda la contraseña en la app. */
class FirebaseCuenta(
    private val contexto: Context,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
) : ServicioCuenta {
    override val disponible = true

    /**
     * Lo genera el plugin de Google a partir de google-services.json cuando el proveedor Google está
     * habilitado. Se busca por nombre para que el proyecto compile aunque no exista.
     */
    private val idClienteWeb: String?
        get() {
            val id = contexto.resources.getIdentifier("default_web_client_id", "string", contexto.packageName)
            return if (id == 0) null else contexto.getString(id)
        }

    override val googleDisponible: Boolean get() = idClienteWeb != null

    override suspend fun iniciarConGoogle(context: Context): UsuarioNube {
        val clienteWeb = idClienteWeb ?: throw ErrorNube("El inicio con Google no está configurado.")
        val credencial = try {
            val pedido = GetCredentialRequest.Builder()
                .addCredentialOption(GetSignInWithGoogleOption.Builder(clienteWeb).setNonce(UUID.randomUUID().toString()).build())
                .build()
            CredentialManager.create(context).getCredential(context, pedido).credential
        } catch (e: GetCredentialCancellationException) {
            throw ErrorNube("No se inició sesión.", e)
        } catch (e: NoCredentialException) {
            throw ErrorNube("Agrega una cuenta de Google al teléfono o entra con correo.", e)
        } catch (e: GetCredentialException) {
            throw ErrorNube("No se pudo usar Google. Puedes entrar con correo.", e)
        }
        if (credencial !is CustomCredential || credencial.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            throw ErrorNube("Google no devolvió una cuenta válida.")
        }
        return llamar {
            val token = GoogleIdTokenCredential.createFrom(credencial.data).idToken
            auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await().user!!.aUsuario()
        }
    }

    /**
     * HU-12. Primero se comprueba que la sesión sea reciente: así nunca quedan los datos borrados y la cuenta
     * viva. Después se retiran los carnets publicados desde este teléfono, se borran las subcolecciones (borrar
     * el documento padre no las borra) y al final el usuario.
     */
    override suspend fun eliminarCuenta() {
        val usuario = auth.currentUser ?: throw ErrorNube("No hay una sesión iniciada.")
        llamar {
            val token = usuario.getIdToken(false).await()
            if (!sesionReciente(token.authTimestamp, System.currentTimeMillis() / 1000)) throw ErrorNube(VUELVE_A_ENTRAR)
            try {
                withTimeout(ESPERA_BORRADO_MS) {
                    val bd = FirebaseFirestore.getInstance()
                    val raiz = bd.collection("usuarios").document(usuario.uid)
                    // Source.SERVER: sin conexión falla aquí y no se borra nada.
                    val mascotas = raiz.collection("mascotas").get(Source.SERVER).await().documents
                    retirarCarnets(bd, mascotas.map { it.id })
                    for (nombre in listOf("vacunas_aplicadas", "mascotas")) {
                        raiz.collection(nombre).get(Source.SERVER).await().documents.chunked(400).forEach { grupo ->
                            val lote = bd.batch()
                            grupo.forEach { lote.delete(it.reference) }
                            lote.commit().await()
                        }
                    }
                    usuario.delete().await()
                }
            } catch (e: TimeoutCancellationException) {
                throw ErrorNube("No se pudo eliminar la cuenta. Revisa tu conexión e inténtalo de nuevo.", e)
            } catch (e: FirebaseFirestoreException) {
                throw ErrorNube("No se pudieron borrar los datos de la nube (${e.code}). La cuenta no se eliminó.", e)
            } catch (e: FirebaseAuthRecentLoginRequiredException) {
                throw ErrorNube(VUELVE_A_ENTRAR, e)
            }
        }
        olvidarCredencial()
    }

    /**
     * Borra los carnets en línea que este teléfono publicó para esas mascotas. Las reglas solo dejan borrar a
     * quien lo creó: uno publicado con otra sesión (por ejemplo, antes de crear la cuenta) se rechaza y caduca solo.
     */
    private suspend fun retirarCarnets(bd: FirebaseFirestore, mascotaIds: List<String>) {
        val ajustes = contexto.contenedor.ajustes
        for (mascotaId in mascotaIds) {
            val publicado = ajustes.carnetPublicoGuardado(mascotaId) ?: continue
            try {
                bd.collection(COLECCION_CARNETS).document(publicado.id).delete().await()
                ajustes.borrarCarnetPublico(mascotaId)
            } catch (e: FirebaseFirestoreException) {
                if (e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) throw e
            }
        }
    }

    /**
     * Quien publica un carnet: la sesión actual si la hay (cuenta normal); si no, una sesión anónima que
     * Firebase crea sin pedir nada. Una sesión anónima no cuenta como cuenta iniciada (ver [usuario]).
     */
    suspend fun uidParaPublicar(): String {
        auth.currentUser?.let { return it.uid }
        val resultado = auth.signInAnonymously().await()
        return resultado.user?.uid ?: throw ErrorNube("No se pudo preparar la publicación del carnet.")
    }

    override val usuario: Flow<UsuarioNube?> = callbackFlow {
        // Una sesión anónima (solo para publicar carnets) no es una cuenta: no se muestra como iniciada ni se sincroniza.
        val escucha = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.takeUnless { u -> u.isAnonymous }?.aUsuario()) }
        auth.addAuthStateListener(escucha)
        awaitClose { auth.removeAuthStateListener(escucha) }
    }

    override suspend fun crearCuenta(correo: String, contrasena: String): UsuarioNube = llamar {
        auth.createUserWithEmailAndPassword(correo.trim(), contrasena).await().user!!.aUsuario()
    }

    override suspend fun iniciarSesion(correo: String, contrasena: String): UsuarioNube = llamar {
        auth.signInWithEmailAndPassword(correo.trim(), contrasena).await().user!!.aUsuario()
    }

    override suspend fun recuperarContrasena(correo: String) = llamar {
        auth.sendPasswordResetEmail(correo.trim()).await()
        Unit
    }

    override fun cerrarSesion() {
        auth.signOut()
        CoroutineScope(Dispatchers.Main).launch { olvidarCredencial() }
    }

    /** Para que Google vuelva a preguntar qué cuenta usar la próxima vez. */
    private suspend fun olvidarCredencial() {
        try {
            CredentialManager.create(contexto).clearCredentialState(ClearCredentialStateRequest())
        } catch (e: ClearCredentialException) {
            // Sin Play Services no hay nada que olvidar.
        }
    }

    private fun FirebaseUser.aUsuario() = UsuarioNube(uid, email, displayName)

    /** Traduce los errores de Firebase a mensajes claros en español. */
    private suspend fun <T> llamar(bloque: suspend () -> T): T = try {
        bloque()
    } catch (e: FirebaseAuthWeakPasswordException) {
        throw ErrorNube("La contraseña es muy débil: usa al menos 6 caracteres.", e)
    } catch (e: FirebaseAuthUserCollisionException) {
        throw ErrorNube("Ya existe una cuenta con ese correo. Inicia sesión.", e)
    } catch (e: FirebaseAuthInvalidUserException) {
        throw ErrorNube("Correo o contraseña incorrectos.", e)
    } catch (e: FirebaseAuthInvalidCredentialsException) {
        throw ErrorNube("Correo o contraseña incorrectos.", e)
    } catch (e: FirebaseNetworkException) {
        throw ErrorNube("Sin conexión. Revisa tu internet e inténtalo de nuevo.", e)
    } catch (e: FirebaseAuthException) {
        throw ErrorNube("No se pudo completar la operación (${e.errorCode}).", e)
    }
}
