# Camcore Suite V1.0

Transforme o seu celular Android em webcam e microfone para o Linux.

O celular atua como **servidor** (captura câmera + microfone e publica via WebSocket) e o
computador atua como **cliente** (recebe, exibe e reproduz o áudio). A conexão pode ser feita
por **USB**, **Wi‑Fi (descoberta automática)** ou **IP manual**, com reconexão automática.

## Pacotes prontos (`dist/`)

| Arquivo | Uso |
| --- | --- |
| `Camcore-Suite-1.0.0-installer.sh` | Instalador único para Debian/Ubuntu (embute o `.deb`, instala dependências e a câmera virtual). **Recomendado.** |
| `Camcore-Suite-1.0.0-amd64.deb` | Pacote Debian/Ubuntu x86_64. |
| `Camcore-Suite-1.0.0-x86_64.AppImage` | Executável portátil (não instala nada). |
| `Camcore-Suite-1.0.0.apk` | Aplicativo Android (servidor de câmera/áudio). |

Todos os pacotes correspondem à mesma versão da interface e do protocolo.

## Requisitos

### Linux
- Debian, Ubuntu ou derivado **x86_64** (testado em Ubuntu com Wayland e X11).
- `ffmpeg` (obrigatório para a câmera virtual), `adb` (para USB) e `v4l2loopback-dkms`
  (câmera virtual). O instalador `.sh` instala esses itens automaticamente.
- Para o AppImage: FUSE 2 (`libfuse2`) ou executar com `--appimage-extract-and-run`.

### Android
- Android **7.0 (API 24) ou superior**.
- Permissões de câmera e microfone.
- Para USB: depuração USB ativada e o computador autorizado no celular.

## Instalação no Linux

### Opção 1 — Instalador `.sh` (recomendado)

```bash
chmod +x Camcore-Suite-1.0.0-installer.sh
./Camcore-Suite-1.0.0-installer.sh
```

O instalador pede `sudo`, instala o `.deb`, garante `ffmpeg`/`adb`/`v4l2loopback-dkms`,
carrega a câmera virtual em `/dev/video10`, cria regras udev e adiciona o usuário ao grupo
`video`. Ao final, oferece abrir o aplicativo.

> Se o usuário foi adicionado ao grupo `video`, **saia e entre novamente na sessão** para que
> a câmera virtual funcione em todos os programas.

### Opção 2 — Pacote `.deb`

```bash
sudo apt install ./Camcore-Suite-1.0.0-amd64.deb
```

Ou:

```bash
sudo dpkg -i Camcore-Suite-1.0.0-amd64.deb
sudo apt-get -f install
```

O aplicativo é instalado em `/opt/Camcore Suite V1.0/` e aparece no menu do sistema como
**Camcore Suite V1.0**. Também há o atalho de terminal `camcore-suite`.

### Opção 3 — AppImage (portátil)

```bash
chmod +x Camcore-Suite-1.0.0-x86_64.AppImage
./Camcore-Suite-1.0.0-x86_64.AppImage
```

Se o sistema não tiver FUSE:

```bash
./Camcore-Suite-1.0.0-x86_64.AppImage --appimage-extract-and-run
```

O AppImage já inicia com `--no-sandbox`, necessário em distribuições que bloqueiam o sandbox
SUID do Chromium. O aviso de Vulkan no Wayland é inofensivo.

## Instalação no Android

1. Copie `Camcore-Suite-1.0.0.apk` para o celular (USB, download ou `adb install`).
2. Permita "instalar aplicativos de fontes desconhecidas" para o app usado na instalação.
   O APK é assinado em modo debug, próprio para instalação direta.
3. Instale e abra o **Camcore Suite V1.0**.
4. Conceda as permissões de **câmera** e **microfone**.
5. Mantenha o aplicativo aberto: ele exibe a pré‑visualização e o status do servidor.

Via ADB:

```bash
adb install -r Camcore-Suite-1.0.0.apk
```

## Como usar

1. Abra o aplicativo no Android e autorize câmera/microfone.
2. Abra o Camcore Suite no Linux (menu do sistema ou `camcore-suite`).
3. A conexão acontece sozinha:
   - **USB tem prioridade**: com o cabo conectado e a depuração USB autorizada, o Linux abre
     o app no celular, cria o encaminhamento `adb forward` e inicia o streaming. Se o cabo for
     desconectado, o app tenta reconectar automaticamente.
   - **Wi‑Fi**: celular e computador na **mesma rede**. O Android responde à descoberta UDP na
     porta `8766` e o Linux conecta na porta `8765`.
   - **IP manual**: informe o IPv4, IPv6 ou endereço `ws://` no campo de conexão direta
     (porta padrão `8765`) e clique em **Conectar**.
4. Ao conectar, a tela mostra o vídeo do celular, as estatísticas de vídeo/áudio e o modo
   usado (USB, WI‑FI ou IP).

### Controles da interface

- **Resolução** (480p, 540p, 720p, 1080p) e **FPS** (30, 60, 120).
- **Câmera** frontal/traseira, rotação `-90°`/`+90°`, **Auto**, **Flip H**, **Flip V**, **Ajustar**.
- **AF** (foco automático), **Vídeo** e **Áudio** (liga/desliga o envio).
- **Mudo** e volume da reprodução do áudio no Linux.
- **Câmera virtual**: envia o vídeo para `/dev/video10` (veja abaixo).
- **HUD**: estilo dos controles (ícones, ícones + título ou somente texto).
- **Desconectar**: encerra a sessão e impede a reconexão automática até uma nova conexão
  manual (útil para trocar de rede ou de celular).
- **Encerrar**: fecha o aplicativo.

### Câmera virtual (`/dev/video10`)

Com `v4l2loopback` carregado, o Linux envia os quadros recebidos para o `ffmpeg`, que publica
um fluxo MJPEG em `/dev/video10`. Selecione **Camcore Virtual Cam** no Zoom, Meet, OBS,
navegador, etc.

Verifique:

```bash
ls -l /dev/video10
v4l2-ctl --list-devices
```

Carregar manualmente, se necessário:

```bash
sudo modprobe v4l2loopback video_nr=10 card_label="Camcore Virtual Cam" exclusive_caps=1
```

## Portas e protocolo

| Porta | Protocolo | Função |
| --- | --- | --- |
| `8765` | TCP/WebSocket | Mídia e controle (Linux conecta; Android escuta) |
| `8766` | UDP | Descoberta automática na rede local |
| `18765+` | TCP local | Encaminhamento USB via `adb forward` (um por celular) |
| `8767` | HTTP local (Android) | Interface WebView em `127.0.0.1` (contexto seguro para `getUserMedia`) |

- Papéis: o Android conecta na WebView como `producer`; o Linux conecta como `consumer`.
- Mídia: JPEG (vídeo) e PCM16 mono 48 kHz (áudio), com prefixo de 1 byte
  (`1` = vídeo, `2` = áudio).
- Após a conexão, o servidor envia `server_hello` e notifica os consumidores quando o produtor
  entra ou sai.

Se houver firewall, libere TCP `8765` e UDP `8766` na rede local.

## Compilar a partir do código

### Linux (Electron)

Requisitos: Node.js 20+ e npm.

```bash
cd linux-electron
npm install
npm start                 # desenvolvimento
npm run build:linux       # gera AppImage + .deb em dist/
bash scripts/make-sh-installer.sh   # gera o instalador .sh
```

Saídas:

- `linux-electron/dist/Camcore-Suite-1.0.0-x86_64.AppImage`
- `linux-electron/dist/Camcore-Suite-1.0.0-amd64.deb`
- `linux-electron/dist/Camcore-Suite-1.0.0-installer.sh`

O `package.json` já define `--no-sandbox` e `--ozone-platform-hint=auto` nos executáveis e no
`.desktop`, além dos scripts de pós‑instalação/remoção do `.deb`.

### Android (Gradle nativo)

Requisitos: JDK **21**, Android SDK com **platform 35** e **build-tools 35.0.0**.

```bash
cd android-app/native-android
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export ANDROID_HOME=$HOME/Android/Sdk
./gradlew assembleDebug
```

APK gerado em:

```
android-app/native-android/app/build/outputs/apk/debug/app-debug.apk
```

O projeto usa `compileSdk`/`targetSdk` 35, `minSdk` 24, AGP 8.7.3 e Gradle 8.9. O servidor
WebSocket usa `org.java-websocket:Java-WebSocket:1.6.0`.

### Sincronizar a interface

A interface é compartilhada entre Linux e Android. Após editar `shared-ui/index.html`,
copie para os destinos usados pelos builds:

```bash
cp shared-ui/index.html linux-electron/ui/index.html
cp shared-ui/index.html android-app/native-android/app/src/main/assets/www/index.html
cp shared-ui/index.html android-app/www/index.html
cp shared-ui/index.html index.html
```

## Estrutura do projeto

```
.
├── dist/                        # Pacotes finais (.deb, .sh, AppImage, .apk)
├── shared-ui/index.html         # Fonte da interface Linux/Android
├── linux-electron/              # App Electron (cliente)
│   ├── main.js                  # Descoberta UDP, ADB, WebSocket, mídia e câmera virtual
│   ├── preload.js               # Bridge segura para a interface
│   ├── ui/index.html            # Cópia da interface usada no build
│   ├── build/                   # after-install.sh, after-remove.sh, ícones
│   └── scripts/                 # Gerador do instalador .sh
└── android-app/native-android/  # App Android (servidor)
    └── app/src/main/
        ├── java/com/camcore/suite/  # MainActivity, WebSocket, UDP, HTTP local
        ├── assets/www/index.html    # Interface embarcada na WebView
        └── AndroidManifest.xml
```

## Solução de problemas

**O aplicativo não abre ao clicar (erro de sandbox do Chromium).**
Os executáveis e o atalho `.desktop` já incluem `--no-sandbox`. Se estiver chamando o binário
diretamente, use:

```bash
"/opt/Camcore Suite V1.0/camcore-suite" --no-sandbox
```

**O Linux não encontra o Android por Wi‑Fi.**
Confirme que estão na mesma rede, que o app Android está aberto e que UDP `8766` e TCP `8765`
não estão bloqueados. Evite redes de convidados com isolamento entre clientes. Como alternativa,
use o IP manual.

**USB não conecta.**
Instale `adb`, ative a depuração USB e autorize o computador no celular. Verifique:

```bash
adb devices
```

O estado deve ser `device` (e não `unauthorized` ou `offline`). O app Linux abre o aplicativo
no celular automaticamente e cria o `adb forward`.

**Vídeo preto ou "Sem vídeo do celular".**
Verifique a permissão de câmera no Android, feche outros apps que usam a câmera e mantenha o
Camcore em primeiro plano durante a conexão. Em emuladores, use uma câmera virtual
(`-camera-back virtualscene`).

**Sem áudio.**
Confira o botão **Mudo**, o volume do sistema/PulseAudio e se o microfone foi autorizado no
Android. O áudio é reproduzido no Linux; o celular não deve estar em modo silencioso para a
captura do microfone.

**A câmera virtual não aparece.**
Instale `v4l2loopback-dkms`, carregue o módulo e confirme `/dev/video10`. Se o dispositivo
existir mas o app não tiver acesso, entre novamente na sessão após o usuário ser adicionado ao
grupo `video`, ou ajuste as permissões:

```bash
sudo chgrp video /dev/video10
sudo chmod 660 /dev/video10
```

**AppImage não executa.**
Dê permissão de execução (`chmod +x`) e, se faltar FUSE, use
`--appimage-extract-and-run`.

**Android recusa a instalação do APK.**
Permita instalação de fontes desconhecidas para o gerenciador de arquivos/navegador usado. O
APK é assinado em modo debug, o que é suficiente para instalação direta, mas não para publicação
na Play Store.

## Testes realizados

- **Celular real (POCO X5 Pro / Xiaomi 22101320G, Android 14)**: APK instalado, conexão USB
  automática, Wi‑Fi por descoberta e IP manual, câmera frontal/traseira, 720p/1080p, áudio
  ligado/desligado, desconexão manual persistente, reconexão e recuperação após `force-stop`.
- Câmera virtual validada no celular real: `/dev/video10` publicando vídeo 1080×1920 via
  `ffmpeg`; reprodução confirmada no PulseAudio.
- Descoberta UDP + WebSocket + JPEG + PCM também validados com Android simulado e com
  **emulador Android 35** (USB e Wi‑Fi).
- Streaming USB automático validado: o Linux abriu o app, criou `adb forward`, recebeu vídeo
  em 720p/1080p a ~18–24 fps e áudio PCM 48 kHz.
- Janela Electron, AppImage e pacote empacotado abrem visivelmente e renderizam o vídeo.
- Instalador `.sh` validado por extração do `.deb` embutido com SHA‑256 idêntico.
