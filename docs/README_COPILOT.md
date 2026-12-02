# Pack de Copilot para TACNALAPTOP (VS Code)

Este pack separa todo en los formatos que usa Copilot en VS Code, con las rutas reales de tu proyecto:

```
.github/
  copilot-instructions.md              reglas generales (siempre activas)
  instructions/
    android-ui.instructions.md         reglas Android, solo para res/ y java/
    visor-3d.instructions.md           reglas 3D, solo para assets/3d/
  prompts/
    p1-catalogo.prompt.md              /p1-catalogo
    p2-datos-3d.prompt.md              /p2-datos-3d
    p3-gabinete-aleatorio.prompt.md    /p3-gabinete-aleatorio
    p4-proforma.prompt.md              /p4-proforma
    p5-rendimiento-3d.prompt.md        /p5-rendimiento-3d
    p6-diseno-movimiento.prompt.md     /p6-diseno-movimiento
    p7-ui-visor.prompt.md              /p7-ui-visor
    p8-validador-pruebas.prompt.md     /p8-validador-pruebas
  skills/
    tacnalaptop-colocacion-3d/SKILL.md       medidas y errores conocidos del 3D
    tacnalaptop-movimiento-android/SKILL.md  principios de movimiento en Android
docs/
  README_COPILOT.md                    este archivo
```

## 1. Instalar

1. Haz un commit o copia de seguridad del proyecto.
2. Descomprime el zip **en la raíz** de `TACNALAPTOP_Servicios_web` (donde están `app/`, `docs/` y `validate_parts_manifest.js`).
3. Si ya tenías `.github/copilot-instructions.md`, **no lo sobrescribas**: abre el nuevo y fusiona su contenido con el tuyo.
4. Abre la carpeta del proyecto en VS Code.

## 2. Usar

1. Abre el chat de Copilot y elige el modo **Agent**.
2. Escribe `/p1-catalogo` y envía. El prompt ya trae el diagnóstico, los archivos, los pasos y los criterios de aceptación; no tienes que escribir nada más.
3. Revisa los cambios (el diff de VS Code) antes de aceptarlos. Compila en Android Studio y prueba en el teléfono. Haz commit.
4. Pasa al siguiente prompt **en una conversación nueva**, en este orden: P1 → P2 → P3 → P4 → P5 → P6 → P7 → P8.

Si `/p1-catalogo` no aparece al escribir `/`, revisa que el archivo esté en `.github/prompts/` y termine en `.prompt.md`. También puedes abrir el panel *Agent Debug Log* desde el menú "..." del chat para ver qué se descubrió.

## 3. Skills

VS Code Copilot soporta **Agent Skills** (estándar abierto): carpetas con un `SKILL.md`, ubicadas en `.github/skills/<nombre>/`. Se cargan bajo demanda cuando son relevantes.

- Para ver las que tienes: escribe `/skills` en el chat, o ejecuta *Chat: Open Customizations* desde la paleta de comandos.
- Que una skill esté descubierta **no garantiza** que el modelo la use siempre. Por eso cada prompt dice qué skills usar; si quieres forzarlo, agrega a tu mensaje: "usa la skill tacnalaptop-colocacion-3d".

### Instalar las skills de Emil Kowalski (opcional)

Usan el mismo formato estándar, así que Copilot puede cargarlas copiándolas a `.github/skills/`. Desde PowerShell, en la raíz del proyecto (requiere Git):

```powershell
git clone https://github.com/emilkowalski/skills $env:TEMP\emil-skills
New-Item -ItemType Directory -Force .github\skills | Out-Null
Copy-Item "$env:TEMP\emil-skills\skills\*" ".github\skills\" -Recurse
```

Antes de usarlas, **abre cada `SKILL.md` y revísalo**: las skills son instrucciones que el agente va a seguir, y pueden incluir scripts. Instálalas solo desde el repositorio oficial. Las más útiles aquí: `emil-design-eng`, `animate`, `review-animations`, `apple-design`.

Están pensadas para web. Para la parte Android nativa usa `tacnalaptop-movimiento-android`, que traduce sus principios; para el HTML del visor (P7) se aplican tal cual.

Si no quieres instalarlas, el pack funciona igual: sus principios están escritos dentro de los prompts y de `tacnalaptop-movimiento-android`.

## 4. Si Copilot se equivoca

- **Tocó otros archivos:** "Revierte todo lo que no esté en la lista de archivos permitidos del prompt y repite solo lo pedido."
- **P1 con listeners de scroll en Kotlin:** "La causa es el primer hijo del AppBarLayout sin scrollFlags. Reestructura el XML como indican los pasos 1 y 2 y elimina el código de scroll manual."
- **Inventó nombres:** "Muéstrame el símbolo exacto en el archivo (nombre y línea) antes de usarlo. Si no existe, propón el nombre y dime dónde lo creaste."
- **Compila pero el 3D se ve mal:** pídele activar `?debug=1` y que te dé la tabla pieza → caja → ¿cabe?
- **Se pierde por contexto largo:** abre una conversación nueva y vuelve a lanzar solo ese prompt.

## 5. Importante

- Los números de línea de los prompts son del zip analizado; los prompts piden buscar por nombre de símbolo.
- Las medidas 3D salen de leer los `.glb`, no de ver el render. Los valores iniciales (`gpuMaxX`, offsets) se afinan mirando el visor.
- Los prompts no compilan por ti: la compilación y la prueba en el teléfono son tuyas.
