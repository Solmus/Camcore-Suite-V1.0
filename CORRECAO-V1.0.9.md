# Camcore Suite V1.0.9 — correção do cliente Linux

Data: 2026-12-10
Sistema usado na validação: **Ubuntu 26.04.1 LTS (Wayland)**

## Arquivos prontos (pasta `dist/`)

| Arquivo | Tamanho | SHA-256 |
|---|---|---|
| `Camcore-Suite-V1.0.9-amd64.deb` | 101.515.644 bytes | `b31f4c4d1255daa4fab8ec7da24dc119469d10bbf77d877104c419de5feae81d` |
| `Camcore-Suite-V1.0.9-x86_64.AppImage` | 126.037.758 bytes | `78467e058d11bdb14cab3937609206c430c6f0d97db499b0e3fa31b576f40d52` |
| `Camcore-Suite-V1.0.9.apk` | 3.344.098 bytes | (APK Android, inalterado) |

## O que estava errado no V1.0.9 anterior

1. **Pacote com nome diferente e arquivos de menu iguais**
   - O `.deb` antigo tinha `Package: camcore-linux-client` (o V1.0.6 usa
     `Package: camcore-suite`), mas instalava **os mesmos caminhos**:
     - `/usr/share/applications/camcore-suite.desktop`
     - `/usr/share/icons/hicolor/*/apps/camcore-suite.png`
   - Dois pacotes diferentes donos dos mesmos arquivos de menu/ícone geram
     conflito. Ao remover/atualizar um deles, o atalho e os ícones do outro
     somem — é exatamente o sintoma de "instalou, mas não aparece no menu"
     ou "sumiu depois de reiniciar".

2. **Electron antigo**
   - V1.0.9 estava compilado com **Electron 33.4.11 / electron-builder 25.1.8**.
   - O V1.0.6 que funciona usa **Electron 45.6.1 / electron-builder 26.18.0**.
   - Em Ubuntu 26.04 com Wayland, o Electron 33 é bem menos confiável.

3. **Cliente Linux simplificado demais**
   - O `main.js` do V1.0.9 tinha só ~260 linhas: não tinha descoberta UDP,
     watcher de ADB, reconexão, persistência de configuração e, principalmente,
     **não alimentava o `ffmpeg` da câmera virtual**. Ou seja, mesmo abrindo,
     a câmera virtual não funcionaria.

4. **Pós-instalação incompleta**
   - O `after-install.sh` do V1.0.9 só mexia no cache do menu. Não carregava o
     `v4l2loopback`, não criava a regra udev, não adicionava o usuário ao grupo
     `video` e não criava o atalho de terminal.

## O que foi feito

- Mantida a **interface nova do V1.0.9** (`ui/index.html` com os novos modais de
  Sair/Sobre/README, botão de encerrar, tela de blackout, etc.).
- Por baixo, foi usado o **motor completo e comprovado do V1.0.6** (`main.js`):
  descoberta UDP, ADB/USB, WebSocket com heartbeat, reconexão, áudio, vídeo,
  câmera virtual via `ffmpeg` e configurações persistentes.
- Foram ligados os 4 recursos novos que a interface do V1.0.9 usa:
  `setStreamAspect`, `shutdownSession`, `onRemoteShutdown` e `openReadme`.
- Empacotamento igual ao V1.0.6 que funciona:
  - nome do pacote: **`camcore-suite`** (atualiza o V1.0.6 normalmente);
  - `Conflicts` + `Replaces`: **`camcore-linux-client`** (remove o pacote
    quebrado antigo automaticamente);
  - Electron **45.6.1** / electron-builder **26.18.0**;
  - mesmo caminho de menu: `/usr/share/applications/camcore-suite.desktop`;
  - mesmo nome de ícone: `camcore-suite`;
  - `StartupWMClass=camcore-suite`, `StartupNotify=true`, `Terminal=false`;
  - pós-instalação robusta: `NoDisplay=false`, caches de menu/ícone,
    `v4l2loopback`, regra udev, grupo `video` e atalho `/usr/local/bin/camcore-suite`.
- O `after-remove.sh` agora **não apaga nada durante upgrade** (só em
  `remove`/`purge`), evitando sumiço de atalho ao atualizar do V1.0.6.

## Como instalar

> Se o pacote quebrado antigo ainda estiver instalado, o próprio `.deb` novo
> cuida dele (`Conflicts`/`Replaces`). Se preferir remover antes:
> ```bash
> sudo apt remove camcore-linux-client
> ```

Instalação recomendada (pelo `apt`, resolve dependências):

```bash
cd "/home/unity/Downloads/Camcore Suite/Camcore-Suite-V1.0.8-Project"
sudo apt install ./dist/Camcore-Suite-V1.0.9-amd64.deb
```

Ou use o atalho `dist/instalar.sh` (faz a remoção do pacote antigo, instala e
atualiza os caches do menu):

```bash
bash dist/instalar.sh
```

Se o menu não atualizar na hora:

```bash
sudo update-desktop-database /usr/share/applications
sudo gtk-update-icon-cache -f -t /usr/share/icons/hicolor
```

Depois procure por **"Camcore Suite V1.0.9"** no menu. Também pode abrir pelo
terminal:

```bash
camcore-suite
# ou
"/opt/Camcore Suite V1.0.9/camcore-suite" --no-sandbox
```

### AppImage

```bash
chmod +x dist/Camcore-Suite-V1.0.9-x86_64.AppImage
./dist/Camcore-Suite-V1.0.9-x86_64.AppImage
```

## Validação feita nesta correção

- `.deb` extraído e inspecionado:
  - `Package: camcore-suite`, `Version: 1.0.9`
  - `Conflicts: camcore-linux-client`, `Replaces: camcore-linux-client`
  - `Desktop Entry` válido (`desktop-file-validate` sem erros)
  - `Exec="/opt/Camcore Suite V1.0.9/camcore-suite" --no-sandbox --ozone-platform-hint=auto %U`
- Binário do `.deb` executado em Ubuntu 26.04 Wayland: abriu normalmente.
- AppImage executado: abriu normalmente.
- Teste com `HOME` e perfil (`--user-data-dir`) totalmente novos: abriu normalmente.
- Página carregada confirmada via DevTools:
  - título `Camcore Suite V1.0.9`
  - `file:///.../resources/app.asar/ui/index.html`
  - `window.electronAPI` presente
  - novos modais e botões presentes
  - câmera virtual detectada (`Pronta`)
- Asar contém `ui/index.html`, `ui/logo.png`, `main.js`, `preload.js` e `ws`.

## Causa do "instalei mas não abriu" (atalho local antigo)

Nesta máquina existia um atalho **do usuário** que tinha prioridade sobre o
atalho do sistema:

```
~/.local/share/applications/camcore-suite.desktop
```

Ele apontava para `/opt/Camcore Suite V1.0/camcore-suite`, caminho que não
existe mais. O GNOME usava esse atalho quebrado e ignorava o V1.0.9 instalado
em `/usr/share/applications/camcore-suite.desktop`.

Correção (sem sudo):

```bash
rm -f ~/.local/share/applications/camcore-suite.desktop
update-desktop-database ~/.local/share/applications
```

Depois procure por **"Camcore Suite V1.0.9"** no menu (ou faça logoff/login).

## Se ainda não abrir (diagnóstico rápido)

1. Rode pelo terminal para ver o erro real:
   ```bash
   "/opt/Camcore Suite V1.0.9/camcore-suite" --no-sandbox --ozone-platform-hint=auto
   ```
2. Confira o atalho instalado:
   ```bash
   grep -E '^(Name|Exec|Icon|StartupWMClass|NoDisplay|Terminal)=' /usr/share/applications/camcore-suite.desktop
   ```
3. Confira se o pacote certo está instalado:
   ```bash
   dpkg -l | grep -i camcore
   ```
   Deve aparecer `ii  camcore-suite  1.0.9  amd64`.
4. Feche e abra o menu de aplicativos, ou faça logoff/login da sessão gráfica.
5. Se o problema for Wayland/GPU, teste forçando X11:
   ```bash
   "/opt/Camcore Suite V1.0.9/camcore-suite" --no-sandbox --ozone-platform=x11
   ```

## Fonte do build

- Projeto: `linux-client/`
- Comando:
  ```bash
  cd linux-client
  npx electron-builder --linux deb AppImage --x64
  ```
- A versão original quebrada ficou preservada em
  `linux-client/backup-original-v1.0.9/`.
