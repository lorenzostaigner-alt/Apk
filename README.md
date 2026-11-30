# MySpotify Android

Port Android (Kotlin + Jetpack Compose + Material 3) inspirado no projeto [MySpotify](https://github.com/margbug01/MySpotify).

## Funcionalidades

- **Reprodução com Widevine DRM nativo do Android**: usa `WebView` persistente com `PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID` autorizado e User-Agent desktop, permitindo reproduzir músicas completas diretamente no celular.
- **Captura de Sessão (`capture.js`)**: adaptado de `MySpotify/internal/spotify/capture.js` para capturar `accessToken` e `clientToken` automaticamente e alimentar a API nativa.
- **Busca e Biblioteca Nativas**: telas nativas em Jetpack Compose para buscar faixas, ver suas playlists e músicas curtidas.
- **Letras Sincronizadas (LRCLIB)**: port de `MySpotify/internal/spotify/lrclib.go` com rolagem automática sincronizada ao tempo da música.
- **Reprodução em Segundo Plano + Controles na Tela de Bloqueio**: `PlaybackService` (`ForegroundService` tipo `mediaPlayback`) integrado ao `MediaSessionCompat`.

## Como gerar o APK instalável

### Opção 1 — Pelo GitHub Actions (sem instalar nada no PC)
1. Crie um repositório no GitHub e envie os arquivos da pasta `MySpotifyAndroid/`.
2. Abra a aba **Actions** no GitHub e execute o workflow **Build Android APK** (ou ele rodará automaticamente no `push`).
3. Ao terminar (~2 minutos), baixe o arquivo **`MySpotify-android-universal.apk`** em **Artifacts** e instale no seu Android.

### Opção 2 — Localmente com Android Studio
1. Abra a pasta `MySpotifyAndroid/` no **Android Studio** (JDK 17, Android SDK 34).
2. Vá em **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
3. O APK será gerado em `app/build/outputs/apk/release/app-release.apk`.
