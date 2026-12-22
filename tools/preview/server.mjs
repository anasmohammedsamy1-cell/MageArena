import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ROOT = path.resolve(__dirname, '../..');
const PORT = Number(process.env.PORT || 3000);
const HOST = '0.0.0.0';

const TEXTURES_DIR = path.join(ROOT, 'src/main/resources/assets/mage_arena/textures');
const ART_PREVIEW_DIR = path.join(ROOT, 'docs/art-preview');

const ALLOWED_SHEETS = new Map([
  ['spell-pages', 'contact_sheet_spell_pages_8x.png'],
  ['dark', 'contact_sheet_dark.png'],
  ['neutral', 'contact_sheet_neutral.png'],
]);

const ALLOWED_DOCS = new Map([
  ['checklist', { label: 'S03c Checklist', file: path.join(ROOT, 'docs/checklists/S03c.md') }],
  ['art-spec', { label: 'Art Spec', file: path.join(ROOT, 'docs/ART_SPEC.md') }],
  ['art-readme', { label: 'Art Preview Notes', file: path.join(ROOT, 'docs/art-preview/README.md') }],
]);

function escapeHtml(value) {
  return String(value)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

function listTextures() {
  const groups = ['entity', 'item', 'particle', 'gui'];
  const result = {};
  for (const group of groups) {
    const dir = path.join(TEXTURES_DIR, group);
    if (!fs.existsSync(dir)) {
      result[group] = [];
      continue;
    }
    result[group] = fs
      .readdirSync(dir)
      .filter((name) => name.endsWith('.png'))
      .sort();
  }
  return result;
}

function sendJson(res, status, data) {
  const body = JSON.stringify(data);
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Content-Length': Buffer.byteLength(body),
    'Cache-Control': 'no-store',
  });
  res.end(body);
}

function sendText(res, status, text, contentType = 'text/plain; charset=utf-8') {
  res.writeHead(status, {
    'Content-Type': contentType,
    'Content-Length': Buffer.byteLength(text),
    'Cache-Control': 'no-store',
  });
  res.end(text);
}

function sendFile(res, filePath, contentType) {
  fs.readFile(filePath, (err, data) => {
    if (err) {
      sendText(res, 404, 'Not found');
      return;
    }
    res.writeHead(200, {
      'Content-Type': contentType,
      'Content-Length': data.length,
      'Cache-Control': 'no-store',
    });
    res.end(data);
  });
}

function renderHtml() {
  const textures = listTextures();
  const totalSprites = Object.values(textures).reduce((sum, list) => sum + list.length, 0);

  const spriteSections = Object.entries(textures)
    .map(([group, files]) => {
      const cards = files
        .map((file) => {
          const url = `/textures/${encodeURIComponent(group)}/${encodeURIComponent(file)}`;
          const label = file.replace(/\.png$/, '');
          const isBook = group === 'entity';
          const isBar = group === 'gui' && label.startsWith('mana_bar');
          const imgClass = isBook ? 'sprite-img sprite-book' : isBar ? 'sprite-img sprite-bar' : 'sprite-img';
          return `<button type="button" class="sprite-card" data-src="${escapeHtml(url)}" data-label="${escapeHtml(group + '/' + file)}">
            <span class="sprite-stage checker-dark"><img class="${imgClass}" src="${escapeHtml(url)}" alt="${escapeHtml(label)}" loading="lazy"></span>
            <span class="sprite-name">${escapeHtml(label)}</span>
          </button>`;
        })
        .join('');
      return `<section class="group">
        <h2>${escapeHtml(group)} <span>${files.length}</span></h2>
        <div class="sprite-grid">${cards}</div>
      </section>`;
    })
    .join('');

  return `<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Mage Arena — S03 Art &amp; Checklist Preview</title>
  <style>
    :root {
      color-scheme: dark;
      --bg: #121018;
      --panel: #1b1724;
      --panel-2: #241f31;
      --border: #362e49;
      --text: #f3effa;
      --muted: #a99ec2;
      --accent: #a855f7;
      --accent-soft: #c084fc;
      --gold: #eab308;
    }
    * { box-sizing: border-box; }
    body {
      margin: 0;
      font-family: ui-sans-serif, system-ui, -apple-system, Segoe UI, Roboto, sans-serif;
      background: var(--bg);
      color: var(--text);
      line-height: 1.5;
    }
    header {
      border-bottom: 1px solid var(--border);
      background: var(--panel);
      padding: 20px 24px;
    }
    .header-inner {
      max-width: 1280px;
      margin: 0 auto;
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: 16px;
    }
    h1 {
      margin: 0;
      font-size: 20px;
      font-weight: 700;
      letter-spacing: -0.01em;
    }
    .subtitle {
      margin: 4px 0 0;
      font-size: 13px;
      color: var(--muted);
    }
    .meta {
      display: flex;
      gap: 18px;
      font-size: 12px;
      color: var(--muted);
    }
    .meta strong {
      color: var(--text);
      font-weight: 600;
    }
    nav {
      max-width: 1280px;
      margin: 0 auto;
      padding: 16px 24px 0;
      display: flex;
      flex-wrap: wrap;
      gap: 8px;
    }
    .tab {
      background: var(--panel);
      color: var(--muted);
      border: 1px solid var(--border);
      border-radius: 6px;
      padding: 8px 14px;
      font-size: 13px;
      font-weight: 600;
      cursor: pointer;
    }
    .tab:hover { color: var(--text); border-color: var(--accent); }
    .tab.active {
      background: var(--panel-2);
      color: var(--text);
      border-color: var(--accent);
    }
    main {
      max-width: 1280px;
      margin: 0 auto;
      padding: 20px 24px 48px;
    }
    .panel { display: none; }
    .panel.active { display: block; }
    .sheet-card {
      background: var(--panel);
      border: 1px solid var(--border);
      border-radius: 8px;
      padding: 16px;
      margin-bottom: 20px;
    }
    .sheet-card h2 {
      margin: 0 0 12px;
      font-size: 15px;
      font-weight: 600;
      color: var(--text);
    }
    .sheet-img {
      width: 100%;
      height: auto;
      display: block;
      image-rendering: pixelated;
      border: 1px solid var(--border);
      border-radius: 4px;
      background: #0d0b12;
    }
    .toolbar {
      display: flex;
      align-items: center;
      justify-content: space-between;
      flex-wrap: wrap;
      gap: 12px;
      margin-bottom: 16px;
    }
    .group { margin-bottom: 24px; }
    .group h2 {
      margin: 0 0 10px;
      font-size: 14px;
      text-transform: uppercase;
      letter-spacing: 0.06em;
      color: var(--accent-soft);
      display: flex;
      align-items: center;
      gap: 8px;
    }
    .group h2 span {
      color: var(--muted);
      font-weight: 500;
      font-size: 12px;
    }
    .sprite-grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(140px, 1fr));
      gap: 10px;
    }
    .sprite-card {
      background: var(--panel);
      border: 1px solid var(--border);
      border-radius: 6px;
      padding: 8px;
      color: inherit;
      text-align: center;
      cursor: pointer;
      display: flex;
      flex-direction: column;
      gap: 6px;
    }
    .sprite-card:hover { border-color: var(--accent); }
    .sprite-stage {
      height: 80px;
      border-radius: 4px;
      display: flex;
      align-items: center;
      justify-content: center;
      overflow: hidden;
    }
    .checker-dark {
      background-image:
        linear-gradient(45deg, #221d2d 25%, transparent 25%),
        linear-gradient(-45deg, #221d2d 25%, transparent 25%),
        linear-gradient(45deg, transparent 75%, #221d2d 75%),
        linear-gradient(-45deg, transparent 75%, #221d2d 75%);
      background-size: 16px 16px;
      background-position: 0 0, 0 8px, 8px -8px, -8px 0;
      background-color: #16131d;
    }
    .checker-light {
      background-image:
        linear-gradient(45deg, #d8d4df 25%, transparent 25%),
        linear-gradient(-45deg, #d8d4df 25%, transparent 25%),
        linear-gradient(45deg, transparent 75%, #d8d4df 75%),
        linear-gradient(-45deg, transparent 75%, #d8d4df 75%);
      background-size: 16px 16px;
      background-position: 0 0, 0 8px, 8px -8px, -8px 0;
      background-color: #ece9f2;
    }
    .sprite-img {
      width: 48px;
      height: 48px;
      object-fit: contain;
      image-rendering: pixelated;
    }
    .sprite-book { width: 112px; height: 56px; }
    .sprite-bar { width: 112px; height: auto; }
    .sprite-name {
      font-size: 11px;
      color: var(--muted);
      word-break: break-word;
    }
    .doc-pre {
      background: var(--panel);
      border: 1px solid var(--border);
      border-radius: 8px;
      padding: 18px;
      overflow-x: auto;
      white-space: pre-wrap;
      font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
      font-size: 12.5px;
      line-height: 1.55;
      color: #e6dff2;
      margin: 0;
    }
    .modal-backdrop {
      position: fixed;
      inset: 0;
      background: rgba(8, 6, 12, 0.8);
      display: none;
      align-items: center;
      justify-content: center;
      padding: 20px;
      z-index: 50;
    }
    .modal-backdrop.open { display: flex; }
    .modal {
      background: var(--panel);
      border: 1px solid var(--border);
      border-radius: 8px;
      padding: 16px;
      max-width: 560px;
      width: 100%;
    }
    .modal-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      gap: 12px;
      margin-bottom: 12px;
    }
    .modal-title { font-size: 14px; font-weight: 600; word-break: break-all; }
    .modal-stage {
      height: 280px;
      border-radius: 6px;
      border: 1px solid var(--border);
      display: flex;
      align-items: center;
      justify-content: center;
    }
    .modal-stage img {
      max-width: 90%;
      max-height: 90%;
      width: auto;
      height: 224px;
      object-fit: contain;
      image-rendering: pixelated;
    }
    .note {
      font-size: 12px;
      color: var(--muted);
      margin-top: 8px;
    }
  </style>
</head>
<body>
  <header>
    <div class="header-inner">
      <div>
        <h1>Mage Arena — S03 Asset &amp; Checklist Preview</h1>
        <p class="subtitle">Minecraft 26.4.1 Fabric mod workspace (builds &amp; tests run via Gradle / GitHub Actions)</p>
      </div>
      <div class="meta">
        <div><strong>${totalSprites}</strong> texture PNGs</div>
        <div><strong>16</strong> spell book pages</div>
        <div><strong>3</strong> contact sheets</div>
      </div>
    </div>
  </header>

  <nav role="tablist">
    <button type="button" class="tab active" data-tab="sheets">Contact Sheets</button>
    <button type="button" class="tab" data-tab="sprites">All Sprites (${totalSprites})</button>
    <button type="button" class="tab" data-tab="checklist">S03c Checklist</button>
    <button type="button" class="tab" data-tab="art-spec">Art Spec</button>
    <button type="button" class="tab" data-tab="art-readme">Art Notes</button>
  </nav>

  <main>
    <section id="panel-sheets" class="panel active">
      <div class="sheet-card">
        <h2>16 Spell Book Pages (2&times; detail, UV 68&times;38 at 4&times; scale)</h2>
        <img class="sheet-img" src="/sheets/spell-pages" alt="16 spell book pages contact sheet">
      </div>
      <div class="sheet-card">
        <h2>All Sprites — Dark Background (2&times; detail at 4&times; scale)</h2>
        <img class="sheet-img" src="/sheets/dark" alt="Dark background contact sheet">
      </div>
      <div class="sheet-card">
        <h2>All Sprites — Neutral Background (2&times; detail at 4&times; scale)</h2>
        <img class="sheet-img" src="/sheets/neutral" alt="Neutral background contact sheet">
      </div>
    </section>

    <section id="panel-sprites" class="panel">
      <div class="toolbar">
        <span class="note" style="margin:0;">Click any sprite to inspect it enlarged.</span>
        <button type="button" class="tab" id="toggle-bg">Background: Dark Checker</button>
      </div>
      ${spriteSections}
    </section>

    <section id="panel-checklist" class="panel">
      <pre class="doc-pre" id="doc-checklist">Loading...</pre>
    </section>

    <section id="panel-art-spec" class="panel">
      <pre class="doc-pre" id="doc-art-spec">Loading...</pre>
    </section>

    <section id="panel-art-readme" class="panel">
      <pre class="doc-pre" id="doc-art-readme">Loading...</pre>
    </section>
  </main>

  <div class="modal-backdrop" id="modal">
    <div class="modal">
      <div class="modal-header">
        <div class="modal-title" id="modal-title"></div>
        <button type="button" class="tab" id="modal-close">Close</button>
      </div>
      <div class="modal-stage checker-dark" id="modal-stage">
        <img id="modal-img" alt="">
      </div>
    </div>
  </div>

  <script>
    const tabs = document.querySelectorAll('nav .tab');
    const panels = document.querySelectorAll('.panel');
    const loadedDocs = new Set();

    async function loadDoc(key) {
      if (loadedDocs.has(key)) return;
      loadedDocs.add(key);
      const target = document.getElementById('doc-' + key);
      try {
        const res = await fetch('/docs/' + key);
        target.textContent = res.ok ? await res.text() : 'Could not load document.';
      } catch {
        target.textContent = 'Could not load document.';
      }
    }

    tabs.forEach((btn) => {
      btn.addEventListener('click', () => {
        const name = btn.dataset.tab;
        tabs.forEach((b) => b.classList.toggle('active', b === btn));
        panels.forEach((p) => p.classList.toggle('active', p.id === 'panel-' + name));
        if (name === 'checklist' || name === 'art-spec' || name === 'art-readme') {
          loadDoc(name);
        }
      });
    });

    let darkBg = true;
    const toggleBg = document.getElementById('toggle-bg');
    toggleBg.addEventListener('click', () => {
      darkBg = !darkBg;
      toggleBg.textContent = darkBg ? 'Background: Dark Checker' : 'Background: Light Checker';
      document.querySelectorAll('.sprite-stage, #modal-stage').forEach((el) => {
        el.classList.toggle('checker-dark', darkBg);
        el.classList.toggle('checker-light', !darkBg);
      });
    });

    const modal = document.getElementById('modal');
    const modalTitle = document.getElementById('modal-title');
    const modalImg = document.getElementById('modal-img');
    document.querySelectorAll('.sprite-card').forEach((card) => {
      card.addEventListener('click', () => {
        modalTitle.textContent = card.dataset.label;
        modalImg.src = card.dataset.src;
        modalImg.alt = card.dataset.label;
        modal.classList.add('open');
      });
    });
    document.getElementById('modal-close').addEventListener('click', () => modal.classList.remove('open'));
    modal.addEventListener('click', (e) => {
      if (e.target === modal) modal.classList.remove('open');
    });
    document.addEventListener('keydown', (e) => {
      if (e.key === 'Escape') modal.classList.remove('open');
    });
  </script>
</body>
</html>`;
}

const server = http.createServer((req, res) => {
  const method = req.method || 'GET';
  if (method !== 'GET' && method !== 'HEAD') {
    sendText(res, 405, 'Method not allowed');
    return;
  }

  let pathname = '/';
  try {
    pathname = new URL(req.url || '/', `http://${req.headers.host || 'localhost'}`).pathname;
  } catch {
    sendText(res, 400, 'Bad request');
    return;
  }

  if (pathname === '/healthz') {
    sendJson(res, 200, { ok: true });
    return;
  }

  if (pathname === '/' || pathname === '/index.html') {
    const html = renderHtml();
    sendText(res, 200, html, 'text/html; charset=utf-8');
    return;
  }

  if (pathname.startsWith('/sheets/')) {
    const key = pathname.slice('/sheets/'.length);
    const file = ALLOWED_SHEETS.get(key);
    if (!file) {
      sendText(res, 404, 'Sheet not found');
      return;
    }
    sendFile(res, path.join(ART_PREVIEW_DIR, file), 'image/png');
    return;
  }

  if (pathname.startsWith('/docs/')) {
    const key = pathname.slice('/docs/'.length);
    const doc = ALLOWED_DOCS.get(key);
    if (!doc) {
      sendText(res, 404, 'Document not found');
      return;
    }
    sendFile(res, doc.file, 'text/plain; charset=utf-8');
    return;
  }

  if (pathname.startsWith('/textures/')) {
    const parts = pathname.slice('/textures/'.length).split('/');
    if (parts.length !== 2) {
      sendText(res, 404, 'Texture not found');
      return;
    }
    let group;
    let file;
    try {
      group = decodeURIComponent(parts[0]);
      file = decodeURIComponent(parts[1]);
    } catch {
      sendText(res, 400, 'Invalid path');
      return;
    }
    if (!['entity', 'item', 'particle', 'gui'].includes(group) || !file.endsWith('.png') || file.includes('/') || file.includes('\\') || file.includes('..')) {
      sendText(res, 400, 'Invalid texture path');
      return;
    }
    const target = path.resolve(TEXTURES_DIR, group, file);
    if (!target.startsWith(TEXTURES_DIR + path.sep)) {
      sendText(res, 403, 'Forbidden');
      return;
    }
    sendFile(res, target, 'image/png');
    return;
  }

  sendText(res, 404, 'Not found');
});

server.listen(PORT, HOST, () => {
  console.log(`Mage Arena preview server listening on http://${HOST}:${PORT}`);
});

function shutdown() {
  server.close(() => process.exit(0));
}

process.on('SIGTERM', shutdown);
process.on('SIGINT', shutdown);
