# localTube

**Tu YouTube. A tu manera.** — Aplicación Android para organizar y reproducir tu propia biblioteca de videos **100 % localmente y sin anuncios**.

## Características principales

- **Biblioteca local sin conexión**: importa videos mediante Storage Access Framework (SAF), con opción de copiar a la biblioteca interna o vincular carpetas sin duplicar archivos.
- **Reproductor real AndroidX Media3 / ExoPlayer**: controles por gestos (brillo, volumen, ±10 s), velocidad variable, subtítulos/pistas de audio, marcadores, temporizador de apagado, mini reproductor y reproducción en segundo plano.
- **Playlists y Colecciones Inteligentes**: listas automáticas (Favoritos, Ver más tarde, Historial, Sin terminar), listas personalizadas con portada y reordenamiento, y reglas automáticas dinámicas.
- **localAI (doble modo)**:
  - **AI Offline**: bot local de órdenes 100 % desconectado para crear playlists, buscar, ordenar, detectar duplicados y consultar estadísticas (pide confirmación antes de acciones destructivas).
  - **Chat Gemini (opcional, online)**: integración en streaming mediante Firebase AI Logic.
- **localBackup**: respaldos locales en JSON con verificación SHA-256 exportables a almacenamiento interno, externo o memorias USB-C (metadatos o copia completa con videos).
- **Personalización y Estadísticas**: temas Oscuro/Claro/Auto, acentos, efecto Glass, logo alternativo, secciones de Inicio y pestañas reordenables, y panel de estadísticas locales.
- **Privacidad**: sin anuncios, sin cuentas obligatorias, sin permisos amplios de almacenamiento (`READ_MEDIA_VIDEO` / `MANAGE_EXTERNAL_STORAGE`).

## Cómo obtener el APK gratis (sin crear ninguna keystore)

No necesitas crear ni administrar ninguna clave `.jks`. El flujo `.github/workflows/build-apk.yml` genera automáticamente una firma temporal dentro de GitHub Actions y compila `localTube.apk`:

1. Sube este proyecto a GitHub.
2. Abre la pestaña **Actions** en GitHub y espera a que termine el flujo **Build localTube APK**.
3. Descarga el archivo `localTube-apk` (o crea un tag como `v1.0.0` para que aparezca automáticamente en **Releases**).
4. Instálalo en tu Android (activando *Instalar apps desconocidas* si el sistema lo pide).

> **Nota:** Android exige que todo APK esté firmado para poder instalarse. Como GitHub Actions usa una firma temporal automática, si en el futuro actualizas a un APK nuevo generado en otra ejecución, quizá debas desinstalar la versión anterior primero (puedes respaldar tus listas e historial con **localBackup** antes). En **F-Droid**, sus propios servidores se encargan de firmar la app automáticamente sin que tú tengas que gestionar ninguna keystore.

## Nota importante sobre F-Droid

- **F-Droid (repositorio principal)** exige compilaciones 100 % de software libre sin SDKs propietarios de Google/Firebase (como `firebase-ai` y `firebase-appcheck-recaptcha`).
- Para distribuir **localTube** inmediatamente gratis, usa **GitHub Releases** (compatible con apps como **Obtainium** para actualizaciones automáticas).
- Si deseas enviar la app al **repositorio principal de F-Droid**, necesitarás una variante/rama *FOSS* que omita Firebase AI Logic y deje únicamente **AI Offline** y todas las funciones locales.

## Licencia

MIT License — consulta el archivo [LICENSE](LICENSE).
