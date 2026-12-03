# Aetherio TV

Fork nativo de [NuvioTV](https://github.com/NuvioMedia/NuvioTV) para Android TV, preparado para recibir la interfaz de **Aetherio Big Picture**.

> **Estado: pre-alpha.** Esta primera compilación conserva la interfaz de NuvioTV. La identidad, el actualizador y el canal de distribución ya son de Aetherio; el rediseño visual se hará por pantallas en las siguientes versiones.

## Descargar e instalar

1. Abre [Releases](https://github.com/trklll/aetherio-tv/releases/latest) desde el navegador del proyector o descarga el APK en otro dispositivo y pásalo por USB.
2. Instala `app-full-universal-release.apk` si no sabes qué arquitectura usa el equipo. Para menor tamaño, usa `app-full-arm64-v8a-release.apk` en televisiones y boxes modernos.
3. Permite la instalación de aplicaciones desconocidas para el navegador o el explorador de archivos que abras el APK.

No hace falta ADB, Android Studio ni tener Aetherio de escritorio encendido.

## Actualizaciones dentro de la app

Aetherio TV consulta las GitHub Releases de este repositorio y descarga la versión nueva. En **Ajustes** puedes activar la instalación automática: en Android 12 o superior el sistema puede instalarla sin abrir el diálogo de confirmación. Si el proyector no lo permite, la app deja el APK descargado y muestra el aviso para instalarlo manualmente.

Las actualizaciones solo se instalan sobre una versión anterior si están firmadas con la misma clave. No cambies la firma entre releases.

## Construir desde el código fuente

El flujo previsto es GitHub Actions: cada tag `v*` compila, firma y publica los APK. El workflow está en [.github/workflows/aetherio-release.yml](.github/workflows/aetherio-release.yml).

Para compilar localmente hacen falta JDK 17 y Android SDK; no es necesario Android Studio:

~~~bash
git clone https://github.com/trklll/aetherio-tv.git
cd aetherio-tv
./gradlew :app:assembleFullRelease
~~~

La compilación local de release necesita las variables `AETHERIO_RELEASE_STORE_FILE`, `AETHERIO_RELEASE_KEY_ALIAS`, `AETHERIO_RELEASE_KEY_PASSWORD` y `AETHERIO_RELEASE_STORE_PASSWORD`, o sus equivalentes en `local.properties`.

## Origen y licencia

- Upstream: [NuvioMedia/NuvioTV](https://github.com/NuvioMedia/NuvioTV), tag `1.1.1`, commit `4cb3e3492a1e17a911702e74926bedecd593edea`.
- Este fork se distribuye bajo [GNU General Public License v3.0](./LICENSE), igual que el proyecto original.
- El código fuente de cada versión publicada está en este repositorio. Los avisos y licencias de terceros se conservan en el árbol upstream.
- Aetherio TV no está afiliado a NuvioMedia. Las marcas y recursos de Aetherio pertenecen a Aetherio.
