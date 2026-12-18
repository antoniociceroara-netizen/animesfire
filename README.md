# AnimesFire Android Wrapper

Projeto Android WebView para `https://animesfire.one`.

## Compilação automática

1. Crie um repositório GitHub e envie o conteúdo desta pasta para a branch `main`.
2. Abra **Actions** e execute **Build APK** (ou faça um push na `main`).
3. Ao terminar, baixe o artefato **AnimesFire-APK** e extraia `app-debug.apk`.

O workflow instala Gradle 8.7 e Android SDK 34; não depende de `gradlew` nem de Android Studio local.

## Observações

- O bloqueio de anúncios atua nos hosts listados em `MainActivity.kt`; não é um bloqueador universal.
- O domínio principal e seus subdomínios permanecem no WebView. Links externos de navegação principal são encaminhados ao navegador/aplicativo compatível.
- Se o site mudar de domínio ou o player depender de outro domínio para navegação de tela inteira, esse host poderá precisar ser adicionado à política de navegação.
