# Windows 7 — Guía de CI/CD en GitHub Actions e Instalación Universal

Este repositorio incluye el flujo automatizado `.github/workflows/build-apk.yml` para compilar un **APK universal** (`arm64-v8a` + `armeabi-v7a`) compatible con teléfonos, tablets, modo escritorio y **Android TV / Google TV / Fire TV**, enlazando **FreeRDP 3.x** por NDK/CMake.

## 1. Generar tu keystore de firma (Release)
En tu equipo local ejecuta:
```bash
keytool -genkeypair -v -keystore nexordp-release.jks \
  -alias upload -keyalg RSA -keysize 2048 -validity 10000
```

Convierte el keystore a Base64 (una sola línea):
- **Linux/macOS:** `base64 -w 0 nexordp-release.jks` (o `base64 -i nexordp-release.jks | tr -d '\n'`)
- **PowerShell (Windows):** `[Convert]::ToBase64String([IO.File]::ReadAllBytes("nexordp-release.jks"))`

## 2. Configurar GitHub Secrets
En tu repositorio de GitHub ve a **Settings → Secrets and variables → Actions → New repository secret** y añade:
- `KEYSTORE_BASE64`: contenido Base64 de `nexordp-release.jks`.
- `KEYSTORE_PASSWORD`: contraseña del keystore.
- `KEY_ALIAS`: alias de la llave (por defecto `upload`).
- `KEY_PASSWORD`: contraseña de la llave privada.

## 3. Disparar compilaciones
- **APK Debug universal (con FreeRDP 3.x nativo):** haz `push` a la rama `main`. Descarga el artefacto `windows7-universal-apk-main` desde la pestaña **Actions**. También puedes lanzarlo manualmente con **Run workflow** (desactivando `enable_native_rdp` si quieres un APK de prueba de UI en ~2 minutos).
- **APK Release firmado + GitHub Release:** crea y sube un tag semántico:
  ```bash
  git tag v1.0.0
  git push origin v1.0.0
  ```
  El APK firmado aparecerá automáticamente en **Releases** y en los artefactos del workflow.

## 4. Instalar en Android Móvil y Android TV
- **Teléfono / Tablet:** descarga el `.apk` desde GitHub Releases y ábrelo habilitando "Instalar apps desconocidas".
- **Android TV / Google TV / Fire TV:**
  - Opción rápida: usa la app *Downloader* o *Send Files to TV* con el `.apk`.
  - Opción ADB: `adb connect <IP_DEL_TV>:5555 && adb install -r app-release.apk`.
  - La app aparecerá en el launcher nativo de TV gracias a `LEANBACK_LAUNCHER` y `@drawable/tv_banner` (`320×180 px`).
