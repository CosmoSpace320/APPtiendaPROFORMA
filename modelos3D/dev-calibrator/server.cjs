'use strict';

const fs = require('node:fs');
const http = require('node:http');
const { execFileSync } = require('node:child_process');
const path = require('node:path');
const { randomBytes } = require('node:crypto');

const TOOL_ROOT = path.resolve(__dirname);
const RESOURCE_ROOT = path.resolve(
  process.env.TACNALAPTOP_RESOURCE_ROOT || path.resolve(__dirname, '..', '..')
);
const ANDROID_PROJECT_ROOT = path.resolve(
  process.env.TACNALAPTOP_ANDROID_PROJECT_ROOT || RESOURCE_ROOT
);
const ANDROID_ASSET_ROOT = path.join(
  ANDROID_PROJECT_ROOT,
  'app',
  'src',
  'main',
  'assets',
  '3d'
);
const THREE_VENDOR_ROOT = path.join(ANDROID_ASSET_ROOT, 'stage', 'vendor', 'three');
const REFERENCE_ROOT = path.resolve(
  process.env.TACNALAPTOP_REFERENCE_ROOT || ANDROID_ASSET_ROOT
);
const GENERATED_ROOT = path.resolve(
  process.env.TACNALAPTOP_GENERATED_ROOT ||
    path.join(RESOURCE_ROOT, 'generated', 'tacnalaptop-parts')
);
const ANCHORS_PATH = path.join(REFERENCE_ROOT, 'parts', 'anchors.json');
const MANIFEST_PATH = path.join(REFERENCE_ROOT, 'parts_manifest.json');
const BACKUP_ROOT = path.join(TOOL_ROOT, 'backups');
const CASES = ['default', 'negro', 'gamer_vidrio', 'gamer_vidrio_v2'];
const CAMERA_PRESETS = ['general', 'placa', 'cpu', 'ram', 'gpu', 'psu', 'cooler', 'ssd'];
const MAX_BODY_BYTES = 64 * 1024;
const MIME_TYPES = {
  '.cjs': 'text/javascript; charset=utf-8',
  '.glb': 'model/gltf-binary',
  '.html': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.mjs': 'text/javascript; charset=utf-8',
  '.png': 'image/png',
  '.svg': 'image/svg+xml',
  '.txt': 'text/plain; charset=utf-8'
};

class HttpError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

function sendJson(response, status, value) {
  const body = Buffer.from(`${JSON.stringify(value)}\n`);
  response.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Content-Length': body.length,
    'Cache-Control': 'no-store',
    'X-Content-Type-Options': 'nosniff'
  });
  response.end(body);
}

async function readJsonBody(request) {
  const chunks = [];
  let length = 0;
  for await (const chunk of request) {
    length += chunk.length;
    if (length > MAX_BODY_BYTES) {
      throw new HttpError(413, 'El JSON de calibración supera 64 KiB.');
    }
    chunks.push(chunk);
  }
  try {
    return JSON.parse(Buffer.concat(chunks).toString('utf8'));
  } catch {
    throw new HttpError(400, 'El cuerpo no contiene JSON válido.');
  }
}

function isPlainObject(value) {
  return value !== null && typeof value === 'object' && !Array.isArray(value);
}

function readVector(value, label, options = {}) {
  if (!Array.isArray(value) || value.length !== 3 ||
      value.some((component) => typeof component !== 'number' || !Number.isFinite(component))) {
    throw new HttpError(400, `${label} debe ser un arreglo de tres números finitos.`);
  }
  if (options.positive && value.some((component) => component <= 0 || component > 100)) {
    throw new HttpError(400, `${label} debe contener escalas entre 0 y 100.`);
  }
  return value;
}

function validatePayload(payload, manifest) {
  if (!isPlainObject(payload)) throw new HttpError(400, 'El cuerpo debe ser un objeto JSON.');

  const { case: caseName, slot, variant, transform, cameraPreset, anchors } = payload;
  if (!CASES.includes(caseName) || !manifest.case?.variants?.[caseName]) {
    throw new HttpError(400, 'Gabinete no reconocido.');
  }
  if (typeof slot !== 'string' || typeof variant !== 'string' ||
      !manifest.slots?.[slot]?.variants?.[variant]) {
    throw new HttpError(400, 'La ranura o variante no existe en parts_manifest.json.');
  }
  if (!isPlainObject(transform)) throw new HttpError(400, 'Falta el objeto transform.');
  const normalizedTransform = {
    offset: readVector(transform.offset, 'transform.offset'),
    rotation: readVector(transform.rotation, 'transform.rotation'),
    scale: readVector(transform.scale, 'transform.scale', { positive: true })
  };

  if (!isPlainObject(cameraPreset) || !CAMERA_PRESETS.includes(cameraPreset.name)) {
    throw new HttpError(400, 'Preset de cámara no reconocido.');
  }
  const normalizedCamera = {
    name: cameraPreset.name,
    pos: readVector(cameraPreset.pos, 'cameraPreset.pos'),
    target: readVector(cameraPreset.target, 'cameraPreset.target')
  };
  if (typeof cameraPreset.fov !== 'number' ||
      !Number.isFinite(cameraPreset.fov) ||
      cameraPreset.fov <= 1 ||
      cameraPreset.fov >= 179) {
    throw new HttpError(400, 'cameraPreset.fov debe estar entre 1 y 179 grados.');
  }
  normalizedCamera.fov = cameraPreset.fov;

  if (!isPlainObject(anchors)) throw new HttpError(400, 'Falta el objeto anchors.');
  const normalizedAnchors = {};
  for (const [name, position] of Object.entries(anchors)) {
    if (!/^slot_[a-z0-9_]+$/.test(name)) {
      throw new HttpError(400, `Nombre de ancla no permitido: ${name}.`);
    }
    normalizedAnchors[name] = readVector(position, `anchors.${name}`);
  }
  if (Object.keys(normalizedAnchors).length === 0) {
    throw new HttpError(400, 'Se requiere al menos un ancla para guardar.');
  }
  return { caseName, slot, variant, transform: normalizedTransform, cameraPreset: normalizedCamera, anchors: normalizedAnchors };
}

function serializeJson(value) {
  return `${JSON.stringify(value, null, 2)}\n`;
}

function writeTextAtomically(filePath, content) {
  const tempPath = `${filePath}.${process.pid}.${randomBytes(4).toString('hex')}.tmp`;
  fs.writeFileSync(tempPath, content, { flag: 'wx' });
  try {
    fs.renameSync(tempPath, filePath);
  } catch (error) {
    fs.rmSync(tempPath, { force: true });
    throw error;
  }
}

function createBackups(files) {
  fs.mkdirSync(BACKUP_ROOT, { recursive: true });
  const stamp = new Date().toISOString().replace(/[:.]/g, '-');
  const suffix = randomBytes(3).toString('hex');
  return files.map(({ label, filePath }) => {
    const backupPath = path.join(BACKUP_ROOT, `${label}-${stamp}-${suffix}.json.bak`);
    fs.copyFileSync(filePath, backupPath, fs.constants.COPYFILE_EXCL);
    return backupPath;
  });
}

function regularFile(filePath) {
  try {
    return fs.lstatSync(filePath).isFile();
  } catch {
    return false;
  }
}

function resolveModelFile(fileName) {
  if (typeof fileName !== 'string' || path.basename(fileName) !== fileName ||
      !/^[a-z0-9_-]+\.glb$/i.test(fileName)) {
    throw new HttpError(400, 'Nombre de modelo GLB inválido.');
  }
  const projectAsset = path.join(REFERENCE_ROOT, 'parts', fileName);
  if (regularFile(projectAsset)) {
    const source = path.resolve(REFERENCE_ROOT) === path.resolve(ANDROID_ASSET_ROOT)
      ? 'project'
      : 'reference';
    return { filePath: projectAsset, source };
  }
  const generated = path.join(GENERATED_ROOT, fileName);
  if (regularFile(generated)) return { filePath: generated, source: 'generated' };
  throw new HttpError(404, `No se encontró ${fileName} en los assets del proyecto ni en generated.`);
}

function saveCalibration(calibration) {
  const originalManifest = fs.readFileSync(MANIFEST_PATH, 'utf8');
  const originalAnchors = fs.readFileSync(ANCHORS_PATH, 'utf8');
  const manifest = JSON.parse(originalManifest);
  const anchors = JSON.parse(originalAnchors);
  const payload = validatePayload(calibration, manifest);

  const variantValue = manifest.slots[payload.slot].variants[payload.variant];
  const variant = typeof variantValue === 'string' ? { file: variantValue } : variantValue;
  const caseProfiles = isPlainObject(variant.caseProfiles) ? variant.caseProfiles : {};
  const caseProfile = isPlainObject(caseProfiles[payload.caseName])
    ? caseProfiles[payload.caseName]
    : {};
  Object.assign(variant, payload.transform);
  variant.caseProfiles = {
    ...caseProfiles,
    [payload.caseName]: { ...caseProfile, ...payload.transform }
  };
  manifest.slots[payload.slot].variants[payload.variant] = variant;
  manifest.camara_presets[payload.cameraPreset.name] = {
    pos: payload.cameraPreset.pos,
    target: payload.cameraPreset.target,
    fov: payload.cameraPreset.fov
  };
  anchors.caseProfiles = isPlainObject(anchors.caseProfiles) ? anchors.caseProfiles : {};
  anchors.caseProfiles[payload.caseName] = {
    ...(isPlainObject(anchors.caseProfiles[payload.caseName])
      ? anchors.caseProfiles[payload.caseName]
      : {}),
    ...payload.anchors
  };

  const backups = createBackups([
    { label: 'anchors', filePath: ANCHORS_PATH },
    { label: 'parts_manifest', filePath: MANIFEST_PATH }
  ]);
  try {
    writeTextAtomically(ANCHORS_PATH, serializeJson(anchors));
    writeTextAtomically(MANIFEST_PATH, serializeJson(manifest));
  } catch (error) {
    const restoreErrors = [];
    for (const [filePath, original] of [
      [ANCHORS_PATH, originalAnchors],
      [MANIFEST_PATH, originalManifest]
    ]) {
      try {
        writeTextAtomically(filePath, original);
      } catch (restoreError) {
        restoreErrors.push(restoreError.message);
      }
    }
    if (restoreErrors.length > 0) {
      throw new Error(`No se guardó la calibración y falló la restauración: ${restoreErrors.join('; ')}`);
    }
    throw error;
  }
  return backups.map((backupPath) => path.relative(TOOL_ROOT, backupPath));
}

function withinDirectory(directory, filePath) {
  const relative = path.relative(directory, filePath);
  return relative !== '' && !relative.startsWith(`..${path.sep}`) &&
    relative !== '..' && !path.isAbsolute(relative);
}

function resolveStaticPath(pathname) {
  let decodedPath;
  try {
    decodedPath = decodeURIComponent(pathname);
  } catch {
    throw new HttpError(400, 'Ruta URL inválida.');
  }
  const projectAssetsPrefix = '/project-assets/';
  const legacyReferencePrefix = '/reference-media/tacnalaptop-base/';
  const threePrefix = '/vendor/three/';
  const controlsPrefix = '/vendor/controls/';
  let base;
  let relative;
  const assetPrefix = decodedPath.startsWith(projectAssetsPrefix)
    ? projectAssetsPrefix
    : decodedPath.startsWith(legacyReferencePrefix)
      ? legacyReferencePrefix
      : null;
  if (assetPrefix) {
    base = REFERENCE_ROOT;
    relative = decodedPath.slice(assetPrefix.length);
    if (!/^(?:parts_manifest\.json|pc_compatibility_rules\.json|parts\/(?:anchors\.json|[a-z0-9_-]+\.glb))$/i.test(relative)) {
      throw new HttpError(404, 'Recurso de assets no encontrado.');
    }
  } else if (decodedPath.startsWith(threePrefix)) {
    base = THREE_VENDOR_ROOT;
    relative = decodedPath.slice(threePrefix.length);
  } else if (decodedPath.startsWith(controlsPrefix)) {
    base = path.join(TOOL_ROOT, 'vendor', 'controls');
    relative = decodedPath.slice(controlsPrefix.length);
  } else {
    base = TOOL_ROOT;
    relative = decodedPath.replace(/^\/+/, '');
    if (!['index.html', 'calibrator.js'].includes(relative)) {
      throw new HttpError(404, 'Recurso no encontrado.');
    }
  }
  const filePath = path.resolve(base, relative);
  if (!withinDirectory(base, filePath)) throw new HttpError(404, 'Recurso no encontrado.');
  let stat;
  try {
    stat = fs.statSync(filePath);
  } catch {
    throw new HttpError(404, 'Recurso no encontrado.');
  }
  if (!stat.isFile()) throw new HttpError(404, 'Recurso no encontrado.');
  return filePath;
}

function serveStatic(request, response, pathname) {
  const filePath = resolveStaticPath(pathname);
  const stat = fs.statSync(filePath);
  const extension = path.extname(filePath).toLowerCase();
  response.writeHead(200, {
    'Content-Type': MIME_TYPES[extension] || 'application/octet-stream',
    'Content-Length': stat.size,
    'Cache-Control': 'no-store',
    'X-Content-Type-Options': 'nosniff'
  });
  if (request.method === 'HEAD') response.end();
  else fs.createReadStream(filePath).pipe(response);
}

function validateLocalOrigin(request) {
  const origin = request.headers.origin;
  const host = request.headers.host;
  if (!origin || !host) throw new HttpError(403, 'La solicitud debe provenir del servidor local.');
  let originUrl;
  try {
    originUrl = new URL(origin);
  } catch {
    throw new HttpError(403, 'Origen no permitido.');
  }
  if (!['127.0.0.1', 'localhost'].includes(originUrl.hostname) ||
      originUrl.origin !== `http://${host}`) {
    throw new HttpError(403, 'Origen no permitido.');
  }
}

function copyFileAtomically(destination, source) {
  const temporary = `${destination}.${process.pid}.${randomBytes(4).toString('hex')}.tmp`;
  fs.copyFileSync(source, temporary, fs.constants.COPYFILE_EXCL);
  try {
    fs.renameSync(temporary, destination);
  } catch (error) {
    fs.rmSync(temporary, { force: true });
    throw error;
  }
}

function formatCommandOutput(value) {
  if (Buffer.isBuffer(value)) return value.toString('utf8');
  return String(value || '');
}

function syncToAndroid() {
  if (!regularFile(MANIFEST_PATH) || !regularFile(ANCHORS_PATH)) {
    throw new Error(`No se encontraron anchors.json y parts_manifest.json en ${REFERENCE_ROOT}.`);
  }
  if (!regularFile(path.join(ANDROID_PROJECT_ROOT, 'validate_parts_manifest.js'))) {
    throw new Error('No se encontró validate_parts_manifest.js en la raíz del proyecto Android.');
  }
  let generatedModels;
  try {
    generatedModels = fs.readdirSync(GENERATED_ROOT, { withFileTypes: true })
      .filter((entry) => entry.isFile() && /\.glb$/i.test(entry.name))
      .map((entry) => entry.name);
  } catch {
    throw new HttpError(409, `No existe la carpeta de modelos generados: ${GENERATED_ROOT}`);
  }
  if (generatedModels.length === 0) {
    throw new HttpError(409, `No hay archivos GLB en ${GENERATED_ROOT}; no se sincronizó nada.`);
  }

  const plan = generatedModels.map((name) => {
    const source = path.join(GENERATED_ROOT, name);
    const destination = path.join(ANDROID_ASSET_ROOT, 'parts', name);
    if (path.basename(name) !== name || !regularFile(source)) {
      throw new HttpError(400, `Archivo generado no válido: ${name}`);
    }
    return { source, destination };
  });
  if (path.resolve(REFERENCE_ROOT) !== path.resolve(ANDROID_ASSET_ROOT)) {
    plan.push(
      {
        source: ANCHORS_PATH,
        destination: path.join(ANDROID_ASSET_ROOT, 'parts', 'anchors.json')
      },
      {
        source: MANIFEST_PATH,
        destination: path.join(ANDROID_ASSET_ROOT, 'parts_manifest.json')
      }
    );
  }

  const previousFiles = new Map(
    plan.map(({ destination }) => [
      destination,
      fs.existsSync(destination) ? fs.readFileSync(destination) : null
    ])
  );
  try {
    fs.mkdirSync(path.join(ANDROID_ASSET_ROOT, 'parts'), { recursive: true });
    for (const { source, destination } of plan) copyFileAtomically(destination, source);
    let validation;
    try {
      validation = execFileSync(
        process.execPath,
        [path.join(ANDROID_PROJECT_ROOT, 'validate_parts_manifest.js')],
        { cwd: ANDROID_PROJECT_ROOT, encoding: 'utf8', maxBuffer: 2 * 1024 * 1024 }
      );
    } catch (error) {
      const output = [
        formatCommandOutput(error.stdout),
        formatCommandOutput(error.stderr)
      ].filter(Boolean).join('\n').trim();
      throw new HttpError(
        422,
        `La validación del manifest falló; se restauraron los assets Android.\n${output}`
      );
    }
    return { copied: generatedModels, validation };
  } catch (error) {
    const restoreErrors = [];
    for (const [filePath, original] of previousFiles) {
      try {
        if (original === null) fs.rmSync(filePath, { force: true });
        else fs.writeFileSync(filePath, original);
      } catch (restoreError) {
        restoreErrors.push(`${filePath}: ${restoreError.message}`);
      }
    }
    if (restoreErrors.length > 0) {
      throw new Error(`Falló la sincronización y no se pudieron restaurar todos los assets: ${restoreErrors.join('; ')}`);
    }
    throw error;
  }
}

async function handleSave(request, response) {
  validateLocalOrigin(request);
  if (!/^application\/json(?:\s*;|$)/i.test(request.headers['content-type'] || '')) {
    throw new HttpError(415, 'Content-Type debe ser application/json.');
  }
  const payload = await readJsonBody(request);
  const backups = saveCalibration(payload);
  sendJson(response, 200, { ok: true, backups });
}

async function handleSync(request, response) {
  validateLocalOrigin(request);
  if (!/^application\/json(?:\s*;|$)/i.test(request.headers['content-type'] || '')) {
    throw new HttpError(415, 'Content-Type debe ser application/json.');
  }
  const payload = await readJsonBody(request);
  if (!isPlainObject(payload) || payload.confirm !== true) {
    throw new HttpError(400, 'Confirma la sincronización explícita con confirm: true.');
  }
  const result = syncToAndroid();
  sendJson(response, 200, {
    ok: true,
    copied: result.copied,
    validation: result.validation
  });
}

async function handleRequest(request, response) {
  const url = new URL(request.url, 'http://127.0.0.1');
  if (url.pathname === '/api/save-calibration' && request.method === 'POST') {
    await handleSave(request, response);
    return;
  }
  if (url.pathname === '/api/sync-to-android' && request.method === 'POST') {
    await handleSync(request, response);
    return;
  }
  if (url.pathname.startsWith('/api/model/')) {
    if (request.method !== 'GET' && request.method !== 'HEAD') {
      throw new HttpError(405, 'Método no permitido.');
    }
    const modelName = decodeURIComponent(url.pathname.slice('/api/model/'.length));
    const { filePath, source } = resolveModelFile(modelName);
    const stat = fs.statSync(filePath);
    response.writeHead(200, {
      'Content-Type': MIME_TYPES['.glb'],
      'Content-Length': stat.size,
      'Cache-Control': 'no-store',
      'X-Model-Source': source,
      'X-Content-Type-Options': 'nosniff'
    });
    if (request.method === 'HEAD') response.end();
    else fs.createReadStream(filePath).pipe(response);
    return;
  }
  if (url.pathname.startsWith('/api/')) throw new HttpError(404, 'Endpoint no encontrado.');
  if (request.method !== 'GET' && request.method !== 'HEAD') {
    throw new HttpError(405, 'Método no permitido.');
  }
  if (url.pathname === '/') {
    response.writeHead(302, { Location: '/index.html', 'Cache-Control': 'no-store' });
    response.end();
    return;
  }
  serveStatic(request, response, url.pathname);
}

const server = http.createServer((request, response) => {
  handleRequest(request, response).catch((error) => {
    const status = error instanceof HttpError ? error.status : 500;
    if (status >= 500) console.error(`Error del calibrador: ${error.message}`);
    if (!response.headersSent) sendJson(response, status, { ok: false, error: error.message });
    else response.destroy();
  });
});

if (require.main === module) {
  const port = Number(process.env.PORT || 4317);
  if (!Number.isInteger(port) || port < 1 || port > 65535) {
    console.error('PORT debe ser un puerto entre 1 y 65535.');
    process.exitCode = 1;
  } else {
    server.listen(port, '127.0.0.1', () => {
      console.log(`Calibrador disponible en http://127.0.0.1:${port}/`);
      console.log('Arráncalo desde la raíz del proyecto con node modelos3D/dev-calibrator/server.cjs');
    });
  }
}
