# AnimesFire Android TV

Aplicativo Android baseado em WebView para `https://animefire.one`, com suporte a Android TV e navegação pelo D-pad.

## Recursos

- Disponível nos launchers Android e Android TV.
- Navegação por D-pad nas páginas e em diálogos HTML detectados.
- Links HTTP/HTTPS, inclusive `target="_blank"` e `window.open()`, permanecem no aplicativo.
- Reprodução de mídia sem exigir toque e suporte a cookies de terceiros para players incorporados.
- Bloqueio de hosts de publicidade definidos em `MainActivity.kt`.

## Compilação

O workflow **Build APK** compila o APK de depuração ao enviar alterações para `main` ou ao ser executado manualmente em **Actions**. O artefato gerado é `AnimesFire-APK`.

O workflow usa Gradle 8.7 e Android SDK 34; não é necessário instalar o Android Studio localmente.

## Versão 1.0.11

- `versionCode`: 9
- `versionName`: 1.0.11
- Verifica automaticamente a última release do GitHub.
- Oferece download da nova versão pelo navegador/instalador Android.
- Intercepta as teclas D-pad no Android para navegar e selecionar submenus.
- Bloqueia pop-ups gerados sem gesto do controle.
- Amplia o bloqueio de hosts e URLs de publicidade.
