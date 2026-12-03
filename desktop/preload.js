const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('native', {
  text: (url) => ipcRenderer.invoke('http-text', url),
  openPlayer: (url) => ipcRenderer.invoke('open-player', url),
  download: (url) => ipcRenderer.invoke('download', url),
  openExternal: (url) => ipcRenderer.invoke('open-external', url),
  setFullscreen: (on) => ipcRenderer.invoke('set-fullscreen', on),
  isFullscreen: () => ipcRenderer.invoke('is-fullscreen'),
  version: () => ipcRenderer.invoke('app-version'),
  onFullscreen: (cb) => ipcRenderer.on('fullscreen', (_e, on) => cb(on)),
});
