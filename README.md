# Camcore Suite V1.10 — Guia de Uso e Compilação

## Visão Geral
O **Camcore Suite** transforma seu smartphone Android em uma webcam e microfone de baixa latência para Linux (OBS Studio, Google Meet, Zoom, Discord), operando via **USB (ADB)** ou **Wi-Fi (Rede Local)**.

## Como Usar
1. **No Android:** Abra o **Camcore Server** (mantenha na tela ou use o botão de lua no topo para apagar a tela e poupar bateria).
2. **No Linux:** Abra o **Camcore Client V1.10**. Ele detecta automaticamente o celular conectado via USB ou na mesma rede Wi-Fi.
3. **OBS / Chamadas:** Clique na engrenagem e ative a **Câmera Virtual** (`/dev/video10`). Selecione **Camcore Camera** no seu software de vídeo.

## Atalhos e Controles
- **Toque na tela:** Oculta ou exibe toda a HUD.
- **AF (ao lado do microfone):** Aciona o foco automático contínuo na câmera do smartphone.
- **Auto Rotação:** Detecta automaticamente a orientação vertical ou horizontal do smartphone.
- **Encerrar (botão vermelho no final):** Exibe confirmação e encerra ambos os aplicativos (Linux e Android) sem reconexão automática.

## Instaladores (V1.10)

Os arquivos prontos estão em `dist/V1.10/`:

- `camcore_client_V1.10.deb` — Ubuntu/Debian
- `camcore_client_V1.10.rpm` — Fedora/openSUSE
- `camcore_client_V1.10.appimage` — qualquer distro
- `camcore_client_V1.10.sh` — instalador standalone autocontido

Aplicativo Android (servidor) em `dist/android/`:

- `Camcore-Suite-V1.10.apk` — Android 7.0+ (API 24), versão 1.10

Instruções detalhadas: `dist/V1.10/INSTALACAO-V1.10.md`.

## Compilação (OpenCode / Terminal)
### 1. Cliente Linux
```bash
cd linux-client
npm install
npm run build:linux
```
Gera `.deb`, `.rpm` e `.AppImage` em `linux-client/dist/`.

Para gerar o instalador `.sh` autocontido:
```bash
cp build/installer.sh.in dist/camcore_client_V1.10.sh
cat dist/camcore_client_V1.10.appimage >> dist/camcore_client_V1.10.sh
chmod 755 dist/camcore_client_V1.10.sh
```

### 2. Servidor Android (.apk)
```bash
cd android-server
gradle assembleDebug
```

## Solução de problemas

Se o aplicativo não abrir após instalar, veja a seção
**"Se o aplicativo não abrir"** em `dist/V1.10/INSTALACAO-V1.10.md`.
O V1.10 usa nomes novos de pacote, atalho e ícone, e remove resíduos das
versões anteriores durante a instalação.
