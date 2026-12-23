// The only bridge between the UI and the launcher back end.
const { contextBridge, ipcRenderer } = require('electron');

const listen = (channel) => (callback) => {
  const handler = (_event, data) => callback(data);
  ipcRenderer.on(channel, handler);
  return () => ipcRenderer.removeListener(channel, handler);
};

contextBridge.exposeInMainWorld('stellar', {
  settings: {
    get: () => ipcRenderer.invoke('settings:get'),
    save: (patch) => ipcRenderer.invoke('settings:save', patch),
    system: () => ipcRenderer.invoke('settings:system'),
    openRoot: () => ipcRenderer.invoke('settings:openRoot'),
  },
  // Settings > Appearance: your own background picture (everything else rides on settings.save).
  look: {
    pickBackground: () => ipcRenderer.invoke('look:pickBackground'),
    background: () => ipcRenderer.invoke('look:background'),
    clearBackground: () => ipcRenderer.invoke('look:clearBackground'),
  },
  versions: {
    list: () => ipcRenderer.invoke('versions:list'),
    fabricGames: () => ipcRenderer.invoke('versions:fabricGames'),
    fabricLoaders: (mcVersion) => ipcRenderer.invoke('versions:fabricLoaders', mcVersion),
  },
  instances: {
    list: () => ipcRenderer.invoke('instances:list'),
    create: (data) => ipcRenderer.invoke('instances:create', data),
    update: (id, patch) => ipcRenderer.invoke('instances:update', id, patch),
    remove: (id) => ipcRenderer.invoke('instances:remove', id),
    openFolder: (id) => ipcRenderer.invoke('instances:openFolder', id),
    saveSettings: (id, patch) => ipcRenderer.invoke('instances:saveSettings', id, patch),
    duplicate: (id) => ipcRenderer.invoke('instances:duplicate', id),
    pickIcon: (id) => ipcRenderer.invoke('instances:pickIcon', id),
    clearIcon: (id) => ipcRenderer.invoke('instances:clearIcon', id),
    pickJava: () => ipcRenderer.invoke('instances:pickJava'),
    testJava: (javaPath) => ipcRenderer.invoke('instances:testJava', javaPath),
    detectJava: () => ipcRenderer.invoke('instances:detectJava'),
    exportInfo: (id) => ipcRenderer.invoke('instances:exportInfo', id),
    exportProfile: (id, parts) => ipcRenderer.invoke('instances:export', id, parts),
    onExportProgress: (fn) => ipcRenderer.on('instances:exportProgress', (_e, p) => fn(p)),
    setVersion: (id, mcVersion, loader, loaderVersion) => ipcRenderer.invoke('instances:setVersion', id, mcVersion, loader, loaderVersion),
  },
  importer: {
    detect: () => ipcRenderer.invoke('import:detect'),
    pickFolder: () => ipcRenderer.invoke('import:pickFolder'),
    pickZip: () => ipcRenderer.invoke('import:pickZip'),
    run: (key, options) => ipcRenderer.invoke('import:run', key, options),
    done: () => ipcRenderer.invoke('import:done'),
    onProgress: listen('import:progress'),
  },
  auth: {
    status: () => ipcRenderer.invoke('auth:status'),
    login: () => ipcRenderer.invoke('auth:login'),
    logout: (id) => ipcRenderer.invoke('auth:logout', id),
    switch: (id) => ipcRenderer.invoke('auth:switch', id),
    defaultSkin: () => ipcRenderer.invoke('skin:default'),
    lookupSkin: (name) => ipcRenderer.invoke('skin:lookup', name),
    badges: () => ipcRenderer.invoke('badges:get'),
  },
  wardrobe: {
    get: () => ipcRenderer.invoke('wardrobe:get'),
    set: (equipped) => ipcRenderer.invoke('wardrobe:set', equipped),
  },
  stellar: {
    instance: () => ipcRenderer.invoke('stellar:instance'),
    versions: () => ipcRenderer.invoke('stellar:versions'),
    setVersion: (version) => ipcRenderer.invoke('stellar:setVersion', version),
    supported: () => ipcRenderer.invoke('stellar:supported'),
    addon: (id) => ipcRenderer.invoke('stellar:addon', id),
    setAddon: (id, on) => ipcRenderer.invoke('stellar:setAddon', id, on),
    via: (id) => ipcRenderer.invoke('stellar:via', id),
    setVia: (id, on) => ipcRenderer.invoke('stellar:setVia', id, on),
    links: () => ipcRenderer.invoke('links:get'),
    community: () => ipcRenderer.invoke('community:get'),
    news: () => ipcRenderer.invoke('news:get'),
    pvpStyles: () => ipcRenderer.invoke('pvp:styles'),
    pvpItemIcons: () => ipcRenderer.invoke('pvp:itemIcons'),
  },
  updater: {
    status: () => ipcRenderer.invoke('updater:status'),
    check: () => ipcRenderer.invoke('updater:check'),
    install: () => ipcRenderer.invoke('updater:install'),
    onStatus: listen('updater:status'),
  },
  version: () => ipcRenderer.invoke('app:version'),
  social: {
    get: () => ipcRenderer.invoke('social:get'),
    send: (type, fields) => ipcRenderer.invoke('social:send', type, fields),
    onUpdate: listen('social:update'),
    onNotify: listen('social:notify'),
  },
  modrinth: {
    search: (opts) => ipcRenderer.invoke('modrinth:search', opts),
    installModpack: (projectId) => ipcRenderer.invoke('modpack:install', projectId),
    onModpackProgress: listen('modpack:progress'),
  },
  mods: {
    list: (id) => ipcRenderer.invoke('mods:list', id),
    install: (id, projectId) => ipcRenderer.invoke('mods:install', id, projectId),
    installPack: (id, projectId, kind) => ipcRenderer.invoke('packs:install', id, projectId, kind),
    remove: (id, projectId) => ipcRenderer.invoke('mods:remove', id, projectId),
    setEnabled: (id, filename, enabled) => ipcRenderer.invoke('mods:setEnabled', id, filename, enabled),
    checkUpdates: (id) => ipcRenderer.invoke('mods:checkUpdates', id),
    applyUpdates: (id, updates) => ipcRenderer.invoke('mods:applyUpdates', id, updates),
    onProgress: (fn) => ipcRenderer.on('mods:progress', (_e, data) => fn(data)),
  },
  // The Optimizations tab of an instance (main/optimizations.js).
  optimizations: {
    info: (id) => ipcRenderer.invoke('optimizations:info', id),
    set: (id, slug, on) => ipcRenderer.invoke('optimizations:set', id, slug, on),
    recommended: (id) => ipcRenderer.invoke('optimizations:recommended', id),
    pin: (id, slug, pinned) => ipcRenderer.invoke('optimizations:pin', id, slug, pinned),
    onProgress: listen('optimizations:progress'),
  },
  modcheck: {
    run: (id) => ipcRenderer.invoke('modcheck:run', id),
    fix: (id, which) => ipcRenderer.invoke('modcheck:fix', id, which),
    onProgress: listen('modcheck:progress'),
  },
  diagnostics: {
    fix: (id, action) => ipcRenderer.invoke('diagnostics:fix', id, action),
    openReport: (id, file) => ipcRenderer.invoke('diagnostics:openReport', id, file),
    shareLog: (text) => ipcRenderer.invoke('diagnostics:shareLog', text),
  },
  game: {
    launch: (id, options) => ipcRenderer.invoke('game:launch', id, options || {}),
    kill: (id) => ipcRenderer.invoke('game:kill', id),
    active: () => ipcRenderer.invoke('game:active'),
    onProgress: listen('game:progress'),
    onLog: listen('game:log'),
    onState: listen('game:state'),
  },
});
