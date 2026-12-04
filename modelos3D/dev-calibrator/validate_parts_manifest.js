import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const projectRoot = path.dirname(fileURLToPath(import.meta.url));
const assetsRoot = projectRoot;
const generatedRoot = path.resolve(projectRoot, '..', '..', 'generated', 'tacnalaptop-parts');
const manifestPath = path.join(assetsRoot, 'parts_manifest.json');
const anchorsPath = path.join(assetsRoot, 'parts', 'anchors.json');
const compatibilityRulesPath = path.join(projectRoot, 'pc_compatibility_rules.json');
const errors = [];
const warnings = [];
const parsedFiles = new Map();
let anchorConfig = {};

function fail(message) {
  errors.push(message);
}

function vector3(value, fallback) {
  return Array.isArray(value) && value.length === 3 ? value.map(Number) : fallback;
}

function identityMatrix() {
  return [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1];
}

function multiplyMatrices(a, b) {
  const result = new Array(16).fill(0);
  for (let column = 0; column < 4; column += 1) {
    for (let row = 0; row < 4; row += 1) {
      for (let inner = 0; inner < 4; inner += 1) {
        result[column * 4 + row] += a[inner * 4 + row] * b[column * 4 + inner];
      }
    }
  }
  return result;
}

function nodeMatrix(node) {
  if (Array.isArray(node.matrix) && node.matrix.length === 16) return node.matrix;

  const translation = vector3(node.translation, [0, 0, 0]);
  const scale = vector3(node.scale, [1, 1, 1]);
  const rotation = Array.isArray(node.rotation) && node.rotation.length === 4
    ? node.rotation
    : [0, 0, 0, 1];
  const [x, y, z, w] = rotation;
  const x2 = x + x;
  const y2 = y + y;
  const z2 = z + z;
  const xx = x * x2;
  const xy = x * y2;
  const xz = x * z2;
  const yy = y * y2;
  const yz = y * z2;
  const zz = z * z2;
  const wx = w * x2;
  const wy = w * y2;
  const wz = w * z2;
  const [sx, sy, sz] = scale;

  return [
    (1 - (yy + zz)) * sx,
    (xy + wz) * sx,
    (xz - wy) * sx,
    0,
    (xy - wz) * sy,
    (1 - (xx + zz)) * sy,
    (yz + wx) * sy,
    0,
    (xz + wy) * sz,
    (yz - wx) * sz,
    (1 - (xx + yy)) * sz,
    0,
    translation[0],
    translation[1],
    translation[2],
    1
  ];
}

function eulerTransform(transform) {
  const translation = vector3(transform?.offset, [0, 0, 0]);
  const rotation = vector3(transform?.rotation, [0, 0, 0]);
  const scale = vector3(transform?.scale, [1, 1, 1]);
  const [x, y, z] = rotation;
  const a = Math.cos(x);
  const b = Math.sin(x);
  const c = Math.cos(y);
  const d = Math.sin(y);
  const e = Math.cos(z);
  const f = Math.sin(z);

  return [
    c * e * scale[0],
    (a * f + b * d * e) * scale[0],
    (b * f - a * d * e) * scale[0],
    0,
    -c * f * scale[1],
    (a * e - b * d * f) * scale[1],
    (b * e + a * d * f) * scale[1],
    0,
    d * scale[2],
    -b * c * scale[2],
    a * c * scale[2],
    0,
    translation[0],
    translation[1],
    translation[2],
    1
  ];
}

function transformPoint(matrix, point) {
  const [x, y, z] = point;
  const w = matrix[3] * x + matrix[7] * y + matrix[11] * z + matrix[15] || 1;
  return [
    (matrix[0] * x + matrix[4] * y + matrix[8] * z + matrix[12]) / w,
    (matrix[1] * x + matrix[5] * y + matrix[9] * z + matrix[13]) / w,
    (matrix[2] * x + matrix[6] * y + matrix[10] * z + matrix[14]) / w
  ];
}

function emptyBounds() {
  return {
    min: [Infinity, Infinity, Infinity],
    max: [-Infinity, -Infinity, -Infinity]
  };
}

function addPoint(bounds, point) {
  for (let axis = 0; axis < 3; axis += 1) {
    bounds.min[axis] = Math.min(bounds.min[axis], point[axis]);
    bounds.max[axis] = Math.max(bounds.max[axis], point[axis]);
  }
}

function addTransformedBounds(target, source, matrix) {
  for (let mask = 0; mask < 8; mask += 1) {
    const point = [0, 1, 2].map((axis) =>
      (mask & (1 << axis)) ? source.max[axis] : source.min[axis]
    );
    addPoint(target, transformPoint(matrix, point));
  }
}

function boundsSize(bounds) {
  return bounds.min.every(Number.isFinite)
    ? bounds.max.map((value, axis) => value - bounds.min[axis])
    : null;
}

function componentValue(buffer, offset, componentType) {
  switch (componentType) {
    case 5120: return buffer.readInt8(offset);
    case 5121: return buffer.readUInt8(offset);
    case 5122: return buffer.readInt16LE(offset);
    case 5123: return buffer.readUInt16LE(offset);
    case 5125: return buffer.readUInt32LE(offset);
    case 5126: return buffer.readFloatLE(offset);
    default: throw new Error(`POSITION usa componentType no soportado: ${componentType}`);
  }
}

function readAccessorBounds(gltf, binary, accessorIndex) {
  const accessor = gltf.json.accessors?.[accessorIndex];
  if (!accessor || accessor.type !== 'VEC3') {
    throw new Error(`Accessor POSITION inválido (${accessorIndex}).`);
  }
  if (accessor.min?.length === 3 && accessor.max?.length === 3) {
    return { min: accessor.min, max: accessor.max };
  }
  if (accessor.sparse) {
    throw new Error(`Accessor sparse sin min/max no soportado (${accessorIndex}).`);
  }

  const view = gltf.json.bufferViews?.[accessor.bufferView];
  if (!view || view.buffer !== 0 || !binary) {
    throw new Error(`No se puede leer POSITION del accessor ${accessorIndex}.`);
  }
  const componentBytes = ({
    5120: 1, 5121: 1, 5122: 2, 5123: 2, 5125: 4, 5126: 4
  })[accessor.componentType];
  if (!componentBytes) throw new Error(`Tipo de POSITION no soportado (${accessor.componentType}).`);

  const offset = (view.byteOffset || 0) + (accessor.byteOffset || 0);
  const stride = view.byteStride || componentBytes * 3;
  const result = emptyBounds();
  for (let index = 0; index < accessor.count; index += 1) {
    const point = [0, 1, 2].map((axis) => {
      const value = componentValue(
        binary,
        offset + index * stride + axis * componentBytes,
        accessor.componentType
      );
      if (!accessor.normalized) return value;
      if (accessor.componentType === 5120) return Math.max(value / 127, -1);
      if (accessor.componentType === 5121) return value / 255;
      if (accessor.componentType === 5122) return Math.max(value / 32767, -1);
      if (accessor.componentType === 5123) return value / 65535;
      return value;
    });
    addPoint(result, point);
  }
  return result;
}

function parseGlb(filePath) {
  if (parsedFiles.has(filePath)) return parsedFiles.get(filePath);
  const buffer = fs.readFileSync(filePath);
  if (buffer.length < 20 || buffer.readUInt32LE(0) !== 0x46546c67) {
    throw new Error('No es un GLB válido (magic/header).');
  }
  if (buffer.readUInt32LE(4) !== 2) throw new Error('GLB debe usar versión 2.');
  if (buffer.readUInt32LE(8) !== buffer.length) {
    throw new Error('La longitud del header GLB no coincide con el archivo.');
  }

  let json = null;
  let binary = null;
  let offset = 12;
  while (offset + 8 <= buffer.length) {
    const length = buffer.readUInt32LE(offset);
    const type = buffer.readUInt32LE(offset + 4);
    const start = offset + 8;
    const end = start + length;
    if (end > buffer.length) throw new Error('Chunk GLB truncado.');
    if (type === 0x4e4f534a) {
      json = JSON.parse(buffer.subarray(start, end).toString('utf8').replace(/\0+$/g, '').trim());
    } else if (type === 0x004e4942) {
      binary = buffer.subarray(start, end);
    }
    offset = end;
  }
  if (!json) throw new Error('Falta el chunk JSON del GLB.');

  const gltf = { json, binary, byteLength: buffer.length };
  const sceneData = calculateSceneBounds(gltf);
  gltf.bounds = sceneData.bounds;
  gltf.nodeMatrices = sceneData.nodeMatrices;
  gltf.nodeNames = new Set((json.nodes || []).map((node) => node.name).filter(Boolean));
  gltf.meshNodeCount = (json.nodes || []).filter((node) => Number.isInteger(node.mesh)).length;
  parsedFiles.set(filePath, gltf);
  return gltf;
}

function calculateSceneBounds(gltf) {
  const json = gltf.json;
  const nodes = json.nodes || [];
  const meshes = json.meshes || [];
  const sceneIndex = Number.isInteger(json.scene) ? json.scene : 0;
  const roots = json.scenes?.[sceneIndex]?.nodes || [];
  const hasChild = new Set();
  nodes.forEach((node) => (node.children || []).forEach((child) => hasChild.add(child)));
  const startNodes = roots.length
    ? roots
    : nodes.map((_, index) => index).filter((index) => !hasChild.has(index));
  const result = emptyBounds();
  const nodeMatrices = new Map();

  function visit(index, parentMatrix, ancestors) {
    if (ancestors.has(index)) throw new Error(`Ciclo en jerarquía de nodos (${index}).`);
    const node = nodes[index];
    if (!node) throw new Error(`Índice de nodo inválido (${index}).`);
    const world = multiplyMatrices(parentMatrix, nodeMatrix(node));
    if (node.name) nodeMatrices.set(node.name, world);
    if (Number.isInteger(node.mesh)) {
      const mesh = meshes[node.mesh];
      if (!mesh) throw new Error(`Mesh inválido en nodo ${node.name || index}.`);
      for (const primitive of mesh.primitives || []) {
        const positionIndex = primitive.attributes?.POSITION;
        if (!Number.isInteger(positionIndex)) continue;
        const localBounds = readAccessorBounds(gltf, gltf.binary, positionIndex);
        addTransformedBounds(result, localBounds, world);
      }
    }
    const nextAncestors = new Set(ancestors);
    nextAncestors.add(index);
    for (const child of node.children || []) visit(child, world, nextAncestors);
  }

  for (const index of startNodes) visit(index, identityMatrix(), new Set());
  return { bounds: result, nodeMatrices };
}

function transformedBounds(gltf, transform) {
  const bounds = emptyBounds();
  addTransformedBounds(bounds, gltf.bounds, eulerTransform(transform));
  return bounds;
}

function transformedSize(gltf, transform) {
  return boundsSize(transformedBounds(gltf, transform));
}

function formatVector(values) {
  return values.map((value) => Number(value).toFixed(3)).join(', ');
}

function fileFromVariant(value) {
  if (typeof value === 'string') return value;
  if (value && typeof value === 'object') return value.file || value.path || null;
  return null;
}

function collectReferences(manifest) {
  const refs = [];
  const add = (slot, variant, value) => {
    const file = fileFromVariant(value);
    if (file) refs.push({ slot, variant, file, transform: value });
  };

  add('case', 'file', manifest.case?.file);
  for (const [variant, value] of Object.entries(manifest.case?.variants || {})) {
    add('case', variant, value);
  }
  for (const [slot, definition] of Object.entries(manifest.slots || {})) {
    for (const [variant, value] of Object.entries(definition.variants || {})) {
      add(slot, variant, value);
    }
  }
  for (const [name, value] of Object.entries(manifest.perifericos || {})) {
    add(`periferico:${name}`, 'default', value);
  }
  add('hero', 'default', manifest.hero);
  return refs;
}

function resolveAsset(file) {
  if (path.isAbsolute(file)) throw new Error(`Ruta absoluta no permitida: ${file}`);
  const resolved = path.resolve(assetsRoot, file);
  const relative = path.relative(assetsRoot, resolved);
  if (relative.startsWith('..') || path.isAbsolute(relative)) {
    throw new Error(`La ruta sale del directorio de assets: ${file}`);
  }
  const generated = path.join(generatedRoot, path.basename(file));
  if (path.extname(file).toLowerCase() === '.glb' && fs.existsSync(generated)) {
    return generated;
  }
  return resolved;
}

function categoryPathError(slot, file) {
  const basename = path.basename(file).toLowerCase();
  if (slot === 'gpu' && !/^gpu(?:[_-].*)?\.glb$/.test(basename)) {
    return `GPU apunta a archivo de otra categoría: ${file}`;
  }
  if (slot === 'psu' && !/^psu(?:[_-].*)?\.glb$/.test(basename)) {
    return `PSU apunta a archivo de otra categoría: ${file}`;
  }
  if (slot === 'ram' && !/^ram(?:[_-].*)?\.glb$/.test(basename)) {
    return `RAM apunta a archivo de otra categoría: ${file}`;
  }
  if (slot === 'ssd' && !/^ssd(?:[_-].*)?\.glb$/.test(basename)) {
    return `Almacenamiento apunta a archivo de otra categoría: ${file}`;
  }
  return null;
}

function checkPlausibleSize(slot, size, file) {
  const largest = Math.max(...size);
  const compactGpu = slot === 'gpu' && path.basename(file).toLowerCase() === 'gpu_compacta.glb';
  if (slot === 'gpu' && !compactGpu && (largest < 0.20 || largest > 0.40)) {
    warnings.push(`${file}: GPU, dimensión mayor ${largest.toFixed(3)} m; referencia aproximada 0.25–0.35 m.`);
  }
  if (compactGpu && (largest < 0.15 || largest > 0.22)) {
    warnings.push(`${file}: GPU compacta, dimensión mayor ${largest.toFixed(3)} m; referencia aproximada 0.16–0.21 m.`);
  }
  if (slot === 'ram' && (largest < 0.10 || largest > 0.19)) {
    warnings.push(`${file}: RAM, dimensión mayor ${largest.toFixed(3)} m; referencia aproximada 0.13–0.15 m.`);
  }
  if (size.some((axis) => !Number.isFinite(axis) || axis <= 0)) {
    fail(`${file}: bounding box vacío o inválido (${size.join(', ')}).`);
  }
}

function printMountAnchors(manifest, caseReference) {
  const gltf = parseGlb(resolveAsset(caseReference.file));
  for (const [slot, definition] of Object.entries(manifest.slots || {})) {
    const anchors = definition.anchors || (definition.anchor ? [definition.anchor] : []);
    for (const anchor of anchors) {
      const matrix = gltf.nodeMatrices.get(anchor);
      const position = matrix
        ? [matrix[12], matrix[13], matrix[14]]
        : virtualAnchorPosition(caseReference.variant, anchor);
      if (!position) continue;
      const line =
        `  mount ${slot}/${anchor}: ` +
        `(${formatVector(position)}) m`;
      if (slot === 'psu') {
        const transform = definition.variants?.default;
        const offset = vector3(transform?.offset, [0, 0, 0]);
        const rotation = vector3(transform?.rotation, [0, 0, 0]);
        const scale = vector3(transform?.scale, [1, 1, 1]);
        const placed = position.map((value, axis) => value + offset[axis]);
        const componentPath = fileFromVariant(definition.variants?.default);
        const component = componentPath
          ? parseGlb(resolveAsset(componentPath))
          : null;
        const localBounds = component
          ? transformedBounds(component, transform)
          : null;
        const mountedBounds = localBounds && {
          min: localBounds.min.map((value, axis) => value + placed[axis]),
          max: localBounds.max.map((value, axis) => value + placed[axis])
        };
        console.log(
          `${line}; final position=(${formatVector(placed)}) m; ` +
          `offset=(${formatVector(offset)}) m rotation=(${formatVector(rotation)}) rad ` +
          `scale=(${formatVector(scale)})` +
          (mountedBounds
            ? `; mounted bbox min=(${formatVector(mountedBounds.min)}) ` +
              `max=(${formatVector(mountedBounds.max)}) m`
            : '')
        );
      } else {
        console.log(line);
      }
    }
  }
}

function validateProfileBounds(manifest) {
  const checkedSlots = new Set(['cooler', 'gpu', 'ram', 'ssd', 'ssd_sata', 'cables']);
  const cases = Object.entries(manifest.case?.variants || {});
  for (const [caseVariant, caseFile] of cases) {
    const caseGltf = parseGlb(resolveAsset(caseFile));
    for (const [slot, definition] of Object.entries(manifest.slots || {})) {
      if (!checkedSlots.has(slot)) continue;
      for (const [variant, value] of Object.entries(definition.variants || {})) {
        const anchors = slot === 'ssd' && (variant === 'sata' || variant === 'ssd_sata')
          ? ['slot_ssd_sata', 'slot_ssd_sata_2']
          : definition.anchors || (definition.anchor ? [definition.anchor] : []);
        const file = fileFromVariant(value);
        if (!file) continue;
        const model = parseGlb(resolveAsset(file));
        const profile = value && typeof value === 'object'
          ? value.caseProfiles?.[caseVariant]
          : null;
        const transform = value && typeof value === 'object'
          ? { ...value, ...(profile || {}) }
          : profile || {};
        const bounds = transformedBounds(model, transform);
        const margin = 0.005;
        for (const [anchorIndex, anchorName] of anchors.entries()) {
          const matrix = caseGltf.nodeMatrices.get(anchorName);
          const anchor = matrix
            ? [matrix[12], matrix[13], matrix[14]]
            : virtualAnchorPosition(caseVariant, anchorName);
          if (!anchor) {
            fail(`${slot}/${variant} en ${caseVariant}: falta el ancla ${anchorName}.`);
            continue;
          }
          const min = bounds.min.map((value, axis) => value + anchor[axis]);
          const max = bounds.max.map((value, axis) => value + anchor[axis]);
          const outside = [0, 1, 2].some((axis) =>
            min[axis] < caseGltf.bounds.min[axis] + margin ||
            max[axis] > caseGltf.bounds.max[axis] - margin
          );
          if (outside) {
            fail(
              `${slot}/${variant} en ${caseVariant} (ancla ${anchorIndex + 1}): ` +
              `bbox min=(${formatVector(min)}) max=(${formatVector(max)}) m ` +
              `fuera del gabinete con margen ${margin.toFixed(3)} m.`
            );
          }
          if ((slot === 'cooler' && (variant === 'liquida' || variant.endsWith('_360'))) ||
              slot === 'cables') {
            const roofClearance = caseGltf.bounds.max[1] - max[1];
            const rearClearance = min[2] - caseGltf.bounds.min[2];
            console.log(
              `  ${slot}/${variant} en ${caseVariant}: ` +
              `bbox min=(${formatVector(min)}) max=(${formatVector(max)}) m; ` +
              `holgura techo=${roofClearance.toFixed(3)} m, ` +
              `pared trasera -Z=${rearClearance.toFixed(3)} m`
            );
          }
        }
      }
    }
  }
}

function validateModelVariantRules(rules) {
  const checks = [
    ['cooler', 'Cooler Master MasterLiquid 240L', 'liquida'],
    ['cooler', 'DeepCool LS520', 'liquida'],
    ['cooler', 'DeepCool LS720', 'liquida_360'],
    ['cooler', 'Cooler Master ML360', 'liquida_360'],
    ['cooler', 'Corsair H150', 'liquida_360'],
    ['gpu', 'ASUS Dual RTX 4070', '2fan'],
    ['gpu', 'RX 7600 Gaming OC', '3fan'],
    ['gabinete', 'Antryx FX 650', 'gamer_vidrio']
  ];
  for (const [category, product, expected] of checks) {
    const match = (rules.modelos_3d?.[category] || []).find((rule) =>
      new RegExp(rule.patron, 'i').test(product)
    );
    if (match?.variante !== expected) {
      fail(
        `Regla 3D ${category}: "${product}" resolvió a ` +
        `${match?.variante || 'ninguna'}; se esperaba ${expected}.`
      );
    }
  }
  console.log(`Reglas de variantes verificadas: ${checks.length}.`);
}

function main() {
  const manifest = JSON.parse(fs.readFileSync(manifestPath, 'utf8'));
  anchorConfig = JSON.parse(fs.readFileSync(anchorsPath, 'utf8'));
  const compatibilityRules = JSON.parse(fs.readFileSync(compatibilityRulesPath, 'utf8'));
  const references = collectReferences(manifest);
  const requiredAnchors = new Set();
  const virtualAnchorNames = new Set(
    Object.entries(anchorConfig)
      .filter(([, value]) => Array.isArray(value) && value.length === 3)
      .map(([name]) => name)
  );
  for (const profile of Object.values(anchorConfig.caseProfiles || {})) {
    for (const anchor of Object.keys(profile)) virtualAnchorNames.add(anchor);
  }
  for (const definition of Object.values(manifest.slots || {})) {
    if (definition.anchor && !virtualAnchorNames.has(definition.anchor)) {
      requiredAnchors.add(definition.anchor);
    }
    for (const anchor of definition.anchors || []) {
      if (!virtualAnchorNames.has(anchor)) requiredAnchors.add(anchor);
    }
  }
  for (const anchor of virtualAnchorNames) {
    const position = virtualAnchorPosition('default', anchor);
    if (!position || position.length !== 3 || position.some((value) => !Number.isFinite(value))) {
      fail(`Ancla virtual ${anchor}: falta una posición 3D válida en ${path.relative(projectRoot, anchorsPath)}.`);
    }
  }

  for (const ref of references) {
    const categoryError = categoryPathError(ref.slot, ref.file);
    if (categoryError) fail(`${ref.slot}/${ref.variant}: ${categoryError}`);
    let resolved;
    try {
      resolved = resolveAsset(ref.file);
    } catch (error) {
      fail(`${ref.slot}/${ref.variant}: ${error.message}`);
      continue;
    }
    if (!fs.existsSync(resolved)) {
      fail(`${ref.slot}/${ref.variant}: no existe ${ref.file}`);
      continue;
    }
    try {
      const gltf = parseGlb(resolved);
      const localSize = boundsSize(gltf.bounds);
      if (!localSize || localSize.some((axis) => !Number.isFinite(axis) || axis <= 0)) {
        fail(`${ref.slot}/${ref.variant}: ${ref.file} no contiene geometría POSITION válida.`);
        continue;
      }
      const placedSize = transformedSize(gltf, ref.transform);
      if (['gpu', 'psu', 'ram', 'ssd'].includes(ref.slot)) {
        checkPlausibleSize(ref.slot, placedSize, ref.file);
      }
      if (ref.slot === 'case') {
        const missing = [...requiredAnchors].filter((anchor) => !gltf.nodeNames.has(anchor));
        if (missing.length) {
          fail(`${ref.file}: faltan anclas del gabinete: ${missing.join(', ')}`);
        }
      }
      const placedBounds = transformedBounds(gltf, ref.transform);
      const location =
        `${ref.slot}/${ref.variant}: ${ref.file} | ${gltf.byteLength} bytes | ` +
        `${gltf.meshNodeCount} mesh nodes | bbox=${placedSize.map((v) => v.toFixed(3)).join(' x ')} m`
      if (['gpu', 'psu', 'ram'].includes(ref.slot)) {
        console.log(
          `${location} | min=(${formatVector(placedBounds.min)}) max=(${formatVector(placedBounds.max)}) ` +
          `rotation=(${formatVector(vector3(ref.transform?.rotation, [0, 0, 0]))}) rad ` +
          `offset=(${formatVector(vector3(ref.transform?.offset, [0, 0, 0]))}) m ` +
          `scale=(${formatVector(vector3(ref.transform?.scale, [1, 1, 1]))})`
        );
      } else if (ref.slot === 'case') {
        console.log(
          `${location} | min=(${formatVector(gltf.bounds.min)}) ` +
          `max=(${formatVector(gltf.bounds.max)})`
        );
      } else {
        console.log(location);
      }
      if (ref.slot === 'case' && ref.variant !== 'file') {
        printMountAnchors(manifest, ref);
      }
    } catch (error) {
      fail(`${ref.slot}/${ref.variant}: ${ref.file}: ${error.message}`);
    }
  }

  validateProfileBounds(manifest);
  validateModelVariantRules(compatibilityRules);

  for (const warning of warnings) console.warn(`WARN: ${warning}`);
  if (errors.length) {
    for (const error of errors) console.error(`ERROR: ${error}`);
    console.error(`Manifest inválido: ${errors.length} error(es), ${warnings.length} warning(s).`);
    process.exitCode = 1;
    return;
  }
  console.log(`Manifest válido: ${references.length} referencias verificadas; ${warnings.length} warning(s).`);
}

main();

function virtualAnchorPosition(caseVariant, anchor) {
  const profile = anchorConfig.caseProfiles?.[caseVariant];
  return profile?.[anchor] || anchorConfig[anchor] || null;
}
