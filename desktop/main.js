// Sakinati pour ordinateur (Windows, Mac, Linux) : la même application, hors ligne,
// avec rappels de prière tant que l'app tourne (elle reste dans la barre des tâches quand on la ferme).
const { app, BrowserWindow, Tray, Menu, shell, protocol, net, nativeImage, session } = require('electron');
const path = require('path');
const { pathToFileURL } = require('url');

protocol.registerSchemesAsPrivileged([{ scheme: 'app', privileges: { standard: true, secure: true, supportFetchAPI: true } }]);
if (!app.requestSingleInstanceLock()) app.quit();
app.setAppUserModelId('com.sakinati.desktop');

let win = null, tray = null, quitting = false;
const WWW = path.join(__dirname, 'www');
const icon = () => nativeImage.createFromPath(path.join(__dirname, 'build', 'icon.png'));

function create() {
  win = new BrowserWindow({
    width: 480, height: 860, minWidth: 340, minHeight: 560, title: 'Sakinati · سكينتي', icon: icon(),
    backgroundColor: '#0b1f18', autoHideMenuBar: true,
    webPreferences: { preload: path.join(__dirname, 'preload.js'), contextIsolation: true, nodeIntegration: false, sandbox: true, spellcheck: false }
  });
  win.loadURL('app://sakinati/index.html');
  // Liens externes (Google Maps, YouTube…) : ouverts dans le navigateur, jamais dans l'app.
  win.webContents.setWindowOpenHandler(({ url }) => { if (/^https?:\/\//.test(url)) shell.openExternal(url); return { action: 'deny' }; });
  win.webContents.on('will-navigate', (e, url) => { if (!url.startsWith('app://sakinati/')) { e.preventDefault(); if (/^https?:\/\//.test(url)) shell.openExternal(url); } });
  win.on('close', e => { if (!quitting) { e.preventDefault(); win.hide(); } });
}

app.whenReady().then(() => {
  // Sert uniquement les fichiers du dossier www (pas d'accès au reste du disque).
  protocol.handle('app', req => {
    const u = new URL(req.url); const p = path.normalize(path.join(WWW, decodeURIComponent(u.pathname)));
    if (u.host !== 'sakinati' || !p.startsWith(WWW)) return new Response('Interdit', { status: 403 });
    return net.fetch(pathToFileURL(p).toString());
  });
  // Autorisations : seulement les notifications (et la position si le système la fournit).
  session.defaultSession.setPermissionRequestHandler((wc, perm, cb) => cb(['notifications', 'geolocation', 'media'].includes(perm)));
  create();
  tray = new Tray(icon().resize({ width: 18, height: 18 }));
  tray.setToolTip('Sakinati');
  tray.setContextMenu(Menu.buildFromTemplate([
    { label: 'Ouvrir Sakinati', click: () => { win.show(); win.focus(); } },
    { label: 'Démarrer avec l\'ordinateur', type: 'checkbox', checked: app.getLoginItemSettings().openAtLogin, click: i => app.setLoginItemSettings({ openAtLogin: i.checked }) },
    { type: 'separator' },
    { label: 'Quitter', click: () => { quitting = true; app.quit(); } }
  ]));
  tray.on('click', () => { win.isVisible() ? win.focus() : win.show(); });
  if (!app.getLoginItemSettings().openAtLogin && !require('fs').existsSync(path.join(app.getPath('userData'), '.first'))) {
    app.setLoginItemSettings({ openAtLogin: true });
    try { require('fs').writeFileSync(path.join(app.getPath('userData'), '.first'), '1'); } catch (e) {}
  }
});
app.on('second-instance', () => { if (win) { win.show(); win.focus(); } });
app.on('before-quit', () => { quitting = true; });
app.on('activate', () => { if (win) win.show(); });
