(function(){
/**
 * patches/web_optimizations/taps.js - kill the 300ms double-tap delay.
 */
'use strict';

function installTaps(doc) {
  try {
    var style = doc.createElement('style');
    style.setAttribute('data-agy', 'web-optimizations');
    style.textContent =
      'button,a,[role="button"],input,select,textarea{touch-action:manipulation;}';
    (doc.head || doc.documentElement).appendChild(style);
  } catch (e) {}
}

/**
 * patches/web_optimizations/viewport.js - keep --agy-vvh honest while the
 * soft keyboard opens.
 */
function installViewport(global, doc) {
  try {
    if (global.visualViewport) {
      global.visualViewport.addEventListener('resize', function () {
        var vv = global.visualViewport;
        if (vv && vv.height && doc.documentElement) {
          doc.documentElement.style.setProperty(
            '--agy-vvh', Math.round(vv.height) + 'px');
        }
      }, { passive: true });
    }
  } catch (e) {}
}

/**
 * patches/web_optimizations/gpu.js - GPU-accelerate scroll/animation surfaces
 * and isolate layout for lists.
 */
function installGpu(doc) {
  try {
    if (!doc.querySelector('style[data-agy="gpu-acceleration"]')) {
      var gpu = doc.createElement('style');
      gpu.setAttribute('data-agy', 'gpu-acceleration');
      // Promote ONLY the real scroll containers. Never inline <code>/<pre>:
      // per-element layers explode on Mali and saturate RenderThread.
      gpu.textContent =
        'main, [data-testid="chat-container"], .scrollable {' +
        ' transform: translateZ(0);' +
        ' -webkit-overflow-scrolling: touch; }' +
        '[role="listitem"], .message-row, .artifact-viewer {' +
        ' contain: layout style; }' +
        '*{ -webkit-tap-highlight-color: transparent; }';
      (doc.head || doc.documentElement).appendChild(gpu);
    }
  } catch (e) {}
}

/**
 * patches/web_optimizations/liquid-glass.js - Full-surface Liquid Glass UI
 * with theme-adaptive ambient backdrop and frosted blur surfaces.
 */
function installLiquidGlass(global, doc) {
  var STORAGE_KEY = 'ag_liquid_glass';
  var CLASS_NAME = 'ag-liquid-glass';

  function isEnabled() {
    try {
      return global.localStorage && global.localStorage.getItem(STORAGE_KEY) === 'true';
    } catch (e) {
      return false;
    }
  }

  function applyClass(enabled) {
    try {
      if (doc.documentElement && doc.documentElement.classList) {
        doc.documentElement.classList.toggle(CLASS_NAME, !!enabled);
      }
    } catch (e) {}
  }

  function setEnabled(enabled) {
    var on = !!enabled;
    try {
      if (global.localStorage) {
        global.localStorage.setItem(STORAGE_KEY, String(on));
      }
    } catch (e) {}
    applyClass(on);
  }

  try {
    if (!doc.querySelector('style[data-agy="liquid-glass"]')) {
      var style = doc.createElement('style');
      style.setAttribute('data-agy', 'liquid-glass');
      style.textContent =
        /* Ambient backdrop (Dark default) */
        'html.ag-liquid-glass, html.ag-liquid-glass body {' +
        '  background-color: #070b14 !important;' +
        '  background-image:' +
        '    radial-gradient(120% 85% at 12% 8%, rgba(56, 189, 248, 0.19) 0%, transparent 55%),' +
        '    radial-gradient(95% 80% at 88% 18%, rgba(99, 102, 241, 0.22) 0%, transparent 58%),' +
        '    radial-gradient(110% 90% at 50% 95%, rgba(20, 184, 166, 0.16) 0%, transparent 60%) !important;' +
        '  background-attachment: fixed !important;' +
        '}' +
        /* Ambient backdrop (Light) */
        'html.ag-liquid-glass.light, html.ag-liquid-glass body.theme-light, html.ag-liquid-glass .vscode-light {' +
        '  background-color: #eef4fb !important;' +
        '  background-image:' +
        '    radial-gradient(120% 85% at 12% 8%, rgba(56, 189, 248, 0.22) 0%, transparent 55%),' +
        '    radial-gradient(95% 80% at 88% 18%, rgba(167, 139, 250, 0.20) 0%, transparent 58%),' +
        '    radial-gradient(110% 90% at 50% 95%, rgba(52, 211, 153, 0.16) 0%, transparent 60%) !important;' +
        '  background-attachment: fixed !important;' +
        '}' +
        /* Translucent Dark theme variables */
        'html.ag-liquid-glass {' +
        '  --shell: rgba(12, 17, 30, 0.42) !important;' +
        '  --background: rgba(12, 17, 30, 0.36) !important;' +
        '  --sidebar: rgba(16, 23, 40, 0.56) !important;' +
        '  --sidebar-secondary: rgba(24, 34, 56, 0.54) !important;' +
        '  --sidebar-muted: rgba(18, 25, 44, 0.48) !important;' +
        '  --card: rgba(22, 31, 52, 0.52) !important;' +
        '  --card-border: rgba(255, 255, 255, 0.12) !important;' +
        '  --muted: rgba(20, 29, 48, 0.50) !important;' +
        '  --secondary: rgba(34, 46, 74, 0.54) !important;' +
        '  --border: rgba(255, 255, 255, 0.12) !important;' +
        '  --glass: rgba(20, 29, 48, 0.62) !important;' +
        '  --glass-border: rgba(255, 255, 255, 0.18) !important;' +
        '  --glass-highlight: rgba(255, 255, 255, 0.18) !important;' +
        '  --glass-shadow: 0 16px 40px -12px rgba(0, 0, 0, 0.55), 0 4px 14px -2px rgba(0, 0, 0, 0.35) !important;' +
        '}' +
        /* Translucent Light theme variables */
        'html.ag-liquid-glass.light, html.ag-liquid-glass body.theme-light, html.ag-liquid-glass .vscode-light {' +
        '  --shell: rgba(255, 255, 255, 0.44) !important;' +
        '  --background: rgba(255, 255, 255, 0.38) !important;' +
        '  --sidebar: rgba(255, 255, 255, 0.58) !important;' +
        '  --sidebar-secondary: rgba(245, 249, 255, 0.62) !important;' +
        '  --sidebar-muted: rgba(240, 246, 255, 0.52) !important;' +
        '  --card: rgba(255, 255, 255, 0.56) !important;' +
        '  --card-border: rgba(15, 23, 42, 0.10) !important;' +
        '  --muted: rgba(248, 251, 255, 0.54) !important;' +
        '  --secondary: rgba(226, 236, 249, 0.62) !important;' +
        '  --border: rgba(15, 23, 42, 0.11) !important;' +
        '  --glass: rgba(255, 255, 255, 0.68) !important;' +
        '  --glass-border: rgba(255, 255, 255, 0.72) !important;' +
        '  --glass-highlight: rgba(255, 255, 255, 0.85) !important;' +
        '  --glass-shadow: 0 16px 36px -12px rgba(15, 23, 42, 0.14), 0 4px 12px -2px rgba(15, 23, 42, 0.08) !important;' +
        '}' +
        /* Floating glass surfaces */
        'html.ag-liquid-glass .surface-glass,' +
        'html.ag-liquid-glass .agy-overlay,' +
        'html.ag-liquid-glass .agy-fastpick,' +
        'html.ag-liquid-glass [role="dialog"],' +
        'html.ag-liquid-glass [role="menu"],' +
        'html.ag-liquid-glass [role="listbox"] {' +
        '  -webkit-backdrop-filter: blur(24px) saturate(1.85) !important;' +
        '  backdrop-filter: blur(24px) saturate(1.85) !important;' +
        '  background-color: var(--glass) !important;' +
        '  border-color: var(--glass-border) !important;' +
        '  box-shadow: inset 0 1px 0 var(--glass-highlight), var(--glass-shadow) !important;' +
        '}' +
        /* Full-surface panels, sidebars, headers, cards & settings */
        'html.ag-liquid-glass .bg-sidebar,' +
        'html.ag-liquid-glass .bg-card,' +
        'html.ag-liquid-glass .bg-muted,' +
        'html.ag-liquid-glass .surface-opaque,' +
        'html.ag-liquid-glass aside,' +
        'html.ag-liquid-glass header,' +
        'html.ag-liquid-glass nav {' +
        '  -webkit-backdrop-filter: blur(18px) saturate(1.65) !important;' +
        '  backdrop-filter: blur(18px) saturate(1.65) !important;' +
        '  box-shadow: inset 0 1px 0 var(--glass-highlight);' +
        '}' +
        /* Keep inline code crisp without per-element backdrop layers */
        'html.ag-liquid-glass code:not(pre code) {' +
        '  -webkit-backdrop-filter: none !important;' +
        '  backdrop-filter: none !important;' +
        '}';
      (doc.head || doc.documentElement).appendChild(style);
    }
  } catch (e) {}

  applyClass(isEnabled());
  global.__agLiquidGlass = {
    isEnabled: isEnabled,
    setEnabled: setEnabled
  };
}

/**
 * patches/web_optimizations/public-api.js - install and expose.
 */
var global = window;

if (global.__AG_WEB_OPTIMIZATIONS__) return;
global.__AG_WEB_OPTIMIZATIONS__ = true;

var doc = global.document;
if (!doc) return;

installTaps(doc);
installViewport(global, doc);
installGpu(doc);
installLiquidGlass(global, doc);

global.__agWebOptimizations = { installed: true };


})();
