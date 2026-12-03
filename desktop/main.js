// FutureGen Flix desktop — Electron main process.
// Developed by Md Mishkatullah, FutureGen Academy.
const { app, BrowserWindow, ipcMain, shell, Menu } = require('electron');
const path = require('path');
const fs = require('fs');
const { spawn } = require('child_process');

// Lets the built-in player list and switch audio tracks (dual audio) and use HEVC where Windows supports it.
app.commandLine.appendSwitch('enable-blink-features', 'AudioVideoTracks');
app.commandLine.appendSwitch('enable-features', 'PlatformHEVCDecoderSupport');

let win;

function createWindow() {
  win = new BrowserWindow({
    width: 1320,
    height: 840,
    minWidth: 960,
    minHeight: 620,
    backgroundColor: '#0a0a0f',
    title: 'FutureGen Flix',
    icon: path.join(__dirname, 'build', 'icon.png'),
    autoHideMenuBar: true,
    show: false,
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
    },
  });
  Menu.setApplicationMenu(null);
  win.loadFile(path.join(__dirname, 'src', 'index.html'));
  win.once('ready-to-show', () => win.show());
  win.webContents.setWindowOpenHandler(({ url }) => {
    shell.openExternal(url);
    return { action: 'deny' };
  });
  win.webContents.on('before-input-event', (e, input) => {
    if (input.type === 'keyDown' && input.key === 'F11') win.setFullScreen(!win.isFullScreen());
    if (input.type === 'keyDown' && input.key === 'F12' && input.control && input.shift) win.webContents.toggleDevTools();
  });
  win.on('enter-full-screen', () => win.webContents.send('fullscreen', true));
  win.on('leave-full-screen', () => win.webContents.send('fullscreen', false));
}

app.whenReady().then(createWindow);
app.on('window-all-closed', () => app.quit());

// Network requests run here, so the Circle API needs no CORS headers.
ipcMain.handle('http-text', async (_e, url) => {
  const res = await fetch(url, {
    headers: { 'User-Agent': 'FutureGenFlix-Desktop/1.0' },
    signal: AbortSignal.timeout(20000),
  });
  if (!res.ok) throw new Error('Server answered HTTP ' + res.status);
  return await res.text();
});

function findPlayer() {
  const pf = [process.env['ProgramFiles'], process.env['ProgramFiles(x86)'], process.env['LOCALAPPDATA']].filter(Boolean);
  const candidates = [];
  for (const base of pf) {
    candidates.push(path.join(base, 'VideoLAN', 'VLC', 'vlc.exe'));
    candidates.push(path.join(base, 'DAUM', 'PotPlayer', 'PotPlayerMini64.exe'));
    candidates.push(path.join(base, 'DAUM', 'PotPlayer', 'PotPlayerMini.exe'));
    candidates.push(path.join(base, 'MPC-HC', 'mpc-hc64.exe'));
    candidates.push(path.join(base, 'MPC-HC', 'mpc-hc.exe'));
    candidates.push(path.join(base, 'mpv', 'mpv.exe'));
  }
  candidates.push('/usr/bin/vlc', '/Applications/VLC.app/Contents/MacOS/VLC');
  return candidates.find((p) => {
    try { return fs.existsSync(p); } catch { return false; }
  });
}

ipcMain.handle('open-player', (_e, url) => {
  const exe = findPlayer();
  if (!exe) return false;
  const child = spawn(exe, [url], { detached: true, stdio: 'ignore' });
  child.unref();
  return path.basename(exe);
});

ipcMain.handle('download', (_e, url) => {
  win.webContents.downloadURL(url);
  return true;
});

ipcMain.handle('open-external', (_e, url) => shell.openExternal(url));
ipcMain.handle('set-fullscreen', (_e, on) => win.setFullScreen(!!on));
ipcMain.handle('is-fullscreen', () => win.isFullScreen());
ipcMain.handle('app-version', () => app.getVersion());
