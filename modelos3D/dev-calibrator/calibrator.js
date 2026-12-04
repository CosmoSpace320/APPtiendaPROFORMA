import * as THREE from 'three';
import { GLTFLoader } from 'three/addons/loaders/GLTFLoader.js';

const ASSET_ROOT = new URL('/project-assets/', location.origin);
const CASES = ['default', 'negro', 'gamer_vidrio', 'gamer_vidrio_v2'];
const CAMERA_PRESETS = ['general', 'placa', 'cpu', 'ram', 'gpu', 'psu', 'cooler', 'ssd'];
const PART_LABELS = {
  placa: 'Placa madre',
  cpu: 'CPU',
  ram: 'RAM',
  gpu: 'GPU',
  ssd: 'SSD M.2',
  ssd_sata: 'SSD SATA',
  cooler: 'Cooler',
  psu: 'Fuente'
};
const DEFAULT_CHOICES = {
  placa: 'placa:default',
  cpu: 'cpu:default',
  ram: 'ram:default',
  gpu: 'gpu:default',
  ssd: 'ssd:default',
  ssd_sata: 'ssd_sata:default',
  cooler: 'cooler:stock',
  psu: 'psu:default'
};
const INNER_CASE_BOUNDS = {
  default: { min: [-0.195, 0.005, -0.130], max: [0.195, 0.450, 0.133] },
  negro: { min: [-0.195, 0.005, -0.130], max: [0.195, 0.450, 0.133] },
  gamer_vidrio: { min: [-0.145, 0.005, -0.115], max: [0.145, 0.437, 0.115] },
  gamer_vidrio_v2: { min: [-0.195, 0.005, -0.130], max: [0.195, 0.450, 0.133] }
};
const LOCAL_CONTROL_URLS = {
  orbit: './vendor/controls/OrbitControls.js',
  transform: './vendor/controls/TransformControls.js'
};
const CDN_CONTROL_URLS = {
  orbit: 'https://esm.sh/three@0.187.0/examples/jsm/controls/OrbitControls.js?external=three',
  transform: 'https://esm.sh/three@0.187.0/examples/jsm/controls/TransformControls.js?external=three'
};

const canvas = document.getElementById('canvas');
const caseSelect = document.getElementById('case-select');
const partSelect = document.getElementById('part-select');
const cameraSelect = document.getElementById('camera-select');
const pieceTelemetry = document.getElementById('piece-telemetry');
const cameraTelemetry = document.getElementById('camera-telemetry');
const status = document.getElementById('status');
const saveButton = document.getElementById('save-button');
const syncButton = document.getElementById('sync-button');

let OrbitControls;
let TransformControls;
let manifest;
let anchors;
let scene;
let camera;
let renderer;
let orbitControls;
let transformControls;
let caseRoot;
let caseBoxHelper;
let innerBoundsHelper;
let activeCase = 'default';
let selectedPart = null;
let caseLoadRevision = 0;
let animationFrame = 0;
const loader = new GLTFLoader();
const gltfCache = new Map();
const choices = new Map();
const choicesBySlot = new Map();
const mountedParts = new Map();
const partBoxHelpers = new Map();
const raycaster = new THREE.Raycaster();
const pointer = new THREE.Vector2();
const pointerDown = new Map();

async function loadControls() {
  let timeoutId;
  try {
    const cdnModules = Promise.all([
      import(CDN_CONTROL_URLS.orbit),
      import(CDN_CONTROL_URLS.transform)
    ]);
    const timeout = new Promise((_, reject) => {
      timeoutId = setTimeout(() => reject(new Error('Tiempo de espera agotado.')), 4000);
    });
    const modules = await Promise.race([cdnModules, timeout]);
    return [modules[0].OrbitControls, modules[1].TransformControls];
  } catch (cdnError) {
    try {
      const modules = await Promise.all([
        import(LOCAL_CONTROL_URLS.orbit),
        import(LOCAL_CONTROL_URLS.transform)
      ]);
      return [modules[0].OrbitControls, modules[1].TransformControls];
    } catch (localError) {
      throw new Error(
        `No se pudieron cargar los controles, ni desde esm.sh (${cdnError.message}) ` +
        `ni desde el respaldo local (${localError.message}).`
      );
    }
  } finally {
    clearTimeout(timeoutId);
  }
}

function setStatus(message, isError = false) {
  status.textContent = message;
  status.dataset.error = String(isError);
}

function requestRender() {
  if (animationFrame) return;
  animationFrame = requestAnimationFrame(() => {
    animationFrame = 0;
    updateHelpers();
    updateTelemetry();
    renderer.render(scene, camera);
  });
}

function vectorText(vector) {
  return `[${vector.map((value) => Number(value).toFixed(3)).join(', ')}]`;
}

function currentPayload() {
  if (!selectedPart) throw new Error('Selecciona una pieza montada antes de guardar.');
  const baseAnchor = getAnchorPosition(selectedPart.userData.mountSlot, selectedPart.userData.anchorIndex);
  if (!baseAnchor) throw new Error(`No se encontró el ancla ${selectedPart.userData.anchorName}.`);
  const position = selectedPart.position;
  const transform = {
    offset: [position.x - baseAnchor.x, position.y - baseAnchor.y, position.z - baseAnchor.z],
    rotation: [selectedPart.rotation.x, selectedPart.rotation.y, selectedPart.rotation.z],
    scale: selectedPart.scale.toArray()
  };
  return {
    case: activeCase,
    slot: selectedPart.userData.slot,
    variant: selectedPart.userData.variant,
    transform,
    cameraPreset: {
      name: cameraSelect.value,
      pos: camera.position.toArray(),
      target: orbitControls.target.toArray(),
      fov: camera.fov
    },
    anchors: snapshotAnchors()
  };
}

function snapshotAnchors() {
  const positions = {};
  caseRoot.updateMatrixWorld(true);
  caseRoot.traverse((node) => {
    if (!node.name.startsWith('slot_')) return;
    const worldPosition = node.getWorldPosition(new THREE.Vector3());
    positions[node.name] = caseRoot.worldToLocal(worldPosition).toArray();
  });
  return positions;
}

function updateTelemetry() {
  if (!camera || !orbitControls) return;
  cameraTelemetry.textContent =
    `pos: ${vectorText(camera.position.toArray())}\n` +
    `target: ${vectorText(orbitControls.target.toArray())}\n` +
    `fov: ${camera.fov.toFixed(1)}°`;

  if (!selectedPart || !caseRoot) {
    pieceTelemetry.textContent = 'No hay una pieza seleccionada.';
    return;
  }
  const anchor = getAnchorPosition(selectedPart.userData.mountSlot, selectedPart.userData.anchorIndex);
  const offset = anchor
    ? selectedPart.position.clone().sub(anchor).toArray()
    : [0, 0, 0];
  pieceTelemetry.textContent = [
    `pieza: ${selectedPart.userData.label}`,
    `ancla ${selectedPart.userData.anchorName}: ${vectorText(anchor?.toArray() || [0, 0, 0])}`,
    `offset: ${vectorText(offset)}`,
    `rotation: ${vectorText([selectedPart.rotation.x, selectedPart.rotation.y, selectedPart.rotation.z])} rad`,
    `scale: ${vectorText(selectedPart.scale.toArray())}`,
    `estado: ${selectedPart.userData.boundsStatus || 'calculando'}`
  ].join('\n');
}

function selectedChoiceForPart(part) {
  return `${part.userData.slot}:${part.userData.variant}`;
}

function selectPart(part) {
  selectedPart = part;
  if (part) {
    const choiceId = selectedChoiceForPart(part);
    if (choices.has(choiceId)) partSelect.value = choiceId;
    transformControls.attach(part);
  } else {
    transformControls.detach();
  }
  requestRender();
}

function getPartRoot(object) {
  let current = object;
  while (current && current !== caseRoot) {
    if (current.userData.calibratorSlot) return current;
    current = current.parent;
  }
  return null;
}

function getVariantTransform(slot, variant) {
  const definition = manifest.slots[slot].variants[variant];
  const base = typeof definition === 'string' ? {} : definition;
  return { ...base, ...(base.caseProfiles?.[activeCase] || {}) };
}

function getAnchorPosition(slot, index = 0) {
  const definition = manifest.slots[slot];
  const name = definition.anchors?.[index] || definition.anchor;
  if (!name) return null;
  const anchor = caseRoot.getObjectByName(name);
  if (anchor) {
    caseRoot.updateMatrixWorld(true);
    const worldPosition = anchor.getWorldPosition(new THREE.Vector3());
    return caseRoot.worldToLocal(worldPosition);
  }
  const profilePosition = anchors.caseProfiles?.[activeCase]?.[name] || anchors[name];
  if (!Array.isArray(profilePosition) || profilePosition.length !== 3) return null;
  return new THREE.Vector3(...profilePosition);
}

function resolveChoices() {
  for (const slot of Object.keys(DEFAULT_CHOICES)) {
    const definition = manifest.slots[slot];
    if (!definition) continue;
    for (const [variant, value] of Object.entries(definition.variants || {})) {
      if (slot === 'ssd' && (variant === 'sata' || variant === 'ssd_sata')) continue;
      const file = typeof value === 'string' ? value : value.file || value.path;
      if (!file) continue;
      const id = `${slot}:${variant}`;
      const choice = {
        id,
        slot,
        variant,
        file,
        label: `${PART_LABELS[slot] || slot} · ${file.split('/').pop()} (${variant})`,
        mountSlot: slot
      };
      choices.set(id, choice);
      if (!choicesBySlot.has(slot)) choicesBySlot.set(slot, []);
      choicesBySlot.get(slot).push(choice);
    }
  }

  partSelect.replaceChildren();
  for (const [slot, slotChoices] of choicesBySlot) {
    const group = document.createElement('optgroup');
    group.label = PART_LABELS[slot] || slot;
    for (const choice of slotChoices) {
      const option = document.createElement('option');
      option.value = choice.id;
      option.textContent = choice.label;
      group.appendChild(option);
    }
    partSelect.appendChild(group);
  }
  const missing = Object.entries(DEFAULT_CHOICES)
    .filter(([slot, id]) => manifest.slots[slot] && !choices.has(id));
  if (missing.length) {
    throw new Error(`Faltan variantes por defecto en parts_manifest.json: ${missing.map(([slot]) => slot).join(', ')}.`);
  }
}

function loadGltf(file) {
  if (!gltfCache.has(file)) {
    const modelName = file.split('/').pop();
    const promise = loader.loadAsync(
      new URL(`/api/model/${encodeURIComponent(modelName)}`, location.origin).href
    )
      .catch((error) => {
        gltfCache.delete(file);
        throw error;
      });
    gltfCache.set(file, promise);
  }
  return gltfCache.get(file);
}

function partAnchorIndices(slot) {
  return slot === 'ram' ? [0, 2] : [0];
}

async function mountChoice(choice, revision = caseLoadRevision) {
  const loaded = await loadGltf(choice.file);
  if (revision !== caseLoadRevision || !caseRoot) return [];
  const previous = mountedParts.get(choice.slot) || [];
  previous.forEach((part) => {
    transformControls.detach();
    selectedPart = selectedPart === part ? null : selectedPart;
    caseRoot.remove(part);
    const helper = partBoxHelpers.get(part.uuid);
    if (helper) {
      scene.remove(helper);
      helper.geometry.dispose();
      helper.material.dispose();
      partBoxHelpers.delete(part.uuid);
    }
  });

  const transform = getVariantTransform(choice.slot, choice.variant);
  const baseOffset = transform.offset || [0, 0, 0];
  const rotation = transform.rotation || [0, 0, 0];
  const scale = transform.scale || [1, 1, 1];
  const mounted = [];
  for (const anchorIndex of partAnchorIndices(choice.slot)) {
    const anchorName = manifest.slots[choice.slot].anchors?.[anchorIndex] ||
      manifest.slots[choice.slot].anchor;
    const anchor = getAnchorPosition(choice.mountSlot, anchorIndex);
    if (!anchor) throw new Error(`No se encontró el ancla ${anchorName} para ${choice.slot}.`);
    const part = loaded.scene.clone(true);
    part.name = `calibration_${choice.slot}_${anchorIndex}`;
    part.userData.calibratorSlot = choice.slot;
    part.userData.slot = choice.slot;
    part.userData.variant = choice.variant;
    part.userData.choiceId = choice.id;
    part.userData.mountSlot = choice.mountSlot;
    part.userData.anchorIndex = anchorIndex;
    part.userData.anchorName = anchorName;
    part.userData.label = choice.label;
    part.position.set(
      anchor.x + baseOffset[0],
      anchor.y + baseOffset[1],
      anchor.z + baseOffset[2]
    );
    part.rotation.set(rotation[0], rotation[1], rotation[2]);
    part.scale.set(scale[0], scale[1], scale[2]);
    const axes = new THREE.AxesHelper(0.055);
    axes.name = 'calibrator_axes';
    part.add(axes);
    caseRoot.add(part);
    mounted.push(part);

    const helper = new THREE.Box3Helper(new THREE.Box3(), 0x2ed18b);
    scene.add(helper);
    partBoxHelpers.set(part.uuid, helper);
  }
  mountedParts.set(choice.slot, mounted);
  return mounted;
}

function getCaseBounds() {
  const definition = INNER_CASE_BOUNDS[activeCase];
  const bounds = new THREE.Box3(
    new THREE.Vector3(...definition.min),
    new THREE.Vector3(...definition.max)
  );
  caseRoot.updateMatrixWorld(true);
  return bounds.applyMatrix4(caseRoot.matrixWorld);
}

function computeBounds(object) {
  const bounds = new THREE.Box3();
  object.updateMatrixWorld(true);
  object.traverse((node) => {
    if (!node.isMesh) return;
    node.updateWorldMatrix(true, false);
    bounds.expandByObject(node);
  });
  return bounds;
}

function computeCabinetBounds() {
  const bounds = new THREE.Box3();
  caseRoot.updateMatrixWorld(true);
  caseRoot.traverse((node) => {
    if (!node.isMesh || getPartRoot(node)) return;
    node.updateWorldMatrix(true, false);
    bounds.expandByObject(node);
  });
  return bounds;
}

function isOutside(bounds, limits) {
  return bounds.isEmpty() ||
    bounds.min.x < limits.min.x || bounds.max.x > limits.max.x ||
    bounds.min.y < limits.min.y || bounds.max.y > limits.max.y ||
    bounds.min.z < limits.min.z || bounds.max.z > limits.max.z;
}

function updateHelpers() {
  if (!caseRoot) return;
  caseRoot.updateMatrixWorld(true);
  const caseBounds = computeCabinetBounds();
  if (!caseBoxHelper) {
    caseBoxHelper = new THREE.Box3Helper(new THREE.Box3(), 0x64748b);
    scene.add(caseBoxHelper);
  }
  caseBoxHelper.box.copy(caseBounds);
  caseBoxHelper.updateMatrixWorld(true);

  const innerBounds = getCaseBounds();
  if (!innerBoundsHelper) {
    innerBoundsHelper = new THREE.Box3Helper(new THREE.Box3(), 0x38bdf8);
    scene.add(innerBoundsHelper);
  }
  innerBoundsHelper.box.copy(innerBounds);
  innerBoundsHelper.updateMatrixWorld(true);

  const allParts = [...mountedParts.values()].flat();
  const partBounds = new Map(allParts.map((part) => [part.uuid, computeBounds(part)]));
  const collided = new Set();
  const ramParts = mountedParts.get('ram') || [];
  for (const ram of ramParts) {
    const ramBounds = partBounds.get(ram.uuid);
    for (const slot of ['gpu', 'cooler']) {
      for (const other of mountedParts.get(slot) || []) {
        if (ramBounds.intersectsBox(partBounds.get(other.uuid))) {
          collided.add(ram.uuid);
          collided.add(other.uuid);
        }
      }
    }
  }

  for (const part of allParts) {
    const bounds = partBounds.get(part.uuid);
    const outside = isOutside(bounds, innerBounds);
    const collision = collided.has(part.uuid);
    const helper = partBoxHelpers.get(part.uuid);
    if (!helper) continue;
    helper.box.copy(bounds);
    helper.material.color.setHex(outside ? 0xef4444 : collision ? 0xf97316 : 0x2ed18b);
    helper.updateMatrixWorld(true);
    part.userData.boundsStatus = outside
      ? 'FUERA del límite interno'
      : collision
        ? 'COLISIÓN RAM / GPU / cooler'
        : 'Dentro del gabinete';
  }
}

function initializeScene() {
  scene = new THREE.Scene();
  scene.background = new THREE.Color('#070b13');
  camera = new THREE.PerspectiveCamera(35, 1, 0.005, 20);
  camera.position.set(0.52, 0.46, 0.78);
  renderer = new THREE.WebGLRenderer({ canvas, antialias: true, alpha: false });
  renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 1.5));
  renderer.outputColorSpace = THREE.SRGBColorSpace;
  renderer.toneMapping = THREE.ACESFilmicToneMapping;
  renderer.toneMappingExposure = 1.05;
  scene.add(new THREE.HemisphereLight(0xc8ddff, 0x18202d, 2.2));
  const key = new THREE.DirectionalLight(0xffffff, 3.2);
  key.position.set(1.7, 2.4, 2.5);
  scene.add(key);
  const fill = new THREE.DirectionalLight(0x49b8ff, 1.4);
  fill.position.set(-1.5, 1.2, -1.6);
  scene.add(fill);
  const grid = new THREE.GridHelper(1.2, 24, 0x334155, 0x1e293b);
  grid.position.y = -0.002;
  scene.add(grid);

  orbitControls = new OrbitControls(camera, renderer.domElement);
  orbitControls.enableDamping = false;
  orbitControls.minDistance = 0.25;
  orbitControls.maxDistance = 2.8;
  transformControls = new TransformControls(camera, renderer.domElement);
  transformControls.setSize(0.8);
  transformControls.translationSnap = 0.001;
  scene.add(transformControls.getHelper());
  orbitControls.addEventListener('change', requestRender);
  transformControls.addEventListener('change', requestRender);
  transformControls.addEventListener('objectChange', requestRender);
  transformControls.addEventListener('dragging-changed', (event) => {
    orbitControls.enabled = !event.value;
  });
  window.addEventListener('resize', resize);
  canvas.addEventListener('pointerdown', onPointerDown);
  canvas.addEventListener('pointerup', onPointerUp);
  document.addEventListener('keydown', onKeyDown);
  resize();
}

function resize() {
  if (!renderer) return;
  const width = Math.max(1, canvas.clientWidth);
  const height = Math.max(1, canvas.clientHeight);
  renderer.setSize(width, height, false);
  camera.aspect = width / height;
  camera.updateProjectionMatrix();
  requestRender();
}

function fillSelectors() {
  caseSelect.replaceChildren();
  for (const caseName of CASES) {
    if (!manifest.case.variants?.[caseName]) continue;
    const option = document.createElement('option');
    option.value = caseName;
    option.textContent = caseName;
    caseSelect.appendChild(option);
  }
  cameraSelect.replaceChildren();
  for (const preset of CAMERA_PRESETS) {
    if (!manifest.camara_presets?.[preset]) continue;
    const option = document.createElement('option');
    option.value = preset;
    option.textContent = preset;
    cameraSelect.appendChild(option);
  }
}

function setCameraPreset(preset, moveCamera) {
  if (cameraSelect.value !== preset) cameraSelect.value = preset;
  const value = manifest.camara_presets[preset];
  if (!value) return;
  if (moveCamera) {
    camera.position.fromArray(value.pos);
    orbitControls.target.fromArray(value.target);
    camera.fov = value.fov;
    camera.updateProjectionMatrix();
    orbitControls.update();
  }
  requestRender();
}

async function changeCase(caseName) {
  const revision = ++caseLoadRevision;
  transformControls.detach();
  selectedPart = null;
  mountedParts.clear();
  for (const helper of partBoxHelpers.values()) {
    scene.remove(helper);
    helper.geometry.dispose();
    helper.material.dispose();
  }
  partBoxHelpers.clear();
  if (caseBoxHelper) {
    scene.remove(caseBoxHelper);
    caseBoxHelper.geometry.dispose();
    caseBoxHelper.material.dispose();
    caseBoxHelper = null;
  }
  if (innerBoundsHelper) {
    scene.remove(innerBoundsHelper);
    innerBoundsHelper.geometry.dispose();
    innerBoundsHelper.material.dispose();
    innerBoundsHelper = null;
  }
  if (caseRoot) scene.remove(caseRoot);
  activeCase = caseName;
  caseRoot = null;
  setStatus(`Cargando gabinete ${caseName}…`);
  try {
    const gltf = await loadGltf(manifest.case.variants[caseName]);
    if (revision !== caseLoadRevision) return;
    caseRoot = gltf.scene.clone(true);
    caseRoot.name = 'calibration_case';
    caseRoot.userData.caseVariant = caseName;
    scene.add(caseRoot);
    const cameraName = cameraSelect.value || 'general';
    setCameraPreset(cameraName, true);
    for (const [slot, defaultId] of Object.entries(DEFAULT_CHOICES)) {
      const validChoice = choices.has(defaultId)
        ? choices.get(defaultId)
        : choicesBySlot.get(slot)?.[0];
      if (!validChoice) throw new Error(`No hay una variante cargable para ${slot}.`);
      const mounted = await mountChoice(validChoice, revision);
      if (mounted.length) mountedParts.set(slot, mounted);
    }
    const first = mountedParts.get('gpu')?.[0] || mountedParts.get('placa')?.[0] || null;
    selectPart(first);
    partSelect.value = first ? selectedChoiceForPart(first) : '';
    setStatus(`Gabinete ${caseName} listo. Cajas: verde dentro, rojo fuera, naranja colisión RAM.`);
    requestRender();
  } catch (error) {
    if (revision === caseLoadRevision) setStatus(error.message, true);
  }
}

function onPointerDown(event) {
  pointerDown.set(event.pointerId, { x: event.clientX, y: event.clientY });
}

function onPointerUp(event) {
  const start = pointerDown.get(event.pointerId);
  pointerDown.delete(event.pointerId);
  if (!start || transformControls.dragging ||
      Math.hypot(event.clientX - start.x, event.clientY - start.y) > 5) return;
  const rect = canvas.getBoundingClientRect();
  pointer.set(
    ((event.clientX - rect.left) / rect.width) * 2 - 1,
    -((event.clientY - rect.top) / rect.height) * 2 + 1
  );
  raycaster.setFromCamera(pointer, camera);
  const hit = raycaster.intersectObject(caseRoot, true)
    .map((intersection) => getPartRoot(intersection.object))
    .find(Boolean);
  if (hit) selectPart(hit);
}

function onKeyDown(event) {
  if (!selectedPart || event.ctrlKey || event.metaKey || event.altKey ||
      ['SELECT', 'INPUT', 'TEXTAREA'].includes(document.activeElement?.tagName)) return;
  const key = event.key.toLowerCase();
  const modes = { w: 'translate', e: 'rotate', r: 'scale' };
  if (modes[key]) {
    transformControls.setMode(modes[key]);
    document.querySelectorAll('[data-mode]').forEach((button) => {
      button.setAttribute('aria-pressed', String(button.dataset.mode === modes[key]));
    });
    event.preventDefault();
    requestRender();
    return;
  }
  if (!event.key.startsWith('Arrow')) return;
  const direction = event.key === 'ArrowUp' || event.key === 'ArrowRight' ? 1 : -1;
  if (event.shiftKey) {
    selectedPart.position.z += direction * 0.001;
  } else if (event.key === 'ArrowLeft' || event.key === 'ArrowRight') {
    selectedPart.position.x += direction * 0.001;
  } else {
    selectedPart.position.y += direction * 0.001;
  }
  event.preventDefault();
  requestRender();
}

async function saveCalibration() {
  saveButton.disabled = true;
  setStatus('Guardando calibración y creando respaldos…');
  try {
    const payload = currentPayload();
    const response = await fetch('/api/save-calibration', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload)
    });
    const result = await response.json();
    if (!response.ok || !result.ok) throw new Error(result.error || `HTTP ${response.status}`);
    const savedVariant = manifest.slots[payload.slot].variants[payload.variant];
    manifest.slots[payload.slot].variants[payload.variant] = {
      ...(typeof savedVariant === 'string' ? { file: savedVariant } : savedVariant),
      ...payload.transform,
      caseProfiles: {
        ...(savedVariant.caseProfiles || {}),
        [activeCase]: payload.transform
      }
    };
    manifest.camara_presets[cameraSelect.value] = {
      pos: payload.cameraPreset.pos,
      target: payload.cameraPreset.target,
      fov: payload.cameraPreset.fov
    };
    anchors.caseProfiles = anchors.caseProfiles || {};
    anchors.caseProfiles[activeCase] = { ...anchors.caseProfiles[activeCase], ...snapshotAnchors() };
    setStatus(`Guardado. Respaldos: ${result.backups.join(' · ')}`);
  } catch (error) {
    setStatus(`No se pudo guardar: ${error.message}`, true);
  } finally {
    saveButton.disabled = false;
    requestRender();
  }
}

async function copyJson() {
  try {
    await navigator.clipboard.writeText(JSON.stringify(currentPayload(), null, 2));
    setStatus('JSON de la calibración copiado.');
  } catch (error) {
    setStatus(`No se pudo copiar el JSON: ${error.message}`, true);
  }
}

async function start() {
  [OrbitControls, TransformControls] = await loadControls();
  initializeScene();
  const [manifestResponse, anchorsResponse] = await Promise.all([
    fetch(new URL('parts_manifest.json', ASSET_ROOT)),
    fetch(new URL('parts/anchors.json', ASSET_ROOT))
  ]);
  if (!manifestResponse.ok) throw new Error(`No se pudo leer parts_manifest.json (HTTP ${manifestResponse.status}).`);
  if (!anchorsResponse.ok) throw new Error(`No se pudo leer anchors.json (HTTP ${anchorsResponse.status}).`);
  [manifest, anchors] = await Promise.all([manifestResponse.json(), anchorsResponse.json()]);
  resolveChoices();
  fillSelectors();
  caseSelect.value = 'default';
  cameraSelect.value = 'general';

  caseSelect.addEventListener('change', () => void changeCase(caseSelect.value));
  partSelect.addEventListener('change', async () => {
    const choice = choices.get(partSelect.value);
    if (!choice || !caseRoot) return;
    try {
      const mounted = await mountChoice(choice);
      const selected = mounted[0] || null;
      selectPart(selected);
      setStatus(`Variante ${choice.file} montada en ${activeCase}.`);
    } catch (error) {
      setStatus(error.message, true);
    }
  });
  cameraSelect.addEventListener('change', () => setCameraPreset(cameraSelect.value, true));
  document.querySelectorAll('[data-mode]').forEach((button) => {
    button.addEventListener('click', () => {
      transformControls.setMode(button.dataset.mode);
      document.querySelectorAll('[data-mode]').forEach((item) => {
        item.setAttribute('aria-pressed', String(item === button));
      });
      canvas.focus();
      requestRender();
    });
  });
  document.getElementById('camera-save').addEventListener('click', () => {
    const value = {
      pos: camera.position.toArray(),
      target: orbitControls.target.toArray(),
      fov: camera.fov
    };
    manifest.camara_presets[cameraSelect.value] = value;
    setStatus(`Vista actual lista para guardar en el preset ${cameraSelect.value}.`);
    requestRender();
  });
  document.getElementById('copy-button').addEventListener('click', () => void copyJson());
  saveButton.addEventListener('click', () => void saveCalibration());
  syncButton.addEventListener('click', () => void syncToAndroid());
  await changeCase('default');
}

async function syncToAndroid() {
  const confirmed = window.confirm(
    'Copiar los GLB generados al proyecto Android y ejecutar su validador? Los JSON se copian solo si la calibración usa una fuente externa.'
  );
  if (!confirmed) return;
  syncButton.disabled = true;
  setStatus('Sincronizando recursos y ejecutando validate_parts_manifest.js…');
  try {
    const response = await fetch('/api/sync-to-android', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ confirm: true })
    });
    const result = await response.json();
    if (!response.ok || !result.ok) throw new Error(result.error || `HTTP ${response.status}`);
    const validationSummary = result.validation.trim().split(/\r?\n/).slice(-1)[0];
    setStatus(
      `Sincronizados ${result.copied.length} GLB. ${validationSummary}`,
      !/Manifest válido:.*0 warning\(s\)\./.test(validationSummary)
    );
  } catch (error) {
    setStatus(`Sincronización fallida: ${error.message}`, true);
  } finally {
    syncButton.disabled = false;
  }
}

start().catch((error) => {
  setStatus(`Error al iniciar el calibrador: ${error.message}`, true);
  console.error(error);
});
