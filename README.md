# LinkDrop

Aplicativo nativo Android (**Kotlin + Jetpack Compose + Material 3 Expressive**) para baixar **imagens, carrosséis, vídeos e GIFs** do **X (Twitter)**, **Instagram** e outras redes sociais — **100% no dispositivo**, sem backend externo.

## Principais Recursos

- **Extração híbrida on-device**:
  - **X (Twitter)**: fotos em resolução máxima (`name=orig`), carrosséis mistos, quote tweets, vídeos em múltiplas resoluções e GIFs via cascata FxTwitter → VxTwitter → Syndication → `yt-dlp`.
  - **Instagram**: fotos, carrosséis mistos (fotos + vídeos), Reels e Stories via GraphQL/Embed + `yt-dlp` com login opcional local via WebView.
  - **Outras redes**: fallback universal via `yt-dlp` embarcado (`youtubedl-android`), com atualização OTA do motor direto nas Configurações.
- **GIFs do X flexíveis**: escolha entre baixar o **MP4 original** (instantâneo) ou converter localmente para **`.gif` real** em 2 passos com FFmpeg (`palettegen` + `paletteuse`).
- **UX Material 3 Expressive (`material3 1.5.0`)**: `MaterialExpressiveTheme`, `MotionScheme.expressive()`, `ContainedLoadingIndicator`, `LinearWavyProgressIndicator`, `SplitButtonLayout`, `ToggleButton` conectados, `HorizontalFloatingToolbar` e Cores Dinâmicas (Material You).
- **Fluxo ultra-rápido**: Share Sheet nativo (*Compartilhar → Baixar no LinkDrop*) + detecção automática de links na área de transferência.
- **Galeria interna**: histórico local em Room DB + salvamento no MediaStore (`Pictures/LinkDrop` e `Movies/LinkDrop`), filtros por rede/tipo, busca, visualizador fullscreen com pinch-to-zoom e player **Media3 ExoPlayer**.
- **Auto-updater direto do repositório privado GitHub**: verifica e baixa novas Releases assinadas dentro do próprio app.

## Como configurar o Auto-Updater (Repositório Privado)

1. No GitHub, acesse **Settings → Developer settings → Personal access tokens → Fine-grained tokens → Generate new token**.
2. Selecione apenas o repositório **`NuncaMorto/LinkDrop`** e conceda **Repository permissions → Contents: Read-only**.
3. No app, abra **Ajustes → Atualizações do App (GitHub)** e cole o token (ele é criptografado com **Android Keystore AES-256-GCM** e fica apenas no seu aparelho).
4. Sempre que uma nova tag (ex.: `v1.0.1`) for enviada ao repositório, o GitHub Actions compila o APK assinado com a mesma chave de release e o LinkDrop avisa automaticamente para baixar e instalar em 1 toque.

## Publicando uma nova versão

```bash
git tag v1.0.1
git push origin v1.0.1
```
