<div align="center">

# LinkDrop

**Baixador nativo de mídias do X (Twitter), Instagram e outras redes sociais para Android — 100% no aparelho, sem servidores externos e com visual Material 3 Expressive.**

[![Release](https://img.shields.io/github/v/release/NuncaMorto/LinkDrop?style=for-the-badge&color=4F46E5)](https://github.com/NuncaMorto/LinkDrop/releases/latest)
[![Build](https://img.shields.io/github/actions/workflow/status/NuncaMorto/LinkDrop/android-release.yml?style=for-the-badge&label=CI%20Release)](https://github.com/NuncaMorto/LinkDrop/actions/workflows/android-release.yml)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![License: MIT](https://img.shields.io/badge/Licen%C3%A7a-MIT-blue?style=for-the-badge)](LICENSE)

</div>

---

## Capturas de Tela

<p align="center">
  <img src="docs/screenshots/home_light.png" alt="Tela inicial (Claro)" width="19%" />
  <img src="docs/screenshots/home_dark_indigo.png" alt="Tela inicial (Escuro Índigo)" width="19%" />
  <img src="docs/screenshots/gallery_light.png" alt="Galeria interna" width="19%" />
  <img src="docs/screenshots/settings_themes_dark.png" alt="9 Temas Material 3" width="19%" />
  <img src="docs/screenshots/settings_updater_dark.png" alt="Tema Grafite AMOLED e Auto-Updater" width="19%" />
</p>

---

## Principais Recursos

- **Extração híbrida 100% on-device**:
  - **X (Twitter)**: fotos em resolução original (`name=orig`), carrosséis mistos, quote tweets, vídeos em múltiplas qualidades e GIFs via cascata inteligente **FxTwitter → VxTwitter → Syndication → `yt-dlp`**.
  - **Instagram**: fotos, carrosséis mistos (fotos + vídeos), Reels e Stories via **GraphQL / Embed + `yt-dlp`**, com login opcional local via WebView para conteúdo com login wall.
  - **Outras redes**: fallback universal via **`yt-dlp` embarcado** (`youtubedl-android`), com atualização OTA do motor direto nas configurações do app.
- **GIFs do X do seu jeito**:
  - Baixe o **MP4 original** (instantâneo e leve) ou converta localmente para **`.gif` real** em 2 passos com **FFmpeg** (`palettegen` + `paletteuse`).
- **Visual Material 3 Expressive + 9 Temas**:
  - **Cores do Sistema (Material You)** no Android 12+ acompanhando o papel de parede do aparelho.
  - **8 paletas Material 3 curadas**: *Índigo*, *Oceano*, *Esmeralda*, *Pôr do Sol*, *Framboesa*, *Lavanda*, *Carmesim* e *Grafite (AMOLED)* — todas com suporte a **Modo Claro, Escuro e Automático**.
  - `MaterialExpressiveTheme`, `MotionScheme.expressive()`, `ContainedLoadingIndicator`, `LinearWavyProgressIndicator`, `SplitButtonLayout`, `ToggleButton` conectados, barra flutuante expansível (`HorizontalFloatingToolbar`) e transições direcionais suaves entre abas.
- **Fluxo ultrarrápido**:
  - Integração nativa com o menu **Compartilhar → "Baixar no LinkDrop"**.
  - Detecção inteligente de links copiados na área de transferência ao abrir o app.
- **Galeria interna completa**:
  - Histórico local em **Room Database** + salvamento direto na galeria do Android via **MediaStore** (`Pictures/LinkDrop` e `Movies/LinkDrop`).
  - Busca por autor/`@handle`/legenda, filtros por plataforma e tipo de mídia, visualizador em tela cheia com pinch-to-zoom e player nativo **Media3 ExoPlayer**.
- **Auto-updater OTA via GitHub Releases**:
  - Verifica automaticamente novas versões públicas em `NuncaMorto/LinkDrop`, seleciona o APK ideal para a arquitetura do seu aparelho (`arm64-v8a` ou `universal`) e instala direto pelo app — sem precisar configurar chaves ou tokens.

---

## Instalação (APK)

1. Acesse a página de [**Releases**](https://github.com/NuncaMorto/LinkDrop/releases/latest).
2. Baixe o APK correspondente ao seu aparelho:
   - **`app-arm64-v8a-release.apk`** *(recomendado — mais leve)*: compatível com praticamente todos os celulares Android modernos (ex.: Samsung Galaxy A36, S23/S24/S25, Pixel, Motorola, Xiaomi 64-bit).
   - **`app-universal-release.apk`**: compatível com qualquer arquitetura suportada (`arm64-v8a` + `x86_64`).
3. Abra o arquivo baixado no celular e permita a instalação de apps desconhecidos quando solicitado.
4. A partir daí, o próprio LinkDrop avisa sempre que houver uma nova versão disponível em **Ajustes → Atualizações do App**.

---

## Arquitetura e Stack

```mermaid
flowchart TB
    UI["Jetpack Compose + Material 3 Expressive<br/>(Home, Gallery, MediaViewer, Settings, SessionWebView)"]
    VM["ViewModels (Hilt + StateFlow)"]
    EXT["HybridMediaExtractor<br/>(XMediaExtractor • InstagramMediaExtractor • YtDlpExtractor)"]
    DL["WorkManager + MediaDownloadWorker<br/>(OkHttp • FFmpeg GifConverter • MediaStoreSaver)"]
    LOCAL["Persistência Local<br/>(Room DB • DataStore Preferences • SessionCookieStore)"]
    OTA["AppUpdateRepository<br/>(GitHub Public Releases API + FileProvider)"]

    UI --> VM
    VM --> EXT
    VM --> DL
    VM --> LOCAL
    VM --> OTA
    DL --> LOCAL
```

| Camada | Tecnologias |
| --- | --- |
| **Linguagem & UI** | Kotlin 2.4, Jetpack Compose (BOM `2026.12.00`), Material 3 Expressive, Navigation Compose (Type-Safe) |
| **Injeção & Assíncrono** | Hilt (KSP), Coroutines & Flow, WorkManager |
| **Extração & Conversão** | OkHttp 5, Jsoup, Kotlinx Serialization, `youtubedl-android` (`yt-dlp` + FFmpeg) |
| **Mídia & Persistência** | Coil 3 (imagens, GIFs, thumbnails de vídeo), Media3 ExoPlayer, Room, DataStore Preferences |
| **Testes** | JUnit 4, MockK, Turbine, Coroutines Test, OkHttp MockWebServer |

### Estrutura de Pastas

```text
app/src/main/java/com/linkdrop/app/
├── core/
│   ├── clipboard/        # Detecção inteligente de links na área de transferência
│   ├── designsystem/     # 9 temas Material 3, tipografia, shapes e componentes reutilizáveis
│   ├── network/          # Cliente OkHttp, armazenamento local de cookies e formato Netscape
│   └── storage/          # Salvamento seguro via MediaStore (Android 8–16+)
├── data/
│   ├── downloader/       # WorkManager worker, repositório de fila e conversor FFmpeg MP4→GIF
│   ├── extractor/        # Cascata híbrida X, Instagram e yt-dlp
│   ├── local/            # Room DB (histórico) e DataStore (preferências e temas)
│   └── updater/          # Auto-updater OTA consumindo GitHub Releases públicas
├── domain/model/         # Modelos de domínio, plataformas, qualidades e paletas de tema
├── feature/
│   ├── home/             # Tela inicial, preview de carrossel e barra de downloads ativos
│   ├── gallery/          # Galeria local com filtros e visualizador fullscreen/ExoPlayer
│   ├── sessions/         # WebView opcional para captura local de sessão X/Instagram
│   ├── settings/         # Seletor de temas, preferências, contas e atualizações
│   └── share/            # Activity transparente para Android Share Sheet
└── navigation/           # NavHost com transições direcionais Shared Axis e barra flutuante
```

---

## Como Compilar e Testar Localmente

### Pré-requisitos
- **JDK 21**
- **Android SDK** (`compileSdk 37.1`, `build-tools 37.0.0`)

### Comandos

```bash
# Rodar todos os testes unitários
./gradlew testDebugUnitTest

# Rodar Android Lint
./gradlew lintDebug

# Gerar APK de debug
./gradlew assembleDebug

# Gerar APKs de release (split por ABI + universal)
./gradlew assembleRelease -PsplitApks=true -PversionName=1.1.0 -PversionCode=2
```

*(No Windows PowerShell, utilize `.\gradlew.bat` e envolva flags `-P` entre aspas, ex.: `"-PversionName=1.1.0"`.)*

---

## CI/CD e Publicação de Releases

O workflow [`.github/workflows/android-release.yml`](.github/workflows/android-release.yml) executa automaticamente a cada tag `v*` (ou disparo manual via `workflow_dispatch`):

1. Executa `./gradlew testDebugUnitTest`
2. Compila e assina os APKs `arm64-v8a` e `universal` (usando os secrets opcionais `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` e `KEY_PASSWORD`)
3. Publica a **GitHub Release** com notas automáticas e os arquivos `.apk` anexados

```bash
git tag v1.1.0
git push origin v1.1.0
```

---

## Privacidade e Aviso Legal

- **Zero telemetria e zero servidores intermediários**: toda a extração, conversão e armazenamento acontece exclusivamente no seu aparelho.
- **Cookies locais opcionais**: caso você conecte uma conta do X ou Instagram para acessar Reels ou perfis privados que você segue, os cookies ficam armazenados apenas localmente no dispositivo e podem ser apagados a qualquer momento em **Ajustes → Contas conectadas**.
- **Uso pessoal**: este projeto é destinado apenas a uso pessoal e arquivamento. Respeite os direitos autorais e os termos de uso das plataformas de origem.

---

## Licença

Distribuído sob a licença **MIT**. Veja [LICENSE](LICENSE) para mais informações.
