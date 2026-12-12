# Camcore Client V1.10 — instaladores

Gerado em 2026-12-12. Pacote renomeado para **`camcore-client`**, com nomes de
arquivos `camcore_client_V1.10` para evitar colisão com as instalações antigas
(`camcore-suite` / `camcore-linux-client`) que deixavam resíduos no menu.

## Arquivos desta pasta

| Arquivo | Uso |
|---|---|
| `camcore_client_V1.10.deb` | Ubuntu, Debian, Linux Mint, Pop!_OS, Zorin |
| `camcore_client_V1.10.rpm` | Fedora, openSUSE, RHEL, Rocky, AlmaLinux |
| `camcore_client_V1.10.appimage` | Qualquer distro (executa sem instalar) |
| `camcore_client_V1.10.sh` | Instalador standalone (não precisa de .deb/.rpm/FUSE/internet) |
| `camcore_client_V1.10.png` / `.svg` | Ícone/logo do aplicativo |
| `SHA256SUMS` | Conferência de integridade |

O `.sh` já contém o AppImage embutido. Ele instala em
`/opt/Camcore Client V1.10`, cria o atalho do menu, instala o ícone em todos os
tamanhos, cria o comando `camcore-client` e limpa resíduos das versões antigas.

## Instalação recomendada

### Ubuntu / Debian (.deb)
```bash
sudo apt install ./camcore_client_V1.10.deb
```

### Fedora / openSUSE (.rpm)
```bash
sudo dnf install ./camcore_client_V1.10.rpm
# openSUSE: sudo zypper install ./camcore_client_V1.10.rpm
```

### Instalador standalone (.sh)
```bash
bash camcore_client_V1.10.sh
# ou
chmod +x camcore_client_V1.10.sh
./camcore_client_V1.10.sh
```
O instalador pede a senha do `sudo` automaticamente. Para desinstalar:
```bash
sudo bash camcore_client_V1.10.sh --uninstall
```

### AppImage (sem instalar)
```bash
chmod +x camcore_client_V1.10.appimage
./camcore_client_V1.10.appimage
```

## Abrir pelo menu

Depois de instalar, pesquise no menu por:

- `Camcore`
- `Camcore Client`
- `webcam`

O atalho usa:

```ini
Name=Camcore Client V1.10
Exec="/opt/Camcore Client V1.10/camcore-client" --no-sandbox --ozone-platform-hint=auto %U
Icon=camcore-client
StartupWMClass=camcore-client
NoDisplay=false
Terminal=false
```

O `--no-sandbox` é intencional: evita a falha de abertura causada pelo sandbox
do Chromium em sistemas nos quais o `chrome-sandbox` perdeu o setuid ou o
AppArmor bloqueia namespaces de usuário.

## Se o aplicativo não abrir

1. Teste pelo terminal (mostra a mensagem real de erro):
   ```bash
   camcore-client
   # ou
   "/opt/Camcore Client V1.10/camcore-client" --no-sandbox --ozone-platform-hint=auto
   ```
2. Confira o atalho:
   ```bash
   grep -E '^(Name|Exec|Icon|StartupWMClass|NoDisplay|Terminal)=' /usr/share/applications/camcore-client.desktop
   ```
3. Atualize os caches do menu/ícones:
   ```bash
   sudo update-desktop-database /usr/share/applications
   sudo gtk-update-icon-cache -f -t /usr/share/icons/hicolor
   ```
4. Faça logoff/login da sessão gráfica (o GNOME só recarrega alguns menus
   nesse momento).
5. Remova restos de versões antigas, se ainda existirem:
   ```bash
   sudo apt remove --purge camcore-suite camcore-linux-client
   sudo rm -rf "/opt/Camcore Suite V1.0.9" \
               /usr/share/applications/camcore-suite.desktop \
               /usr/local/bin/camcore-suite
   ```

## Câmera virtual

O pós-instalação configura o `v4l2loopback` em `/dev/video10` e adiciona os
usuários ao grupo `video`. Se o módulo não estiver instalado:

```bash
sudo apt install v4l2loopback-dkms v4l2loopback-utils
sudo modprobe v4l2loopback video_nr=10 card_label="Camcore Virtual Cam" exclusive_caps=1
```

Depois selecione **Camcore Camera** no OBS, Google Meet, Zoom ou Discord.

## Integridade

Confira com:
```bash
sha256sum -c SHA256SUMS
```
