// Seule information donnée à la page : « c'est l'application pour ordinateur ».
const { contextBridge } = require('electron');
contextBridge.exposeInMainWorld('sakinaDesktop', { platform: process.platform, version: '2.5' });
