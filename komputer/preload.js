const { contextBridge, ipcRenderer } = require('electron');
contextBridge.exposeInMainWorld('fh', {
  wolaj: (co, ...a) => ipcRenderer.invoke(co, ...a),
  na: (co, f) => ipcRenderer.on(co, (_, ...a) => f(...a)),
});
