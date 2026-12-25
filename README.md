# Boot-Motorista (Urbano AutoAceite v3.4)

Aplicativo Android nativo (Java / Android SDK puro, `minSdk 26`, `targetSdk 34`) que captura a tela em tempo real via `MediaProjection`, detecta o card de **Nova solicitação** do **Urbano Norte - Motorista** (`br.com.urbanonorte.taxi.drivermachine`) e executa automaticamente o gesto realista de **pressionar o carrinho central e arrastar para a direita (Aceitar)** — ou para a esquerda (*Recusar automático*, opcional) — via `AccessibilityService`.

## Download

Baixe o APK pronto (`UrbanoAutoAceite.apk`) na aba [**Releases → v3.4**](https://github.com/andreifrank41-create/Boot-Motorista/releases/tag/v3.4).

## Novidades da v3.4

- **Interface Paper & Ink Bento (Dia ☀ / Noite ☾):** 4 abas dedicadas (**Início**, **Regras**, **Permissões**, **Atividade**), display 7-segmentos, botão Play/Stop tátil (`INICIAR` / `PARAR`), micro-animações spring e alternância instantânea entre tema claro e escuro.
- **Fundo 3D Interativo (Tesla Model 3):** carregado junto com o app atrás da tela de abertura com **barra de progresso de mini carro até a linha de chegada**, preservado na troca Dia ↔ Noite, sem pins numerados e com transição nativa suave em 4 ângulos:
  - **Aba 1 (Início):** frente 3/4 com perspectiva elevada.
  - **Aba 2 (Regras):** zoom lateral esportivo.
  - **Aba 3 (Permissões):** 3/4 traseiro dinâmico.
  - **Aba 4 (Atividade — Cabine):** câmera reta de frente para o painel central 15" com **HUD translúcido no para-brisa**, **dados travados na tela central** (scroll interno fixo + ajuste fino `⊞ Ajustar`) e **Console central de atalhos** abaixo.
- **Dados 100% isolados (Real vs Simulação):** contadores, resumos e histórico do **Urbano Norte (Real)** nunca se misturam com os testes do **Simulador**.
- **Filtros avançados + Recusa automática:** além de valor mínimo (`R$`) e distância máxima (`km`), bloqueia corridas em **Dinheiro**, filtra categorias/chips configuráveis (`Via central`, `Entrega`, etc.) e pode arrastar automaticamente para `✕` quando a corrida reprova nos filtros.
- **Auto-calibração universal por aparelho (`DeviceProfiler`):** detecta automaticamente taxa de atualização (Hz), RAM, núcleos de CPU, margens de gestos do sistema e fabricante (Samsung, Xiaomi, Motorola, Pixel, etc.) com perfis `Auto / Eco / Equil. / Máx`.
- **Guia Android 14–16 em 3 etapas diretas para Acessibilidade (`AccessibilityGuideActivity`):** orienta desbloqueio de *Configurações Restritas* (`⋮`), deep-link direto nos *Aplicativos instalados* da Samsung e retorno automático ao conectar.

## Assistente Guiado de Permissões (5 etapas)

1. **Notificações** (serviço em primeiro plano e atalhos guia).
2. **Sobreposição (*Aparecer sobre outros*)** com deep-link destacando `Urbano AutoAceite`.
3. **Bateria sem Restrições** (`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`).
4. **Acessibilidade** com fluxo guiado em 3 etapas para Android 16 (desbloqueio `⋮` → `Aplicativos instalados` → `Urbano AutoAceite`) e banner flutuante.
5. **Compartilhamento de Tela Inteira (Android 14–16):** modal visual orientando escolher **"Tela inteira"** (nunca *"Um aplicativo"*), disparando `MediaProjectionConfig.createConfigForDefaultDisplay()` na API 34+.

## Como compilar no Termux

```bash
pkg install -y aapt aapt2 d8 apksigner openjdk-21
mkdir -p .tools
curl -fSL -o .tools/android.jar "https://raw.githubusercontent.com/Sable/android-platforms/master/android-34/android.jar"
chmod +x build.sh
./build.sh
```

O APK assinado (v2/v3) será gerado em `dist/UrbanoAutoAceite.apk`.

## Testes Automatizados

```bash
mkdir -p "$TMPDIR/urbano_test_classes"
javac -cp build/classes -d "$TMPDIR/urbano_test_classes" test/RideDetectorTest.java
java -cp "build/classes:$TMPDIR/urbano_test_classes" RideDetectorTest
```
