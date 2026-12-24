# Boot-Motorista (Urbano AutoAceite)

Aplicativo Android nativo (Java / Android SDK puro, `minSdk 26`, `targetSdk 34`) que captura a tela em tempo real via `MediaProjection`, detecta o card de **Nova solicitação** do **Urbano Norte - Motorista** (`br.com.urbanonorte.taxi.drivermachine`) e executa automaticamente o gesto realista de **pressionar o carrinho central e arrastar para a direita (Aceitar)** via `AccessibilityService`.

## Download

Baixe o APK pronto (`UrbanoAutoAceite.apk`) na aba [**Releases → v1.1**](https://github.com/andreifrank41-create/Boot-Motorista/releases/tag/v1.1).

## Recursos Principais

- **Captura em tempo real (`MediaProjection`)** em serviço em primeiro plano compatível com Android 14, 15 e 16 (`START_NOT_STICKY`, `onCapturedContentResize`, `onCapturedContentVisibilityChanged`).
- **Detecção precisa do card**: valida faixa inferior clara, `X` vermelho (*Recusar*), anel verde regressivo vazado do carrinho no centro e `✓` verde (*Aceitar*), alinhados na mesma altura.
- **Arrasto realista (`dispatchGesture`)**: ancoragem firme de `20 ms` + curva suave configurável (`80`–`450 ms`).
- **Modo Turbo ou Filtros opcionais**: aceita todas as corridas imediatamente ou filtra por **valor mínimo (`R$`)** e **distância máxima de embarque (`km`)**, ignorando o saldo exibido no topo da tela e com modo seguro caso não consiga ler valor/distância.
- **Botão flutuante arrastável** (`ATIVO` / `PAUSA` / `PARCIAL`, contador de aceitas e menu com *Calibrar*, *Simular* e *Parar*).
- **Calibração visual na tela** e **Simulador embutido** (réplica fiel da tela do Urbano Norte para testar sem esperar corrida real).

## Assistente Guiado de Permissões (5 passos)

1. **Notificações** (serviço em primeiro plano).
2. **Sobreposição (*Aparecer sobre outros*)** com deep-link destacando `Urbano AutoAceite` na lista da Samsung.
3. **Bateria sem Restrições** (`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`) para evitar fechamento pela One UI.
4. **Acessibilidade** com **banner-guia flutuante** passo a passo (*Samsung: Aplicativos instalados → Urbano AutoAceite → Ativar*), botão **"Está bloqueado? Abrir ⋮"** (*Permitir configurações restritas*), detecção de serviço suspenso (`REATIVAR`) e retorno automático ao app ao ativar.
5. **Compartilhamento de Tela Inteira (Android 14–16)**: modal visual guiado orientando escolher **"Tela inteira"** (nunca *"Um aplicativo"*), disparando `MediaProjectionConfig.createConfigForDefaultDisplay()` na API 34+.

## Otimizações para Samsung Linha S20 (120Hz)

- **Slice-copy**: copia somente a faixa inferior onde o card aparece (~75% menos tráfego de RAM e menor aquecimento).
- **120Hz & GPU Mali-G77 / Adreno 650**: captura alinhada em múltiplos de 16 (`320px`), `ImageReader` com `maxImages = 3`, intervalo padrão de `45 ms` (~22 FPS) e **event-driven boost** via eventos de acessibilidade.
- **Zero gasto em outros apps + cache versionado**: descarta frames antes de ler `ByteBuffer` quando pausado ou fora do Urbano Norte.
- **Proteção Painel Edge / Tela Curva**: arrasto limitado em `91,5%` (`DEFAULT_END_X_NORM = 0.89`), botão flutuante à esquerda e `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES` na calibração.
- **Tolerância a Conforto Ocular / Filtro de Luz Azul** (AMOLED Samsung) mantendo zero falsos positivos nos testes.

## Como compilar no Termux

```bash
pkg install -y aapt aapt2 d8 apksigner
mkdir -p .tools
curl -fSL -o .tools/android.jar "https://raw.githubusercontent.com/Sable/android-platforms/master/android-34/android.jar"
chmod +x build.sh
./build.sh
```

O APK assinado será gerado em `dist/UrbanoAutoAceite.apk`.

## Estrutura do Projeto

- `AndroidManifest.xml` — manifesto, permissões e serviços
- `res/` — ícone vetorial, strings, tema e configuração de acessibilidade
- `src/com/urbanonorte/autoaceite/` — código-fonte Java (`MainActivity`, `ScreenCaptureService`, `UrbanoAccessibilityService`, `RideDetector`, `RideFilterParser`, `PermissionHelper`, `PermissionGuideOverlay`, `SimulatorActivity`, `BotConfig`, `BotState`)
- `test/RideDetectorTest.java` — testes unitários de detecção, slice-copy, Filtro de Luz Azul, proteção Edge Panel e parser de filtros
- `build.sh` — script de compilação e assinatura sem Gradle
