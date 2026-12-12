#!/usr/bin/env bash
# Verifica a câmera virtual do Camcore e confirma que os frames estão ao vivo.
# Uso: bash tools/check-virtualcam.sh [dispositivo]   (padrão: /dev/video10)
set -u

DEV="${1:-/dev/video10}"
TMP="${TMPDIR:-/tmp}/camcore-vcam-check"
mkdir -p "$TMP"

echo "== Dispositivo =="
if [ ! -e "$DEV" ]; then
    echo "ERRO: $DEV não existe."
    echo "Carregue o módulo: sudo modprobe v4l2loopback video_nr=10 card_label=\"Camcore Virtual Cam\" exclusive_caps=1"
    exit 1
fi
ls -l "$DEV"

echo
echo "== Módulo =="
if lsmod | grep -q '^v4l2loopback'; then
    lsmod | grep '^v4l2loopback'
else
    echo "AVISO: v4l2loopback não está carregado."
fi

echo
echo "== Usuário =="
id -nG "$(id -un)"

echo
echo "== Formato publicado =="
if ! command -v ffprobe >/dev/null 2>&1; then
    echo "ERRO: ffprobe/ffmpeg não encontrados."
    exit 1
fi
FMT_OUT="$(ffprobe -v error -f v4l2 -i "$DEV" \
    -show_entries stream=codec_name,width,height,pix_fmt \
    -of default=noprint_wrappers=1 2>&1)"
if [ $? -ne 0 ]; then
    echo "$FMT_OUT"
    echo
    if printf '%s' "$FMT_OUT" | grep -qi 'Not a video capture device'; then
        echo "Nenhum produtor conectado. Com exclusive_caps=1 isso é normal:"
        echo "abra o Camcore Suite e conecte o celular para o /dev/video10 publicar vídeo."
    elif printf '%s' "$FMT_OUT" | grep -qi 'Permission denied'; then
        echo "Sem permissão para ler $DEV."
        echo "Entre novamente na sessão após ser adicionado ao grupo video:"
        echo "  sudo usermod -aG video \"$(id -un)\""
    fi
    exit 2
fi
printf '%s\n' "$FMT_OUT"

echo
echo "== Capturando dois frames (intervalo de 2 s) =="
if ! ffmpeg -hide_banner -loglevel error -f v4l2 -i "$DEV" -frames:v 1 -y "$TMP/a.jpg"; then
    echo "ERRO: não foi possível ler $DEV."
    exit 1
fi
sleep 2
if ! ffmpeg -hide_banner -loglevel error -f v4l2 -i "$DEV" -frames:v 1 -y "$TMP/b.jpg"; then
    echo "ERRO: não foi possível ler $DEV no segundo frame."
    exit 1
fi

python3 - "$TMP/a.jpg" "$TMP/b.jpg" <<'PY'
import sys
try:
    from PIL import Image, ImageChops, ImageStat
except ImportError:
    print("Pillow não instalado; compare manualmente:")
    print("  " + sys.argv[1])
    print("  " + sys.argv[2])
    raise SystemExit(0)

a = Image.open(sys.argv[1]).convert("RGB")
b = Image.open(sys.argv[2]).convert("RGB")
print(f"Frames: {a.size[0]}x{a.size[1]}  ({sys.argv[1]} / {sys.argv[2]})")

if a.size != b.size:
    print("ATENÇÃO: os frames têm tamanhos diferentes.")
    raise SystemExit(0)

diff = ImageChops.difference(a, b)
px = list(diff.getdata()) if hasattr(diff, "getdata") else list(diff.get_flattened_data())
total = len(px) or 1
changed = sum(1 for p in px if sum(p) > 30)
mean = sum(sum(p) for p in px) / total / 3

stat = ImageStat.Stat(b)
brightness = sum(stat.mean) / 3
print(f"Brilho médio do frame: {brightness:.1f}")
print(f"Pixels alterados entre os frames: {changed / total:.1%}")
print(f"Diferença média: {mean:.2f}")

if changed / total > 0.005 or mean > 0.2:
    print("RESULTADO: VIVO — a câmera virtual está publicando frames que mudam.")
else:
    print("RESULTADO: SEM MUDANÇA — verifique se o celular está transmitindo e se a câmera não está tampada.")
PY

echo
echo "Capturas mantidas em: $TMP/a.jpg e $TMP/b.jpg"
