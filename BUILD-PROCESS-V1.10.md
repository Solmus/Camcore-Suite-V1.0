# Camcore Client V1.10 — processo de build

Data: 2026-12-12

## O que mudou em relação ao V1.0.9

- Pacote renomeado para `camcore-client` (evita colisão com o pacote quebrado
  `camcore-linux-client` e com o antigo `camcore-suite`).
- Novos nomes de atalho/ícone: `camcore-client.desktop` e `camcore-client.png`.
- Instalação em `/opt/Camcore Client V1.10`.
- O pós-instalação remove resíduos de versões antigas:
  `/opt/Camcore Suite V1.0.9`, `camcore-suite.desktop`, `camcore-linux-client.desktop`,
  `/usr/local/bin/camcore-suite` e ícones antigos.
- Atalho do menu com `--no-sandbox` (abertura confiável), `StartupWMClass`,
  `NoDisplay=false`, `Terminal=false` e `Keywords` para busca no menu.
- Ícone/logo gerado em todos os tamanhos do hicolor (16 a 1024).
- Novos instaladores: `.deb`, `.rpm`, `.appimage` e `.sh` autocontido.

## Configuração

- `name`: `camcore-client`
- `version`: `1.10.0`
- `productName`: `Camcore Client V1.10`
- `executableName`: `camcore-client`
- `artifactName`: `camcore_client_V1.10.${ext}`
- Electron `45.6.1`, electron-builder `26.18.0`

## Comandos

```bash
cd linux-client
npx electron-builder --linux deb AppImage --x64
```

Para o RPM, o `rpmbuild` é necessário. Neste ambiente foi usado o `rpmbuild`
do Flatpak `org.flatpak.Builder` através de um wrapper:

```bash
mkdir -p ~/.cache/camcore-rpmwrap ~/.cache/camcore-rpm-tmp
cat > ~/.cache/camcore-rpmwrap/rpmbuild <<'EOF'
#!/bin/sh
exec flatpak run --command=rpmbuild org.flatpak.Builder "$@"
EOF
chmod +x ~/.cache/camcore-rpmwrap/rpmbuild

TMPDIR=$HOME/.cache/camcore-rpm-tmp \
PATH=$HOME/.cache/camcore-rpmwrap:$PATH \
npx electron-builder --linux rpm --x64
```

O instalador `.sh` é gerado com:

```bash
cp build/installer.sh.in dist/camcore_client_V1.10.sh
cat dist/camcore_client_V1.10.appimage >> dist/camcore_client_V1.10.sh
chmod 755 dist/camcore_client_V1.10.sh
```

## Saídas

- `linux-client/dist/camcore_client_V1.10.deb`
- `linux-client/dist/camcore_client_V1.10.rpm`
- `linux-client/dist/camcore_client_V1.10.appimage`
- `linux-client/dist/camcore_client_V1.10.sh`

Cópias para distribuição em `dist/V1.10/`, com `SHA256SUMS` e
`INSTALACAO-V1.10.md`.

## Validação executada

- AppImage extraído com `--appimage-extract` e binário executado por 15 s sem
  encerrar (abertura OK em Wayland/GNOME; apenas aviso não fatal de Vulkan).
- `.deb` extraído com `dpkg-deb -x`; binário executado a partir do caminho real
  de instalação com `--no-sandbox --ozone-platform-hint=auto`.
- `dpkg-deb -I` confirma `Package: camcore-client`, `Version: 1.10.0`,
  `Conflicts/Replaces: camcore-suite, camcore-linux-client`.
- `.rpm` inspecionado com `rpm -qip` / `rpm -qlp`; scripts de pós-instalação
  contêm a limpeza de resíduos e a criação do atalho.
- Payload do `.sh` conferido por SHA-256 e extraído com sucesso.
