import * as THREE from 'three';
import { GLTFLoader } from 'three/addons/loaders/GLTFLoader.js';
import * as SkeletonUtils from 'three/addons/utils/SkeletonUtils.js';

const canvas = document.getElementById('canvas');
const params = new URLSearchParams(location.search);
const assetRoot = new URL('../', location.href).href;
let reduceMotion = params.get('reduceMotion') === '1';
const diagnosticsEnabled = params.get('diagnostics') === '1';
const debugEnabled = params.get('debug') === '1';
const mode = params.get('mode') || 'single';
const singleModel = params.get('model');
const rotationSpeed = Number(params.get('rotationSpeed') || '0') * Math.PI / 180;
const bridge = window.AndroidBridge;
const loader = new GLTFLoader();
const gltfCache = new Map();
const activeAnimations = new Set();
const slotRevisions = Object.create(null);
const ghostRevisions = new Map();
const recentFocusObjectBySlot = new Map();
const ghostSlots = new Set();
const pendingPartSlots = new Set();
const pendingPartRequests = new Map();
let commandChain = Promise.resolve();
const requiredGhostSlots = new Set(['placa', 'cpu', 'ram', 'ssd', 'psu']);
const raycaster = new THREE.Raycaster();
const pointer = new THREE.Vector2();
const tempPosition = new THREE.Vector3();
const cameraTarget = new THREE.Vector3(0, 0.22, -0.02);
let renderer;
let scene;
let camera;
let stageRoot;
let tableMesh;
let deskMesh;
let caseRoot;
let debugCaseHelper = null;
let debugBadge = null;
const debugPartHelpers = new Map();
let manifest;
let anchorConfig;
let selectedSlot = null;
let outlineNodes = [];
let animationFrame = 0;
let visible = true;
let pausedAt = null;
let pointerDown = null;
const pointers = new Map();
let pinchDistance = 0;
let dragging = false;
let singleRoot = null;
let motionTime = 0;
let lastFrameTime = performance.now();
let modelMotion = [];
let modelMixer = null;
let mixerRoot = null;
let modelClips = [];
let modelLoaded = false;
let sceneReadyNotified = false;
let viewMode = 'free';
let orbitRadius = 1.2;
let orbitPhi = 0.6;
let orbitTheta = 1.1;
let caseRevision = 0;
let finalShowcase = false;
let fullShowcaseMode = false;
let hudHidden = false;
let cameraTransition = null;
let loadingStateNotified = false;
let lastFocusedSlot = 'general';
let lastStorageAnchorName = null;
let lastShowcasePinsEmit = 0;
const cinematicStage = {
  focusSlot: null,
  buildComplete: false,
  materials: [],
  fans: [],
  focusTarget: new THREE.Vector3(0, 0.22, -0.02),
  lightPositionTarget: new THREE.Vector3(0.18, 0.42, 0.28),
  focusRadius: 0.04,
  spotAngleTarget: Math.PI / 4.2,
  keyLight: null,
  fillLight: null,
  rimLight: null,
  spotLight: null,
  floorGlow: null,
  reflectiveFloor: null
};

function emit(type, payload = {}) {
  if (!bridge || typeof bridge.onEvent !== 'function') return;
  bridge.onEvent(JSON.stringify({ type, ...payload }));
}

if (diagnosticsEnabled) {
  window.addEventListener('error', (event) => {
    emit('jsError', {
      message: event.message || event.error?.message || 'Error de JavaScript no especificado.',
      source: event.filename || '',
      line: Number(event.lineno) || 0
    });
  });

  window.addEventListener('unhandledrejection', (event) => {
    const reason = event.reason;
    const stackLocation = String(reason?.stack || '')
      .match(/((?:https?:\/\/|file:\/\/)[^\s)]+):(\d+):\d+/);
    emit('jsError', {
      message: reason?.message || String(reason || 'Promesa rechazada sin manejar.'),
      source: reason?.fileName || stackLocation?.[1] || 'unhandledrejection',
      line: Number(reason?.lineNumber || stackLocation?.[2]) || 0
    });
  });
}

function reportLoadingState() {
  const isLoading = pendingPartSlots.size > 0;
  if (isLoading === loadingStateNotified) return;
  loadingStateNotified = isLoading;
  if (typeof bridge?.onLoadingStateChanged === 'function') {
    bridge.onLoadingStateChanged(isLoading);
  } else {
    emit('loadingStateChanged', { isLoading });
  }
}

function addPendingPartSlot(slot) {
  const wasLoading = pendingPartSlots.size > 0;
  pendingPartSlots.add(slot);
  if (!wasLoading) reportLoadingState();
}

function removePendingPartSlot(slot) {
  const wasLoading = pendingPartSlots.size > 0;
  pendingPartSlots.delete(slot);
  if (wasLoading && pendingPartSlots.size === 0) reportLoadingState();
}

function clearPendingPartSlots() {
  if (pendingPartSlots.size === 0) return;
  pendingPartSlots.clear();
  reportLoadingState();
}

function emitPartError(slot, path, error) {
  emit('partError', {
    slot,
    path: path || '',
    msg: error?.message || String(error || 'No se pudo cargar el componente.')
  });
}

function serial(name, fn) {
  return (...args) => {
    commandChain = commandChain.then(() => fn(...args))
      .catch((error) => emitPartError(name, '', error));
    return commandChain;
  };
}

function concurrent(name, fn) {
  return (...args) => fn(...args).catch((error) => emitPartError(name, '', error));
}

function loadGltf(path) {
  const assetPath = path.replace(/^3d\//, '');
  const url = new URL(assetPath, assetRoot).href;
  if (gltfCache.has(url)) return gltfCache.get(url);
  const promise = new Promise((resolve, reject) => {
    loader.load(
      url,
      (gltf) => {
        requestRender();
        resolve(gltf);
      },
      undefined,
      (error) => {
        gltfCache.delete(url);
        reject(error);
      }
    );
  });
  gltfCache.set(url, promise);
  return promise;
}

function loadAsset(path) {
  return loadGltf(path).then((gltf) => {
    return gltf.scene;
  });
}

function easeOut(value) {
  const x1 = 0.23, y1 = 1, x2 = 0.32, y2 = 1;
  const cx = 3 * x1;
  const bx = 3 * (x2 - x1) - cx;
  const ax = 1 - cx - bx;
  const cy = 3 * y1;
  const by = 3 * (y2 - y1) - cy;
  const ay = 1 - cy - by;
  let t = value;
  for (let i = 0; i < 6; i += 1) {
    const error = ((ax * t + bx) * t + cx) * t - value;
    const derivative = (3 * ax * t + 2 * bx) * t + cx;
    if (Math.abs(error) < 1e-5 || Math.abs(derivative) < 1e-6) break;
    t -= error / derivative;
  }
  return ((ay * t + by) * t + cy) * t;
}

function requestRender() {
  if (!visible || animationFrame) return;
  animationFrame = requestAnimationFrame(renderFrame);
}

function updateCinematicStage(delta) {
  const blend = 1 - Math.exp(-6 * delta);
  const focused = Boolean(cinematicStage.focusSlot);
  const showcase = fullShowcaseMode;
  let changing = false;
  for (const state of cinematicStage.materials) {
    if (!state.root.parent && state.root !== caseRoot) continue;
    const active = focused && state.slot === cinematicStage.focusSlot;
    const target = showcase ? 1 : focused && !active ? 0.22 : 1;
    state.factor += (target - state.factor) * blend;
    if (Math.abs(target - state.factor) > 0.002) changing = true;
    if (state.material.color && state.baseColor) {
      state.material.color.copy(state.baseColor).multiplyScalar(state.factor);
    }
    if (state.material.emissive && state.baseEmissive) {
      state.material.emissive.copy(state.baseEmissive).multiplyScalar(state.factor);
      state.material.emissiveIntensity = state.baseEmissiveIntensity *
        (state.isRgb ? (cinematicStage.buildComplete ? 1.25 : active ? 1.5 : 0.18) : 1);
    }
    if (state.isGlass) {
      const opacityFactor = showcase ? 0.82 : focused ? 0.12 : cinematicStage.buildComplete ? 0.82 : 0.45;
      state.material.opacity = state.baseOpacity * opacityFactor;
    }
    state.rimUniforms.intensity.value = showcase ? 0.5 : focused ? (active ? 1.15 : 0.06) :
      cinematicStage.buildComplete ? 0.5 : 0.16;
  }

  const keyTarget = showcase ? 2.4 : cinematicStage.buildComplete ? 2.0 : focused ? 0.95 : 1.45;
  const fillTarget = showcase ? 1.8 : cinematicStage.buildComplete ? 1.15 : focused ? 0.35 : 0.72;
  const rimTarget = showcase ? 1.8 : cinematicStage.buildComplete ? 1.5 : focused ? 2.2 : 0.85;
  const spotTarget = showcase ? 0 : focused ? 5.5 : cinematicStage.buildComplete ? 1.15 : 0.15;
  const keyLight = cinematicStage.keyLight;
  const fillLight = cinematicStage.fillLight;
  const rimLight = cinematicStage.rimLight;
  const spotLight = cinematicStage.spotLight;
  if (keyLight) {
    keyLight.intensity += (keyTarget - keyLight.intensity) * blend;
    if (Math.abs(keyTarget - keyLight.intensity) > 0.01) changing = true;
  }
  if (fillLight) {
    fillLight.intensity += (fillTarget - fillLight.intensity) * blend;
    if (Math.abs(fillTarget - fillLight.intensity) > 0.01) changing = true;
  }
  if (rimLight) {
    rimLight.intensity += (rimTarget - rimLight.intensity) * blend;
    if (Math.abs(rimTarget - rimLight.intensity) > 0.01) changing = true;
  }
  if (spotLight) {
    spotLight.intensity += (spotTarget - spotLight.intensity) * blend;
    if (Math.abs(spotTarget - spotLight.intensity) > 0.01) changing = true;
    spotLight.angle += (cinematicStage.spotAngleTarget - spotLight.angle) * blend;
    if (Math.abs(cinematicStage.spotAngleTarget - spotLight.angle) > 0.002) changing = true;
  }
  if (cinematicStage.spotLight) {
    if (
      cinematicStage.spotLight.position.distanceToSquared(
        cinematicStage.lightPositionTarget
      ) > 0.000001 ||
      cinematicStage.spotLight.target.position.distanceToSquared(
        cinematicStage.focusTarget
      ) > 0.000001
    ) changing = true;
    cinematicStage.spotLight.position.lerp(cinematicStage.lightPositionTarget, blend);
    cinematicStage.spotLight.target.position.lerp(cinematicStage.focusTarget, blend);
  }
  if (cinematicStage.floorGlow) {
    const floorTarget = focused ? 0.38 : cinematicStage.buildComplete ? 0.58 : 0.3;
    cinematicStage.floorGlow.material.uniforms.uOpacity.value +=
      (floorTarget - cinematicStage.floorGlow.material.uniforms.uOpacity.value) * blend;
  }
  if (cinematicStage.buildComplete && !reduceMotion) {
    for (const fan of cinematicStage.fans) {
      fan.node.rotation.y += fan.speed * delta;
    }
  }
  return changing;
}

function renderFrame(now) {
  animationFrame = 0;
  if (!visible || !renderer) return;
  const delta = Math.min(Math.max((now - lastFrameTime) / 1000, 0), 0.05);
  lastFrameTime = now;
  motionTime += delta;
  if (!reduceMotion && rotationSpeed !== 0 && singleRoot) {
    singleRoot.rotation.y += rotationSpeed * delta;
  }
  const deskOpacityChanging = updateDeskOpacity();
  if (!reduceMotion) {
    if (modelMixer) modelMixer.update(delta);
    else updateModelMotion(motionTime);
  }
  const cinematicChanging = updateCinematicStage(delta);

  for (const animation of activeAnimations) {
    const raw = Math.min((now - animation.startedAt) / animation.duration, 1);
    animation.update(easeOut(raw));
    if (raw === 1) activeAnimations.delete(animation);
  }
  if (debugEnabled) {
    updateDebugHelpers();
    updateDebugBadge();
  }
  renderer.render(scene, camera);
  if (fullShowcaseMode) emitShowcasePins();
  if (modelLoaded && !sceneReadyNotified) {
    sceneReadyNotified = true;
    if (typeof bridge?.onSceneReady === 'function') bridge.onSceneReady();
    else emit('sceneReady');
  }
  if (
    activeAnimations.size > 0 ||
    deskOpacityChanging ||
    cinematicChanging ||
    (!reduceMotion &&
      (rotationSpeed !== 0 && singleRoot || modelMixer || modelMotion.length > 0 ||
        finalShowcase || cinematicStage.buildComplete))
  ) {
    requestRender();
  }
}

function resize() {
  if (!renderer || !camera) return;
  const width = Math.max(1, canvas.clientWidth);
  const height = Math.max(1, canvas.clientHeight);
  renderer.setSize(width, height, false);
  renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 1.5));
  camera.aspect = width / height;
  camera.updateProjectionMatrix();
  requestRender();
}

function animate(duration, update, finish) {
  if (reduceMotion || duration <= 0) {
    update(1);
    if (finish) finish();
    requestRender();
    return;
  }
  const animation = {
    startedAt: performance.now(),
    duration,
    update: (progress) => {
      update(progress);
      if (progress === 1 && finish) finish();
    }
  };
  activeAnimations.add(animation);
  requestRender();
  return animation;
}

function addEnvironment() {
  scene = new THREE.Scene();
  scene.background = new THREE.Color(0x050507);
  scene.fog = new THREE.FogExp2(0x080a10, 0.55);
  camera = new THREE.PerspectiveCamera(30, 1, 0.005, 50);
  camera.position.set(0.52, 0.46, 0.78);
  camera.lookAt(cameraTarget);

  cinematicStage.fillLight = new THREE.HemisphereLight(0x94cfff, 0x10121a, 0.72);
  scene.add(cinematicStage.fillLight);
  const keyLight = new THREE.DirectionalLight(0xffffff, 1.6);
  keyLight.position.set(2.5, 4, 3);
  keyLight.castShadow = false;
  cinematicStage.keyLight = keyLight;
  scene.add(keyLight);
  cinematicStage.rimLight = new THREE.PointLight(0x24ffd0, 0.85, 1.6, 2);
  cinematicStage.rimLight.position.set(-0.45, 0.42, -0.22);
  scene.add(cinematicStage.rimLight);
  cinematicStage.spotLight = new THREE.SpotLight(0xfff8ee, 0.15, 2.2, Math.PI / 4.2, 0.65, 1.4);
  cinematicStage.spotLight.position.copy(cinematicStage.lightPositionTarget);
  cinematicStage.spotLight.castShadow = false;
  cinematicStage.spotLight.target.position.copy(cinematicStage.focusTarget);
  scene.add(cinematicStage.spotLight, cinematicStage.spotLight.target);

  const floorGlowMaterial = new THREE.ShaderMaterial({
    transparent: true,
    depthWrite: false,
    uniforms: {
      uColor: { value: new THREE.Color(0x263044) },
      uOpacity: { value: 0.3 }
    },
    vertexShader: `
      varying vec2 vUv;
      void main() {
        vUv = uv;
        gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.0);
      }
    `,
    fragmentShader: `
      uniform vec3 uColor;
      uniform float uOpacity;
      varying vec2 vUv;
      void main() {
        float radius = distance(vUv, vec2(0.5));
        float falloff = 1.0 - smoothstep(0.02, 0.5, radius);
        gl_FragColor = vec4(uColor, falloff * uOpacity);
      }
    `
  });
  cinematicStage.floorGlow = new THREE.Mesh(
    new THREE.PlaneGeometry(1.8, 1.35),
    floorGlowMaterial
  );
  cinematicStage.floorGlow.rotation.x = -Math.PI / 2;
  cinematicStage.floorGlow.position.y = -0.012;
  scene.add(cinematicStage.floorGlow);

  cinematicStage.reflectiveFloor = new THREE.Mesh(
    new THREE.PlaneGeometry(1.8, 1.35),
    new THREE.MeshPhysicalMaterial({
      color: 0x111721,
      metalness: 0.32,
      roughness: 0.28,
      clearcoat: 0.24,
      clearcoatRoughness: 0.38,
      transparent: true,
      opacity: 0.72,
      side: THREE.DoubleSide
    })
  );
  cinematicStage.reflectiveFloor.rotation.x = -Math.PI / 2;
  cinematicStage.reflectiveFloor.position.y = -0.018;
  scene.add(cinematicStage.reflectiveFloor);

  tableMesh = new THREE.Mesh(
    new THREE.BoxGeometry(2.4, 0.08, 1.8),
    new THREE.MeshStandardMaterial({
      color: 0x11151c,
      roughness: 0.3,
      metalness: 0.42
    })
  );
  tableMesh.position.set(0, -0.1, 0);
  tableMesh.visible = false;
  tableMesh.receiveShadow = true;
  scene.add(tableMesh);
  deskMesh = new THREE.Mesh(
    new THREE.PlaneGeometry(2.4, 1.8),
    new THREE.ShadowMaterial({ color: 0x64748b, opacity: 0.28, transparent: true })
  );
  deskMesh.rotation.x = -Math.PI / 2;
  deskMesh.position.y = 0;
  deskMesh.receiveShadow = true;
  deskMesh.visible = false;
  scene.add(deskMesh);
  stageRoot = new THREE.Group();
  scene.add(stageRoot);
}

function registerCinematicRoot(root, slot) {
  if (!root) return;
  root.traverse((node) => {
    if (node.isMesh) {
      const source = Array.isArray(node.material) ? node.material : [node.material];
      let materials = source;
      if (!(slot === 'case' && node.userData.caseMaterial)) {
        materials = source.map((material) => material.clone());
        node.material = Array.isArray(node.material) ? materials : materials[0];
        if (slot === 'case') {
          node.userData.cinematicMaterials = materials;
        } else {
          if (!node.userData.ownedMaterials) node.userData.ownedMaterials = [];
          node.userData.ownedMaterials.push(...materials);
        }
      }
      materials.forEach((material) => {
        const rimUniforms = {
          color: { value: new THREE.Color(0x24ffd0) },
          intensity: { value: 0 }
        };
        const originalCompile = material.onBeforeCompile;
        material.onBeforeCompile = function (shader, rendererInstance) {
          originalCompile.call(this, shader, rendererInstance);
          shader.uniforms.uTacnaRimColor = rimUniforms.color;
          shader.uniforms.uTacnaRimIntensity = rimUniforms.intensity;
          shader.fragmentShader = shader.fragmentShader.replace(
            '#include <output_fragment>',
            `float tacnaRim = pow(1.0 - max(dot(normalize(normal), normalize(vViewPosition)), 0.0), 2.2);
             outgoingLight += uTacnaRimColor * tacnaRim * uTacnaRimIntensity;
             #include <output_fragment>`
          );
          shader.fragmentShader = shader.fragmentShader.replace(
            '#include <common>',
            '#include <common>\nuniform vec3 uTacnaRimColor;\nuniform float uTacnaRimIntensity;'
          );
        };
        material.customProgramCacheKey = () => 'tacna-cinematic-rim-v1';
        material.userData.tacnaRimUniforms = rimUniforms;
        material.needsUpdate = true;
        const isGlass = /glass_panel|glass/i.test(node.name);
        const isRgb = /rgb_ring|rgb_bar|vrm_led|led/i.test(node.name);
        cinematicStage.materials.push({
          root,
          slot,
          node,
          material,
          baseColor: material.color?.clone() || null,
          baseEmissive: material.emissive?.clone() || null,
          baseOpacity: material.opacity,
          baseEmissiveIntensity: material.emissiveIntensity || 1,
          factor: 1,
          isGlass,
          isRgb,
          rimUniforms
        });
      });
    }
    if (/^fan_blades(?:_|$)/i.test(node.name)) {
      cinematicStage.fans.push({
        root,
        node,
        speed: 5.2 + cinematicStage.fans.length % 3
      });
    }
  });
}

function unregisterCinematicRoot(root) {
  for (let index = cinematicStage.materials.length - 1; index >= 0; index -= 1) {
    if (cinematicStage.materials[index].root === root) {
      cinematicStage.materials.splice(index, 1);
    }
  }
  for (let index = cinematicStage.fans.length - 1; index >= 0; index -= 1) {
    if (cinematicStage.fans[index].root === root) {
      cinematicStage.fans.splice(index, 1);
    }
  }
}

function slotPosition(slot, index = 0) {
  return slotPositionInRoot(caseRoot, slot, index);
}

function slotPositionInRoot(root, slot, index = 0) {
  const definition = manifest?.slots?.[slot];
  const anchorName = definition?.anchors?.[index] || definition?.anchor;
  const anchor = anchorName ? root?.getObjectByName(anchorName) : null;
  if (!root) return null;
  if (!anchor && anchorName) {
    const profile = anchorConfig?.caseProfiles?.[root.userData.caseVariant];
    const position = profile?.[anchorName] || anchorConfig?.[anchorName];
    return Array.isArray(position) && position.length === 3
      ? new THREE.Vector3(position[0], position[1], position[2])
      : null;
  }
  if (!anchor) return null;
  root.updateMatrixWorld(true);
  anchor.getWorldPosition(tempPosition);
  return root.worldToLocal(tempPosition.clone());
}

function normalizeSlot(slot) {
  if (slot === 'mobo') return 'placa';
  if (slot === 'storage') return 'ssd';
  return slot;
}

function removeGhost(slot) {
  const ghost = caseRoot?.getObjectByName(`ghost_${slot}`);
  if (!ghost) return;
  ghost.parent?.remove(ghost);
  ghost.traverse((node) => {
    if (node.userData.ghostOutline) {
      node.geometry.dispose();
      node.material.dispose();
    } else if (node.userData.ghostMaterial) {
      const materials = Array.isArray(node.material) ? node.material : [node.material];
      materials.forEach((material) => material.dispose());
    }
  });
}

function addRequiredGhost(slot) {
  if (!requiredGhostSlots.has(slot)) return;
  ghostSlots.add(slot);
  removeGhost(slot);
  void showGhost(slot);
}

async function showGhost(slot) {
  if (!caseRoot || !manifest?.slots?.[slot] || !ghostSlots.has(slot) ||
      caseRoot.getObjectByName(`ghost_${slot}`)) return;
  const revision = (ghostRevisions.get(slot) || 0) + 1;
  ghostRevisions.set(slot, revision);
  const path = variantPath(slot, 'default');
  if (!path) {
    emitPartError(slot, '', 'No existe un modelo guía para esta ranura.');
    return;
  }
  try {
    const template = await loadAsset(path);
    if (!caseRoot || !ghostSlots.has(slot) ||
        ghostRevisions.get(slot) !== revision ||
        caseRoot.getObjectByName(`ghost_${slot}`)) return;
    const position = slotPosition(slot, 0);
    if (!position) return;
    const ghost = SkeletonUtils.clone(template);
    ghost.name = `ghost_${slot}`;
    ghost.userData.slot = slot;
    placePart(ghost, slot, 'default', position);
    const ghostEdges = [];
    ghost.traverse((node) => {
      if (!node.isMesh) return;
      node.userData.slot = slot;
      const sourceMaterials = Array.isArray(node.material) ? node.material : [node.material];
      const materials = sourceMaterials.map(() => new THREE.MeshStandardMaterial({
        color: 0xf97316,
        emissive: 0xc2410c,
        emissiveIntensity: 0.16,
        transparent: true,
        opacity: 0.16,
        depthWrite: false
      }));
      node.material = Array.isArray(node.material) ? materials : materials[0];
      node.userData.ghostMaterial = true;
      const edgesGeometry = new THREE.EdgesGeometry(node.geometry, 20);
      if (edgesGeometry.getAttribute('position').count === 0) {
        edgesGeometry.dispose();
        return;
      }
      const edges = new THREE.LineSegments(
        edgesGeometry,
        new THREE.LineBasicMaterial({
          color: 0xf97316,
          transparent: true,
          opacity: 0.9,
          depthWrite: false
        })
      );
      edges.name = '__ghost_outline';
      edges.userData.ghostOutline = true;
      edges.renderOrder = 2;
      ghostEdges.push({ node, edges });
    });
    ghostEdges.forEach(({ node, edges }) => node.add(edges));
    caseRoot.add(ghost);
    if (lastFocusedSlot === slot) focus(slot);
    requestRender();
  } catch (error) {
    if (ghostSlots.has(slot) && ghostRevisions.get(slot) === revision) {
      emitPartError(slot, path, error);
    }
  }
}

function setGhostSlots(ghostList) {
  const requested = new Set(
    (Array.isArray(ghostList) ? ghostList : [])
      .map(normalizeSlot)
      .filter((slot) => requiredGhostSlots.has(slot) && manifest?.slots?.[slot])
  );
  for (const slot of ghostSlots) {
    if (!requested.has(slot) && !pendingPartSlots.has(slot)) {
      ghostRevisions.set(slot, (ghostRevisions.get(slot) || 0) + 1);
      removeGhost(slot);
      ghostSlots.delete(slot);
    }
  }
  for (const slot of requested) {
    ghostSlots.add(slot);
    const installed = slot === 'ram'
      ? caseRoot?.getObjectByName('part_ram_1')
      : slot === 'ssd'
        ? caseRoot?.getObjectByName('part_ssd') ||
          caseRoot?.getObjectByName('part_ssd_sata')
      : caseRoot?.getObjectByName(`part_${slot}`);
    if (installed) {
      ghostSlots.delete(slot);
      removeGhost(slot);
    } else {
      void showGhost(slot);
    }
  }
  requestRender();
}

function removeOutline() {
  for (const node of outlineNodes) {
    if (node.parent) node.parent.remove(node);
    node.geometry.dispose();
    node.material.dispose();
  }
  outlineNodes = [];
  selectedSlot = null;
}

function addOutline(root, color = 0x2ed18b) {
  removeOutline();
  if (!root) return;
  selectedSlot = root.userData.slot || null;
  const meshes = [];
  root.traverse((node) => {
    if (!node.isMesh || node.name === '__outline') return;
    meshes.push(node);
  });
  meshes.forEach((node) => {
    const shell = new THREE.Mesh(
      node.geometry.clone(),
      new THREE.MeshBasicMaterial({ color, side: THREE.BackSide })
    );
    shell.name = '__outline';
    shell.scale.multiplyScalar(1.035);
    node.add(shell);
    outlineNodes.push(shell);
  });
  requestRender();
}

function variantPath(slot, variant) {
  return resolveVariant(slot, variant)?.path || null;
}

function resolveVariant(slot, variant) {
  const definition = manifest?.slots?.[slot];
  if (!definition) return null;
  const variants = definition.variants || {};
  const requested = variant == null ? 'default' : String(variant);
  const requestedValue = variants[requested] || null;
  const value = requestedValue || variants.default;
  const path = typeof value === 'string' ? value : value?.file || value?.path || null;
  if (!path) return null;
  return {
    path,
    variant: requestedValue ? requested : 'default',
    fallback: !requestedValue && requested !== 'default'
  };
}

function variantTransform(slot, variant) {
  const variants = manifest?.slots?.[slot]?.variants || {};
  const value = variants[variant] || variants.default;
  if (!value || typeof value !== 'object') return null;
  const caseProfile = value.caseProfiles?.[caseRoot?.userData.caseVariant];
  return caseProfile ? { ...value, ...caseProfile } : value;
}

function placePart(part, slot, variant, position) {
  const transform = variantTransform(slot, variant);
  const scale = transform?.scale || [1, 1, 1];
  const rotation = transform?.rotation || [0, 0, 0];
  const offset = transform?.offset || [0, 0, 0];
  part.position.set(
    position.x + offset[0],
    position.y + offset[1],
    position.z + offset[2]
  );
  part.rotation.set(rotation[0], rotation[1], rotation[2]);
  part.scale.set(scale[0], scale[1], scale[2]);
}

function configureCaseSkeleton(root) {
  const caseOutlines = [];
  root.traverse((node) => {
    if (!node.isMesh) return;
    node.castShadow = false;
    node.receiveShadow = true;
    const source = Array.isArray(node.material) ? node.material : [node.material];
    const materials = source.map(() => new THREE.MeshStandardMaterial({
      color: 0xcbd5e1,
      transparent: true,
      opacity: 0.30,
      roughness: 0.72,
      metalness: 0.08,
      depthWrite: false,
      side: THREE.DoubleSide
    }));
    node.material = Array.isArray(node.material) ? materials : materials[0];
    node.userData.caseMaterial = true;
    const edges = new THREE.LineSegments(
      new THREE.EdgesGeometry(node.geometry, 18),
      new THREE.LineBasicMaterial({
        color: 0x94a3b8,
        transparent: true,
        opacity: 0.72,
        depthWrite: false
      })
    );
    edges.userData.caseOutline = true;
    edges.renderOrder = 1;
    caseOutlines.push({ node, edges });
  });
  caseOutlines.forEach(({ node, edges }) => node.add(edges));
}

function updateDebugHelpers() {
  if (!debugEnabled || !scene || !caseRoot) return;
  if (!debugCaseHelper) {
    debugCaseHelper = new THREE.Box3Helper(new THREE.Box3(), 0x38bdf8);
    scene.add(debugCaseHelper);
  }
  const caseBounds = new THREE.Box3();
  caseRoot.traverse((node) => {
    if (!node.isMesh || nearestSlot(node)) return;
    node.updateWorldMatrix(true, false);
    caseBounds.expandByObject(node);
  });
  debugCaseHelper.box.copy(caseBounds);
  debugCaseHelper.updateMatrixWorld(true);

  const visibleHelpers = new Set();
  caseRoot.children.forEach((part) => {
    if (!part.userData.slot || part.name.startsWith('ghost_')) return;
    visibleHelpers.add(part.uuid);
    let helper = debugPartHelpers.get(part.uuid);
    if (!helper) {
      helper = new THREE.Box3Helper(new THREE.Box3(), 0x2ed18b);
      debugPartHelpers.set(part.uuid, helper);
      scene.add(helper);
    }
    part.updateWorldMatrix(true, true);
    helper.box.setFromObject(part);
    helper.updateMatrixWorld(true);
  });
  for (const [uuid, helper] of debugPartHelpers) {
    if (visibleHelpers.has(uuid)) continue;
    helper.parent?.remove(helper);
    helper.geometry.dispose();
    helper.material.dispose();
    debugPartHelpers.delete(uuid);
  }

  if (!debugBadge) {
    debugBadge = document.createElement('div');
    debugBadge.setAttribute('aria-label', 'Telemetría de cámara 3D');
    Object.assign(debugBadge.style, {
      position: 'fixed',
      left: '10px',
      bottom: '10px',
      zIndex: '20',
      padding: '6px 8px',
      border: '1px solid rgba(148, 163, 184, 0.55)',
      borderRadius: '6px',
      background: 'rgba(11, 17, 32, 0.88)',
      color: '#F8FAFC',
      font: '11px/1.4 monospace',
      pointerEvents: 'none',
      whiteSpace: 'pre'
    });
    document.body.appendChild(debugBadge);
  }
}

function updateDebugBadge() {
  if (!debugEnabled || !debugBadge || !camera) return;
  const format = (vector) => vector.toArray().map((value) => value.toFixed(3)).join(', ');
  debugBadge.textContent =
    `cam.pos [${format(camera.position)}]\ncam.target [${format(cameraTarget)}]`;
}

function disposeCaseMaterialCopies(root) {
  root.traverse((node) => {
    node.userData.cinematicMaterials?.forEach((material) => material.dispose());
    delete node.userData.cinematicMaterials;
    if (node.userData.ghostOutline || node.userData.caseOutline) {
      node.geometry.dispose();
      node.material.dispose();
    } else if (node.userData.ghostMaterial || node.userData.caseMaterial) {
      const materials = Array.isArray(node.material) ? node.material : [node.material];
      materials.forEach((material) => material.dispose());
    }
  });
}

async function setCase(variant = null, shouldRestoreFocus = true) {
  if (!caseRoot || !manifest?.case) return;
  const revision = ++caseRevision;
  const selectedVariant = variant || 'default';
  const casePath = manifest.case.variants?.[selectedVariant] || manifest.case.file;
  addPendingPartSlot('case');
  try {
    const template = await loadAsset(casePath);
    if (revision !== caseRevision) return;
    const pendingRequests = [...pendingPartRequests.entries()];
    const slots = new Set([
      ...Object.keys(manifest?.slots || {}),
      ...Object.keys(slotRevisions)
    ]);
    slots.forEach((slot) => {
      slotRevisions[slot] = (slotRevisions[slot] || 0) + 1;
    });
    for (const slot of ghostSlots) {
      ghostRevisions.set(slot, (ghostRevisions.get(slot) || 0) + 1);
      removeGhost(slot);
    }
    clearPendingPartSlots();
    pendingPartRequests.clear();
    const nextRoot = SkeletonUtils.clone(template);
    nextRoot.name = 'gabinete';
    nextRoot.userData.caseVariant = selectedVariant;
    const priorRoot = caseRoot;
    const installedParts = priorRoot.children.filter(
      (child) => child.userData.slot && child.userData.slot !== 'case' &&
        !child.name.startsWith('ghost_')
    );
    installedParts.forEach((part) => {
      unregisterCinematicRoot(part);
      priorRoot.remove(part);
    });
    unregisterCinematicRoot(priorRoot);
    nextRoot.rotation.copy(priorRoot.rotation);
    nextRoot.traverse((node) => {
      if (node.isMesh) {
        node.castShadow = true;
        node.receiveShadow = true;
      }
      if (node.name === 'glass_panel' && node.isMesh && node.material) {
        node.visible = true;
        const materials = Array.isArray(node.material) ? node.material : [node.material];
        materials.forEach((material) => {
          material.transparent = true;
          material.opacity = 0.22;
          material.blending = THREE.NormalBlending;
          material.depthWrite = false;
          material.needsUpdate = true;
        });
      }
      if (node.name === 'shroud_window') node.visible = true;
    });
    if (selectedVariant === 'default') configureCaseSkeleton(nextRoot);
    stopModelMixer();
    stageRoot.remove(priorRoot);
    caseRoot = nextRoot;
    stageRoot.add(caseRoot);
    registerCinematicRoot(caseRoot, 'case');
    if (debugEnabled) updateDebugHelpers();
    requestRender();
    installedParts.forEach((part) => {
      const slot = part.userData.slot;
      const mountSlot = part.userData.mountSlot || slot;
      const ramIndex = part.name.match(/^part_ram_(\d+)$/);
      const anchorIndex = Number(part.userData.anchorIndex) ||
        (ramIndex ? Number(ramIndex[1]) - 1 : 0);
      const position = slotPositionInRoot(nextRoot, mountSlot, anchorIndex);
      if (position) {
        part.userData.anchorIndex = anchorIndex;
        placePart(part, mountSlot, part.userData.variant || 'default', position);
      } else {
        emitPartError(slot, '', `No se encontró el ancla al cambiar de gabinete.`);
      }
      mountPart(part, slot, part.userData.path || '');
    });
    syncCables();
    disposeCaseMaterialCopies(priorRoot);
    modelClips = template.animations || [];
    mixerRoot = caseRoot;
    if (modelClips.length > 0 && !reduceMotion) startModelMixer();
    ghostSlots.forEach((slot) => {
      removeGhost(slot);
      void showGhost(slot);
    });
    pendingRequests.forEach(([slot, request]) => {
      if (slot === 'cables') return;
      if (request.kind === 'ram') {
        void setRamVariants(request.variants);
      } else if (request.kind === 'storage') {
        void setStorageVariants(request.variants);
      } else {
        void setPart(slot, request.variant);
      }
    });
    if (shouldRestoreFocus) focus(lastFocusedSlot);
    requestRender();
  } catch (error) {
    if (revision === caseRevision) removePendingPartSlot('case');
    emitPartError('case', casePath, error);
  }
}

function configureSolidPart(part, slot) {
  part.traverse((node) => {
    if (!node.isMesh) return;
    node.castShadow = true;
    node.userData.slot = slot;
    const sourceMaterials = Array.isArray(node.material) ? node.material : [node.material];
    let copied = false;
    const materials = sourceMaterials.map((material) => {
      if (!material.transparent && material.opacity === 1 && material.depthWrite) return material;
      const copy = material.clone();
      copy.transparent = false;
      copy.opacity = 1;
      copy.depthWrite = true;
      copy.needsUpdate = true;
      if (!node.userData.ownedMaterials) node.userData.ownedMaterials = [];
      node.userData.ownedMaterials.push(copy);
      copied = true;
      return copy;
    });
    if (copied) node.material = Array.isArray(node.material) ? materials : materials[0];
  });
}

function configureRgbRam(part) {
  const rgbBar = part.getObjectByName('rgb_bar');
  if (!rgbBar?.isMesh) return;
  const source = Array.isArray(rgbBar.material) ? rgbBar.material : [rgbBar.material];
  const materials = source.map((material) => {
    const copy = material.clone();
    if (copy.emissive) copy.emissive.set(0x24ffd0);
    copy.emissiveIntensity = 1.6;
    return copy;
  });
  rgbBar.material = Array.isArray(rgbBar.material) ? materials : materials[0];
  rgbBar.userData.ownedMaterials = materials;
}

function forceRenderFrames(afterSecondFrame) {
  renderFrame(performance.now());
  requestAnimationFrame(() => {
    renderFrame(performance.now());
    afterSecondFrame?.();
  });
}

function disposeOwnedPartMaterials(part) {
  part.traverse((node) => {
    node.userData.ownedMaterials?.forEach((material) => material.dispose());
    delete node.userData.ownedMaterials;
  });
}

function emitPartMounted(part, slot, path) {
  emit('partMounted', {
    slot,
    variant: part.userData.variant || 'default',
    path,
    position: part.position.toArray(),
    rotation: [part.rotation.x, part.rotation.y, part.rotation.z],
    scale: part.scale.toArray()
  });
}

function mountPart(part, slot, path, revision = slotRevisions[slot]) {
  caseRoot.add(part);
  if (part.parent !== caseRoot || revision !== slotRevisions[slot]) return;
  registerCinematicRoot(part, slot);
  if (debugEnabled) updateDebugHelpers();
  emitPartMounted(part, slot, path);
  confirmPartMounted(slot);
  requestRender();
}

function confirmPartMounted(slot) {
  if (slot !== 'ram' && slot !== 'ssd') removePendingPartSlot(slot);
  ghostSlots.delete(slot);
  ghostRevisions.set(slot, (ghostRevisions.get(slot) || 0) + 1);
  removeGhost(slot);
  requestRender();
}

function finishPendingPartRequest(slot, request, revision) {
  if (slotRevisions[slot] !== revision || pendingPartRequests.get(slot) !== request) return;
  pendingPartRequests.delete(slot);
  removePendingPartSlot(slot);
}

function removeInstalledParts(slot) {
  const names = slot === 'ram'
    ? ['part_ram_1', 'part_ram_2', 'part_ram_3', 'part_ram_4']
    : slot === 'ssd'
      ? ['part_ssd', 'part_ssd_extra', 'part_ssd_sata', 'part_ssd_sata_extra']
      : [`part_${slot}`];
  names.forEach((name) => {
    const installed = caseRoot?.getObjectByName(name);
    if (installed) {
      unregisterCinematicRoot(installed);
      installed.parent?.remove(installed);
      disposeOwnedPartMaterials(installed);
    }
  });
}

function clearSlot(slot, keepGhost = false, keepInstalled = false) {
  const revision = (slotRevisions[slot] || 0) + 1;
  slotRevisions[slot] = revision;
  recentFocusObjectBySlot.delete(slot);
  if (!keepGhost) {
    ghostRevisions.set(slot, (ghostRevisions.get(slot) || 0) + 1);
    removeGhost(slot);
  }

  if (!keepInstalled) removeInstalledParts(slot);
  if (selectedSlot === slot) removeOutline();
  requestRender();
  return revision;
}

async function loadSlotTemplate(slot, variant, revision) {
  const requested = resolveVariant(slot, variant);
  if (!requested) {
    emitPartError(slot, String(variant || ''), 'No existe esa variante en parts_manifest.json.');
    return null;
  }
  if (requested.fallback) {
    emit('partFallback', { slot, variant: String(variant), path: requested.path });
  }

  try {
    const template = await loadAsset(requested.path);
    if (slotRevisions[slot] !== revision) return null;
    return { template, variant: requested.variant, path: requested.path };
  } catch (error) {
    if (slotRevisions[slot] !== revision) return null;
    const fallback = resolveVariant(slot, 'default');
    if (!fallback || fallback.path === requested.path) {
      emitPartError(slot, requested.path, error);
      return null;
    }

    emit('partFallback', { slot, variant: String(variant), path: fallback.path });
    try {
      const template = await loadAsset(fallback.path);
      if (slotRevisions[slot] !== revision) return null;
      return { template, variant: fallback.variant, path: fallback.path };
    } catch (fallbackError) {
      if (slotRevisions[slot] === revision) {
        emitPartError(slot, fallback.path, fallbackError);
      }
      return null;
    }
  }
}

async function setPart(slot, variant) {
  slot = normalizeSlot(slot);
  if (!caseRoot) {
    emitPartError(slot, '', 'El gabinete todavía no está disponible.');
    return;
  }
  if (!manifest?.slots?.[slot]) {
    emitPartError(slot, '', 'La ranura no existe en parts_manifest.json.');
    return;
  }
  if (slot === 'ram') {
    return setRamVariants(variant == null ? [] : [String(variant)]);
  }
  if (slot === 'ssd') {
    return setStorageVariants(variant == null ? [] : [String(variant)]);
  }

  const installed = caseRoot.getObjectByName(`part_${slot}`);
  if (
    variant != null &&
    installed?.userData.requestedVariant === String(variant)
  ) {
    recentFocusObjectBySlot.set(slot, installed.name);
    if (selectedSlot === slot) addOutline(installed);
    if (lastFocusedSlot === slot) focus(slot);
    return;
  }

  const revision = clearSlot(slot, variant != null);
  if (variant == null) {
    pendingPartRequests.delete(slot);
    removePendingPartSlot(slot);
    if (requiredGhostSlots.has(slot)) {
      ghostSlots.add(slot);
      void showGhost(slot);
    }
    if (slot !== 'cables') syncCables();
    return;
  }
  const request = { kind: 'single', variant: String(variant) };
  pendingPartRequests.set(slot, request);
  addPendingPartSlot(slot);
  ghostSlots.delete(slot);
  const loaded = await loadSlotTemplate(slot, variant, revision);
  if (revision !== slotRevisions[slot]) return;
  if (!loaded) {
    finishPendingPartRequest(slot, request, revision);
    if (!caseRoot.getObjectByName(`part_${slot}`)) addRequiredGhost(slot);
    if (slot !== 'cables') syncCables();
    return;
  }
  const position = slotPosition(slot);
  if (!position) {
    finishPendingPartRequest(slot, request, revision);
    emitPartError(slot, loaded.path, `No se encontró el ancla para ${slot}.`);
    if (!caseRoot.getObjectByName(`part_${slot}`)) addRequiredGhost(slot);
    if (slot !== 'cables') syncCables();
    return;
  }
  const part = SkeletonUtils.clone(loaded.template);
  part.name = `part_${slot}`;
  part.userData.slot = slot;
  part.userData.variant = loaded.variant;
  part.userData.requestedVariant = String(variant);
  part.userData.path = loaded.path;
  placePart(part, slot, loaded.variant, position);
  if (slot === 'ram' && loaded.variant === 'rgb') configureRgbRam(part);
  configureSolidPart(part, slot);
  removeInstalledParts(slot);
  mountPart(part, slot, loaded.path, revision);
  recentFocusObjectBySlot.set(slot, part.name);
  finishPendingPartRequest(slot, request, revision);
  if (selectedSlot === slot) addOutline(part);
  if (lastFocusedSlot === slot) focus(slot);
  if (slot === 'cables') updateCableVisibility(part);
  else syncCables();
}

function updateCableVisibility(part) {
  const caseVariant = caseRoot?.userData.caseVariant || 'default';
  const selectedLayout = caseVariant === 'gamer_vidrio'
    ? 'layout_gamer_vidrio'
    : 'layout_default';
  const hasBoard = Boolean(caseRoot?.getObjectByName('part_placa'));
  const hasPsu = Boolean(caseRoot?.getObjectByName('part_psu'));
  const hasCpu = Boolean(caseRoot?.getObjectByName('part_cpu'));
  const hasGpu = Boolean(caseRoot?.getObjectByName('part_gpu'));
  const hasSata = Boolean(
    caseRoot?.getObjectByName('part_ssd_sata') ||
    caseRoot?.getObjectByName('part_ssd_sata_extra')
  );
  const layoutReady = hasBoard && hasPsu;
  part.children.forEach((layout) => {
    if (layout.name !== 'layout_default' && layout.name !== 'layout_gamer_vidrio') return;
    layout.visible = layout.name === selectedLayout && layoutReady;
    if (!layout.visible) return;
    layout.children.forEach((bundle) => {
      if (bundle.name === 'cable_atx24') bundle.visible = layoutReady;
      else if (bundle.name === 'cable_eps8') bundle.visible = layoutReady && hasCpu;
      else if (bundle.name === 'cable_sata_data' || bundle.name === 'cable_sata_power') {
        bundle.visible = layoutReady && hasSata;
      } else if (bundle.name === 'cable_pcie_power') {
        bundle.visible = hasPsu && hasGpu;
      }
    });
  });
  requestRender();
}

function syncCables() {
  if (!caseRoot) return;
  const cables = caseRoot.getObjectByName('part_cables');
  if (cables || pendingPartSlots.has('cables')) void setPart('cables', null);
}

async function setRamVariants(variants) {
  if (!caseRoot) return;
  const selected = (Array.isArray(variants) ? variants : [])
    .map((variant) => String(variant))
    .slice(0, 2);
  const revision = clearSlot('ram', selected.length > 0);
  if (selected.length === 0) {
    pendingPartRequests.delete('ram');
    removePendingPartSlot('ram');
    addRequiredGhost('ram');
    return;
  }
  const request = { kind: 'ram', variants: selected };
  pendingPartRequests.set('ram', request);
  addPendingPartSlot('ram');
  ghostSlots.delete('ram');
  const loaded = await Promise.all(
    selected.map((variant) => loadSlotTemplate('ram', variant, revision))
  );
  if (revision !== slotRevisions.ram) return;
  removePendingPartSlot('ram');
  if (pendingPartRequests.get('ram') === request) pendingPartRequests.delete('ram');
  let mountedCount = 0;
  loaded.forEach((entry, index) => {
    if (!entry || revision !== slotRevisions.ram) return;
    const anchorIndex = index === 0 ? 0 : 2;
    const position = slotPosition('ram', anchorIndex);
    if (!position) {
      emitPartError('ram', entry.path, `No se encontró el ancla slot_ram_${anchorIndex + 1}.`);
      return;
    }
    const module = SkeletonUtils.clone(entry.template);
    module.name = `part_ram_${index + 1}`;
    module.userData.slot = 'ram';
    module.userData.variant = entry.variant;
    module.userData.anchorIndex = anchorIndex;
    module.userData.path = entry.path;
    placePart(module, 'ram', entry.variant, position);
    if (entry.variant === 'rgb') configureRgbRam(module);
    configureSolidPart(module, 'ram');
    mountPart(module, 'ram', entry.path, revision);
    recentFocusObjectBySlot.set('ram', module.name);
    mountedCount += 1;
  });
  if (mountedCount === 0) {
    addRequiredGhost('ram');
  } else if (lastFocusedSlot === 'ram') {
    focus('ram');
  }
}

function namedAnchorPosition(name) {
  const profile = anchorConfig?.caseProfiles?.[caseRoot?.userData.caseVariant];
  const position = profile?.[name] || anchorConfig?.[name];
  return Array.isArray(position) && position.length === 3
    ? new THREE.Vector3(position[0], position[1], position[2])
    : null;
}

async function setStorageVariants(variants) {
  if (!caseRoot) return;
  const selected = (Array.isArray(variants) ? variants : [])
    .map((variant) => String(variant))
    .slice(0, 2);
  const revision = clearSlot('ssd', selected.length > 0);
  slotRevisions.ssd_sata = revision;
  const mountIndices = new Map();
  lastStorageAnchorName = null;
  selected.forEach((variant) => {
    if (variant === 'hdd') return;
    const mountSlot = variant === 'sata' || variant === 'ssd_sata' ? 'ssd_sata' : 'ssd';
    const anchorIndex = mountIndices.get(mountSlot) || 0;
    mountIndices.set(mountSlot, anchorIndex + 1);
    const definition = manifest?.slots?.[mountSlot];
    lastStorageAnchorName = definition?.anchors?.[anchorIndex] || definition?.anchor || null;
  });
  if (selected.length === 0) {
    pendingPartRequests.delete('ssd');
    removePendingPartSlot('ssd');
    addRequiredGhost('ssd');
    syncCables();
    return;
  }
  const request = { kind: 'storage', variants: selected };
  pendingPartRequests.set('ssd', request);
  addPendingPartSlot('ssd');
  ghostSlots.delete('ssd');
  const loaded = await Promise.all(
    selected.map(async (variant) => {
      if (variant === 'hdd') {
        emitPartError(
          'ssd',
          '',
          'No hay un modelo 3D HDD disponible; la selección se conserva en la proforma.'
        );
        return null;
      }
      const isSata = variant === 'sata' || variant === 'ssd_sata';
      const mountSlot = isSata ? 'ssd_sata' : 'ssd';
      const entry = await loadSlotTemplate(mountSlot, variant, revision);
      return entry ? { ...entry, mountSlot, isSata } : null;
    })
  );
  if (revision !== slotRevisions.ssd) return;
  removePendingPartSlot('ssd');
  if (pendingPartRequests.get('ssd') === request) pendingPartRequests.delete('ssd');
  mountIndices.clear();
  let mountedCount = 0;
  loaded.forEach((entry, index) => {
    if (!entry || revision !== slotRevisions.ssd) return;
    const anchorIndex = mountIndices.get(entry.mountSlot) || 0;
    mountIndices.set(entry.mountSlot, anchorIndex + 1);
    const position = slotPosition(entry.mountSlot, anchorIndex);
    if (!position) {
      emitPartError('ssd', entry.path, 'No se encontró el ancla para ssd.');
      return;
    }
    const drive = SkeletonUtils.clone(entry.template);
    drive.name = entry.isSata
      ? (anchorIndex === 0 ? 'part_ssd_sata' : 'part_ssd_sata_extra')
      : (anchorIndex === 0 ? 'part_ssd' : 'part_ssd_extra');
    drive.userData.slot = 'ssd';
    drive.userData.mountSlot = entry.mountSlot;
    drive.userData.variant = entry.variant;
    drive.userData.anchorIndex = anchorIndex;
    drive.userData.path = entry.path;
    if (!entry.isSata) {
      drive.traverse((node) => {
        if (!node.isMesh) return;
        const name = String(node.name || '').toLowerCase();
        if (/(cover|capsule|heatsink|shroud|shield|dissip|thermal|m2_cover)/.test(name)) {
          node.visible = false;
        }
      });
    }
    placePart(drive, entry.mountSlot, entry.variant, position);
    configureSolidPart(drive, 'ssd');
    mountPart(drive, 'ssd', entry.path, revision);
    recentFocusObjectBySlot.set('ssd', drive.name);
    mountedCount += 1;
  });
  if (mountedCount === 0) {
    const hasUnsupportedModel = selected.every((variant) => variant === 'hdd');
    if (hasUnsupportedModel) {
      removePendingPartSlot('ssd');
      removeGhost('ssd');
    } else {
      addRequiredGhost('ssd');
    }
  }
  if (mountedCount > 0 && lastFocusedSlot === 'ssd') focus('ssd');
  syncCables();
}

function emitShowcasePins() {
  if (!caseRoot || !camera || !renderer) return;
  const now = performance.now();
  if (now - lastShowcasePinsEmit < 45) return;
  lastShowcasePinsEmit = now;
  camera.updateMatrixWorld(true);
  const labels = {
    case: 'Gabinete',
    placa: 'Placa madre',
    cpu: 'Procesador',
    ram: 'Memoria RAM',
    gpu: 'Tarjeta gráfica',
    ssd: 'Almacenamiento',
    cooler: 'Refrigeración',
    psu: 'Fuente'
  };
  const slots = ['case', 'placa', 'cpu', 'ram', 'gpu', 'ssd', 'cooler', 'psu'];
  const pins = [];
  slots.forEach((slot) => {
    const bounds = new THREE.Box3();
    let found = false;
    if (slot === 'case') {
      bounds.setFromObject(caseRoot);
      found = !bounds.isEmpty();
    } else {
      caseRoot.children.forEach((child) => {
        if (child.userData.slot === slot) {
          child.updateWorldMatrix(true, true);
          bounds.expandByObject(child);
          found = true;
        }
      });
    }
    if (!found || bounds.isEmpty()) return;
    const center = bounds.getCenter(new THREE.Vector3());
    center.project(camera);
    if (center.z < -1 || center.z > 1) return;
    pins.push({
      slot,
      label: labels[slot],
      x: (center.x * 0.5 + 0.5),
      y: (-center.y * 0.5 + 0.5),
      visible: center.z >= -1 && center.z <= 1
    });
  });
  emit('showcasePinsUpdated', { pins });
}

function highlight(slot, color = 0x2ed18b) {
  removeOutline();
  if (!slot || !caseRoot) return;
  const target = slot === 'ram'
    ? caseRoot.getObjectByName('part_ram_1')
    : caseRoot.getObjectByName(`part_${slot}`) ||
      (slot === 'ssd' ? caseRoot.getObjectByName('part_ssd_sata') : null);
  if (!target) {
    selectedSlot = slot;
    requestRender();
    return;
  }
  addOutline(target, color);
}

function focus(preset = 'general') {
  lastFocusedSlot = preset || 'general';
  cinematicStage.focusSlot = preset === 'general' ? null : normalizeSlot(preset);
  const value = manifest?.camara_presets?.[preset] || manifest?.camara_presets?.general;
  if (!value) return;
  const fallbackTarget = new THREE.Vector3(...value.target);
  const focusObjects = [];
  const slot = cinematicStage.focusSlot;
  if (slot && caseRoot) {
    const recentName = recentFocusObjectBySlot.get(slot);
    const recentObject = recentName ? caseRoot.getObjectByName(recentName) : null;
    if (slot === 'ram') {
      caseRoot.children.forEach((child) => {
        if (child.userData.slot === 'ram' && child.name.startsWith('part_ram_')) {
          focusObjects.push(child);
        }
      });
    } else if (recentObject?.userData.slot === slot) {
      focusObjects.push(recentObject);
    } else {
      caseRoot.children.forEach((child) => {
        if (child.userData.slot === slot && child.userData.path) focusObjects.push(child);
      });
    }
    if (focusObjects.length === 0) {
      const ghost = caseRoot.getObjectByName(`ghost_${slot}`);
      if (ghost) focusObjects.push(ghost);
    }
  }

  const bounds = new THREE.Box3();
  let hasBounds = false;
  focusObjects.forEach((object) => {
    object.updateMatrixWorld(true);
    bounds.expandByObject(object);
    hasBounds = true;
  });
  let focusTarget = fallbackTarget;
  let radius = slot ? 0.04 : 0.2;
  if (hasBounds && !bounds.isEmpty()) {
    const sphere = bounds.getBoundingSphere(new THREE.Sphere());
    focusTarget = sphere.center;
    radius = Math.max(sphere.radius, 0.025);
  } else if (slot && caseRoot) {
    const anchorPosition = slot === 'ssd' && lastStorageAnchorName
      ? namedAnchorPosition(lastStorageAnchorName)
      : slotPosition(slot, 0);
    if (anchorPosition) {
      caseRoot.localToWorld(anchorPosition);
      focusTarget = anchorPosition;
    }
  }
  cinematicStage.focusTarget.copy(focusTarget);
  cinematicStage.focusRadius = radius;
  const presetTarget = new THREE.Vector3(...value.target);
  const coolerVariant = slot === 'cooler'
    ? String(recentFocusObjectBySlot.has(slot)
      ? caseRoot?.getObjectByName(recentFocusObjectBySlot.get(slot))?.userData.variant || ''
      : '')
    : '';
  const liquidCooler = slot === 'cooler' &&
    (coolerVariant.includes('liquida') || coolerVariant.includes('liquid') ||
      coolerVariant.includes('aio'));
  const viewPosition = liquidCooler
    ? new THREE.Vector3(
      focusTarget.x + 0.18,
      Math.max(focusTarget.y + radius * 1.35, 0.44),
      focusTarget.z + Math.max(radius * 3.2, 0.34)
    )
    : slot === 'ssd' && recentFocusObjectBySlot.get('ssd') === 'part_ssd_extra'
      ? new THREE.Vector3(focusTarget.x + 0.28, focusTarget.y - 0.08, focusTarget.z + 0.34)
    : new THREE.Vector3(...value.pos);
  const viewDirection = viewPosition
    .sub(presetTarget)
    .normalize();
  const lightDistance = Math.max(0.42, radius * 2.8);
  cinematicStage.lightPositionTarget
    .copy(focusTarget)
    .addScaledVector(viewDirection, lightDistance);
  cinematicStage.lightPositionTarget.y += radius * 0.45;
  cinematicStage.spotAngleTarget = THREE.MathUtils.clamp(
    Math.atan2(radius * 1.4, lightDistance),
    0.18,
    0.68
  );
  if (value.fov && camera.fov !== value.fov) {
    camera.fov = value.fov;
    camera.updateProjectionMatrix();
  }
  if (cameraTransition) activeAnimations.delete(cameraTransition);
  const from = camera.position.clone();
  const fromTarget = cameraTarget.clone();
  const toTarget = focusTarget.clone();
  let marginFactor = 1.45;
  if (slot === 'cooler' || slot === 'gpu' || liquidCooler) marginFactor = 1.65;
  const distance = hasBounds
    ? Math.max(radius / Math.sin(THREE.MathUtils.degToRad(camera.fov / 2)) * marginFactor, 0.36)
    : new THREE.Vector3(...value.pos).distanceTo(presetTarget) *
      (preset === 'general' ? 1.18 : 1.08);
  const to = toTarget.clone().addScaledVector(viewDirection, distance);
  const duration = reduceMotion ? 0 : 280;
  cameraTransition = animate(duration, (progress) => {
    camera.position.lerpVectors(from, to, progress);
    cameraTarget.lerpVectors(fromTarget, toTarget, progress);
    camera.lookAt(cameraTarget);
  }, () => {
    cameraTransition = null;
    syncOrbitFromCamera();
  });
}

function focusSlot(slotName) {
  focus(normalizeSlot(slotName));
}

function focusComponent(slotName) {
  const slot = normalizeSlot(String(slotName || ''));
  if (!caseRoot || (slot !== 'case' && !manifest?.slots?.[slot])) return false;
  focus(slot);
  requestRender();
  return true;
}

function setBuildCompleteMode(enabled) {
  const wasComplete = cinematicStage.buildComplete;
  cinematicStage.buildComplete = Boolean(enabled);
  finalShowcase = cinematicStage.buildComplete && !reduceMotion;
  if (cinematicStage.buildComplete) {
    setViewMode('free');
    if (tableMesh) tableMesh.visible = true;
    if (deskMesh) deskMesh.visible = false;
    focus('general');
  } else {
    finalShowcase = false;
    if (tableMesh) tableMesh.visible = false;
    if (deskMesh) deskMesh.visible = false;
    if (wasComplete) focus('general');
  }
  requestRender();
}

function setFullShowcaseMode(enabled) {
  fullShowcaseMode = Boolean(enabled);
  cinematicStage.buildComplete = fullShowcaseMode;
  cinematicStage.focusSlot = null;
  finalShowcase = fullShowcaseMode && !reduceMotion;
  if (fullShowcaseMode) {
    setViewMode('free');
    if (tableMesh) tableMesh.visible = true;
    if (deskMesh) deskMesh.visible = false;
    focus('general');
  } else {
    finalShowcase = false;
    if (tableMesh) tableMesh.visible = false;
  }
  requestRender();
}

function setHudHidden(enabled) {
  hudHidden = Boolean(enabled);
}

function syncOrbitFromCamera() {
  const offset = camera.position.clone().sub(cameraTarget);
  const spherical = new THREE.Spherical().setFromVector3(offset);
  orbitRadius = Math.max(0.2, spherical.radius);
  orbitPhi = spherical.phi;
  orbitTheta = spherical.theta;
}

function updateCameraOrbit() {
  camera.position.setFromSphericalCoords(orbitRadius, orbitPhi, orbitTheta).add(cameraTarget);
  camera.lookAt(cameraTarget);
}

function updateDeskOpacity() {
  if (!deskMesh) return false;
  deskMesh.visible = mode === 'assembler' && finalShowcase;
  if (tableMesh) tableMesh.visible = deskMesh.visible;
  if (!deskMesh.visible) return false;
  const material = deskMesh.material;
  const targetOpacity = 0.28;
  if (reduceMotion) {
    material.opacity = targetOpacity;
    return false;
  }
  material.opacity += (targetOpacity - material.opacity) * 0.18;
  return Math.abs(targetOpacity - material.opacity) > 0.002;
}

function setViewMode(nextMode) {
  if (cameraTransition) activeAnimations.delete(cameraTransition);
  cameraTransition = null;
  viewMode = 'free';
  orbitPhi = THREE.MathUtils.clamp(
    orbitPhi,
    0.08,
    Math.PI * 0.92
  );
  updateCameraOrbit();
  emit('viewMode', { mode: viewMode });
  requestRender();
}

function toggleViewMode() {
  setViewMode('free');
}

function startFinalShowcase() {
  if (!caseRoot) return;
  setBuildCompleteMode(true);
}

function clearAssembly() {
  if (!caseRoot) return;
  setBuildCompleteMode(false);
  const slots = new Set([
    ...Object.keys(manifest?.slots || {}),
    ...Object.keys(slotRevisions)
  ]);
  slots.forEach((slot) => {
    slotRevisions[slot] = (slotRevisions[slot] || 0) + 1;
  });
  for (const slot of ghostSlots) {
    ghostRevisions.set(slot, (ghostRevisions.get(slot) || 0) + 1);
    removeGhost(slot);
  }
  ghostSlots.clear();
  for (const child of [...caseRoot.children]) {
    if (child.userData.slot) {
      unregisterCinematicRoot(child);
      caseRoot.remove(child);
      disposeOwnedPartMaterials(child);
    }
  }
  clearPendingPartSlots();
  pendingPartRequests.clear();
  removeOutline();
  requestRender();
}

async function syncState(state = {}) {
  if (typeof state.reduceMotion === 'boolean') {
    window.TacnaStage?.setReduceMotion(state.reduceMotion);
  }
  if (state.caseStateKnown) {
    await setCase(state.caseVariant ?? null, false);
  }
  const parts = Object.entries(state.parts || {})
    .filter(([slot]) => slot !== 'case' && slot !== 'ram' && slot !== 'ssd');
  await Promise.all(parts.map(([slot, variant]) => setPart(slot, variant ?? null)));
  await Promise.all([
    setRamVariants(state.ramVariants || []),
    setStorageVariants(state.storageVariants || [])
  ]);
  setGhostSlots(state.ghostSlots || []);
  if (state.highlight) {
    highlight(state.highlight, state.highlightColor || 0x2ed18b);
  } else {
    highlight(null);
  }
  focus(state.focus || lastFocusedSlot);
  if (typeof state.buildCompleteMode === 'boolean') {
    setBuildCompleteMode(state.buildCompleteMode);
  }
}

function nearestSlot(object) {
  let node = object;
  while (node) {
    if (node.userData?.slot) return node.userData.slot;
    node = node.parent;
  }
  return null;
}

function onPointerDown(event) {
  pointers.set(event.pointerId, { x: event.clientX, y: event.clientY });
  if (pointers.size === 2) {
    const values = [...pointers.values()];
    pinchDistance = Math.hypot(values[0].x - values[1].x, values[0].y - values[1].y);
    dragging = true;
  }
  pointerDown = {
    x: event.clientX,
    y: event.clientY,
    lastX: event.clientX,
    lastY: event.clientY
  };
  dragging = pointers.size > 1;
  try {
    canvas.setPointerCapture(event.pointerId);
  } catch {
    clearPointerState();
  }
  event.preventDefault();
}

function onPointerMove(event) {
  if (pointers.has(event.pointerId)) {
    pointers.set(event.pointerId, { x: event.clientX, y: event.clientY });
  }
  if (pointers.size === 2) {
    const values = [...pointers.values()];
    const distance = Math.hypot(values[0].x - values[1].x, values[0].y - values[1].y);
    if (pinchDistance > 0) {
      orbitRadius = THREE.MathUtils.clamp(
        orbitRadius * (pinchDistance / Math.max(distance, 1)),
        0.25,
        3.5
      );
      updateCameraOrbit();
      requestRender();
    }
    pinchDistance = distance;
    event.preventDefault();
    return;
  }
  if (!pointerDown) return;
  const dx = event.clientX - pointerDown.lastX;
  const dy = event.clientY - pointerDown.lastY;
  pointerDown.lastX = event.clientX;
  pointerDown.lastY = event.clientY;
  if (Math.abs(event.clientX - pointerDown.x) + Math.abs(event.clientY - pointerDown.y) > 5) {
    dragging = true;
  }
  if (dragging && caseRoot) {
    orbitTheta += dx * 0.008;
    orbitPhi = THREE.MathUtils.clamp(
      orbitPhi + dy * 0.008,
      0.08,
      Math.PI * 0.92
    );
    updateCameraOrbit();
    requestRender();
  }
  event.preventDefault();
}

function onPointerUp(event) {
  pointers.delete(event.pointerId);
  if (pointers.size < 2) pinchDistance = 0;
  if (pointerDown && !dragging && mode === 'assembler' && !hudHidden && !fullShowcaseMode) {
    const rect = canvas.getBoundingClientRect();
    pointer.x = ((event.clientX - rect.left) / rect.width) * 2 - 1;
    pointer.y = -((event.clientY - rect.top) / rect.height) * 2 + 1;
    raycaster.setFromCamera(pointer, camera);
    const roots = caseRoot ? [caseRoot] : [];
    const hits = raycaster.intersectObjects(roots, true);
    const selectableHits = hits.filter((hit) =>
      hit.object.visible && !/glass_panel|glass|shroud_window/i.test(hit.object.name)
    );
    const hit = selectableHits.find((candidate) => {
      const slot = nearestSlot(candidate.object);
      return slot != null && slot !== 'case';
    })
      || selectableHits.find((candidate) => nearestSlot(candidate.object) === 'case');
    const slot = hit ? nearestSlot(hit.object) : null;
    if (slot) {
      highlight(slot);
      emit('partTapped', { slot });
    }
  }
  pointerDown = null;
  dragging = false;
  event.preventDefault();
}

function clearPointerState() {
  pointers.clear();
  pointerDown = null;
  pinchDistance = 0;
  dragging = false;
}

function installInput() {
  canvas.addEventListener('pointerdown', onPointerDown, { passive: false });
  canvas.addEventListener('pointermove', onPointerMove, { passive: false });
  canvas.addEventListener('pointerup', onPointerUp, { passive: false });
  canvas.addEventListener('pointercancel', clearPointerState);
  canvas.addEventListener('lostpointercapture', clearPointerState);
  window.addEventListener('blur', clearPointerState);
  canvas.addEventListener('wheel', (event) => {
    orbitRadius = THREE.MathUtils.clamp(
      orbitRadius * (event.deltaY > 0 ? 1.08 : 0.92),
      0.25,
      3.5
    );
    updateCameraOrbit();
    requestRender();
    event.preventDefault();
  }, { passive: false });
}

async function startAssembler() {
  addPendingPartSlot('case');
  try {
    const [manifestResponse, anchorsResponse] = await Promise.all([
      fetch(new URL('../parts_manifest.json', location.href)),
      fetch(new URL('../parts/anchors.json', location.href))
    ]);
    if (!manifestResponse.ok) throw new Error('No se pudo leer parts_manifest.json');
    if (!anchorsResponse.ok) throw new Error('No se pudo leer parts/anchors.json');
    [manifest, anchorConfig] = await Promise.all([
      manifestResponse.json(),
      anchorsResponse.json()
    ]);
    const gltf = await loadGltf(manifest.case.file);
    stopModelMixer();
    caseRoot = SkeletonUtils.clone(gltf.scene);
    caseRoot.userData.caseVariant = 'default';
    modelClips = gltf.animations || [];
    mixerRoot = caseRoot;
    if (modelClips.length > 0 && !reduceMotion) startModelMixer();
    caseRoot.name = 'gabinete';
    configureCaseSkeleton(caseRoot);
    registerCinematicRoot(caseRoot, 'case');
    caseRoot.traverse((node) => {
      if (node.isMesh) {
        node.castShadow = true;
        node.receiveShadow = true;
      }
    });
    stageRoot.add(caseRoot);
    if (debugEnabled) updateDebugHelpers();
    forceRenderFrames();
    if (deskMesh) deskMesh.visible = false;
    syncOrbitFromCamera();
    const anchors = new Set();
    caseRoot.traverse((node) => {
      if (node.name.startsWith('slot_')) anchors.add(node.name);
    });
    const required = Object.values(manifest.slots || {}).flatMap((definition) => (
      definition.anchors || (definition.anchor ? [definition.anchor] : [])
    ));
    const missing = required.filter((name) => !anchors.has(name));
    const virtualMissing = missing.filter((name) => {
      const position = anchorConfig?.caseProfiles?.default?.[name] || anchorConfig?.[name];
      return !Array.isArray(position) || position.length !== 3;
    });
    if (virtualMissing.length > 0) throw new Error(`Faltan anclas: ${virtualMissing.join(', ')}`);
    modelLoaded = true;
    emit('ready', { mode: 'assembler', anchors: [...anchors] });
    if (typeof bridge?.onStageReady === 'function') bridge.onStageReady();
    requestRender();
  } catch (error) {
    removePendingPartSlot('case');
    throw error;
  }
  removePendingPartSlot('case');
}

function centerAndScale(root) {
  root.updateMatrixWorld(true);
  const bounds = new THREE.Box3().setFromObject(root);
  const center = bounds.getCenter(new THREE.Vector3());
  root.position.sub(center);
  root.updateMatrixWorld(true);
  const centeredBounds = new THREE.Box3().setFromObject(root);
  const radius = centeredBounds.getBoundingSphere(new THREE.Sphere()).radius;
  const safeRadius = Number.isFinite(radius) && radius > 0 ? radius : 0.001;
  const distance = safeRadius /
    Math.sin(THREE.MathUtils.degToRad(camera.fov * 0.5)) * 1.12;
  cameraTarget.set(0, 0, 0);
  camera.position.set(1, 0.68, 1.35).normalize().multiplyScalar(distance);
  camera.lookAt(cameraTarget);
  camera.far = Math.max(50, distance * 4);
  camera.updateProjectionMatrix();
}

function addMotionTrack(root, name, type, options = {}) {
  const node = root.getObjectByName(name);
  if (!node) return;
  const track = {
    node,
    type,
    baseY: node.position.y,
    baseRotationY: node.rotation.y,
    baseScale: node.scale.clone(),
    speed: options.speed || 1,
    amplitude: options.amplitude || 0,
    phase: options.phase || 0,
    materials: []
  };
  if (type === 'wave') {
    node.traverse((child) => {
      if (!child.isMesh) return;
      const source = Array.isArray(child.material) ? child.material : [child.material];
      const cloned = source.map((material) => {
        const copy = material.clone();
        copy.transparent = true;
        copy.depthWrite = false;
        copy.opacity = material.opacity;
        return copy;
      });
      child.material = Array.isArray(child.material) ? cloned : cloned[0];
      track.materials.push(...cloned);
    });
  }
  modelMotion.push(track);
}

function configureModelMotion(root, asset) {
  modelMotion = [];
  const name = asset.split('/').pop().replace(/\.glb$/i, '');
  if (name === 'nucleo_carga') {
    addMotionTrack(root, 'ring_outer', 'spin', { speed: 0.34 });
    addMotionTrack(root, 'ring_inner', 'spin', { speed: -0.52 });
  } else if (name === 'flota_hardware') {
    addMotionTrack(root, 'floating_items', 'float', { speed: 1.1, amplitude: 0.012 });
    addMotionTrack(root, 'fan_left', 'spin', { speed: 0.45 });
    addMotionTrack(root, 'fan_right', 'spin', { speed: -0.42 });
    addMotionTrack(root, 'ring_tilt_spin', 'spin', { speed: 0.2 });
  } else if (name === 'caja_pedido') {
    addMotionTrack(root, 'beacon', 'float', { speed: 1.2, amplitude: 0.01 });
    addMotionTrack(root, 'beacon_ring', 'spin', { speed: 0.32 });
  } else if (name === 'consola_admin') {
    addMotionTrack(root, 'shield_group', 'spin', { speed: 0.15 });
    if (!root.getObjectByName('shield_group')) {
      addMotionTrack(root, 'shield', 'spin', { speed: 0.15 });
    }
    addMotionTrack(root, 'halo_ring', 'pulse', { speed: 1.2, amplitude: 0.025 });
  } else if (name === 'router_senal') {
    ['wave_1', 'wave_2', 'wave_3'].forEach((wave, index) => {
      addMotionTrack(root, wave, 'wave', {
        speed: 2.4,
        amplitude: 0.12,
        phase: index * 0.8
      });
    });
  }
}

function updateModelMotion(time) {
  for (const track of modelMotion) {
    const { node, type, baseY, baseRotationY, baseScale, speed, amplitude, phase } = track;
    if (type === 'spin') {
      node.rotation.y = baseRotationY + time * speed;
    } else if (type === 'float') {
      node.position.y = baseY + Math.sin(time * speed + phase) * amplitude;
    } else {
      const pulse = (Math.sin(time * speed + phase) + 1) * 0.5;
      const scale = type === 'wave' ? 0.88 + pulse * amplitude : 1 + pulse * amplitude;
      node.scale.set(baseScale.x * scale, baseScale.y * scale, baseScale.z * scale);
      if (type === 'wave') {
        for (const material of track.materials) material.opacity = 0.2 + pulse * 0.8;
      }
    }
  }
}

async function startSingleModel() {
  if (!singleModel) throw new Error('No se especificó el modelo');
  stopModelMixer();
  const gltf = await loadGltf(singleModel);
  singleRoot = gltf.scene;
  modelClips = gltf.animations || [];
  mixerRoot = singleRoot;
  if (tableMesh) tableMesh.visible = false;
  centerAndScale(singleRoot);
  singleRoot.traverse((node) => {
    if (node.isMesh) {
      node.castShadow = true;
      node.receiveShadow = true;
    }
  });
  stageRoot.add(singleRoot);
  if (modelClips.length > 0) {
    if (!reduceMotion) startModelMixer();
    modelMotion = [];
  } else {
    configureModelMotion(singleRoot, singleModel);
  }
  modelLoaded = true;
  emit('ready', { mode: 'single', model: singleModel });
  if (typeof bridge?.onStageReady === 'function') bridge.onStageReady();
  requestRender();
}

function startModelMixer() {
  if (reduceMotion || !mixerRoot || modelClips.length === 0 || modelMixer) return;
  modelMixer = new THREE.AnimationMixer(mixerRoot);
  const cycleClip = THREE.AnimationClip.findByName(modelClips, 'ciclo_4s') || modelClips[0];
  const action = modelMixer.clipAction(cycleClip);
  action.timeScale = 0.85;
  action.play();
}

function stopModelMixer() {
  if (modelMixer && mixerRoot) {
    modelMixer.stopAllAction();
    modelMixer.uncacheRoot(mixerRoot);
  }
  modelMixer = null;
}

window.TacnaStage = {
  setPart: concurrent('setPart', setPart),
  setRamVariants: concurrent('setRamVariants', setRamVariants),
  confirmPartMounted,
  setCase: concurrent('setCase', setCase),
  setStorageVariants: concurrent('setStorageVariants', setStorageVariants),
  syncState: serial('syncState', syncState),
  setGhostSlots: serial('setGhostSlots', setGhostSlots),
  highlight: serial('highlight', highlight),
  focus,
  focusSlot,
  focusComponent,
  setBuildCompleteMode,
  setFullShowcaseMode,
  setHudHidden,
  toggleViewMode,
  startFinalShowcase,
  clear: serial('clear', clearAssembly),
  setReduceMotion(value) {
    reduceMotion = Boolean(value);
    if (value) {
      stopModelMixer();
      finalShowcase = false;
      for (const animation of activeAnimations) {
        animation.update(1);
        activeAnimations.delete(animation);
      }
    } else {
      startModelMixer();
      finalShowcase = cinematicStage.buildComplete;
    }
    requestRender();
  },
  pause() {
    if (pausedAt === null) pausedAt = performance.now();
    visible = false;
    if (animationFrame) cancelAnimationFrame(animationFrame);
    animationFrame = 0;
    lastFrameTime = performance.now();
    stopModelMixer();
  },
  resume() {
    if (pausedAt !== null) {
      const pausedDuration = performance.now() - pausedAt;
      activeAnimations.forEach((animation) => {
        animation.startedAt += pausedDuration;
      });
      pausedAt = null;
    }
    visible = true;
    lastFrameTime = performance.now();
    if (!reduceMotion) startModelMixer();
    requestRender();
  }
};

try {
  renderer = new THREE.WebGLRenderer({
    canvas,
    alpha: true,
    antialias: true,
    powerPreference: 'high-performance'
  });
  renderer.setClearColor(0x000000, 0);
  renderer.shadowMap.enabled = false;
  renderer.outputColorSpace = THREE.SRGBColorSpace;
  renderer.toneMapping = THREE.ACESFilmicToneMapping;
  renderer.toneMappingExposure = 1.05;
  addEnvironment();
  installInput();
  window.addEventListener('resize', resize, { passive: true });
  resize();
  if (mode === 'assembler') {
    await startAssembler();
  } else {
    await startSingleModel();
  }
} catch (error) {
  emit('fatal', { message: error?.message || 'No se pudo iniciar el visor 3D' });
}
