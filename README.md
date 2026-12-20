# AnimesFire Android TV

Aplicativo Android baseado em WebView para `https://animefire.one`, com suporte a Android TV e navegação pelo D-pad.

## Recursos

- Disponível nos launchers Android e Android TV.
- Navegação por D-pad nas páginas e em diálogos HTML detectados.
- Links HTTP/HTTPS, inclusive `target="_blank"` e `window.open()`, permanecem no aplicativo.
- Reprodução de mídia sem exigir toque e suporte a cookies de terceiros para players incorporados.
- Bloqueio de hosts de publicidade definidos em `MainActivity.kt`.

## Compilação

O workflow **Build APK** compila um APK ao enviar alterações para `main` ou ao ser executado manualmente em **Actions**. Sem Secrets de assinatura, o artefato de depuração é `AnimesFire-APK-debug`; com os quatro Secrets configurados, gera o APK assinado `AnimesFire-APK-signed` e publica-o na release.

O workflow usa Gradle 8.7 e Android SDK 34; não é necessário instalar o Android Studio localmente.

## Versão 1.0.21

- `versionCode`: 19
- `versionName`: 1.0.21
- Não intercepta as setas do D-pad quando o foco está no seletor/menu de temporadas; a navegação fica com o site/WebView.
- Após a seleção, tenta focar o primeiro episódio quando a lista atualiza.
- Mantém foco e navegação do D-pad dentro do player de vídeo/iframe e tenta iniciar a reprodução ao selecionar um episódio.
- Mantém aceleração por hardware para WebView e reprodução de vídeo.
- Amplia o foco do D-pad para itens de episódio e controles personalizados e ativa vídeo HTML5 com OK/Enter.
- Baixa as atualizações dentro do app e abre diretamente o instalador Android.
- Valida o pacote e a versão do APK antes de iniciar a instalação.
- Solicita a permissão de instalação de apps desconhecidos quando necessário.
- Adiciona ícone genérico de chama e banner para Android TV.
- Verifica automaticamente a última release do GitHub.
- Navega espacialmente pelo D-pad sem prender o foco em submenus.
- Após selecionar uma temporada, tenta focar o primeiro episódio disponível.
- Bloqueia pop-ups gerados sem gesto do controle.
- Amplia o bloqueio de hosts e URLs de publicidade.

## Assinatura para atualizações

Para publicar APKs que atualizam a instalação existente, configure estes Actions Secrets:

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

O workflow gera um APK assinado e publica-o na release somente quando os quatro Secrets estão configurados. Sem eles, gera apenas um APK de depuração, que não é publicado como atualização.
