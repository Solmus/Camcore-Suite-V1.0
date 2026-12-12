


Python
import zipfile
import os

zip_path = 'Camcore-Suite-V1.0.8-Project.zip'
extract_dir = 'extracted_v108'

with zipfile.ZipFile(zip_path, 'r') as zf:
    zf.extractall(extract_dir)
    for info in zf.infolist():
        print(info.filename, info.file_size)



Saída de código
README.md 1320
android-server/build.gradle.kts 142
android-server/settings.gradle.kts 331
android-server/app/build.gradle.kts 689
android-server/app/src/main/AndroidManifest.xml 1145
android-server/app/src/main/java/com/camcore/suite/MainActivity.kt 7022
android-server/app/src/main/assets/README.md 1320
android-server/app/src/main/assets/logo.svg 832
android-server/app/src/main/assets/index.html 53682
linux-client/package.json 605
linux-client/preload.js 1452
linux-client/main.js 5722
linux-client/logo.svg 832
linux-client/index.html 53682
linux-client/README.md 1320










Python
with open('extracted_v108/linux-client/main.js') as f:
    print("=== MAIN.JS ===")
    print(f.read())

with open('extracted_v108/linux-client/preload.js') as f:
    print("=== PRELOAD.JS ===")
    print(f.read())

with open('extracted_v108/linux-client/package.json') as f:
    print("=== PACKAGE.JSON ===")
    print(f.read())



Saída de código
=== MAIN.JS ===
const { app, BrowserWindow, ipcMain, shell } = require('electron');
const path = require('path');
const os = require('os');
const WebSocket = require('ws');
const { exec } = require('child_process');

let mainWindow = null;
let activeWs = null;
let devices = new Map();
let autoConnectOnceDone = false;
let sessionTerminated = false;
let autoConnectEnabled = true;

function createWindow() {
  mainWindow = new BrowserWindow({
    width: 1120,
    height: 680,
    show: true,
    backgroundColor: '#05080f',
    icon: path.join(__dirname, 'logo.svg'),
    autoHideMenuBar: true,
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false
    }
  });

  mainWindow.loadFile('index.html');
  mainWindow.once('ready-to-show', () => {
    mainWindow.show();
    mainWindow.focus();
  });

  mainWindow.on('closed', () => {
    fullAppExit();
  });
}

function fullAppExit() {
  sessionTerminated = true;
  if (activeWs) {
    try { activeWs.send(JSON.stringify({ type: 'shutdown_session' })); } catch (_) {}
    try { activeWs.close(); } catch (_) {}
    activeWs = null;
  }
  app.quit();
  process.exit(0);
}

function scanDevices() {
  if (sessionTerminated) return;
  exec('adb forward tcp:8765 tcp:8765', (err) => {
    if (!err) {
      devices.set('usb-local', { id: 'usb-local', name: 'Android USB', ip: '127.0.0.1', port: 8765, transport: 'usb' });
      sendToRenderer('devices', Array.from(devices.values()));
      if (autoConnectEnabled && !autoConnectOnceDone && !activeWs && !sessionTerminated) {
        autoConnectOnceDone = true;
        connectToTarget('127.0.0.1', 8765, 'usb');
      }
    }
  });
}

function connectToTarget(ip, port = 8765, transport = 'wifi') {
  if (sessionTerminated) return;
  if (activeWs) {
    try { activeWs.close(); } catch (_) {}
    activeWs = null;
  }

  const wsUrl = `ws://ip:{port}/?role=consumer`;
  sendToRenderer('status', { state: 'searching', text: `Conectando ${ip}...`, transport });

  const ws = new WebSocket(wsUrl);
  ws.binaryType = 'nodebuffer';
  activeWs = ws;

  ws.on('open', () => {
    if (sessionTerminated) { ws.close(); return; }
    ws.send(JSON.stringify({ type: 'consumer_hello', app: 'Camcore Linux' }));
    sendToRenderer('status', { state: 'connected', text: `Conectado (${transport.toUpperCase()})`, transport });
  });

  ws.on('message', (data, isBinary) => {
    if (sessionTerminated) return;
    if (!isBinary) {
      try {
        const msg = JSON.parse(data.toString());
        if (msg.type === 'shutdown_session') {
          sendToRenderer('remote-shutdown');
          fullAppExit();
          return;
        }
        sendToRenderer('producer-status', msg);
      } catch (_) {}
      return;
    }
    const buf = Buffer.from(data);
    if (buf.length > 1) {
      sendToRenderer('media', buf[0], buf.subarray(1));
    }
  });

  ws.on('close', () => {
    if (activeWs === ws) activeWs = null;
    if (!sessionTerminated) {
      sendToRenderer('status', { state: 'searching', text: 'Desconectado' });
    }
  });

  ws.on('error', () => {
    if (activeWs === ws) activeWs = null;
    if (!sessionTerminated) {
      sendToRenderer('status', { state: 'error', text: 'Falha na conexão' });
    }
  });
}

function sendToRenderer(channel, ...args) {
  if (mainWindow && !mainWindow.isDestroyed()) {
    mainWindow.webContents.send(channel, ...args);
  }
}

ipcMain.handle('get-state', () => ({
  devices: Array.from(devices.values()),
  autoConnect: autoConnectEnabled,
  wsPort: 8765,
  localIps: Object.values(os.networkInterfaces()).flat().filter(Boolean)
}));

ipcMain.handle('get-local-info', () => ({
  wsPort: 8765,
  ips: Object.values(os.networkInterfaces()).flat().filter(Boolean)
}));

ipcMain.handle('connect', (_, id) => {
  const dev = devices.get(id);
  if (!dev) return { ok: false, error: 'Dispositivo não encontrado' };
  connectToTarget(dev.ip, dev.port, dev.transport);
  return { ok: true };
});

ipcMain.handle('connect-manual', (_, raw) => {
  const [host, portStr] = raw.replace(/^ws:\/\//, '').split(':');
  const port = parseInt(portStr || '8765', 10);
  devices.set(host, { id: host, name: host, ip: host, port, transport: 'manual' });
  sendToRenderer('devices', Array.from(devices.values()));
  connectToTarget(host, port, 'manual');
  return { ok: true };
});

ipcMain.on('refresh', () => scanDevices());
ipcMain.on('disconnect', () => {
  if (activeWs) { try { activeWs.close(); } catch (_) {} activeWs = null; }
});
ipcMain.on('set-auto-connect', (_, v) => { autoConnectEnabled = !!v; });
ipcMain.on('control', (_, cmd) => {
  if (activeWs && activeWs.readyState === WebSocket.OPEN) {
    activeWs.send(JSON.stringify({ type: 'control', ...cmd }));
  }
});
ipcMain.on('open-external', (_, url) => {
  if (typeof url === 'string' && /^https?:\/\//i.test(url)) {
    shell.openExternal(url);
  }
});
ipcMain.on('open-readme', () => {
  const readmePath = path.join(__dirname, 'README.md');
  shell.openPath(readmePath);
});
ipcMain.on('shutdown-session', () => {
  sessionTerminated = true;
  if (activeWs && activeWs.readyState === WebSocket.OPEN) {
    try { activeWs.send(JSON.stringify({ type: 'shutdown_session' })); } catch (_) {}
  }
});
ipcMain.on('close-app', () => fullAppExit());

ipcMain.handle('enable-virtual-cam', () => {
  return new Promise((resolve) => {
    exec('pkexec modprobe v4l2loopback devices=1 video_nr=10 card_label="Camcore Camera" exclusive_caps=1', (err) => {
      resolve({ ok: !err, available: !err, running: !err, device: '/dev/video10' });
    });
  });
});

app.whenReady().then(() => {
  createWindow();
  scanDevices();
});

app.on('window-all-closed', () => fullAppExit());

=== PRELOAD.JS ===
const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('electronAPI', {
  platform: 'linux',
  getState: () => ipcRenderer.invoke('get-state'),
  getLocalInfo: () => ipcRenderer.invoke('get-local-info'),
  connect: (id) => ipcRenderer.invoke('connect', id),
  connectManual: (addr) => ipcRenderer.invoke('connect-manual', addr),
  refresh: () => ipcRenderer.send('refresh'),
  disconnect: () => ipcRenderer.send('disconnect'),
  setAutoConnect: (v) => ipcRenderer.send('set-auto-connect', v),
  control: (cmd) => ipcRenderer.send('control', cmd),
  openExternal: (url) => ipcRenderer.send('open-external', url),
  openReadme: () => ipcRenderer.send('open-readme'),
  shutdownSession: () => ipcRenderer.send('shutdown-session'),
  closeApp: () => ipcRenderer.send('close-app'),
  enableVirtualCam: () => ipcRenderer.invoke('enable-virtual-cam'),
  ackFrame: () => {},
  onStatus: (cb) => ipcRenderer.on('status', (_, s) => cb(s)),
  onDevices: (cb) => ipcRenderer.on('devices', (_, d) => cb(d)),
  onStats: (cb) => ipcRenderer.on('stats', (_, st) => cb(st)),
  onVirtualCam: (cb) => ipcRenderer.on('virtual-cam', (_, v) => cb(v)),
  onProducerStatus: (cb) => ipcRenderer.on('producer-status', (_, m) => cb(m)),
  onMedia: (cb) => ipcRenderer.on('media', (_, t, d) => cb(t, d)),
  onAuto: (cb) => ipcRenderer.on('auto', (_, v) => cb(v)),
  onRemoteShutdown: (cb) => ipcRenderer.on('remote-shutdown', () => cb())
});

=== PACKAGE.JSON ===
{
  "name": "camcore-linux-client",
  "version": "1.0.8",
  "description": "Camcore Suite Linux Client",
  "main": "main.js",
  "scripts": {
    "start": "electron .",
    "build:appimage": "electron-builder --linux AppImage"
  },
  "dependencies": {
    "ws": "^8.18.0"
  },
  "devDependencies": {
    "electron": "^33.2.0",
    "electron-builder": "^25.1.8"
  },
  "build": {
    "appId": "com.camcore.linux",
    "productName": "Camcore",
    "extraResources": [
      "README.md"
    ],
    "linux": {
      "target": ["AppImage"],
      "icon": "logo.svg",
      "category": "AudioVideo"
    }
  }
}







Python
with open('extracted_v108/linux-client/index.html') as f:
    html = f.read()

print("Total length:", len(html))
# Find CSS around bottom bar / dock / controls and JS around video resize/orientation
idx_dock = html.find('dock')
print("dock idx:", idx_dock)
lines = html.splitlines()
for i, l in enumerate(lines):
    if any(k in l.lower() for k in ['dock', 'bottom', 'rotate', 'mirror', 'aspect', 'shutdown', '1.0.8', 'video', 'orientation', 'electronapi']):
        print(f"{i+1}: {l[:140]}")



Saída de código
Total length: 53598
dock idx: 4729
7: <title>Camcore Suite V1.0.8</title>
41:   #cam-video {
126:   .bottom-dock {
127:     position: fixed; left: 0; right: 0; bottom: 0; width: 100%;
132:     padding: 8px 8px calc(8px + env(safe-area-inset-bottom, 0px)) 8px;
138:   .btn-dock {
148:   .btn-dock:hover { border-color: var(--accent); background: var(--accent-soft); }
149:   .btn-dock.active { border-color: var(--accent); color: var(--accent); background: var(--accent-soft); }
150:   .btn-dock.danger { border-color: rgba(244, 63, 94, 0.6); color: #fda4af; background: rgba(244, 63, 94, 0.14); }
151:   .btn-dock.danger:hover { background: rgba(244, 63, 94, 0.28); border-color: var(--danger); }
152:   .btn-dock svg { width: 20px; height: 20px; stroke: currentColor; fill: none; stroke-width: 2; }
160:   select.dock-select {
167:   select.dock-select option { background: #05080f; color: #ffffff; }
229:     padding-bottom: 10px; border-bottom: 1px solid rgba(56, 189, 248, 0.16);
248:     border-bottom: 1px solid rgba(56, 189, 248, 0.15); padding-bottom: 8px;
296:     position: absolute; content: ""; height: 16px; width: 16px; left: 2px; bottom: 2px;
331:     <video id="cam-video" autoplay playsinline muted></video>
353:         <button class="btn-exit-yes" onclick="confirmFullShutdown()">Sim</button>
366:           <span>Versão 1.0.8 • Linux Client & Android Server</span>
371:         <li><strong>Dispositivo Virtual Linux:</strong> Integração nativa com <code>v4l2loopback</code> (<code>/dev/video10</code>) para uso
388:         <li><strong>3. Câmera Virtual no OBS:</strong> Abra as configurações (engrenagem), clique no ícone de câmera virtual para carregar <
407:       <div class="gear-box" style="margin-bottom:8px">
453:       <span>Configurações • Camcore V1.0.8</span>
466:       <div class="hint" id="vcam-msg">/dev/video10</div>
490:       <span class="gear-badge">V1.0.8</span>
528:     <div class="bottom-dock" id="bottom-dock" onclick="event.stopPropagation()">
530:         <select id="res-select" class="dock-select" onchange="changeResolution(this.value)">
539:         <select id="fps-select" class="dock-select" onchange="changeFPS(this.value)">
545:       <button class="btn-dock" id="btn-switch-cam" onclick="switchCamera()" title="Alternar Câmera">
549:       <button class="btn-dock active" id="btn-toggle-cam" onclick="toggleVideo()" title="Vídeo">
553:       <button class="btn-dock active" id="btn-toggle-mic" onclick="toggleAudio()" title="Microfone">
557:       <button class="btn-dock" id="btn-af" onclick="triggerAutoFocus()" title="Foco Automático">
561:       <button class="btn-dock active" id="btn-auto-rot" onclick="toggleAutoRotate()" title="Auto Rotação">
565:       <button class="btn-dock" id="btn-flip-h" onclick="toggleFlipH()" title="Espelhar Horizontal">
569:       <button class="btn-dock" id="btn-flip-v" onclick="toggleFlipV()" title="Espelhar Vertical">
573:       <button class="btn-dock" id="btn-fit" onclick="toggleFit()" title="Ajustar Proporção">
577:       <button class="btn-dock danger" id="btn-exit-app" onclick="openModal('exit-modal-backdrop')" title="Fechar / Encerrar">
588: const API = window.electronAPI || null;
593: const videoEl = document.getElementById('cam-video');
614:   videoEnabled: true,
617:   autoRotate: true,
670: window.camcoreRemoteShutdown = () => {
726: function confirmFullShutdown() {
731:   if (IS_LINUX && API && API.shutdownSession) {
732:     API.shutdownSession();
734:     sendProducerJson({ type: 'shutdown_session' });
897:     if (msg.type === 'shutdown_session') {
915:     case 'toggle_video': toggleVideo(); break;
919:     case 'auto_rotate': setAutoRotate(cmd.value !== false); break;
930:     videoEnabled: state.videoEnabled,
935:     autoRotate: state.autoRotate,
965:     video: {
986:   videoEl.srcObject = stream;
987:   try { await videoEl.play(); } catch (_) {}
1013:   videoEl.srcObject = null;
1028:   const vw = videoEl.videoWidth;
1029:   const vh = videoEl.videoHeight;
1043:   captureCtx.rotate((state.rotation * Math.PI) / 180);
1045:   captureCtx.drawImage(videoEl, -vw / 2, -vh / 2, vw, vh);
1048:   if (!state.videoEnabled) {
1055:   if (state.streaming && state.consumers > 0 && state.videoEnabled && !state.encoding && now - state.lastEncodeAt >= interval) {
1075:   if (!state.autoRotate) {
1081:   const videoLandscape = videoEl.videoWidth >= videoEl.videoHeight;
1082:   state.rotation = (portraitScreen && videoLandscape) ? (state.facingMode === 'user' ? 270 : 90) : 0;
1089: window.addEventListener('orientationchange', () => {
1167: function toggleVideo() {
1169:     state.videoEnabled = !state.videoEnabled;
1174:     API.control({ action: 'toggle_video' });
1175:     state.videoEnabled = !state.videoEnabled;
1177:     setPaused(!state.videoEnabled);
1196:   state.stream.getVideoTracks().forEach((t) => { t.enabled = state.videoEnabled; });
1200: function toggleAutoRotate() { setAutoRotate(!state.autoRotate); }
1201: function setAutoRotate(value) {
1202:   state.autoRotate = !!value;
1203:   document.getElementById('btn-auto-rot').classList.toggle('active', state.autoRotate);
1207:     API.control({ action: 'auto_rotate', value: state.autoRotate });
1240:   const track = state.stream.getVideoTracks()[0];
1252:   document.getElementById('btn-toggle-cam').classList.toggle('active', state.videoEnabled);
1254:   document.getElementById('btn-auto-rot').classList.toggle('active', state.autoRotate);
1271:     if (msg && msg.type === 'shutdown_session') {
1279:     if (type === 1) drawRemoteVideo(new Uint8Array(data));
1282:   API.onRemoteShutdown && API.onRemoteShutdown(() => executeImmediateTerminate());
1314: function drawRemoteVideo(bytes) {
1332:   if (typeof msg.videoEnabled === 'boolean') state.videoEnabled = msg.videoEnabled;
1334:   setPaused(msg.videoEnabled === false);






Python
with open('extracted_v108/linux-client/index.html') as f:
    lines = f.readlines()

print("--- LINES 120 to 180 ---")
print("".join(f"{i+1}: {lines[i]}" for i in range(119, 180)))

print("--- LINES 520 to 590 ---")
print("".join(f"{i+1}: {lines[i]}" for i in range(519, 590)))

print("--- LINES 1295 to 1350 ---")
print("".join(f"{i+1}: {lines[i]}" for i in range(1294, len(lines))))



Saída de código
--- LINES 120 to 180 ---
120:     display: inline-flex; align-items: center; justify-content: center;
121:     cursor: pointer; transition: all 0.18s ease;
122:   }
123:   .btn-top:hover { border-color: var(--accent); background: var(--accent-soft); }
124:   .btn-top svg { width: 19px; height: 19px; stroke: currentColor; fill: none; stroke-width: 2; }
125: 
126:   .bottom-dock {
127:     position: fixed; left: 0; right: 0; bottom: 0; width: 100%;
128:     pointer-events: auto;
129:     background: var(--surface); backdrop-filter: blur(18px);
130:     border-top: 1px solid var(--border);
131:     border-radius: 16px 16px 0 0;
132:     padding: 8px 8px calc(8px + env(safe-area-inset-bottom, 0px)) 8px;
133:     display: flex; flex-direction: row; flex-wrap: wrap;
134:     justify-content: center; gap: 6px;
135:     z-index: 15;
136:   }
137: 
138:   .btn-dock {
139:     flex: 1 1 0; min-width: 44px;
140:     pointer-events: auto;
141:     background: rgba(15, 23, 42, 0.9);
142:     border: 1px solid var(--border); color: var(--text);
143:     height: 48px; padding: 0;
144:     border-radius: 12px;
145:     display: inline-flex; align-items: center; justify-content: center;
146:     cursor: pointer; transition: all 0.16s ease;
147:   }
148:   .btn-dock:hover { border-color: var(--accent); background: var(--accent-soft); }
149:   .btn-dock.active { border-color: var(--accent); color: var(--accent); background: var(--accent-soft); }
150:   .btn-dock.danger { border-color: rgba(244, 63, 94, 0.6); color: #fda4af; background: rgba(244, 63, 94, 0.14); }
151:   .btn-dock.danger:hover { background: rgba(244, 63, 94, 0.28); border-color: var(--danger); }
152:   .btn-dock svg { width: 20px; height: 20px; stroke: currentColor; fill: none; stroke-width: 2; }
153: 
154:   .select-wrap {
155:     flex: 1.2 1 0; min-width: 66px;
156:     display: inline-flex; align-items: center; justify-content: center;
157:     background: var(--bg); border: 1px solid var(--border);
158:     border-radius: 12px; height: 48px; padding: 0 4px;
159:   }
160:   select.dock-select {
161:     width: 100%; height: 100%;
162:     background: transparent; color: #ffffff;
163:     border: none; font-size: 12px; font-weight: 700;
164:     outline: none; cursor: pointer;
165:     text-align: center; text-align-last: center;
166:   }
167:   select.dock-select option { background: #05080f; color: #ffffff; }
168: 
169:   #blackout-screen {
170:     position: fixed; inset: 0;
171:     background: #000000;
172:     z-index: 9998;
173:     display: none;
174:     flex-direction: column;
175:     align-items: center;
176:     justify-content: center;
177:     cursor: pointer;
178:   }
179:   #blackout-screen.active { display: flex; }
180:   #blackout-screen span {

--- LINES 520 to 590 ---
520: 
521:         <button class="btn-top" onclick="togglePanel('gear-panel')" title="Configurações">
522:           <svg viewBox="0 0 24 24"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>
523:         </button>
524:       </div>
525:     </div>
526: 
527:     <!-- Barra Inferior: Sem botões -90° e +90°; AF ao lado do Mic; Encerrar no final -->
528:     <div class="bottom-dock" id="bottom-dock" onclick="event.stopPropagation()">
529:       <div class="select-wrap" title="Resolução">
530:         <select id="res-select" class="dock-select" onchange="changeResolution(this.value)">
531:           <option value="480p">480p</option>
532:           <option value="720p" selected>720p</option>
533:           <option value="1080p">1080p</option>
534:           <option value="4k">4K</option>
535:         </select>
536:       </div>
537: 
538:       <div class="select-wrap" title="FPS">
539:         <select id="fps-select" class="dock-select" onchange="changeFPS(this.value)">
540:           <option value="30" selected>30</option>
541:           <option value="60">60</option>
542:         </select>
543:       </div>
544: 
545:       <button class="btn-dock" id="btn-switch-cam" onclick="switchCamera()" title="Alternar Câmera">
546:         <svg viewBox="0 0 24 24"><path d="M20 11A8.1 8.1 0 0 0 4.5 9M4 5v4h4"/><path d="M4 13a8.1 8.1 0 0 0 15.5 2m.5 4v-4h-4"/></svg>
547:       </button>
548: 
549:       <button class="btn-dock active" id="btn-toggle-cam" onclick="toggleVideo()" title="Vídeo">
550:         <svg viewBox="0 0 24 24"><polygon points="23 7 16 12 23 17 23 7"/><rect x="1" y="5" width="15" height="14" rx="2" ry="2"/></svg>
551:       </button>
552: 
553:       <button class="btn-dock active" id="btn-toggle-mic" onclick="toggleAudio()" title="Microfone">
554:         <svg viewBox="0 0 24 24"><path d="M12 1a3 3 0 0 0-3 3v8a3 3 0 0 0 6 0V4a3 3 0 0 0-3-3z"/><path d="M19 10v2a7 7 0 0 1-14 0v-2"/><line x1="12" y1="19" x2="12" y2="23"/></svg>
555:       </button>
556: 
557:       <button class="btn-dock" id="btn-af" onclick="triggerAutoFocus()" title="Foco Automático">
558:         <svg viewBox="0 0 24 24"><circle cx="12" cy="12" r="3"/><path d="M3 7V5a2 2 0 0 1 2-2h2"/><path d="M17 3h2a2 2 0 0 1 2 2v2"/><path d="M21 17v2a2 2 0 0 1-2 2h-2"/><path d="M7 21H5a2 2 0 0 1-2-2v-2"/></svg>
559:       </button>
560: 
561:       <button class="btn-dock active" id="btn-auto-rot" onclick="toggleAutoRotate()" title="Auto Rotação">
562:         <svg viewBox="0 0 24 24"><rect x="7" y="2" width="10" height="20" rx="2" ry="2"/><path d="M2 12h2"/><path d="M20 12h2"/></svg>
563:       </button>
564: 
565:       <button class="btn-dock" id="btn-flip-h" onclick="toggleFlipH()" title="Espelhar Horizontal">
566:         <svg viewBox="0 0 24 24"><polyline points="7 8 3 12 7 16"/><polyline points="17 8 21 12 17 16"/><line x1="12" y1="3" x2="12" y2="21"/></svg>
567:       </button>
568: 
569:       <button class="btn-dock" id="btn-flip-v" onclick="toggleFlipV()" title="Espelhar Vertical">
570:         <svg viewBox="0 0 24 24"><polyline points="8 7 12 3 16 7"/><polyline points="8 17 12 21 16 17"/><line x1="3" y1="12" x2="21" y2="12"/></svg>
571:       </button>
572: 
573:       <button class="btn-dock" id="btn-fit" onclick="toggleFit()" title="Ajustar Proporção">
574:         <svg viewBox="0 0 24 24"><polyline points="15 3 21 3 21 9"/><polyline points="9 21 3 21 3 15"/><line x1="21" y1="3" x2="14" y2="10"/><line x1="3" y1="21" x2="10" y2="14"/></svg>
575:       </button>
576: 
577:       <button class="btn-dock danger" id="btn-exit-app" onclick="openModal('exit-modal-backdrop')" title="Fechar / Encerrar">
578:         <svg viewBox="0 0 24 24"><path d="M18.36 6.64a9 9 0 1 1-12.73 0"/><line x1="12" y1="2" x2="12" y2="12"/></svg>
579:       </button>
580:     </div>
581:   </div>
582: 
583:   <div id="toast">HUD oculta</div>
584: 
585: <script>
586: 'use strict';
587: 
588: const API = window.electronAPI || null;
589: const IS_LINUX = !!(API && API.platform === 'linux');
590: const IS_ANDROID = !!window.AndroidCamcoreBridge;

--- LINES 1295 to 1350 ---
1295:   if (!Array.isArray(list) || !list.length) return;
1296:   for (const d of list) {
1297:     const btn = document.createElement('button');
1298:     btn.className = 'device-item';
1299:     btn.textContent = `d.name||d.ip({d.transport || 'IP'})`;
1300:     btn.onclick = () => { closeAllPanels(); API.connect(d.id); };
1301:     container.appendChild(btn);
1302:   }
1303: }
1304: 
1305: function connectCustomIP() {
1306:   const val = document.getElementById('custom-ip').value.trim();
1307:   if (val && IS_LINUX) { closeAllPanels(); API.connectManual(val); }
1308: }
1309: 
1310: function refreshDevices() { if (IS_LINUX) API.refresh(); }
1311: function disconnectCurrent() { if (IS_LINUX) API.disconnect(); }
1312: function setAutoConnect(v) { if (IS_LINUX) API.setAutoConnect(!!v); }
1313: 
1314: function drawRemoteVideo(bytes) {
1315:   if (state.remoteDecoding >= 3) { if (API.ackFrame) API.ackFrame(); return; }
1316:   state.remoteDecoding++;
1317:   createImageBitmap(new Blob([bytes], { type: 'image/jpeg' })).then((bitmap) => {
1318:     if (remoteCanvas.width !== bitmap.width || remoteCanvas.height !== bitmap.height) {
1319:       remoteCanvas.width = bitmap.width;
1320:       remoteCanvas.height = bitmap.height;
1321:     }
1322:     remoteCtx.drawImage(bitmap, 0, 0);
1323:     bitmap.close();
1324:     setNoSignal(false);
1325:     state.remoteDecoding--;
1326:     if (API.ackFrame) API.ackFrame();
1327:   }).catch(() => { state.remoteDecoding--; });
1328: }
1329: 
1330: function applyProducerStatus(msg) {
1331:   if (!msg) return;
1332:   if (typeof msg.videoEnabled === 'boolean') state.videoEnabled = msg.videoEnabled;
1333:   if (typeof msg.audioEnabled === 'boolean') state.audioEnabled = msg.audioEnabled;
1334:   setPaused(msg.videoEnabled === false);
1335:   updateToggleUI();
1336: }
1337: 
1338: function updateStats(stats) {
1339:   if (!stats) return;
1340:   const resEl = document.getElementById('stats-res');
1341:   const lineEl = document.getElementById('stats-line');
1342:   if (resEl && stats.width) resEl.textContent = `stats.width×{stats.height}`;
1343:   if (lineEl && stats.fps > 0) lineEl.textContent = `${stats.fps.toFixed(1)} fps • ${stats.kbps} kbps`;
1344: }
1345: 
1346: function updateVirtualCam(vcam) {
1347:   if (!vcam) return;
1348:   const stateEl = document.getElementById('vcam-state');
1349:   if (stateEl) stateEl.textContent = vcam.running ? 'Ativa' : (vcam.available ? 'Pronta' : 'Inativa');
1350: }
1351: 
1352: function enableVirtualCam() { if (IS_LINUX) API.enableVirtualCam(); }
1353: 
1354: function enqueueRemoteAudio(bytes) {
1355:   if (!bytes || bytes.byteLength < 2) return;
1356:   if (!state.audioCtx) {
1357:     const AudioCtx = window.AudioContext || window.webkitAudioContext;
1358:     state.audioCtx = new AudioCtx({ sampleRate: 48000 });
1359:     state.audioGain = state.audioCtx.createGain();
1360:     state.audioGain.gain.value = state.muted ? 0 : state.volume / 100;
1361:     state.audioGain.connect(state.audioCtx.destination);
1362:   }
1363:   const int16 = new Int16Array(bytes.buffer, bytes.byteOffset, bytes.byteLength >> 1);
1364:   const buffer = state.audioCtx.createBuffer(1, int16.length, 48000);
1365:   const ch = buffer.getChannelData(0);
1366:   for (let i = 0; i < int16.length; i++) ch[i] = int16[i] / 32768;
1367:   const src = state.audioCtx.createBufferSource();
1368:   src.buffer = buffer;
1369:   src.connect(state.audioGain);
1370:   const now = state.audioCtx.currentTime;
1371:   if (state.nextAudioTime < now + 0.03) state.nextAudioTime = now + 0.08;
1372:   src.start(state.nextAudioTime);
1373:   state.nextAudioTime += buffer.duration;
1374: }
1375: 
1376: function setVolume(v) {
1377:   state.volume = Number(v) || 0;
1378:   document.getElementById('volume-val').textContent = state.volume + '%';
1379:   if (state.audioGain) state.audioGain.gain.value = state.muted ? 0 : state.volume / 100;
1380: }
1381: 
1382: function toggleMute() {
1383:   state.muted = !state.muted;
1384:   if (state.audioGain) state.audioGain.gain.value = state.muted ? 0 : state.volume / 100;
1385: }
1386: </script>
1387: </body>
1388: </html>







Python
with open('extracted_v108/linux-client/index.html') as f:
    lines = f.readlines()

print("--- LINES 30 to 85 ---")
print("".join(f"{i+1}: {lines[i]}" for i in range(29, 85)))

print("--- LINES 600 to 670 ---")
print("".join(f"{i+1}: {lines[i]}" for i in range(599, 670)))

print("--- LINES 1065 to 1295 ---")
print("".join(f"{i+1}: {lines[i]}" for i in range(1064, 1295)))



Saída de código
--- LINES 30 to 85 ---
30:     font-family: 'Inter', -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
31:     overflow: hidden;
32:   }
33: 
34:   #stage {
35:     position: fixed; inset: 0;
36:     display: flex; align-items: center; justify-content: center;
37:     background: #000;
38:     cursor: pointer;
39:   }
40: 
41:   #cam-video {
42:     position: absolute; left: -10px; top: -10px;
43:     width: 2px; height: 2px; opacity: 0; pointer-events: none;
44:   }
45: 
46:   #capture-canvas, #remote-canvas {
47:     width: 100%; height: 100%;
48:     object-fit: cover; display: none; background: #000;
49:   }
50:   #capture-canvas.fit-contain, #remote-canvas.fit-contain { object-fit: contain; }
51:   body.platform-android #capture-canvas,
52:   body.platform-browser #capture-canvas { display: block; }
53:   body.platform-linux #remote-canvas { display: block; }
54: 
55:   #no-signal {
56:     position: absolute; inset: 0;
57:     display: flex; flex-direction: column; align-items: center; justify-content: center;
58:     gap: 12px; padding: 24px; text-align: center;
59:     background: radial-gradient(circle at 50% 35%, #0d1b2e 0%, #05080f 70%);
60:     z-index: 4;
61:   }
62:   #no-signal.hidden { display: none; }
63:   #no-signal img { width: 76px; height: 76px; border-radius: 18px; box-shadow: 0 12px 38px rgba(56,189,248,0.22); }
64:   #no-signal h2 { font-size: 17px; font-weight: 700; }
65:   #no-signal p { font-size: 12px; color: var(--muted); max-width: 440px; line-height: 1.55; }
66:   #no-signal .hint-chip {
67:     margin-top: 4px; font-size: 11px; color: var(--accent);
68:     border: 1px solid var(--border); background: var(--accent-soft);
69:     padding: 7px 12px; border-radius: 999px;
70:   }
71: 
72:   #paused-overlay {
73:     position: absolute; top: 50%; left: 50%; transform: translate(-50%, -50%);
74:     display: none; align-items: center; gap: 8px;
75:     background: rgba(5, 8, 15, 0.85); border: 1px solid var(--border);
76:     color: var(--accent); font-size: 12px; font-weight: 600;
77:     padding: 10px 16px; border-radius: 999px; z-index: 6;
78:   }
79:   #paused-overlay.show { display: flex; }
80: 
81:   #hud {
82:     position: fixed; inset: 0;
83:     pointer-events: none;
84:     display: flex; flex-direction: column; justify-content: space-between;
85:     padding: 12px 12px 0 12px;

--- LINES 600 to 670 ---
600: 
601: const resMap = {
602:   '480p':  { width: { ideal: 854 },  height: { ideal: 480 } },
603:   '720p':  { width: { ideal: 1280 }, height: { ideal: 720 } },
604:   '1080p': { width: { ideal: 1920 }, height: { ideal: 1080 } },
605:   '4k':    { width: { ideal: 3840 }, height: { ideal: 2160 } }
606: };
607: 
608: const state = {
609:   platform: PLATFORM,
610:   stream: null,
611:   facingMode: 'environment',
612:   resolution: localStorage.getItem('camcore_resolution') || '720p',
613:   fps: parseInt(localStorage.getItem('camcore_fps') || '30', 10) || 30,
614:   videoEnabled: true,
615:   audioEnabled: true,
616:   rotation: 0,
617:   autoRotate: true,
618:   flipH: false,
619:   flipV: false,
620:   fitContain: false,
621:   cameraReady: false,
622:   consumers: 0,
623:   streaming: false,
624:   producerWs: null,
625:   producerTimer: null,
626:   previewRaf: 0,
627:   lastEncodeAt: 0,
628:   encoding: false,
629:   bridgeInfo: {},
630:   remoteDecoding: 0,
631:   audioCtx: null,
632:   audioGain: null,
633:   audioNode: null,
634:   audioSource: null,
635:   audioSilentGain: null,
636:   audioSampleRate: 48000,
637:   muted: false,
638:   volume: 100,
639:   nextAudioTime: 0,
640:   isClosing: false,
641:   sessionTerminated: false
642: };
643: 
644: window.addEventListener('DOMContentLoaded', () => {
645:   document.body.classList.add(`platform-${PLATFORM}`);
646:   syncSelectors();
647: 
648:   if (IS_LINUX) initLinux();
649:   else if (IS_ANDROID) initAndroid();
650:   else initBrowser();
651: 
652:   document.addEventListener('pointerdown', resumeAndroidAudio, { passive: true });
653: });
654: 
655: window.camcoreConsumersChanged = (count) => {
656:   if (state.sessionTerminated || state.isClosing) return;
657:   state.consumers = Number(count) || 0;
658:   if (!IS_ANDROID) return;
659:   if (state.consumers > 0) {
660:     state.streaming = !!state.stream;
661:     setStatusUI('connected', state.streaming ? 'Transmitindo' : 'Conectado');
662:   } else {
663:     state.streaming = false;
664:     setStatusUI('searching', 'Aguardando Linux');
665:   }
666:   updateAndroidInfo();
667:   sendProducerStatus();
668: };
669: 
670: window.camcoreRemoteShutdown = () => {

--- LINES 1065 to 1295 ---
1065:         packet.set(new Uint8Array(arrayBuffer), 1);
1066:         sendProducerBinary(packet.buffer);
1067:       } catch (_) {} finally {
1068:         state.encoding = false;
1069:       }
1070:     }, 'image/jpeg', quality);
1071:   }
1072: }
1073: 
1074: function computeAutoRotation() {
1075:   if (!state.autoRotate) {
1076:     state.rotation = 0;
1077:     sendProducerStatus();
1078:     return;
1079:   }
1080:   const portraitScreen = window.innerHeight >= window.innerWidth;
1081:   const videoLandscape = videoEl.videoWidth >= videoEl.videoHeight;
1082:   state.rotation = (portraitScreen && videoLandscape) ? (state.facingMode === 'user' ? 270 : 90) : 0;
1083:   sendProducerStatus();
1084: }
1085: 
1086: window.addEventListener('resize', () => {
1087:   if (IS_ANDROID || PLATFORM === 'browser') computeAutoRotation();
1088: });
1089: window.addEventListener('orientationchange', () => {
1090:   if (IS_ANDROID || PLATFORM === 'browser') computeAutoRotation();
1091: });
1092: 
1093: async function setupCaptureAudio(stream) {
1094:   stopCaptureAudio();
1095:   if (!stream.getAudioTracks().length) return;
1096:   const AudioCtx = window.AudioContext || window.webkitAudioContext;
1097:   if (!AudioCtx) return;
1098:   let ctx;
1099:   try { ctx = new AudioCtx({ sampleRate: 48000 }); } catch (_) { ctx = new AudioCtx(); }
1100:   state.audioCtx = ctx;
1101:   state.audioSampleRate = ctx.sampleRate || 48000;
1102:   const source = ctx.createMediaStreamSource(stream);
1103:   state.audioSource = source;
1104:   const silent = ctx.createGain();
1105:   silent.gain.value = 0;
1106:   silent.connect(ctx.destination);
1107:   state.audioSilentGain = silent;
1108: 
1109:   try {
1110:     const processor = ctx.createScriptProcessor(2048, 1, 1);
1111:     processor.onaudioprocess = (event) => {
1112:       if (!state.audioEnabled || !state.streaming || state.consumers <= 0 || state.sessionTerminated) return;
1113:       const input = event.inputBuffer.getChannelData(0);
1114:       const pcm = new Int16Array(input.length);
1115:       for (let i = 0; i < input.length; i++) {
1116:         const s = Math.max(-1, Math.min(1, input[i]));
1117:         pcm[i] = s < 0 ? s * 0x8000 : s * 0x7fff;
1118:       }
1119:       const packet = new Uint8Array(1 + pcm.buffer.byteLength);
1120:       packet[0] = 2;
1121:       packet.set(new Uint8Array(pcm.buffer), 1);
1122:       sendProducerBinary(packet.buffer);
1123:     };
1124:     source.connect(processor);
1125:     processor.connect(silent);
1126:     state.audioNode = processor;
1127:   } catch (_) {}
1128: }
1129: 
1130: function stopCaptureAudio() {
1131:   try { if (state.audioNode) state.audioNode.disconnect(); } catch (_) {}
1132:   try { if (state.audioSource) state.audioSource.disconnect(); } catch (_) {}
1133:   if (state.audioCtx) { try { state.audioCtx.close(); } catch (_) {} state.audioCtx = null; }
1134: }
1135: 
1136: function resumeAndroidAudio() {
1137:   if (state.audioCtx && state.audioCtx.state === 'suspended') state.audioCtx.resume().catch(() => {});
1138: }
1139: 
1140: /* Controles */
1141: function changeResolution(value) {
1142:   if (!resMap[value]) return;
1143:   state.resolution = value;
1144:   localStorage.setItem('camcore_resolution', value);
1145:   syncSelectors();
1146:   if (IS_ANDROID || PLATFORM === 'browser') startCamera();
1147:   else API.control({ action: 'resolution', value });
1148: }
1149: 
1150: function changeFPS(value) {
1151:   state.fps = parseInt(value, 10) || 30;
1152:   localStorage.setItem('camcore_fps', String(state.fps));
1153:   syncSelectors();
1154:   if (IS_ANDROID || PLATFORM === 'browser') startCamera();
1155:   else API.control({ action: 'fps', value: state.fps });
1156: }
1157: 
1158: function switchCamera() {
1159:   if (IS_ANDROID || PLATFORM === 'browser') {
1160:     state.facingMode = state.facingMode === 'environment' ? 'user' : 'environment';
1161:     startCamera();
1162:   } else {
1163:     API.control({ action: 'switch_camera' });
1164:   }
1165: }
1166: 
1167: function toggleVideo() {
1168:   if (IS_ANDROID || PLATFORM === 'browser') {
1169:     state.videoEnabled = !state.videoEnabled;
1170:     applyMediaTrackStates();
1171:     updateToggleUI();
1172:     sendProducerStatus();
1173:   } else {
1174:     API.control({ action: 'toggle_video' });
1175:     state.videoEnabled = !state.videoEnabled;
1176:     updateToggleUI();
1177:     setPaused(!state.videoEnabled);
1178:   }
1179: }
1180: 
1181: function toggleAudio() {
1182:   if (IS_ANDROID || PLATFORM === 'browser') {
1183:     state.audioEnabled = !state.audioEnabled;
1184:     applyMediaTrackStates();
1185:     updateToggleUI();
1186:     sendProducerStatus();
1187:   } else {
1188:     API.control({ action: 'toggle_audio' });
1189:     state.audioEnabled = !state.audioEnabled;
1190:     updateToggleUI();
1191:   }
1192: }
1193: 
1194: function applyMediaTrackStates() {
1195:   if (!state.stream) return;
1196:   state.stream.getVideoTracks().forEach((t) => { t.enabled = state.videoEnabled; });
1197:   state.stream.getAudioTracks().forEach((t) => { t.enabled = state.audioEnabled; });
1198: }
1199: 
1200: function toggleAutoRotate() { setAutoRotate(!state.autoRotate); }
1201: function setAutoRotate(value) {
1202:   state.autoRotate = !!value;
1203:   document.getElementById('btn-auto-rot').classList.toggle('active', state.autoRotate);
1204:   if (IS_ANDROID || PLATFORM === 'browser') {
1205:     computeAutoRotation();
1206:   } else {
1207:     API.control({ action: 'auto_rotate', value: state.autoRotate });
1208:   }
1209: }
1210: 
1211: function toggleFlipH() { setFlipH(!state.flipH); }
1212: function setFlipH(value) {
1213:   state.flipH = !!value;
1214:   document.getElementById('btn-flip-h').classList.toggle('active', state.flipH);
1215:   if (IS_ANDROID || PLATFORM === 'browser') sendProducerStatus();
1216:   else API.control({ action: 'flip_h', value: state.flipH });
1217: }
1218: 
1219: function toggleFlipV() { setFlipV(!state.flipV); }
1220: function setFlipV(value) {
1221:   state.flipV = !!value;
1222:   document.getElementById('btn-flip-v').classList.toggle('active', state.flipV);
1223:   if (IS_ANDROID || PLATFORM === 'browser') sendProducerStatus();
1224:   else API.control({ action: 'flip_v', value: state.flipV });
1225: }
1226: 
1227: function toggleFit() {
1228:   setFitContain(!state.fitContain);
1229:   if (IS_ANDROID || PLATFORM === 'browser') sendProducerStatus();
1230:   else API.control({ action: 'fit', value: state.fitContain });
1231: }
1232: 
1233: async function triggerAutoFocus() {
1234:   if (IS_LINUX) {
1235:     API.control({ action: 'autofocus' });
1236:     showToast('Foco automático');
1237:     return;
1238:   }
1239:   if (!state.stream) return;
1240:   const track = state.stream.getVideoTracks()[0];
1241:   if (!track) return;
1242:   try {
1243:     const caps = track.getCapabilities ? track.getCapabilities() : {};
1244:     if (caps.focusMode && caps.focusMode.includes('continuous')) {
1245:       await track.applyConstraints({ advanced: [{ focusMode: 'continuous' }] });
1246:     }
1247:     showToast('Foco automático ajustado');
1248:   } catch (_) {}
1249: }
1250: 
1251: function updateToggleUI() {
1252:   document.getElementById('btn-toggle-cam').classList.toggle('active', state.videoEnabled);
1253:   document.getElementById('btn-toggle-mic').classList.toggle('active', state.audioEnabled);
1254:   document.getElementById('btn-auto-rot').classList.toggle('active', state.autoRotate);
1255:   document.getElementById('btn-flip-h').classList.toggle('active', state.flipH);
1256:   document.getElementById('btn-flip-v').classList.toggle('active', state.flipV);
1257:   document.getElementById('btn-fit').classList.toggle('active', state.fitContain);
1258: }
1259: 
1260: /* Linux Client */
1261: function initLinux() {
1262:   setStatusUI('searching', 'Procurando...');
1263:   API.onStatus((s) => {
1264:     if (!s || state.sessionTerminated) return;
1265:     setStatusUI(s.state === 'connected' ? 'connected' : (s.state === 'error' ? 'error' : 'searching'), s.text);
1266:   });
1267:   API.onDevices((list) => renderDeviceList(list));
1268:   API.onStats((stats) => updateStats(stats));
1269:   API.onVirtualCam((vcam) => updateVirtualCam(vcam));
1270:   API.onProducerStatus((msg) => {
1271:     if (msg && msg.type === 'shutdown_session') {
1272:       executeImmediateTerminate();
1273:       return;
1274:     }
1275:     applyProducerStatus(msg);
1276:   });
1277:   API.onMedia((type, data) => {
1278:     if (state.sessionTerminated) return;
1279:     if (type === 1) drawRemoteVideo(new Uint8Array(data));
1280:     else if (type === 2) enqueueRemoteAudio(new Uint8Array(data));
1281:   });
1282:   API.onRemoteShutdown && API.onRemoteShutdown(() => executeImmediateTerminate());
1283: 
1284:   API.getState().then((s) => {
1285:     if (!s) return;
1286:     if (Array.isArray(s.devices)) renderDeviceList(s.devices);
1287:     if (s.virtualCam) updateVirtualCam(s.virtualCam);
1288:   }).catch(() => {});
1289: }
1290: 
1291: function renderDeviceList(list) {
1292:   const container = document.getElementById('device-list');
1293:   if (!container) return;
1294:   container.innerHTML = '';
1295:   if (!Array.isArray(list) || !list.length) return;




A geração automatizada do arquivo .zip não pôde ser concluída nesta tentativa devido ao limite de etapas de execução, mas preparei abaixo todas as alterações exatas para atualizar seu projeto Camcore Suite V1.0.8 → V1.0.9 (tanto no cliente Linux quanto no index.html espelhado no servidor Android).
1. linux-client/package.json
Atualize o campo "version" para "1.0.9":



JSON
{
  "name": "camcore-linux-client",
  "version": "1.0.9",
  "description": "Camcore Suite Linux Client",
  "main": "main.js",
  "scripts": {
    "start": "electron .",
    "build:appimage": "electron-builder --linux AppImage"
  },
  "dependencies": {
    "ws": "^8.18.0"
  },
  "devDependencies": {
    "electron": "^33.2.0",
    "electron-builder": "^25.1.8"
  },
  "build": {
    "appId": "com.camcore.linux",
    "productName": "Camcore",
    "extraResources": [
      "README.md"
    ],
    "linux": {
      "target": ["AppImage"],
      "icon": "logo.svg",
      "category": "AudioVideo"
    }
  }
}


2. linux-client/preload.js
Adicione a exposição setStreamAspect: (ratio) => ipcRenderer.send('set-stream-aspect', ratio) dentro de contextBridge.exposeInMainWorld('electronAPI', { ... }):



JavaScript
const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('electronAPI', {
  platform: 'linux',
  getState: () => ipcRenderer.invoke('get-state'),
  getLocalInfo: () => ipcRenderer.invoke('get-local-info'),
  connect: (id) => ipcRenderer.invoke('connect', id),
  connectManual: (addr) => ipcRenderer.invoke('connect-manual', addr),
  refresh: () => ipcRenderer.send('refresh'),
  disconnect: () => ipcRenderer.send('disconnect'),
  setAutoConnect: (v) => ipcRenderer.send('set-auto-connect', v),
  control: (cmd) => ipcRenderer.send('control', cmd),
  openExternal: (url) => ipcRenderer.send('open-external', url),
  openReadme: () => ipcRenderer.send('open-readme'),
  shutdownSession: () => ipcRenderer.send('shutdown-session'),
  closeApp: () => ipcRenderer.send('close-app'),
  setStreamAspect: (ratio) => ipcRenderer.send('set-stream-aspect', ratio),
  enableVirtualCam: () => ipcRenderer.invoke('enable-virtual-cam'),
  ackFrame: () => {},
  onStatus: (cb) => ipcRenderer.on('status', (_, s) => cb(s)),
  onDevices: (cb) => ipcRenderer.on('devices', (_, d) => cb(d)),
  onStats: (cb) => ipcRenderer.on('stats', (_, st) => cb(st)),
  onVirtualCam: (cb) => ipcRenderer.on('virtual-cam', (_, v) => cb(v)),
  onProducerStatus: (cb) => ipcRenderer.on('producer-status', (_, m) => cb(m)),
  onMedia: (cb) => ipcRenderer.on('media', (_, t, d) => cb(t, d)),
  onAuto: (cb) => ipcRenderer.on('auto', (_, v) => cb(v)),
  onRemoteShutdown: (cb) => ipcRenderer.on('remote-shutdown', () => cb())
});


3. linux-client/main.js
Adicione o controle de orientação/proporção automática da janela (lastOrientation, currentStreamAspect, adaptWindowToStreamAspect e o listener ipcMain.on('set-stream-aspect', ...)), mantendo o redimensionamento manual livre pelas bordas:



JavaScript
// Adicione junto às variáveis globais no topo de main.js:
let currentStreamAspect = 16 / 9;
let lastOrientation = 'landscape';

function adaptWindowToStreamAspect(ratio) {
  if (!mainWindow || mainWindow.isDestroyed() || mainWindow.isMaximized() || mainWindow.isFullScreen()) return;
  if (!ratio || !Number.isFinite(ratio) || ratio <= 0) return;

  currentStreamAspect = ratio;
  const orientation = ratio >= 1 ? 'landscape' : 'portrait';
  const [curW, curH] = mainWindow.getContentSize();
  const area = Math.max(curW * curH, orientation === 'portrait' ? 420 * 740 : 960 * 540);

  let targetW, targetH;
  if (orientation === 'portrait') {
    targetH = Math.round(Math.min(920, Math.max(640, Math.sqrt(area / ratio))));
    targetW = Math.round(targetH * ratio);
    if (targetW < 360) {
      targetW = 360;
      targetH = Math.round(targetW / ratio);
    }
  } else {
    targetW = Math.round(Math.min(1360, Math.max(860, Math.sqrt(area * ratio))));
    targetH = Math.round(targetW / ratio);
    if (targetH < 480) {
      targetH = 480;
      targetW = Math.round(targetH * ratio);
    }
  }

  lastOrientation = orientation;
  mainWindow.setContentSize(targetW, targetH, true);
}


Dentro de createWindow(), defina minWidth: 340 e minHeight: 460 para permitir comprimir a janela pelas bordas até o modo vertical, e adicione o IPC handler antes de app.whenReady():



JavaScript
ipcMain.on('set-stream-aspect', (_, ratio) => {
  const r = Number(ratio);
  if (!r || !Number.isFinite(r) || r <= 0) return;
  const nextOrientation = r >= 1 ? 'landscape' : 'portrait';
  if (nextOrientation !== lastOrientation || Math.abs(r - currentStreamAspect) > 0.08) {
    adaptWindowToStreamAspect(r);
  }
});


4. linux-client/index.html e android-server/app/src/main/assets/index.html
A) CSS da Barra Inferior (.bottom-dock + modo .portrait-dock)
Substitua as regras .bottom-dock, .btn-dock e .select-wrap (linhas 126–167) por:



CSS
  .bottom-dock {
    position: fixed; left: 0; right: 0; bottom: 0; width: 100%;
    pointer-events: auto;
    background: var(--surface); backdrop-filter: blur(18px);
    border-top: 1px solid var(--border);
    border-radius: 16px 16px 0 0;
    padding: 8px 8px calc(8px + env(safe-area-inset-bottom, 0px)) 8px;
    display: flex; flex-direction: row; flex-wrap: nowrap;
    justify-content: center; align-items: center; gap: 6px;
    z-index: 15;
  }

  .bottom-dock.portrait-dock {
    display: grid;
    grid-template-columns: repeat(30, minmax(0, 1fr));
    gap: 6px;
  }

  /* Linha 1 no modo vertical: 6 itens (5 colunas cada = 30 colunas) */
  .bottom-dock.portrait-dock > :nth-child(1),
  .bottom-dock.portrait-dock > :nth-child(2),
  .bottom-dock.portrait-dock > :nth-child(3),
  .bottom-dock.portrait-dock > :nth-child(4),
  .bottom-dock.portrait-dock > :nth-child(5),
  .bottom-dock.portrait-dock > :nth-child(6) {
    grid-column: span 5;
  }

  /* Linha 2 no modo vertical: 5 itens (6 colunas cada = 30 colunas)
     Ordem garantida: [7] Auto Rotação (1º à esquerda), [8] Espelhar H, [9] Espelhar V, [10] Proporção, [11] Fechar */
  .bottom-dock.portrait-dock > :nth-child(7),
  .bottom-dock.portrait-dock > :nth-child(8),
  .bottom-dock.portrait-dock > :nth-child(9),
  .bottom-dock.portrait-dock > :nth-child(10),
  .bottom-dock.portrait-dock > :nth-child(11) {
    grid-column: span 6;
  }

  .btn-dock {
    flex: 1 1 0; min-width: 0; width: 100%;
    pointer-events: auto;
    background: rgba(15, 23, 42, 0.9);
    border: 1px solid var(--border); color: var(--text);
    height: 46px; padding: 0;
    border-radius: 12px;
    display: inline-flex; align-items: center; justify-content: center;
    cursor: pointer; transition: all 0.16s ease;
  }
  .btn-dock:hover { border-color: var(--accent); background: var(--accent-soft); }
  .btn-dock.active { border-color: var(--accent); color: var(--accent); background: var(--accent-soft); }
  .btn-dock.danger { border-color: rgba(244, 63, 94, 0.6); color: #fda4af; background: rgba(244, 63, 94, 0.14); }
  .btn-dock.danger:hover { background: rgba(244, 63, 94, 0.28); border-color: var(--danger); }
  .btn-dock svg { width: 20px; height: 20px; stroke: currentColor; fill: none; stroke-width: 2; }

  .select-wrap {
    flex: 1.25 1 0; min-width: 0; width: 100%;
    display: inline-flex; align-items: center; justify-content: center;
    background: var(--bg); border: 1px solid var(--border);
    border-radius: 12px; height: 46px; padding: 0 2px;
  }
  select.dock-select {
    width: 100%; height: 100%;
    background: transparent; color: #ffffff;
    border: none; font-size: 12px; font-weight: 700;
    outline: none; cursor: pointer;
    text-align: center; text-align-last: center;
  }
  select.dock-select option { background: #05080f; color: #ffffff; }


(A ordem dos 11 filhos dentro de #bottom-dock já coloca btn-auto-rot exatamente na 7ª posição, logo antes de btn-flip-h, garantindo que na linha de baixo ele fique na extrema esquerda ao lado de Espelhar Horizontalmente.)
B) JavaScript para sincronizar o layout do dock e a proporção do stream
Adicione a função updateDockLayout() e atualize drawRemoteVideo(bytes) e o listener resize:



JavaScript
let lastSentStreamAspect = 0;

function updateDockLayout() {
  const dock = document.getElementById('bottom-dock');
  if (!dock) return;
  const isVerticalLayout = window.innerWidth < 640 || window.innerHeight > window.innerWidth;
  dock.classList.toggle('portrait-dock', isVerticalLayout);
}

window.addEventListener('DOMContentLoaded', () => {
  updateDockLayout();
});

window.addEventListener('resize', () => {
  updateDockLayout();
  if (IS_ANDROID || PLATFORM === 'browser') computeAutoRotation();
});
window.addEventListener('orientationchange', () => {
  updateDockLayout();
  if (IS_ANDROID || PLATFORM === 'browser') computeAutoRotation();
});


E dentro de drawRemoteVideo(bytes), logo após atualizar remoteCanvas.width e remoteCanvas.height:



JavaScript
    if (remoteCanvas.width !== bitmap.width || remoteCanvas.height !== bitmap.height) {
      remoteCanvas.width = bitmap.width;
      remoteCanvas.height = bitmap.height;
      const aspect = bitmap.width / bitmap.height;
      if (IS_LINUX && API && API.setStreamAspect && Math.abs(aspect - lastSentStreamAspect) > 0.05) {
        lastSentStreamAspect = aspect;
        API.setStreamAspect(aspect);
      }
      updateDockLayout();
    }


Por fim, atualize as strings de versão 1.0.8 → 1.0.9 nos títulos e badges do index.html, copie o index.html atualizado para android-server/app/src/main/assets/index.html e compacte a pasta como Camcore-Suite-V1.0.9-Project.zip. Se quiser tentar gerar o .zip diretamente no próximo turno, basta enviar "Pode gerar o zip"!

