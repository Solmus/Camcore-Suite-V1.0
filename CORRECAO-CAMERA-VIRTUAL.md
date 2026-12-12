# Câmera virtual — correção do "borrão em cima + metade congelada"

Data: 2026-12-10

## Sintoma

No OBS, a fonte V4L2 (`/dev/video10`) mostrava:

- a metade de cima borrada/embaralhada;
- a metade de baixo congelada (imagem antiga);
- sensação de imagem "tremida" e travando.

## Causa

O formato anunciado pelo `v4l2loopback` estava **1728x2304** (YU12,
`Size Image = 5.971.968` bytes), mas o celular enviava **1080x1920**
(`1080 × 1920 × 1,5 = 3.110.400` bytes).

O `v4l2loopback` **não permite trocar o formato enquanto alguém está lendo**
(o OBS com a fonte ativa). Quando a resolução do celular mudou com o OBS já
capturando, o `ffmpeg` continuou aceitando os quadros de 1080x1920 e escreveu
3.110.400 bytes em um buffer de 5.971.968 bytes:

- a parte de cima recebia o quadro novo;
- o restante ficava com o quadro antigo → borrão em cima e metade congelada.

O log do OBS confirmava:

```
Dequeued v4l2 buffer contains 3110400 bytes, but 5971968 were expected
```

## Correção no código (`linux-client/main.js`)

Em `ensureVirtualCam()`:

1. Lê o formato atual do device (`v4l2-ctl --get-fmt-video`).
2. Tenta fixar o formato no tamanho real do vídeo que chega do celular
   (`v4l2-ctl --set-fmt-video ...`).
3. Se o device estiver ocupado (OBS lendo), **não insiste**: adapta os quadros
   ao formato que o device já anuncia.
4. O filtro do `ffmpeg` agora sempre entrega exatamente o tamanho do formato
   do device, com `scale` + `pad` (mantém proporção, sem distorcer):

```
scale=W:H:force_original_aspect_ratio=decrease,
pad=W:H:(ow-iw)/2:(oh-ih)/2:color=black,
format=yuv420p
```

Assim, o número de bytes escritos sempre bate com o formato anunciado — não
existe mais quadro menor do que o buffer.

O pacote `.deb` passou a depender de `v4l-utils` (fornece o `v4l2-ctl`).

## Correção aplicada ao vivo nesta sessão

Sem reiniciar o OBS/Camcore:

1. fonte do OBS liberada (`device_id` vazio);
2. `ffmpeg` reiniciado → device renegociado para **1080x1920**;
3. fonte do OBS reativada.

Resultado: sem erros de tamanho de buffer, sem metade congelada; a imagem
inteira se atualiza entre quadros.

## Limitação restante: taxa de quadros

O celular em **1080p** está enviando ~**13–14 fps** (não 30). O gargalo é a
codificação JPEG no aparelho (`canvas.toBlob`), não o USB:

- RTT medido pelo ADB/WebSocket: ~4 ms;
- intervalo entre quadros: ~71 ms (p50);
- ~17 Mbit/s de JPEG.

No OBS a 60 fps isso aparece como movimento "tremido"/em saltos, porque cada
quadro do celular é repetido ~4 vezes.

Opções para suavizar (a decidir):

- usar **720p** no app (codifica bem mais rápido, tende a 25–30 fps);
- reduzir a qualidade JPEG em 1080p;
- migrar o transporte de vídeo para WebRTC (mudança maior).

> Importante: **não trocar a resolução no app enquanto o OBS estiver
> capturando** com o build antigo — isso reintroduz o defeito. Com o build
> novo isso deixa de ser problema.

## Build atualizado

Arquivos em `dist/`:

| Arquivo | SHA-256 |
|---|---|
| `Camcore-Suite-V1.0.9-amd64.deb` | `950fae42d7bc49ae7966d564967fee1c8d19931ef0c0cd7e2e94232e79368406` |
| `Camcore-Suite-V1.0.9-x86_64.AppImage` | `3004c43ba94ca99e869b484763ae2190a92729bf1aad1e02e59ce7f28cb2e6db` |

Instalar e **reabrir o Camcore** para o código novo valer:

```bash
sudo apt install ./dist/Camcore-Suite-V1.0.9-amd64.deb
```

O `OBS` não precisa ser reinstalado; a fonte V4L2 continua em
`/dev/video10`.
