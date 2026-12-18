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

## Versão 1.0.18

- `versionCode`: 16
- `versionName`: 1.0.18
- Ao pressionar para baixo no seletor de temporada, move o foco ao primeiro card de episódio abaixo dele.
- Mantém aceleração por hardware para WebView e reprodução de vídeo.
- Amplia o foco do D-pad para itens de episódio e controles personalizados e ativa vídeo HTML5 com OK/Enter.
- Mantém a navegação nativa de `<select>` e tenta mover o foco à lista de episódios após selecionar temporada.
- Baixa as atualizações dentro do app e abre diretamente o instalador Android.
- Valida o pacote e a versão do APK antes de iniciar a instalação.
- Solicita a permissão de instalação de apps desconhecidos quando necessário.
- Adiciona ícone genérico de chama e banner para Android TV.
- Verifica automaticamente a última release do GitHub.
- Navega espacialmente pelo D-pad sem prender o foco em submenus.
- Após selecionar uma temporada, tenta focar o primeiro episódio disponível.
- Bloqueia pop-ups gerados sem gesto do controle.
- Amplia o bloqueio de hosts e URLs de publicidade.
