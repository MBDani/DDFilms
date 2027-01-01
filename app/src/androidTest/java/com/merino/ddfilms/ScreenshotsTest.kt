package com.merino.ddfilms

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Point
import android.graphics.Rect
import android.util.Log
import android.view.KeyEvent
import androidx.test.core.app.ApplicationProvider
import com.merino.ddfilms.ui.MainActivity
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.regex.Pattern

/**
 * Recorre la app real (Firebase + TMDB) con la cuenta de prueba y guarda
 * capturas PNG para la ficha de Google Play en
 * Android/data/com.merino.ddfilms/files/screenshots.
 *
 * Endurecido tras los runs #1-#9: cada paso verifica la pantalla destino,
 * cada interacción tiene fallback id -> texto (sin distinguir mayúsculas)
 * -> coordenadas relativas, y cada paso deja diag-<paso>.png/.xml para que
 * un solo run dé toda la evidencia si algo falla.
 *
 * Textos reales auditados en código (la app mezcla idiomas: barra inferior
 * y strings según locale es/en; varios textos Compose están hardcodeados
 * en español: «Tendencias de la Semana», «Buscar películas...»,
 * «Cerrar sesión», «películas encontradas»).
 *
 * Credenciales por argumentos de instrumentación (nunca en el repo):
 *   -e email <email> -e password <password>
 */
@RunWith(AndroidJUnit4::class)
class ScreenshotsTest {

    private lateinit var device: UiDevice
    private lateinit var context: Context
    private lateinit var outDir: File

    private val pkg = "com.merino.ddfilms"

    @Before
    fun setUp() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        device = UiDevice.getInstance(instrumentation)
        context = ApplicationProvider.getApplicationContext()
        outDir = File(context.getExternalFilesDir(null), "screenshots").apply {
            deleteRecursively()
            mkdirs()
        }
    }

    @Test
    fun captureStoreScreenshots() {
        val args = InstrumentationRegistry.getArguments()
        val email = args.getString("email").orEmpty()
        val password = args.getString("password").orEmpty()
        assertTrue("Falta el argumento de instrumentación 'email'", email.isNotEmpty())
        assertTrue("Falta el argumento de instrumentación 'password'", password.isNotEmpty())

        // NO pm clear desde el test: mata el proceso de instrumentación
        // (run #4). El workflow limpia datos y concede POST_NOTIFICATIONS
        // antes de lanzar; el test además pasa sin ese grant descartando
        // el diálogo de la app y el permiso del sistema.
        step("01-arranque") {
            forceDarkMode()
            launchApp()
            ensureLoggedOutBestEffort()
            if (onLogin()) {
                sleep(1_500)
                screenshot("01-login.png")
            } else {
                // Sin assert: si el cierre de sesión best-effort no llegó
                // a login, se sigue con la sesión existente.
                log("sin pantalla de login tras arranque, sigo con sesión")
                diag("01-sin-login")
            }
        }

        step("02-populares") {
            if (onLogin()) {
                fillLogin(email, password)
                clickLoginButton()
                waitForHome(email, password)
            } else {
                log("ya dentro, sin re-login")
                waitFor("inicio", 30_000) { onHome() }
            }
            waitPopularContent()
            sleep(9_000) // backdrops y pósters de TMDB
            screenshot("02-populares.png")
        }

        step("03-detalle") {
            openFeaturedDetail()
            sleep(7_000) // detalle, reparto y reseñas (TMDB + Firestore)
            screenshot("03-detalle.png")
        }

        step("04-buscar") {
            backToHome()
            goToSearch()
            waitFor("pantalla de búsqueda", 30_000) { onSearch() }
            waitFor("resultados iniciales o vacío en búsqueda", 45_000) {
                findTextContainsCI("películas encontradas") != null ||
                    findTextContainsCI("movies found") != null ||
                    findTextContainsCI("Sin resultados") != null ||
                    findTextContainsCI("No results") != null
            }
            searchDune()
            hideKeyboardIfShown()
            sleep(4_000) // pósters
            screenshot("04-buscar.png")
        }

        step("05-listas") {
            clickBottomNav("lists")
            waitFor("pantalla de listas", 30_000) { onLists() }
            waitFor("listas cargadas", 45_000) {
                findTextExactCI("DDFilms") != null ||
                    findTextContainsCI("haven't created any lists") != null ||
                    findTextContainsCI("no has creado listas") != null ||
                    findTextExactCI("Create list") != null ||
                    findTextExactCI("Crear lista") != null
            }
            if (!scrollFindText("DDFilms", maxSwipes = 4)) {
                createDDFilmsList()
            }
            // Primero llenar la lista con populares: así la captura de
            // listas ya muestra «DDFilms» con películas, no vacía.
            enterDDFilms()
            var count = currentMovieCount()
            log("lista DDFilms: $count películas al entrar")
            var rounds = 0
            while (count < 6 && rounds < 2) {
                rounds++
                addMoviesFromList(6 - count)
                count = currentMovieCount()
                log("lista DDFilms: $count películas tras ronda $rounds de añadir")
            }
            assertTrue(
                "La lista quedó con $count películas (objetivo 6, mínimo 3)",
                count >= 3
            )
            backToLists()
            scrollToTop()
            sleep(2_500)
            screenshot("05-listas.png")
        }

        step("06-lista-detalle") {
            enterDDFilms()
            val count = currentMovieCount()
            log("lista DDFilms: $count películas en la captura de detalle")
            assertTrue(
                "La lista quedó con $count películas (objetivo 6, mínimo 3)",
                count >= 3
            )
            scrollToTop()
            sleep(3_000) // pósters de la lista
            screenshot("06-lista-detalle.png")
        }

        // Actor al final: así no hay que volver a Search desde actor
        // (fallo runs #22/#23). Se reabre detalle desde Populares.
        step("09-actor") {
            backToHome()
            clickBottomNav("popular")
            waitFor("inicio para actor", 30_000) { onHome() }
            waitPopularContent()
            openFeaturedDetail()
            sleep(7_000)
            openActorFromDetail()
            sleep(6_000) // biografía y filmografía TMDB
            screenshot("09-actor.png")
        }
        log("capturas completadas")
    }

    // ------------------------------------------------------------------
    // Pasos
    // ------------------------------------------------------------------

    /**
     * Modo oscuro para las capturas de la ficha, doble capa:
     * 1. Sistema: `cmd uimode night yes` — la app por defecto sigue al
     *    sistema (theme_mode=system en DDFilmsApplication), así que
     *    AppCompat y Compose (isSystemInDarkTheme) entran en oscuro.
     * 2. Preferencia: theme_mode=dark en "Preferences" (clave exacta de
     *    DDFilmsApplication/ProfileFragment) para que el oscuro persista
     *    si la app se recrea o se relanza durante el flujo.
     * El workflow además hace `adb shell cmd uimode night yes` antes de
     * la instrumentación; esto es la red de seguridad si no se aplica.
     */
    private fun forceDarkMode() {
        runCatching {
            val out = device.executeShellCommand("cmd uimode night yes").trim()
            log("modo oscuro sistema: cmd uimode night yes -> $out")
        }.onFailure { log("modo oscuro sistema falló: ${it.message}") }
        runCatching {
            context.getSharedPreferences("Preferences", Context.MODE_PRIVATE)
                .edit().putString("theme_mode", "dark").commit()
            log("modo oscuro preferencia: theme_mode=dark")
        }.onFailure { log("modo oscuro preferencia falló: ${it.message}") }
        sleep(1_500) // que el cambio de uiMode se asiente antes de lanzar
    }

    private fun launchApp() {
        val intent = context.packageManager.getLaunchIntentForPackage(pkg)!!.apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        device.wait(Until.hasObject(By.pkg(pkg).depth(0)), 30_000)
        log("app lanzada")
    }

    /**
     * Si la app arranca ya dentro (sesión previa guardada por
     * LauncherActivity), cierra sesión por UI: Perfil -> «Cerrar sesión»
     * (hardcodeado en español) -> confirmación Yes/Sí.
     */
    private fun ensureLoggedOutBestEffort() {
        try {
            ensureLoggedOut()
        } catch (t: Throwable) {
            log("cierre de sesión best-effort falló, sigo: ${t.message}")
            diag("logout-best-effort-fallo")
        }
    }

    private fun ensureLoggedOut() {
        waitFor("login o inicio tras arranque", 75_000) { onLogin() || onHome() }
        if (onLogin()) {
            log("login visible, sin sesión previa")
            return
        }
        log("sesión previa, cerrando desde Perfil")
        clickBottomNav("profile")
        waitFor("pantalla de perfil", 20_000) {
            findTextContainsCI("Cerrar sesión") != null ||
                findTextContainsCI("Log out") != null ||
                findTextContainsCI("Sign out") != null ||
                findTextContainsCI("Notificaciones") != null ||
                findTextContainsCI("Notifications") != null ||
                findTextContainsCI("Apariencia") != null ||
                findTextContainsCI("Appearance") != null
        }
        if (!scrollFindText("Cerrar sesión", maxSwipes = 4) &&
            !scrollFindText("Log out", maxSwipes = 2) &&
            !scrollFindText("Sign out", maxSwipes = 2)
        ) {
            diag("perfil-sin-cerrar-sesion")
            throw AssertionError("No se encontró «Cerrar sesión» en Perfil")
        }
        clickSmart(
            desc = "botón cerrar sesión",
            texts = listOf("Cerrar sesión", "Log out", "Sign out"),
            timeoutMs = 10_000
        )
        clickSmart(
            desc = "confirmación de cierre de sesión",
            texts = listOf("Yes", "Sí"),
            timeoutMs = 10_000
        )
        waitFor("login tras cerrar sesión", 30_000) { onLogin() }
    }

    private fun fillLogin(email: String, password: String) {
        // Primero sin pulsar los campos: poner texto por código no abre
        // teclado y el botón queda visible (runs #6/#7).
        setFieldText("email_edit_text", email)
        setFieldText("password_edit_text", password)
        var eLen = fieldLength("email_edit_text")
        var pLen = fieldLength("password_edit_text")
        log("login rellenado: emailLen=$eLen pwLen=$pLen")
        if (eLen != email.length || pLen != password.length) {
            log("relleno no coincide, reintentando con foco")
            findId("email_edit_text")?.click(); sleep(500)
            setFieldText("email_edit_text", email)
            findId("password_edit_text")?.click(); sleep(500)
            setFieldText("password_edit_text", password)
            hideKeyboardIfShown()
            eLen = fieldLength("email_edit_text")
            pLen = fieldLength("password_edit_text")
            log("login rellenado (2º intento): emailLen=$eLen pwLen=$pLen")
        }
        assertTrue("El email no se rellenó (len=$eLen)", eLen == email.length)
        assertTrue("La contraseña no se rellenó (len=$pLen)", pLen == password.length)
    }

    private fun clickLoginButton() {
        hideKeyboardIfShown()
        clickSmart(
            desc = "botón de login",
            ids = listOf("button_login"),
            texts = listOf("Log in", "Iniciar sesión", "Sign in"),
            coords = 0.50 to 0.55,
            timeoutMs = 20_000,
            scroll = true
        )
    }

    /** Espera MainActivity tras login, con diagnóstico y un reintento. */
    private fun waitForHome(email: String, password: String) {
        val start = System.currentTimeMillis()
        var diagnosed = false
        var retried = false
        while (System.currentTimeMillis() - start < 110_000) {
            dismissDialogs()
            if (onHome()) {
                log("en inicio tras ${System.currentTimeMillis() - start}ms")
                return
            }
            val elapsed = System.currentTimeMillis() - start
            if (!diagnosed && elapsed > 15_000) {
                diagnosed = true
                log("diagnóstico tras login: login=${onLogin()} home=${onHome()}")
                diag("tras-login")
            }
            if (!retried && elapsed > 40_000 && onLogin()) {
                retried = true
                log("sigue en login, reintentando una vez")
                fillLogin(email, password)
                clickLoginButton()
            }
            sleep(900)
        }
        diag("tras-login-fallo")
        throw AssertionError("No se llegó a inicio tras login (login=${onLogin()})")
    }

    private fun waitPopularContent() {
        // «Tendencias» exige >5 películas y «Favoritas del Público» >12;
        // con 1-5 solo se ve el héroe. Vacío = texto explícito.
        val deadline = System.currentTimeMillis() + 60_000
        var retried = false
        while (System.currentTimeMillis() < deadline) {
            dismissDialogs()
            if (findTextExactCI("Tendencias de la Semana") != null ||
                findTextExactCI("Favoritas del Público") != null
            ) {
                log("populares con contenido TMDB")
                return
            }
            if (findTextContainsCI("No se encontraron películas populares") != null) {
                if (retried) {
                    diag("populares-vacio")
                    throw AssertionError("Populares sin películas tras reintento (TMDB)")
                }
                retried = true
                log("populares vacío, reintentando cambiando de pestaña")
                clickBottomNav("search")
                sleep(3_000)
                clickBottomNav("popular")
                sleep(5_000)
            }
            sleep(900)
        }
        log("populares sin rails tras 60s, sigo con el héroe")
        diag("populares-sin-rails")
    }

    private fun openFeaturedDetail() {
        // Héroe 340dp en la parte superior; título/sinopsis en su parte
        // baja. Intentos: centro del héroe, héroe bajo, pósteres de rail.
        val attempts = listOf(
            0.50 to 0.16,
            0.50 to 0.28,
            0.17 to 0.54,
            0.50 to 0.54
        )
        for ((i, c) in attempts.withIndex()) {
            dismissDialogs()
            log("detalle: intento ${i + 1} en (${c.first}, ${c.second})")
            device.click(
                (device.displayWidth * c.first).toInt(),
                (device.displayHeight * c.second).toInt()
            )
            val deadline = System.currentTimeMillis() + 15_000
            while (System.currentTimeMillis() < deadline) {
                dismissDialogs()
                if (onDetail()) {
                    log("detalle abierto en intento ${i + 1}")
                    return
                }
                sleep(800)
            }
            diag("detalle-intento-${i + 1}")
            if (!onHome()) {
                device.pressBack()
                sleep(2_000)
            }
        }
        throw AssertionError("No se abrió el detalle de ninguna película")
    }

    /** Desde el detalle: scroll a «Main Cast» y toque en el primer actor. */
    private fun openActorFromDetail() {
        val cast = scrollFindText("Main Cast", maxSwipes = 6) ||
            scrollFindText("Cast", maxSwipes = 3)
        assertTrue("No apareció la sección de reparto", cast)
        val title = findTextExactCI("Main Cast") ?: findTextExactCI("Cast")
        val ty = title?.visibleBounds?.bottom ?: (device.displayHeight * 0.5).toInt()
        // Primer actor: columna de 84dp bajo el título, foto circular 72dp.
        val attempts = listOf(
            (device.displayWidth * 0.14).toInt() to ty + 110,
            (device.displayWidth * 0.14).toInt() to ty + 180,
            (device.displayWidth * 0.36).toInt() to ty + 110
        )
        for ((i, c) in attempts.withIndex()) {
            dismissDialogs()
            log("actor: intento ${i + 1} en (${c.first}, ${c.second})")
            device.click(c.first, c.second)
            val deadline = System.currentTimeMillis() + 20_000
            while (System.currentTimeMillis() < deadline) {
                dismissDialogs()
                if (findTextContainsCI("Biography") != null ||
                    findTextContainsCI("Biografía") != null ||
                    findTextContainsCI("Known For") != null ||
                    findTextContainsCI("Conocido por") != null ||
                    findTextContainsCI("Personal Info") != null ||
                    findTextContainsCI("Información personal") != null
                ) {
                    log("pantalla de actor abierta en intento ${i + 1}")
                    return
                }
                sleep(800)
            }
            diag("actor-intento-${i + 1}")
        }
        throw AssertionError("No se abrió la pantalla de actor")
    }

    private fun visibleNavBounds(id: String): Rect? {
        val obj = findId(id) ?: return null
        val b = obj.visibleBounds
        val minY = (device.displayHeight * 0.82).toInt()
        return if (b.width() > 0 && b.height() > 0 && b.centerY() >= minY &&
            b.centerX() in 0..device.displayWidth &&
            b.centerY() in 0..device.displayHeight
        ) b else null
    }

    private fun relaunchMain() {
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_NEW_TASK
            )
        }
        context.startActivity(intent)
        sleep(2_500)
        dismissDialogs()
    }

    private fun backToHome() {
        relaunchMain()
        waitFor("vuelta a inicio desde actor/detalle", 20_000) {
            visibleNavBounds("bottom_navigation") != null ||
                visibleNavBounds("nav_search") != null
        }
    }


    /**
     * Ir a Search tras volver del actor (run #22: el tap a nav_search no
     * abrió Search). Asegura barra inferior visible, reintenta el tap
     * hasta 3 veces verificando el campo de búsqueda y, si sigue en
     * detalle/actor, retrocede antes de reintentar.
     */
    private fun goToSearch() {
        repeat(3) { attempt ->
            dismissDialogs()
            if (onSearch()) return
            if (visibleNavBounds("nav_search") == null || attempt > 0) {
                relaunchMain()
            }
            log(
                "goToSearch intento ${attempt + 1}: navVisible=" +
                    "${visibleNavBounds("nav_search")} detalle=${onDetail()} home=${onHome()}"
            )
            diag("buscar-intento-${attempt + 1}")
            val bounds = visibleNavBounds("nav_search")
            if (bounds != null) {
                device.click(bounds.centerX(), bounds.centerY())
            } else {
                device.click(
                    (device.displayWidth * 0.375).toInt(),
                    (device.displayHeight * 0.955).toInt()
                )
            }
            sleep(1_800)
            val deadline = System.currentTimeMillis() + 12_000
            while (System.currentTimeMillis() < deadline) {
                dismissDialogs()
                if (onSearch()) {
                    log("Search abierta en intento ${attempt + 1}")
                    return
                }
                sleep(700)
            }
            diag("buscar-fallo-intento-${attempt + 1}")
        }
        throw AssertionError("No se abrió Search tras 3 intentos")
    }

    private fun searchDune() {
        repeat(2) { attempt ->
            val field = device.wait(
                Until.findObject(By.clazz("android.widget.EditText")), 15_000
            )
            var typed = false
            if (field != null) {
                field.text = "Dune"
                sleep(600)
                typed = (field.text ?: "").contains("Dune", ignoreCase = true)
            }
            if (!typed) {
                log("búsqueda: setText no cuajó, tecleando por keycodes")
                if (field != null) {
                    field.click()
                } else {
                    device.click(
                        (device.displayWidth * 0.45).toInt(),
                        (device.displayHeight * 0.075).toInt()
                    )
                }
                sleep(700)
                for (code in listOf(
                    KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_U,
                    KeyEvent.KEYCODE_N, KeyEvent.KEYCODE_E
                )) {
                    device.pressKeyCode(code)
                    sleep(250)
                }
            }
            // Debounce 350ms + red TMDB.
            val deadline = System.currentTimeMillis() + 45_000
            while (System.currentTimeMillis() < deadline) {
                dismissDialogs()
                val count = findTextContainsCI("películas encontradas") ?: findTextContainsCI("movies found")
                if (count != null && findTextContainsCI("Dune") != null) {
                    log("búsqueda Dune con resultados: ${count.text}")
                    return
                }
                if (findTextContainsCI("Sin resultados") != null || findTextContainsCI("No results") != null) break
                sleep(900)
            }
            diag("buscar-intento-${attempt + 1}")
            log("búsqueda Dune sin resultados en intento ${attempt + 1}")
            device.findObject(By.clazz("android.widget.EditText"))?.text = ""
            hideKeyboardIfShown()
            sleep(2_000)
        }
        throw AssertionError("La búsqueda «Dune» no devolvió resultados")
    }

    private fun createDDFilmsList() {
        log("creando lista DDFilms")
        clickSmart(
            desc = "botón crear lista",
            texts = listOf("Create list", "Crear lista", "NEW LIST", "NUEVA LISTA"),
            coords = 0.82 to 0.07,
            timeoutMs = 15_000
        )
        waitFor("diálogo crear lista", 15_000) {
            findId("list_name_input") != null ||
                findTextExactCI("Create new list") != null ||
                findTextExactCI("Crear nueva lista") != null
        }
        // Sin pulsar el campo para no abrir teclado sobre el botón.
        setFieldText("list_name_input", "DDFilms")
        if (fieldLength("list_name_input") != "DDFilms".length) {
            findId("list_name_input")?.click()
            sleep(500)
            setFieldText("list_name_input", "DDFilms")
            hideKeyboardIfShown()
        }
        assertTrue(
            "El nombre de lista no se rellenó",
            fieldLength("list_name_input") == "DDFilms".length
        )
        clickSmart(
            desc = "botón crear del diálogo",
            ids = listOf("create_button"),
            texts = listOf("Create", "Crear"),
            coords = 0.50 to 0.62,
            timeoutMs = 15_000
        )
        val deadline = System.currentTimeMillis() + 45_000
        var dialogRetried = false
        while (System.currentTimeMillis() < deadline) {
            dismissDialogs()
            if (findTextExactCI("DDFilms") != null) {
                log("lista DDFilms creada y visible")
                return
            }
            if (findId("list_name_input") != null && !dialogRetried) {
                dialogRetried = true
                log("diálogo crear lista sigue abierto, reintentando")
                diag("crear-lista-dialogo-sigue")
                setFieldText("list_name_input", "DDFilms")
                clickSmart(
                    desc = "botón crear (reintento)",
                    ids = listOf("create_button"),
                    texts = listOf("Create", "Crear"),
                    timeoutMs = 8_000
                )
            }
            sleep(1_200)
        }
        if (scrollFindText("DDFilms", maxSwipes = 4)) return
        diag("crear-lista-fallo")
        throw AssertionError("La lista DDFilms no apareció tras crearla")
    }

    private fun enterDDFilms() {
        if (!scrollFindText("DDFilms", maxSwipes = 4)) {
            diag("ddfilms-no-visible")
            throw AssertionError("«DDFilms» no visible en Listas")
        }
        clickSmart(
            desc = "tarjeta DDFilms",
            texts = listOf("DDFilms"),
            timeoutMs = 10_000
        )
        waitFor("detalle de la lista DDFilms", 30_000) { onListDetail() }
        sleep(2_500)
    }

    /** Vuelta del detalle de la lista a «My Movie Lists». */
    private fun backToLists() {
        for (attempt in 1..4) {
            if (onLists() && !onListDetail() &&
                findTextExactCI("DDFilms") != null
            ) {
                log("de vuelta en listas (intento $attempt)")
                return
            }
            log("volver a listas: intento $attempt")
            if (attempt == 3) {
                device.click(
                    (device.displayWidth * 0.07).toInt(),
                    (device.displayHeight * 0.06).toInt()
                )
            } else {
                device.pressBack()
            }
            sleep(3_000)
            dismissDialogs()
        }
        waitFor("vuelta a listas", 25_000) {
            onLists() && !onListDetail()
        }
    }

    /** Desde el detalle de lista: «+ Add movies» y añadir populares. */
    private fun addMoviesFromList(count: Int) {
        clickSmart(
            desc = "botón añadir películas",
            texts = listOf("Add movies", "+ Add movies", "Añadir películas", "+ Añadir películas"),
            descTexts = listOf("Add movies", "+ Add movies", "Añadir películas", "+ Añadir películas"),
            coords = 0.50 to 0.93,
            timeoutMs = 15_000
        )
        waitFor("pantalla de añadir (búsqueda en modo añadir)", 30_000) {
            onSearch()
        }
        waitFor("grid de populares en modo añadir", 45_000) {
            findTextContainsCI("películas encontradas") != null ||
                findTextContainsCI("movies found") != null ||
                findTextContainsCI("Sin resultados") != null ||
                findTextContainsCI("No results") != null
        }
        if (findTextContainsCI("Sin resultados") != null ||
            findTextContainsCI("No results") != null) {
            diag("anadir-sin-resultados")
            throw AssertionError("Modo añadir sin películas (discover vacío)")
        }
        sleep(5_000) // pósters
        diag("anadir-grid")
        addMovies(count)
        returnToListDetail()
        sleep(4_000) // onResume recarga de Firestore
    }

    private fun onAddScreen(): Boolean =
        findTextContainsCI("Añadiendo películas") != null ||
            findTextContainsCI("Adding movies") != null

    /**
     * Vuelta desde «Añadiendo películas a DDFilms» al detalle de la
     * lista (run #12: un solo Back no bastó / no se verificó bien).
     * Hasta 4 intentos: Back, flecha de toolbar por coordenadas y Back
     * de nuevo, verificando en cada uno que ya no estamos en modo
     * añadir y sí en el detalle (botón «+ Añadir películas»/contador).
     */
    private fun returnToListDetail() {
        hideKeyboardIfShown()
        for (attempt in 1..4) {
            if (onListDetail() && !onAddScreen()) {
                log("de vuelta en detalle de lista (intento $attempt)")
                return
            }
            log("volver a lista: intento $attempt, enAñadir=${onAddScreen()}")
            if (attempt == 3) {
                // Flecha atrás de la toolbar de SearchActivity.
                device.click(
                    (device.displayWidth * 0.07).toInt(),
                    (device.displayHeight * 0.06).toInt()
                )
            } else {
                device.pressBack()
            }
            sleep(3_000)
            dismissDialogs()
        }
        waitFor("vuelta al detalle de lista", 25_000) {
            onListDetail() && !onAddScreen()
        }
    }

    /**
     * En modo añadir cada póster lleva un IconButton circular de 28dp
     * arriba a la izquierda (SearchFragment.MovieGridItem): fondo
     * hardcodeado 0xFFBA1A1A con + si no está en la lista y 0xFF2E7D32
     * con ✓ si ya está (pulsarlo la quitaría), igual en tema claro y
     * oscuro, y sin contentDescription (semántica sin etiqueta).
     *
     * Run #17 (oscuro): 6 pulsaciones por coordenadas y 0 películas.
     * Causa: los candidatos por By.clickable se filtraban a 45..125px,
     * pero Material3 impone mínimo táctil de 48dp (~126px en Pixel 6),
     * así que no había candidatos y el fallback por coordenadas solo
     * comprobaba «píxel rojizo» 28px por encima del punto, con falsos
     * positivos en los pósters, y contaba la pulsación sin verificar.
     *
     * Ahora se escanea la captura buscando blobs del color exacto del
     * botón y solo se cuenta una película cuando el blob rojo pasa a
     * verde (o desaparece) tras pulsar; si sigue rojo se reintenta con
     * offsets, nunca sobre un botón ya verde.
     */
    private data class AddButton(val center: Point, val added: Boolean)

    private fun addMovies(count: Int) {
        var added = 0
        var rounds = 0
        while (added < count && rounds < 6) {
            rounds++
            val buttons = scanAddButtons()
            val reds = buttons.filter { !it.added }
            log(
                "añadir: ronda $rounds, ${buttons.size} botones " +
                    "(${reds.size} rojos, ${buttons.size - reds.size} verdes), " +
                    "añadidas verificadas $added/$count"
            )
            var progressed = false
            for (button in reds) {
                if (added >= count) break
                if (clickAddButtonVerified(button.center)) {
                    added++
                    progressed = true
                    log("añadir: verificada en ${button.center} ($added/$count)")
                } else {
                    log("añadir: sin verificar en ${button.center}, no se cuenta")
                }
            }
            if (added >= count) break
            if (!progressed && reds.isEmpty()) {
                for (bounds in addButtonCandidates()) {
                    if (added >= count) break
                    val center = Point(bounds.centerX(), bounds.centerY())
                    if (clickAddButtonVerified(center)) {
                        added++
                        progressed = true
                        log("añadir: verificada por candidato $bounds ($added/$count)")
                    }
                }
                if (added >= count) break
            }
            if (!progressed && rounds >= 3) break
            device.swipe(
                device.displayWidth / 2, (device.displayHeight * 0.78).toInt(),
                device.displayWidth / 2, (device.displayHeight * 0.38).toInt(), 25
            )
            sleep(2_800)
        }
        log("añadir: total verificadas $added de $count")
        diag("anadir-final")
        assertTrue(
            "Solo se pudieron añadir $added de $count películas",
            added >= minOf(count, 3)
        )
    }

    /**
     * Pulsa el botón y verifica el cambio rojo -> verde. Reintenta con
     * offsets solo mientras el blob siga rojo en el mismo sitio; si el
     * rojo desapareció se da por añadida y no se vuelve a pulsar (un
     * segundo toque sobre el verde la quitaría de la lista).
     */
    private fun clickAddButtonVerified(center: Point): Boolean {
        val offsets = listOf(0 to 0, 0 to -18, 0 to 18, -18 to 0, 18 to 0)
        for ((dx, dy) in offsets) {
            val before = scanAddButtons().firstOrNull {
                kotlin.math.abs(it.center.x - center.x) < 70 &&
                    kotlin.math.abs(it.center.y - center.y) < 70
            }
            if (before?.added == true) return true
            if (before == null && (dx != 0 || dy != 0)) return true
            device.click(center.x + dx, center.y + dy)
            log("añadir: pulso (${center.x + dx},${center.y + dy}) offset=($dx,$dy)")
            val deadline = System.currentTimeMillis() + 7_000
            while (System.currentTimeMillis() < deadline) {
                sleep(1_200)
                dismissDialogs()
                val now = scanAddButtons().firstOrNull {
                    kotlin.math.abs(it.center.x - center.x) < 70 &&
                        kotlin.math.abs(it.center.y - center.y) < 70
                }
                if (now?.added == true) return true
                if (now == null) return true
            }
            log("añadir: sigue rojo tras offset=($dx,$dy)")
        }
        return false
    }

    /**
     * Escanea la pantalla en busca de blobs del color exacto del botón
     * + (rojo BA1A1A / verde 2E7D32, hardcodeados en ambos temas).
     * Agrupa píxeles muestreados cada 4px por proximidad y exige tamaño
     * de botón (~28dp) para descartar pósters con tonos parecidos.
     */
    private fun scanAddButtons(): List<AddButton> {
        val tmp = File(outDir, "diag-color.png")
        outDir.mkdirs()
        if (!device.takeScreenshot(tmp)) return emptyList()
        val bmp = BitmapFactory.decodeFile(tmp.absolutePath) ?: return emptyList()
        data class Cluster(
            val added: Boolean,
            var minX: Int, var maxX: Int, var minY: Int, var maxY: Int,
            var points: Int
        )
        val clusters = mutableListOf<Cluster>()
        var y = (bmp.height * 0.15).toInt()
        while (y < (bmp.height * 0.95).toInt()) {
            var x = 0
            while (x < bmp.width) {
                val p = bmp.getPixel(x, y)
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                val isRed = kotlin.math.abs(r - 0xBA) <= 30 &&
                    kotlin.math.abs(g - 0x1A) <= 30 &&
                    kotlin.math.abs(b - 0x1A) <= 30
                val isGreen = kotlin.math.abs(r - 0x2E) <= 32 &&
                    kotlin.math.abs(g - 0x7D) <= 32 &&
                    kotlin.math.abs(b - 0x32) <= 32
                if (isRed || isGreen) {
                    val added = isGreen
                    val cluster = clusters.firstOrNull {
                        it.added == added &&
                            x in (it.minX - 60)..(it.maxX + 60) &&
                            y in (it.minY - 60)..(it.maxY + 60)
                    }
                    if (cluster == null) {
                        clusters += Cluster(added, x, x, y, y, 1)
                    } else {
                        cluster.minX = minOf(cluster.minX, x)
                        cluster.maxX = maxOf(cluster.maxX, x)
                        cluster.minY = minOf(cluster.minY, y)
                        cluster.maxY = maxOf(cluster.maxY, y)
                        cluster.points++
                    }
                }
                x += 4
            }
            y += 4
        }
        bmp.recycle()
        return clusters
            .filter {
                it.points >= 60 &&
                    (it.maxX - it.minX) in 35..120 &&
                    (it.maxY - it.minY) in 35..120
            }
            .map {
                AddButton(
                    Point((it.minX + it.maxX) / 2, (it.minY + it.maxY) / 2),
                    it.added
                )
            }
            .sortedWith(compareBy({ it.center.y }, { it.center.x }))
            .distinctBy { Point(it.center.x / 80, it.center.y / 80) }
            .also { log("añadir: escaneo -> $it") }
    }

    private fun addButtonCandidates(): List<Rect> {
        val expectedX = listOf(0.083, 0.399, 0.717)
            .map { it * device.displayWidth }
        return device.findObjects(By.clickable(true))
            .map { it.visibleBounds }
            .filter { b ->
                b.width() in 45..145 && b.height() in 45..145 &&
                    b.centerY() in (device.displayHeight * 0.20).toInt()..(device.displayHeight * 0.92).toInt() &&
                    expectedX.any {
                        kotlin.math.abs(it - b.centerX()) < device.displayWidth * 0.07
                    }
            }
            .sortedWith(compareBy({ it.top }, { it.left }))
            .distinctBy { Point(it.centerX() / 40, it.centerY() / 40) }
    }

    private fun currentMovieCount(): Int {
        val regex = Regex("""(\d+)\s+(películas|movies)""")
        val deadline = System.currentTimeMillis() + 15_000
        while (System.currentTimeMillis() < deadline) {
            dismissDialogs()
            for (obj in device.findObjects(By.textContains("películas")) +
                device.findObjects(By.textContains("movies"))) {
                regex.find(obj.text ?: "")?.let {
                    return it.groupValues[1].toInt()
                }
            }
            if (findTextExactCI("Sin películas todavía") != null ||
                findTextExactCI("No movies yet") != null
            ) return 0
            sleep(800)
        }
        log("contador de películas no localizado, asumo 0")
        diag("contador-no-localizado")
        return 0
    }

    // ------------------------------------------------------------------
    // Detección de pantallas
    // ------------------------------------------------------------------

    private fun onLogin(): Boolean = findId("email_edit_text") != null

    private fun onHome(): Boolean =
        findId("bottom_navigation") != null ||
            findId("nav_popular") != null ||
            findTextExactCI("Tendencias de la Semana") != null ||
            findTextExactCI("Favoritas del Público") != null

    private fun onDetail(): Boolean =
        findTextExactCI("Add to list") != null ||
            findTextExactCI("Añadir a lista") != null ||
            findTextExactCI("Synopsis") != null ||
            findTextExactCI("Sinopsis") != null ||
            findTextExactCI("Main Cast") != null ||
            findTextExactCI("Reparto Principal") != null

    private fun onSearch(): Boolean =
        findTextContainsCI("Buscar películas") != null ||
            findTextContainsCI("Search movies") != null ||
            findTextContainsCI("movies found") != null ||
            findTextContainsCI("películas encontradas") != null ||
            (device.findObject(By.clazz("android.widget.EditText")) != null &&
                (findTextExactCI("All") != null ||
                    findTextExactCI("Todas") != null))

    private fun onLists(): Boolean =
        findTextContainsCI("My Movie Lists") != null ||
            findTextContainsCI("Mis Listas de Cine") != null ||
            findTextContainsCI("Mis listas") != null

    /**
     * Run #26: el detalle SÍ se abrió pero la detección esperaba el
     * texto viejo exacto «+ Add movies». Textos reales en inglés:
     * título «DDFilms», «6 movies», «Added on 31/12/2026»,
     * «Added by: Tester1» y botón «Add movies» (sin +).
     * Se acepta cualquiera de esos marcadores; «movies» a secas solo
     * junto al título y fuera de «My Movie Lists», para no confundir
     * la pantalla de listas (backToLists depende de !onListDetail()).
     */
    private fun onListDetail(): Boolean {
        if (findTextContainsCI("Added on") != null ||
            findTextContainsCI("Added by") != null ||
            findTextContainsCI("Añadida el") != null ||
            findTextContainsCI("Añadida por") != null ||
            findTextContainsCI("Add movies") != null ||
            findTextContainsCI("Añadir películas") != null ||
            findDescContainsCI("Add movies") != null ||
            findDescContainsCI("Añadir películas") != null
        ) return true
        val counter = device.findObjects(By.textContains("movies")) +
            device.findObjects(By.textContains("películas"))
        val hasCounter = counter.any {
            Regex("""\d+\s+(movies|películas)""").containsMatchIn(it.text ?: "")
        }
        return hasCounter && findTextExactCI("DDFilms") != null && !onLists()
    }

    // ------------------------------------------------------------------
    // Utilidades genéricas
    // ------------------------------------------------------------------

    private fun log(msg: String) = Log.i("ScreenshotsTest", msg)

    private fun sleep(ms: Long) = Thread.sleep(ms)

    /** Ejecuta un paso con diagnóstico al terminar y si falla. */
    private fun step(name: String, block: () -> Unit) {
        log("=== paso $name ===")
        try {
            block()
            diag(name)
            log("=== paso $name OK ===")
        } catch (t: Throwable) {
            log("=== paso $name FALLÓ: ${t.message} ===")
            diag("fallo-$name")
            throw t
        }
    }

    private fun diag(name: String) {
        try {
            rawScreenshot("diag-$name.png")
            dumpHierarchy("diag-$name.xml")
        } catch (e: Exception) {
            Log.w("ScreenshotsTest", "diag $name falló: ${e.message}")
        }
    }

    private fun rawScreenshot(name: String) {
        outDir.mkdirs()
        val ok = device.takeScreenshot(File(outDir, name))
        log("captura $name ok=$ok")
    }

    private fun screenshot(name: String) {
        dismissDialogs()
        sleep(600)
        outDir.mkdirs()
        log("captura $name")
        assertTrue(
            "No se pudo guardar $name",
            device.takeScreenshot(File(outDir, name))
        )
    }

    private fun dumpHierarchy(name: String) {
        try {
            outDir.mkdirs()
            java.io.FileOutputStream(File(outDir, name)).use {
                device.dumpWindowHierarchy(it)
            }
            log("jerarquía volcada en $name")
        } catch (e: Exception) {
            Log.w("ScreenshotsTest", "dumpHierarchy falló: ${e.message}")
        }
    }

    private fun waitFor(desc: String, timeoutMs: Long, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            dismissDialogs()
            if (condition()) {
                log("espera OK: $desc")
                return
            }
            sleep(800)
        }
        diag("espera-fallo")
        throw AssertionError("Timeout esperando: $desc")
    }

    private fun findId(id: String): UiObject2? =
        device.findObject(By.res(pkg, id))

    private fun findTextExactCI(text: String): UiObject2? =
        device.findObject(
            By.text(
                Pattern.compile(
                    "^" + Pattern.quote(text) + "$",
                    Pattern.CASE_INSENSITIVE
                )
            )
        )

    private fun findTextContainsCI(text: String): UiObject2? =
        device.findObject(
            By.text(
                Pattern.compile(
                    ".*" + Pattern.quote(text) + ".*",
                    Pattern.CASE_INSENSITIVE or Pattern.DOTALL
                )
            )
        )

    private fun findDescExactCI(text: String): UiObject2? =
        device.findObject(
            By.desc(
                Pattern.compile(
                    "^" + Pattern.quote(text) + "$",
                    Pattern.CASE_INSENSITIVE
                )
            )
        )

    private fun findDescContainsCI(text: String): UiObject2? =
        device.findObject(
            By.desc(
                Pattern.compile(
                    ".*" + Pattern.quote(text) + ".*",
                    Pattern.CASE_INSENSITIVE or Pattern.DOTALL
                )
            )
        )

    private fun setFieldText(id: String, value: String) {
        val deadline = System.currentTimeMillis() + 15_000
        while (System.currentTimeMillis() < deadline) {
            findId(id)?.let {
                it.text = value
                sleep(500)
                return
            }
            sleep(700)
        }
        diag("campo-$id-no-aparece")
        throw AssertionError("No apareció el campo $id")
    }

    private fun fieldLength(id: String): Int =
        findId(id)?.text?.length ?: -1

    /**
     * Pulsa por id -> texto exacto CI -> contentDescription CI, con
     * scroll opcional, y como último recurso coordenadas relativas.
     * Devuelve true si pulsó por localizador, false si por coordenadas.
     */
    private fun clickSmart(
        desc: String,
        ids: List<String> = emptyList(),
        texts: List<String> = emptyList(),
        descTexts: List<String> = emptyList(),
        coords: Pair<Double, Double>? = null,
        timeoutMs: Long = 15_000,
        scroll: Boolean = false
    ): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        var lastScroll = System.currentTimeMillis()
        while (System.currentTimeMillis() < deadline) {
            dismissDialogs()
            for (id in ids) {
                findId(id)?.let {
                    log("pulso $desc por id $id en ${it.visibleBounds}")
                    it.click()
                    sleep(1_200)
                    return true
                }
            }
            for (t in texts) {
                findTextExactCI(t)?.let {
                    log("pulso $desc por texto «$t» en ${it.visibleBounds}")
                    it.click()
                    sleep(1_200)
                    return true
                }
            }
            for (t in descTexts) {
                findDescExactCI(t)?.let {
                    log("pulso $desc por descripción «$t» en ${it.visibleBounds}")
                    it.click()
                    sleep(1_200)
                    return true
                }
            }
            if (scroll && System.currentTimeMillis() - lastScroll > 4_000) {
                lastScroll = System.currentTimeMillis()
                device.swipe(
                    device.displayWidth / 2, (device.displayHeight * 0.70).toInt(),
                    device.displayWidth / 2, (device.displayHeight * 0.45).toInt(), 20
                )
                sleep(900)
            }
            sleep(700)
        }
        if (coords != null) {
            val x = (device.displayWidth * coords.first).toInt()
            val y = (device.displayHeight * coords.second).toInt()
            log("pulso $desc por coordenadas ($x,$y): sin localizador")
            device.click(x, y)
            sleep(1_500)
            return false
        }
        diag("click-fallo")
        throw AssertionError("No se pudo pulsar: $desc")
    }

    /**
     * Barra inferior: id de menú -> texto en la zona inferior ->
     * coordenadas por cuartos. Etiquetas es/en según locale.
     */
    private fun clickBottomNav(tab: String) {
        val (id, labels, xFrac) = when (tab) {
            "popular" -> Triple("nav_popular", listOf("Popular"), 0.125)
            "search" -> Triple("nav_search", listOf("Search", "Buscar"), 0.375)
            "lists" -> Triple("nav_lists", listOf("Lists", "Listas"), 0.625)
            "profile" -> Triple("nav_profile", listOf("Profile", "Perfil"), 0.875)
            else -> throw IllegalArgumentException("tab desconocida $tab")
        }
        val minY = (device.displayHeight * 0.82).toInt()
        val deadline = System.currentTimeMillis() + 20_000
        while (System.currentTimeMillis() < deadline) {
            dismissDialogs()
            visibleNavBounds(id)?.let { b ->
                log("barra inferior $tab por id $id en $b")
                device.click(b.centerX(), b.centerY())
                sleep(1_800)
                return
            }
            for (label in labels) {
                val candidates = device.findObjects(By.text(label)) +
                    device.findObjects(By.desc(label))
                candidates.firstOrNull { it.visibleBounds.centerY() >= minY }
                    ?.let {
                        log("barra inferior $tab por texto «$label»")
                        it.click()
                        sleep(1_800)
                        return
                    }
            }
            sleep(700)
        }
        val x = (device.displayWidth * xFrac).toInt()
        val y = (device.displayHeight * 0.955).toInt()
        log("barra inferior $tab por coordenadas ($x,$y)")
        device.click(x, y)
        sleep(1_800)
    }

    /** Busca un texto haciendo scroll hacia abajo si hace falta. */
    private fun scrollFindText(text: String, maxSwipes: Int): Boolean {
        repeat(maxSwipes + 1) { i ->
            dismissDialogs()
            if (findTextExactCI(text) != null) {
                log("«$text» visible tras $i scrolls")
                return true
            }
            if (i < maxSwipes) {
                device.swipe(
                    device.displayWidth / 2, (device.displayHeight * 0.75).toInt(),
                    device.displayWidth / 2, (device.displayHeight * 0.35).toInt(), 25
                )
                sleep(1_400)
            }
        }
        return false
    }

    private fun scrollToTop() {
        repeat(3) {
            device.swipe(
                device.displayWidth / 2, (device.displayHeight * 0.35).toInt(),
                device.displayWidth / 2, (device.displayHeight * 0.80).toInt(), 25
            )
            sleep(900)
        }
    }

    /**
     * Cierra el teclado solo si está abierto de verdad. Pulsar Back sin
     * teclado sale de la pantalla (run #6).
     */
    private fun hideKeyboardIfShown() {
        val shown = try {
            val out = device.executeShellCommand("dumpsys input_method")
            out.contains("mInputShown=true") || out.contains("mShowRequested=true")
        } catch (e: Exception) {
            false
        }
        if (shown) {
            log("teclado abierto, cierro con Back")
            device.pressBack()
            sleep(900)
        }
    }

    // ------------------------------------------------------------------
    // Diálogos: ANR/permiso del sistema + notificaciones de la app
    // ------------------------------------------------------------------

    private fun dismissDialogs(): Boolean =
        dismissSystemDialogs() || dismissNotificationDialog()

    /**
     * Descarta diálogos del sistema que tapan la app, en especial el
     * ANR «<app> isn't responding» / «<app> no responde» (run #19:
     * «Pixel Launcher isn't responding» sobre el login en oscuro, con
     * «Close app» / «Wait»). Preferencia: Wait/Esperar, para no cerrar
     * nada; si no aparece, Close app/Cerrar. También cubre el permiso
     * del sistema. Se llama en cada vuelta de waitFor, antes de cada
     * captura (screenshot) y en la navegación (clickBottomNav/scroll),
     * igual que el diálogo de notificaciones.
     */
    private fun dismissSystemDialogs(): Boolean {
        val anr = findTextContainsCI("isn't responding")
            ?: findTextContainsCI("isn’t responding")
            ?: findTextContainsCI("not responding")
            ?: findTextContainsCI("no responde")
        if (anr != null) {
            log("diálogo ANR detectado: ${anr.text}")
            // Botones del diálogo ANR por id del sistema.
            for (id in listOf("aerr_wait", "aerr_close")) {
                device.findObject(By.res("android", id))?.let {
                    log("ANR: pulso android:id/$id")
                    it.click(); sleep(1_500)
                    return true
                }
            }
            for (t in listOf(
                "Wait", "Esperar", "Close app", "Cerrar aplicación",
                "Cerrar la aplicación", "Cerrar"
            )) {
                findTextExactCI(t)?.let {
                    log("ANR: pulso $t")
                    it.click(); sleep(1_500)
                    return true
                }
            }
            log("ANR sin botones localizables, sigo esperando")
            return false
        }
        return dismissSystemPermissionDialog()
    }

    /**
     * Descarta el permiso del sistema (POST_NOTIFICATIONS) si está
     * visible. Preferencia: denegar; si solo aparece permitir, se permite
     * para no quedar bloqueado. También por id del controlador.
     */
    private fun dismissSystemPermissionDialog(): Boolean {
        for (controller in listOf(
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller"
        )) {
            for (id in listOf(
                "permission_deny_button",
                "permission_deny_and_dont_ask_again_button"
            )) {
                device.findObject(By.res(controller, id))?.let {
                    log("permiso sistema: pulso $id")
                    it.click(); sleep(1_000)
                    return true
                }
            }
        }
        for (t in listOf("Don't allow", "Don’t allow", "No permitir", "Denegar")) {
            findTextExactCI(t)?.let {
                log("permiso sistema: pulso $t")
                it.click(); sleep(1_000)
                return true
            }
        }
        for (controller in listOf(
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller"
        )) {
            device.findObject(By.res(controller, "permission_allow_button"))?.let {
                log("permiso sistema: pulso permission_allow_button")
                it.click(); sleep(1_000)
                return true
            }
        }
        for (t in listOf("Allow", "Permitir")) {
            findTextExactCI(t)?.let {
                log("permiso sistema: pulso $t")
                it.click(); sleep(1_000)
                return true
            }
        }
        return false
    }

    /**
     * Descarta el diálogo «Enable Notifications»/«Activar notificaciones»
     * (no cancelable, primera entrada en MainActivity). Preferencia:
     * NOT NOW / Ahora no en cualquier capitalización. Si el texto no se
     * localiza pero ENABLE sí (run #9), se pulsa por coordenadas el botón
     * izquierdo a la misma altura. Último recurso: ENABLE y descartar el
     * permiso del sistema que salga.
     */
    private fun dismissNotificationDialog(): Boolean {
        if (dismissSystemPermissionDialog()) return true
        for (t in listOf("NOT NOW", "Not Now", "Ahora no", "AHORA NO")) {
            findTextExactCI(t)?.let {
                log("diálogo notificaciones: pulso $t")
                it.click(); sleep(1_200)
                return true
            }
        }
        val dialogTitle = findTextExactCI("Enable Notifications")
            ?: findTextExactCI("Activar notificaciones")
        if (dialogTitle != null) {
            val enable = listOf("ENABLE", "Enable", "Activar", "ACTIVAR")
                .firstNotNullOfOrNull { findTextExactCI(it) }
            if (enable != null) {
                val b = enable.visibleBounds
                val x = (b.centerX() - device.displayWidth * 0.20).toInt()
                    .coerceIn(10, device.displayWidth - 10)
                val y = b.centerY()
                log(
                    "diálogo notificaciones sin NOT NOW localizable: " +
                        "pulso coordenadas ($x,$y), ENABLE en $b"
                )
                device.click(x, y)
                sleep(1_500)
                if (findTextExactCI("Enable Notifications") == null &&
                    findTextExactCI("Activar notificaciones") == null
                ) {
                    log("diálogo notificaciones descartado por coordenadas")
                    return true
                }
                log("diálogo sigue tras coordenadas, pulso ENABLE")
                enable.click()
                val deadline = System.currentTimeMillis() + 6_000
                while (System.currentTimeMillis() < deadline) {
                    if (dismissSystemPermissionDialog()) break
                    sleep(600)
                }
                return true
            }
            val tb = dialogTitle.visibleBounds
            val x = (device.displayWidth * 0.59).toInt()
            val y = tb.bottom + (device.displayHeight * 0.09).toInt()
            log(
                "diálogo notificaciones sin botones: pulso coordenadas " +
                    "($x,$y), título en $tb"
            )
            device.click(x, y)
            sleep(1_500)
            return true
        }
        return false
    }
}
