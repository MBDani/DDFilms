package com.merino.ddfilms

import android.content.Context
import android.content.Intent
import android.graphics.Point
import android.graphics.Rect
import android.util.Log
import androidx.test.core.app.ApplicationProvider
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

        // NO pm clear desde el test: mata el proceso de instrumentación.
        // El workflow limpia datos antes de lanzar el test; si aun así hay
        // sesión previa, se cierra desde la UI para capturar el login.
        launchApp()
        Log.i("ScreenshotsTest", "app lanzada")
        ensureLoggedOut()

        // 1) Login
        val emailField = waitForRes("email_edit_text", 60_000)
        sleep(1_500)
        screenshot("01-login.png")

        fillLogin(email, password)
        clickLoginButton()
        waitForHome(email, password)

        // 2) Populares (pantalla inicial tras login). «Tendencias» solo
        // aparece si TMDB devolvió películas; la barra inferior es el
        // indicador fiable de que estamos en MainActivity.
        waitForAnyText(
            listOf("Tendencias de la Semana", "Favoritas del Público",
                "No se encontraron películas populares"),
            45_000
        )
        sleep(9_000) // que carguen backdrops y pósters
        screenshot("02-populares.png")

        // 3) Detalle de la película destacada del carrusel
        device.click(device.displayWidth / 2, (device.displayHeight * 0.30).toInt())
        sleep(7_000)
        screenshot("03-detalle.png")
        device.pressBack()
        sleep(2_500)

        // 4) Buscar, con una búsqueda con resultados vistosos
        clickBottomNav(listOf("Buscar", "Search"))
        sleep(4_000)
        val searchField = device.wait(
            Until.findObject(By.clazz("android.widget.EditText")), 20_000
        )
        searchField?.click()
        sleep(800)
        searchField?.text = "Dune"
        sleep(7_000) // debounce + red + pósters
        device.pressBack() // cerrar teclado sin salir de la pantalla
        sleep(2_000)
        screenshot("04-buscar.png")

        // 5) Listas: crear «Favoritas» si no existe
        clickBottomNav(listOf("Listas", "Lists"))
        waitForAnyText(listOf("Mis Listas de Cine", "My Movie Lists"), 30_000)
        sleep(3_000)
        if (findText("Favoritas") == null) {
            clickText(listOf("Crear lista", "Create list"), 10_000)
            waitForRes("list_name_input", 15_000).text = "Favoritas"
            sleep(600)
            waitForRes("create_button", 10_000).click()
            waitForAnyText(listOf("Favoritas"), 30_000)
            sleep(2_500)
        }
        screenshot("05-listas.png")

        // 6) Entrar en la lista y rellenarla con películas populares
        clickText(listOf("Favoritas"), 10_000)
        waitForAnyText(
            listOf("+ Añadir películas", "+ Add movies", "Sin películas todavía", "No movies yet"),
            30_000
        )
        sleep(2_500)

        val current = currentMovieCount()
        if (current < 6) {
            clickText(listOf("+ Añadir películas", "+ Add movies"), 10_000)
            sleep(7_000) // discover de populares en modo añadir
            addMovies(6 - current)
            device.pressBack()
            sleep(4_000)
        }
        screenshot("06-lista-favoritas.png")
    }

    // ------------------------------------------------------------------

    private fun launchApp() {
        val intent = context.packageManager.getLaunchIntentForPackage(pkg)!!.apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        device.wait(Until.hasObject(By.pkg(pkg).depth(0)), 30_000)
    }

    /** Si la app arranca ya dentro (sesión previa), cierra sesión por UI. */
    private fun ensureLoggedOut() {
        val deadline = System.currentTimeMillis() + 45_000
        while (System.currentTimeMillis() < deadline) {
            dismissNotificationDialog()
            if (device.findObject(By.res(pkg, "email_edit_text")) != null) {
                Log.i("ScreenshotsTest", "login visible, sin sesión previa")
                return
            }
            if (findText("Tendencias de la Semana") != null ||
                findText("Popular") != null
            ) {
                Log.i("ScreenshotsTest", "sesión previa, cerrando desde Perfil")
                clickBottomNav(listOf("Perfil", "Profile"))
                sleep(2_500)
                // El botón puede quedar bajo el pliegue: scroll si hace falta.
                if (findText("Cerrar sesión") == null &&
                    findText("Log out") == null
                ) {
                    device.swipe(
                        device.displayWidth / 2, (device.displayHeight * 0.75).toInt(),
                        device.displayWidth / 2, (device.displayHeight * 0.35).toInt(), 25
                    )
                    sleep(1_500)
                }
                clickText(listOf("Cerrar sesión", "Log out"), 15_000)
                sleep(1_500)
                // Diálogo de confirmación: botón positivo.
                clickTextIfPresent(listOf("Sí", "Yes", "Aceptar", "OK"), 5_000)
                return
            }
            sleep(700)
        }
        Log.i("ScreenshotsTest", "ensureLoggedOut: estado no reconocido, sigo")
    }


    private fun fillLogin(email: String, password: String) {
        val emailField = waitForRes("email_edit_text", 15_000)
        emailField.click(); sleep(400)
        emailField.text = email
        val pwField = waitForRes("password_edit_text", 10_000)
        pwField.click(); sleep(400)
        pwField.text = password
        sleep(600)
        // Verificar longitudes sin registrar valores.
        val eLen = device.findObject(By.res(pkg, "email_edit_text"))?.text?.length ?: -1
        val pLen = device.findObject(By.res(pkg, "password_edit_text"))?.text?.length ?: -1
        Log.i("ScreenshotsTest", "login rellenado: emailLen=$eLen pwLen=$pLen")
        if (eLen != email.length) {
            Log.w("ScreenshotsTest", "email no coincide, reintentando relleno")
            device.findObject(By.res(pkg, "email_edit_text"))?.let { it.text = email }
            sleep(500)
        }
    }

    private fun onHome(): Boolean =
        device.findObject(By.res(pkg, "bottom_navigation")) != null ||
            device.findObject(By.res(pkg, "nav_popular")) != null ||
            findText("Tendencias de la Semana") != null ||
            findText("Favoritas del Público") != null ||
            findText("Popular") != null

    private fun onLogin(): Boolean =
        device.findObject(By.res(pkg, "email_edit_text")) != null

    /** Espera MainActivity tras login, con diagnóstico y un reintento. */
    private fun waitForHome(email: String, password: String) {
        val start = System.currentTimeMillis()
        var diagnosed = false
        var retried = false
        while (System.currentTimeMillis() - start < 100_000) {
            // Diálogo de notificaciones de primera entrada: puede salir
            // en cualquier vuelta y tapa Populares (run #8).
            dismissNotificationDialog()
            if (onHome()) {
                Log.i("ScreenshotsTest", "en inicio tras ${System.currentTimeMillis()-start}ms")
                return
            }
            val elapsed = System.currentTimeMillis() - start
            if (!diagnosed && elapsed > 12_000) {
                diagnosed = true
                Log.i("ScreenshotsTest", "diagnóstico tras login: login=${onLogin()} home=${onHome()}")
                screenshot("01b-tras-login.png")
                dumpHierarchy("tras-login.xml")
            }
            if (!retried && elapsed > 35_000 && onLogin()) {
                retried = true
                Log.w("ScreenshotsTest", "sigue en login, reintentando una vez")
                fillLogin(email, password)
                clickLoginButton()
            }
            sleep(900)
        }
        screenshot("01b-tras-login.png")
        dumpHierarchy("tras-login.xml")
        throw AssertionError("No se llegó a inicio tras login (login=${onLogin()})")
    }

    private fun clickLoginButton() {
        val deadline = System.currentTimeMillis() + 20_000
        while (System.currentTimeMillis() < deadline) {
            device.findObject(By.res(pkg, "button_login"))?.let {
                Log.i("ScreenshotsTest", "pulsando button_login ${it.visibleBounds}")
                it.click(); return
            }
            for (t in listOf("Iniciar sesión", "Log in", "Sign in")) {
                findText(t)?.let { Log.i("ScreenshotsTest", "pulsando login por texto $t"); it.click(); return }
            }
            // Por si quedara bajo el pliegue con el teclado abierto.
            device.swipe(device.displayWidth/2, (device.displayHeight*0.70).toInt(),
                device.displayWidth/2, (device.displayHeight*0.45).toInt(), 20)
            sleep(900)
        }
        dumpHierarchy("login-fallo.xml")
        throw AssertionError("No apareció button_login ni texto de login")
    }

    private fun dumpHierarchy(name: String) {
        try {
            outDir.mkdirs()
            java.io.FileOutputStream(File(outDir, name)).use { device.dumpWindowHierarchy(it) }
            Log.i("ScreenshotsTest", "jerarquía volcada en $name")
        } catch (e: Exception) {
            Log.w("ScreenshotsTest", "dumpHierarchy falló: ${e.message}")
        }
    }

    private fun screenshot(name: String) {
        dismissNotificationDialog()
        outDir.mkdirs()
        Log.i("ScreenshotsTest", "captura $name")
        val file = File(outDir, name)
        assertTrue("No se pudo guardar $name", device.takeScreenshot(file))
    }

    private fun sleep(ms: Long) = Thread.sleep(ms)

    private fun waitForRes(id: String, timeoutMs: Long): UiObject2 {
        val obj = device.wait(Until.findObject(By.res(pkg, id)), timeoutMs)
        assertTrue("No apareció la vista $id", obj != null)
        return obj!!
    }

    private fun findText(text: String): UiObject2? =
        device.findObject(By.text(text)) ?: device.findObject(By.textContains(text))

    /** Busca texto exacto sin distinguir mayúsculas (NOT NOW, Not Now…). */
    private fun findTextIgnoreCase(text: String): UiObject2? =
        device.findObject(
            By.text(Pattern.compile("^" + Pattern.quote(text) + "$", Pattern.CASE_INSENSITIVE))
        )

    /**
     * Descarta el diálogo de permiso del sistema (POST_NOTIFICATIONS) si
     * está visible. Preferencia: denegar; si solo aparece permitir, se
     * permite para no quedar bloqueado. También por id del controlador
     * de permisos, por si el texto no se localiza.
     */
    private fun dismissSystemPermissionDialog(): Boolean {
        for (controller in listOf(
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller"
        )) {
            for (id in listOf("permission_deny_button", "permission_deny_and_dont_ask_again_button")) {
                device.findObject(By.res(controller, id))?.let {
                    Log.i("ScreenshotsTest", "permiso sistema: pulso $id")
                    it.click(); sleep(1_000)
                    return true
                }
            }
        }
        for (t in listOf("Don't allow", "Don’t allow", "No permitir", "Denegar")) {
            findTextIgnoreCase(t)?.let {
                Log.i("ScreenshotsTest", "permiso sistema: pulso $t")
                it.click(); sleep(1_000)
                return true
            }
        }
        for (controller in listOf(
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller"
        )) {
            device.findObject(By.res(controller, "permission_allow_button"))?.let {
                Log.i("ScreenshotsTest", "permiso sistema: pulso permission_allow_button")
                it.click(); sleep(1_000)
                return true
            }
        }
        for (t in listOf("Allow", "Permitir")) {
            findTextIgnoreCase(t)?.let {
                Log.i("ScreenshotsTest", "permiso sistema: pulso $t")
                it.click(); sleep(1_000)
                return true
            }
        }
        return false
    }

    /**
     * Descarta el diálogo «Enable Notifications» si está visible.
     * Preferencia: NOT NOW / Ahora no en cualquier capitalización. Si el
     * texto de NOT NOW no se localiza pero ENABLE sí (run #9), se pulsa
     * por coordenadas el botón izquierdo del diálogo, a la misma altura
     * que ENABLE y desplazado a su izquierda. Solo como último recurso
     * se pulsa ENABLE y se descarta el permiso del sistema que salga.
     * Devuelve true si pulsó algo.
     */
    private fun dismissNotificationDialog(): Boolean {
        if (dismissSystemPermissionDialog()) return true
        for (t in listOf("NOT NOW", "Not Now", "Ahora no", "AHORA NO")) {
            findTextIgnoreCase(t)?.let {
                Log.i("ScreenshotsTest", "diálogo notificaciones: pulso $t")
                it.click(); sleep(1_200)
                return true
            }
        }
        val dialogTitle = findTextIgnoreCase("Enable Notifications")
            ?: findTextIgnoreCase("Activar notificaciones")
        if (dialogTitle != null) {
            val enable = listOf("ENABLE", "Enable", "Activar", "ACTIVAR")
                .firstNotNullOfOrNull { findTextIgnoreCase(it) }
            if (enable != null) {
                // NOT NOW está a la izquierda de ENABLE, misma fila:
                // en la captura del run #8, ~20 % del ancho de pantalla
                // a la izquierda del centro de ENABLE.
                val b = enable.visibleBounds
                val x = (b.centerX() - device.displayWidth * 0.20).toInt()
                    .coerceIn(10, device.displayWidth - 10)
                val y = b.centerY()
                Log.i(
                    "ScreenshotsTest",
                    "diálogo notificaciones sin NOT NOW localizable: " +
                        "pulso coordenadas ($x,$y), ENABLE en $b"
                )
                device.click(x, y)
                sleep(1_500)
                if (findTextIgnoreCase("Enable Notifications") == null &&
                    findTextIgnoreCase("Activar notificaciones") == null
                ) {
                    Log.i("ScreenshotsTest", "diálogo notificaciones descartado por coordenadas")
                    return true
                }
                Log.w("ScreenshotsTest", "diálogo sigue tras coordenadas, pulso ENABLE")
                enable.click()
                // El permiso del sistema puede tardar en salir: esperar
                // unos segundos descartándolo en cuanto aparezca.
                val deadline = System.currentTimeMillis() + 6_000
                while (System.currentTimeMillis() < deadline) {
                    if (dismissSystemPermissionDialog()) break
                    sleep(600)
                }
                return true
            }
            // Diálogo presente sin ningún botón localizable: pulsar la
            // zona inferior izquierda del diálogo según el título.
            val tb = dialogTitle.visibleBounds
            val x = (device.displayWidth * 0.59).toInt()
            val y = tb.bottom + (device.displayHeight * 0.09).toInt()
            Log.i(
                "ScreenshotsTest",
                "diálogo notificaciones sin botones: pulso coordenadas ($x,$y), título en $tb"
            )
            device.click(x, y)
            sleep(1_500)
            return true
        }
        return false
    }

    private fun waitForAnyText(texts: List<String>, timeoutMs: Long): UiObject2 {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            dismissNotificationDialog()
            for (t in texts) findText(t)?.let { return it }
            sleep(700)
        }
        throw AssertionError("No apareció ninguno de los textos $texts")
    }

    private fun clickText(texts: List<String>, timeoutMs: Long) {
        waitForAnyText(texts, timeoutMs).click()
    }

    private fun clickTextIfPresent(texts: List<String>, timeoutMs: Long) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            for (t in texts) {
                findText(t)?.let {
                    it.click()
                    sleep(1_200)
                    return
                }
            }
            // Si ya estamos en Populares sin diálogo, no seguir esperando.
            if (findText("Tendencias de la Semana") != null) return
            sleep(700)
        }
    }

    private fun clickBottomNav(labels: List<String>) {
        // La barra inferior está en el último tramo de la pantalla; se busca
        // el texto dentro de esa zona para no confundirlo con contenido.
        val minY = (device.displayHeight * 0.82).toInt()
        val deadline = System.currentTimeMillis() + 20_000
        while (System.currentTimeMillis() < deadline) {
            dismissNotificationDialog()
            for (label in labels) {
                val candidates = device.findObjects(By.text(label)) +
                    device.findObjects(By.desc(label))
                candidates.firstOrNull { it.visibleBounds.centerY() >= minY }?.let {
                    it.click()
                    sleep(1_500)
                    return
                }
            }
            sleep(700)
        }
        throw AssertionError("No se encontró la pestaña $labels en la barra inferior")
    }

    private fun currentMovieCount(): Int {
        val regex = Regex("""(\d+)\s+(películas|movies)""")
        val deadline = System.currentTimeMillis() + 10_000
        while (System.currentTimeMillis() < deadline) {
            for (obj in device.findObjects(By.textContains("películas")) +
                device.findObjects(By.textContains("movies"))) {
                regex.find(obj.text ?: "")?.let { return it.groupValues[1].toInt() }
            }
            if (findText("Sin películas todavía") != null ||
                findText("No movies yet") != null
            ) return 0
            sleep(700)
        }
        return 0
    }

    /**
     * En modo añadir, cada póster lleva un botón circular pequeño arriba a
     * la izquierda. Se pulsan los visibles sin repetir posición (pulsar dos
     * veces el mismo quitaría la película).
     */
    private fun addMovies(count: Int) {
        val clicked = mutableListOf<Point>()
        var attempts = 0
        while (clicked.size < count && attempts < 6) {
            attempts++
            val buttons = device.findObjects(By.clickable(true))
                .map { it.visibleBounds }
                .filter { isAddButton(it) }
                .sortedWith(compareBy({ it.top }, { it.left }))
            var progressed = false
            for (bounds in buttons) {
                if (clicked.size >= count) break
                val center = Point(bounds.centerX(), bounds.centerY())
                if (clicked.any { it.distanceTo(center) < 90 }) continue
                device.click(center.x, center.y)
                clicked.add(center)
                progressed = true
                sleep(2_200) // guardado en Firestore + toast
            }
            if (clicked.size < count) {
                device.swipe(
                    device.displayWidth / 2, (device.displayHeight * 0.75).toInt(),
                    device.displayWidth / 2, (device.displayHeight * 0.35).toInt(), 25
                )
                sleep(2_500)
                if (!progressed) break
            }
        }
        assertTrue(
            "Solo se pudieron añadir ${clicked.size} de $count películas",
            clicked.size >= minOf(count, 3)
        )
    }

    private fun isAddButton(bounds: Rect): Boolean {
        val w = bounds.width()
        val h = bounds.height()
        return w in 40..160 && h in 40..160 &&
            bounds.centerY() in 320..(device.displayHeight - 320)
    }

    private fun Point.distanceTo(other: Point): Double {
        val dx = (x - other.x).toDouble()
        val dy = (y - other.y).toDouble()
        return kotlin.math.sqrt(dx * dx + dy * dy)
    }
}
