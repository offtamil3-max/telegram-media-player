package com.offtamil3.telegrammediaplayer.telegram

import android.content.Context
import android.os.Build
import java.lang.reflect.Proxy
import java.io.File
import java.util.Locale

/**
 * Thin runtime bridge to the official TDLib Java/JNI distribution.
 *
 * The generated official Java API classes and matching libtdjni.so must be added
 * using the instructions in TDLIB_ANDROID_SETUP.md. Reflection keeps the base
 * project buildable before those generated upstream files are installed.
 */
internal class TdLibReflectionClient(
    private val context: Context,
    private val onState: (String, String?) -> Unit
) {
    private var client: Any? = null
    private var resultHandlerType: Class<*>? = null

    @Synchronized
    fun start() {
        if (client != null) return
        try {
            // The pinned prebuilt AAR supplies libtdjni.so but its generated Java
            // classes do not load it automatically. Load JNI before resolving Client.
            System.loadLibrary("tdjni")
            val clientClass = Class.forName("org.drinkless.tdlib.Client")
            resultHandlerType = Class.forName("org.drinkless.tdlib.Client\$ResultHandler")
            val updateHandler = Proxy.newProxyInstance(
                resultHandlerType!!.classLoader,
                arrayOf(resultHandlerType)
            ) { _, method, args ->
                if (method.name == "onResult") {
                    val update = args?.firstOrNull()
                    if (update != null && update.javaClass.simpleName == "UpdateAuthorizationState") {
                        val auth = readField(update, "authorizationState")
                        if (auth != null) handleAuthorizationState(auth)
                    }
                }
                null
            }
            val create = clientClass.methods.firstOrNull {
                it.name == "create" && it.parameterTypes.size == 3
            } ?: error("Official TDLib Client.create API was not found")
            client = create.invoke(null, updateHandler, null, null)
            onState("INITIALIZING", null)
        } catch (error: Throwable) {
            val root = generateSequence(error) { it.cause }.last()
            onState(
                "UNAVAILABLE",
                "TDLib is not installed yet. Add the official generated Java classes and matching Android JNI libraries. Details: ${root.message ?: root.javaClass.simpleName}"
            )
        }
    }

    @Synchronized
    fun submitPhone(phone: String) = send("SetAuthenticationPhoneNumber") {
        set("phoneNumber", phone)
        set("settings", null)
    }

    @Synchronized
    fun submitCode(code: String) = send("CheckAuthenticationCode") {
        set("code", code)
    }

    @Synchronized
    fun submitPassword(password: String) = send("CheckAuthenticationPassword") {
        set("password", password)
    }

    @Synchronized
    fun submitEmail(email: String) = send("SetAuthenticationEmailAddress") {
        set("emailAddress", email)
    }

    @Synchronized
    fun submitEmailCode(code: String) {
        val codeType = apiClass("EmailAddressAuthenticationCode")
            .getDeclaredConstructor(String::class.java).newInstance(code)
        send("CheckAuthenticationEmailCode") { set("code", codeType) }
    }

    @Synchronized
    fun submitRegistration(firstName: String, lastName: String) =
        send("RegisterUser") {
            set("firstName", firstName)
            set("lastName", lastName)
            set("disableNotification", false)
        }

    @Synchronized
    fun logout() {
        send("LogOut") {}
    }

    private fun handleAuthorizationState(state: Any) {
        when (state.javaClass.simpleName) {
            "AuthorizationStateWaitTdlibParameters" -> configure()
            "AuthorizationStateWaitEncryptionKey" -> {
                val key = EncryptedTdlibKeyStore(context).getOrCreate()
                send("CheckDatabaseEncryptionKey") { set("encryptionKey", key) }
            }
            "AuthorizationStateWaitPhoneNumber" -> onState("WAIT_PHONE", null)
            "AuthorizationStateWaitCode" -> onState("WAIT_CODE", null)
            "AuthorizationStateWaitPassword" -> {
                val hint = readField(state, "passwordHint") as? String
                onState("WAIT_PASSWORD", hint?.takeIf { it.isNotBlank() })
            }
            "AuthorizationStateWaitRegistration" -> onState("WAIT_REGISTRATION", null)
            "AuthorizationStateWaitEmailAddress" -> onState("WAIT_EMAIL", null)
            "AuthorizationStateWaitEmailCode" -> onState("WAIT_EMAIL_CODE", null)
            "AuthorizationStateWaitOtherDeviceConfirmation" -> onState("WAIT_DEVICE_CONFIRMATION", null)
            "AuthorizationStateReady" -> onState("READY", null)
            "AuthorizationStateLoggingOut" -> onState("LOGGING_OUT", null)
            "AuthorizationStateClosing" -> onState("CLOSING", null)
            "AuthorizationStateClosed" -> {
                client = null
                onState("CLOSED", null)
            }
            else -> onState("UNKNOWN", state.javaClass.simpleName)
        }
    }

    private fun configure() {
        val database = File(context.filesDir, "tdlib/database").apply { mkdirs() }
        val files = File(context.filesDir, "tdlib/files").apply { mkdirs() }
        send("SetTdlibParameters") {
            set("databaseDirectory", database.absolutePath)
            set("filesDirectory", files.absolutePath)
            set("useFileDatabase", true)
            set("useChatInfoDatabase", true)
            set("useMessageDatabase", true)
            set("useSecretChats", true)
            set("apiId", TelegramApiConfig.apiId)
            set("apiHash", TelegramApiConfig.apiHash)
            set("systemLanguageCode", Locale.getDefault().toLanguageTag())
            set("deviceModel", Build.MODEL ?: "Android")
            set("systemVersion", Build.VERSION.RELEASE ?: "Android")
            set("applicationVersion", "0.1.0")
            set("enableStorageOptimizer", true)
            set("ignoreFileNames", false)
        }
    }

    internal fun execute(functionName: String, fields: Map<String, Any?> = emptyMap(), onResult: ((Any?) -> Unit)? = null) {
        send(functionName, { fields.forEach { (name, value) -> set(name, value) } }, onResult)
    }

    private fun send(functionName: String, configure: FunctionBuilder.() -> Unit, onResult: ((Any?) -> Unit)? = null) {
        val activeClient = client ?: run {
            onState("ERROR", "TDLib client is not initialized.")
            return
        }
        try {
            val function = apiClass(functionName).getDeclaredConstructor().newInstance()
            FunctionBuilder(function).configure()
            val handlerType = resultHandlerType ?: Class.forName("org.drinkless.tdlib.Client\$ResultHandler")
            val handler = Proxy.newProxyInstance(handlerType.classLoader, arrayOf(handlerType)) { _, method, args ->
                if (method.name == "onResult") {
                    val result = args?.firstOrNull()
                    onResult?.invoke(result)
                    if (result?.javaClass?.simpleName == "Error") {
                        val code = readField(result, "code")
                        val message = readField(result, "message")?.toString()
                        val errorText = message ?: "Request failed"
                        if (code?.toString() == "400" && errorText.contains("PHONE_NUMBER_INVALID", ignoreCase = true)) {
                            onState(
                                "WAIT_PHONE",
                                "Telegram rejected this phone number. Enter the full international format with +country code (for India: +91 followed by your 10-digit mobile number). Check every digit and try again."
                            )
                        } else {
                            onState("ERROR", "Telegram error ${code ?: ""}: $errorText")
                        }
                    }
                }
                null
            }
            val sendMethod = activeClient.javaClass.methods.firstOrNull {
                it.name == "send" && it.parameterTypes.size == 2 &&
                    it.parameterTypes[1].isAssignableFrom(handlerType)
            } ?: error("Official TDLib Client.send API was not found")
            sendMethod.invoke(activeClient, function, handler)
        } catch (error: Throwable) {
            val root = generateSequence(error) { it.cause }.last()
            onState("ERROR", root.message ?: root.javaClass.simpleName)
        }
    }

    private fun apiClass(name: String): Class<*> =
        Class.forName("org.drinkless.tdlib.TdApi\$$name")

    private fun readField(target: Any, name: String): Any? =
        runCatching { target.javaClass.getField(name).get(target) }.getOrNull()

    private class FunctionBuilder(private val target: Any) {
        fun set(name: String, value: Any?) {
            runCatching {
                target.javaClass.getField(name).set(target, value)
            }.onFailure {
                if (name in setOf("apiId", "apiHash", "databaseDirectory", "useMessageDatabase")) {
                    throw it
                }
            }
        }
    }
}
