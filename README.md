# DDFilms

Tu diario de cine en Android: descubre películas populares, busca qué ver, guarda lo que ya has visto y lo que quieres ver, crea listas personalizadas —también compartidas— y escribe reseñas con nota.

> **Estado:** proyecto personal en **prueba cerrada en Google Play** con un grupo reducido de testers. No es un lanzamiento público.

## Capturas

| Populares | Detalle | Buscar |
|---|---|---|
| <img src="https://raw.githubusercontent.com/MBDani/DDFilms/feat/screenshots-ci/screenshots/02-populares.png" width="240" alt="Pantalla de películas populares"> | <img src="https://raw.githubusercontent.com/MBDani/DDFilms/feat/screenshots-ci/screenshots/03-detalle.png" width="240" alt="Detalle de película con sinopsis y reparto"> | <img src="https://raw.githubusercontent.com/MBDani/DDFilms/feat/screenshots-ci/screenshots/04-buscar.png" width="240" alt="Búsqueda de películas con filtros"> |

| Listas | Detalle de lista | Actor |
|---|---|---|
| <img src="https://raw.githubusercontent.com/MBDani/DDFilms/feat/screenshots-ci/screenshots/05-listas.png" width="240" alt="Listas personalizadas"> | <img src="https://raw.githubusercontent.com/MBDani/DDFilms/feat/screenshots-ci/screenshots/06-lista-detalle.png" width="240" alt="Detalle de una lista con películas e icono de calendario"> | <img src="https://raw.githubusercontent.com/MBDani/DDFilms/feat/screenshots-ci/screenshots/09-actor.png" width="240" alt="Ficha de actor con biografía"> |

| Acceso |
|---|
| <img src="https://raw.githubusercontent.com/MBDani/DDFilms/feat/screenshots-ci/screenshots/01-login.png" width="240" alt="Pantalla de inicio de sesión"> |

## Funcionalidades

- **Populares y tendencias:** pantalla principal con la película destacada, tendencias de la semana y favoritas del público.
- **Búsqueda con filtros:** busca películas por título y filtra por género, año y nota.
- **Detalle de película:** sinopsis, nota, duración, director, géneros y reparto principal.
- **Ficha de actor:** desde el reparto del detalle, abre la información del actor con biografía, datos personales y películas conocidas.
- **Diario:** registra las películas que ya has visto.
- **Watchlist:** guarda las películas que quieres ver.
- **Listas personalizadas compartidas:** crea listas, añade películas y compártelas con otras personas mediante enlace. Cada película muestra la fecha en que se añadió, editable con el icono de calendario.
- **Reseñas:** escribe reseñas con nota y valora las de otros usuarios con me gusta / no me gusta.
- **Perfil:** avatar, contadores de actividad y ajustes de la cuenta.
- **Modo oscuro:** tema claro, oscuro o según el sistema.
- **Sincronización en la nube:** cuenta con email y contraseña; diario, watchlist, listas y reseñas se guardan en Firebase y están disponibles al iniciar sesión.

El acceso requiere cuenta: no hay modo invitado.

## Stack técnico

| Área | Tecnología |
|---|---|
| Lenguaje | Kotlin |
| UI | Jetpack Compose + Material 3, con pantallas clásicas (Activities/Fragments, RecyclerView, Navigation Component) |
| Backend | Firebase Authentication, Cloud Firestore, Firebase Analytics y Firebase Remote Config |
| Datos de cine | API de TMDB (The Movie Database) vía Retrofit + Gson / OkHttp |
| Imágenes | Coil (Compose) y Glide |
| Build | Gradle, `compileSdk`/`targetSdk` 36, `minSdk` 30 (Android 11+) |
| `applicationId` | `com.merino.ddfilms` |

## Arquitectura y estructura

Aplicación Android de un solo módulo (`app`), organizada por paquetes:

```text
app/src/main/java/com/merino/ddfilms/
├── api/            # Cliente TMDB (Retrofit): búsqueda, populares, detalle y créditos
├── configuration/  # Configuración de Firebase y Remote Config
├── model/          # Modelos de datos (películas, listas, reseñas, usuarios)
├── ui/
│   ├── auth/       # Inicio de sesión y registro
│   ├── fragment/   # Populares, búsqueda, listas, perfil y detalle
│   ├── components/ # Componentes de UI reutilizables
│   ├── theme/      # Tema Compose (claro/oscuro)
│   └── viewModel/  # ViewModels y estado de pantalla
├── adapters/       # Adaptadores de listas clásicas
├── intentFilter/   # Enlaces profundos de listas compartidas
├── transitions/    # Transiciones entre pantallas
└── utils/          # Utilidades comunes
```

Flujo de datos, en resumen:

1. La app obtiene la clave de la API de TMDB desde **Firebase Remote Config** (parámetro `TMDB_API_KEY`); no está escrita en el código.
2. Los datos de películas (populares, búsqueda, detalle, reparto) vienen de **TMDB** por HTTPS.
3. La cuenta y los datos del usuario (diario, watchlist, listas compartidas y reseñas) viven en **Firebase Authentication + Cloud Firestore**, asociados al UID del usuario.

## Requisitos y puesta en marcha

- **Android Studio** reciente con JDK 17.
- Un proyecto de **Firebase** propio con Authentication (email/contraseña), Cloud Firestore, Analytics y Remote Config habilitados.
- Una clave de la **API de TMDB**.

Pasos:

1. Clona el repositorio y ábrelo en Android Studio.
2. Descarga el `google-services.json` de tu proyecto de Firebase y colócalo en `app/google-services.json`.
3. En Firebase Remote Config crea el parámetro `TMDB_API_KEY` con tu clave de TMDB y publícalo.
4. Compila e instala la versión de depuración:

   ```bash
   ./gradlew assembleDebug
   ```

   o ejecuta la app directamente desde Android Studio en un emulador o dispositivo con Android 11 o superior.

> Sin un proyecto de Firebase propio y sin la clave de TMDB en Remote Config, la app compila pero no podrá iniciar sesión ni cargar películas.

## Privacidad y contacto

- Política de privacidad: <https://shimmering-puffpuff-0e63fa.netlify.app/privacy>
- Contacto: [mbdani.dev@gmail.com](mailto:mbdani.dev@gmail.com)

## Atribución

This product uses the TMDB API but is not endorsed or certified by TMDB.

Los datos e imágenes de películas proceden de [TMDB](https://www.themoviedb.org/).
