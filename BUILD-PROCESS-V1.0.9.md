# Camcore Suite V1.0.9 — processo de build (revisado)

Data: 2026-12-10

> Detalhes da correção e instruções de instalação: veja `CORRECAO-V1.0.9.md`.

## Saídas geradas

- Linux (.deb): `dist/Camcore-Suite-V1.0.9-amd64.deb`
- Linux (.AppImage): `dist/Camcore-Suite-V1.0.9-x86_64.AppImage`
- Android (.apk, debug): `dist/Camcore-Suite-V1.0.9.apk`

Cópias do build do cliente Linux:
- `linux-client/dist/Camcore-Suite-1.0.9-amd64.deb`
- `linux-client/dist/Camcore-Suite-1.0.9-x86_64.AppImage`

## Arquitetura final do cliente Linux

- Interface: `linux-client/ui/index.html` (UI do V1.0.9 — modais Sair/Sobre/README,
  botão de encerrar, blackout, novos botões/interações).
- Motor: `linux-client/main.js` (motor completo do V1.0.6 — descoberta UDP,
  ADB/USB, WebSocket com heartbeat, reconexão, áudio/vídeo, câmera virtual via
  `ffmpeg`, configurações persistentes).
- IPC: `linux-client/preload.js` (API original + `setStreamAspect`,
  `shutdownSession`, `onRemoteShutdown`, `openReadme`).

## Empacotamento

- `name`: `camcore-suite` (mesmo pacote do V1.0.6, para atualização limpa)
- `version`: `1.0.9`
- `productName`: `Camcore Suite V1.0.9`
- Electron `45.6.1`, electron-builder `26.18.0`
- `.deb`:
  - `Conflicts` + `Replaces`: `camcore-linux-client` (remove o pacote quebrado
    antigo, que usava os mesmos arquivos de menu/ícone)
  - `afterInstall`: câmera virtual (v4l2loopback/udev/grupo video), atalho
    `/usr/local/bin/camcore-suite`, `NoDisplay=false`, caches de menu/ícone
  - `afterRemove`: limpa só em `remove`/`purge` (não em `upgrade`)
- Desktop entry:
  - arquivo `/usr/share/applications/camcore-suite.desktop`
  - `Name=Camcore Suite V1.0.9`
  - `Exec="/opt/Camcore Suite V1.0.9/camcore-suite" --no-sandbox --ozone-platform-hint=auto %U`
  - `Icon=camcore-suite`, `StartupWMClass=camcore-suite`
  - `StartupNotify=true`, `Terminal=false`, `Categories=AudioVideo;`

## Comandos de build

```bash
# Linux
cd linux-client
npx electron-builder --linux deb AppImage --x64

# Android (inalterado)
cd android-server
ANDROID_HOME=/home/unity/Android/Sdk JAVA_HOME=/home/unity/jdks/jdk-17 ./gradlew :app:assembleDebug
```

## Validação

- `.deb` e `.AppImage` abriram em Ubuntu 26.04.1 LTS (Wayland).
- Primeira execução com `HOME`/perfil novos também abriu.
- UI carregada confirmada via DevTools (título, `electronAPI`, modais, botões,
  câmera virtual).
- `desktop-file-validate` sem erros.
- `dpkg-deb -I` confirma `Package: camcore-suite`, `Version: 1.0.9`,
  `Conflicts/Replaces: camcore-linux-client`.

## Se o app não abrir após instalar

1. Testar pelo terminal:
   ```bash
   "/opt/Camcore Suite V1.0.9/camcore-suite" --no-sandbox --ozone-platform-hint=auto
   ```
2. Conferir o atalho:
   ```bash
   grep -E '^(Name|Exec|Icon|StartupWMClass|NoDisplay|Terminal)=' /usr/share/applications/camcore-suite.desktop
   ```
3. Conferir o pacote:
   ```bash
   dpkg -l | grep -i camcore
   ```
4. Atualizar caches do menu:
   ```bash
   sudo update-desktop-database /usr/share/applications
   sudo gtk-update-icon-cache -f -t /usr/share/icons/hicolor
   ```
5. Fazer logoff/login da sessão gráfica se o menu não atualizar.
