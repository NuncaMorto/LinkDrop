# Contribuindo com o LinkDrop

Obrigado pelo interesse em contribuir com o **LinkDrop**! Pull Requests, relatos de bugs e sugestões de melhorias são muito bem-vindos.

## Como configurar o ambiente local

1. **Requisitos**:
   - **JDK 21** (ex.: Temurin 21 ou o JBR do Android Studio)
   - **Android Studio** atualizado ou Android SDK com **API 37.1** e **Build Tools 37.0.0**
2. **Clone e abra o projeto**:
   ```bash
   git clone https://github.com/NuncaMorto/LinkDrop.git
   cd LinkDrop
   ```
3. **Execute os testes e o Lint antes de abrir um PR**:
   ```bash
   ./gradlew testDebugUnitTest lintDebug assembleDebug
   ```
   *(No Windows PowerShell, use `.\gradlew.bat`.)*

## Boas práticas

- Siga o padrão **Material 3 Expressive** já adotado em `core/designsystem`.
- Mantenha a arquitetura separada por camadas (`core`, `data`, `domain`, `feature`, `navigation`).
- Toda nova regra de extração, preferência ou atualização deve incluir testes unitários em `app/src/test`.
- Evite dependências de servidores externos: o LinkDrop é **100% on-device**.
- Use mensagens de commit claras e objetivas (ex.: `feat:`, `fix:`, `style:`, `test:`, `docs:`).

## Reportando problemas

Ao abrir uma Issue, inclua:
- Modelo do aparelho e versão do Android (ex.: Samsung Galaxy A36 — Android 15 / One UI 7)
- Versão instalada do LinkDrop (visível no topo da aba **Ajustes**)
- Passos para reproduzir e, se possível, capturas de tela ou logs relevantes (sem expor cookies pessoais).
