// Candle Focus 3D prototype: a procedural three.js candle driven by the same MeltModel as the 2D one
// (MeltModel, candleById come from candle.js, loaded first as a classic script).
import * as THREE from './vendor/three.module.min.js';

const col = h => new THREE.Color(h.startsWith('rgba') ? h.replace(/rgba\(([^,]+),([^,]+),([^,]+),[^)]+\)/, 'rgb($1,$2,$3)') : h);

const FLAME_VS = `varying vec2 vUv; void main(){ vUv = uv; gl_Position = projectionMatrix * modelViewMatrix * vec4(position,1.0); }`;
const FLAME_FS = `
uniform vec3 uCore; uniform vec3 uOuter; uniform float uSway; uniform float uFlick; uniform float uTime;
varying vec2 vUv;
void main(){
  float y = vUv.y;
  float x = vUv.x - 0.5 - uSway * y * y;
  float hw = 0.36 * pow(max(sin(3.14159 * pow(y, 0.62)), 0.0), 0.85) + 0.001;
  float d = abs(x) / hw;                       // 0 at centre, 1 at edge
  float body = smoothstep(1.0, 0.55, d) * smoothstep(1.0, 0.75, y);
  float core = smoothstep(0.75, 0.15, d) * smoothstep(0.78, 0.25, y) * smoothstep(0.02, 0.18, y);
  float blue = smoothstep(1.0, 0.3, d) * smoothstep(0.22, 0.0, y);
  float dark = smoothstep(0.35, 0.0, length(vec2(x * 2.2, y - 0.1)) * 3.0);
  vec3 c = uOuter * body * 0.9 + uCore * core * 1.3 + vec3(0.25, 0.4, 1.0) * blue * 0.55;
  c *= (1.0 - 0.35 * dark);
  float a = clamp(body + core * 0.5 + blue * 0.3, 0.0, 1.0) * uFlick;
  gl_FragColor = vec4(c * a, a);
}`;

const GLOW_FS = `
uniform vec3 uColor; uniform float uStrength; varying vec2 vUv;
void main(){ float r = length(vUv - 0.5) * 2.0; float a = pow(max(1.0 - r, 0.0), 2.2) * uStrength; gl_FragColor = vec4(uColor * a, a); }`;

export class Candle3D {
  constructor(canvas) {
    this.canvas = canvas;
    const r = this.renderer = new THREE.WebGLRenderer({ canvas, antialias: true, preserveDrawingBuffer: true });
    r.setPixelRatio(Math.min(2, window.devicePixelRatio || 1));
    r.outputColorSpace = THREE.SRGBColorSpace;
    r.toneMapping = THREE.ACESFilmicToneMapping;
    r.toneMappingExposure = 1.05;
    r.shadowMap.enabled = true;
    r.shadowMap.type = THREE.PCFSoftShadowMap;

    this.scene = new THREE.Scene();
    this.scene.background = new THREE.Color('#0c0806');
    this.camera = new THREE.PerspectiveCamera(32, 1, 0.05, 50);
    this.yaw = 0; this.pitch = 0.22;

    this.scene.add(new THREE.AmbientLight('#3a2a20', 0.35));
    const rim = new THREE.DirectionalLight('#6b7fa8', 0.25); rim.position.set(-2, 2, -2); this.scene.add(rim);
    // Soft fill from the viewer's side so the wax colour reads (a room is never pitch black).
    this.fill = new THREE.DirectionalLight('#ffd7b0', 0.55); this.scene.add(this.fill); this.scene.add(this.fill.target);

    const table = new THREE.Mesh(new THREE.CircleGeometry(6, 64), new THREE.MeshStandardMaterial({ color: '#3a2618', roughness: 0.7 }));
    table.rotation.x = -Math.PI / 2; table.receiveShadow = true; this.scene.add(table);

    this.light = new THREE.PointLight('#ffad5c', 3, 0, 2);
    this.light.castShadow = true; this.light.shadow.mapSize.set(1024, 1024); this.light.shadow.bias = -0.002; this.light.shadow.radius = 4;
    this.scene.add(this.light);

    this.group = new THREE.Group(); this.scene.add(this.group);

    this.flameMat = new THREE.ShaderMaterial({
      vertexShader: FLAME_VS, fragmentShader: FLAME_FS, transparent: true, depthWrite: false, blending: THREE.AdditiveBlending,
      uniforms: { uCore: { value: new THREE.Color() }, uOuter: { value: new THREE.Color() }, uSway: { value: 0 }, uFlick: { value: 1 }, uTime: { value: 0 } },
    });
    const fg = new THREE.PlaneGeometry(1, 1); fg.translate(0, 0.5, 0);
    this.flame = new THREE.Mesh(fg, this.flameMat); this.flame.renderOrder = 10; this.scene.add(this.flame);
    this.glowMat = new THREE.ShaderMaterial({
      vertexShader: FLAME_VS, fragmentShader: GLOW_FS, transparent: true, depthWrite: false, blending: THREE.AdditiveBlending,
      uniforms: { uColor: { value: new THREE.Color('#ff9a40') }, uStrength: { value: 0.5 } },
    });
    this.glow = new THREE.Mesh(new THREE.PlaneGeometry(1, 1), this.glowMat); this.glow.renderOrder = 9; this.scene.add(this.glow);

    let drag = null;
    canvas.addEventListener('pointerdown', e => { drag = { x: e.clientX, y: e.clientY, yaw: this.yaw, pitch: this.pitch }; canvas.setPointerCapture(e.pointerId); });
    canvas.addEventListener('pointermove', e => {
      if (!drag) { this.gust = Math.min(1, (this.gust || 0) + Math.abs(e.movementX) / 400); return; }
      this.yaw = drag.yaw - (e.clientX - drag.x) * 0.008;
      this.pitch = Math.min(0.9, Math.max(0.02, drag.pitch + (e.clientY - drag.y) * 0.005));
    });
    canvas.addEventListener('pointerup', () => { drag = null; });
    this.gust = 0;
  }

  setCandle(candle, seed) {
    if (this.candle && this.candle.id === candle.id && this.seed === seed) return;
    this.candle = candle; this.seed = seed; this.model = new MeltModel(candle, seed);
    this.group.clear();
    const shape = candle.shape;
    this.R = 0.3 * candle.w * (shape === 'JAR' ? 0.86 : 1);
    this.H = 1.0 * candle.h;
    this.base = shape === 'JAR' ? this.H * 0.06 : shape === 'TAPER' ? 0.09 : 0;
    this.usable = shape === 'JAR' ? this.H * 0.9 - this.base : this.H;

    // Wax with a warm glow near the top: an extra emissive term that fades with depth below the rim.
    const wax = this.waxMat = new THREE.MeshPhysicalMaterial({ color: col(candle.wax), roughness: 0.55, sheen: 0.4, sheenColor: col(candle.melt), clearcoat: 0.1 });
    wax.userData.uniforms = { uGlowTop: { value: 1 }, uGlowStrength: { value: 0 }, uGlowDepth: { value: 0.25 }, uGlowColor: { value: col(candle.melt).lerp(new THREE.Color('#ff8a3a'), 0.55) } };
    wax.onBeforeCompile = sh => {
      Object.assign(sh.uniforms, wax.userData.uniforms);
      sh.vertexShader = sh.vertexShader.replace('#include <common>', '#include <common>\nvarying float vY;')
        .replace('#include <begin_vertex>', '#include <begin_vertex>\nvY = (modelMatrix * vec4(position,1.0)).y;');
      sh.fragmentShader = sh.fragmentShader.replace('#include <common>', '#include <common>\nvarying float vY; uniform float uGlowTop; uniform float uGlowStrength; uniform float uGlowDepth; uniform vec3 uGlowColor;')
        .replace('#include <emissivemap_fragment>', '#include <emissivemap_fragment>\ntotalEmissiveRadiance += uGlowColor * uGlowStrength * exp(-max(uGlowTop - vY, 0.0) / uGlowDepth);');
    };
    this.body = new THREE.Mesh(new THREE.BufferGeometry(), wax); this.body.castShadow = true; this.body.receiveShadow = true; this.group.add(this.body);

    this.poolMat = new THREE.MeshPhysicalMaterial({ color: col(candle.melt), roughness: 0.08, clearcoat: 1, emissive: new THREE.Color('#ff9a4a'), emissiveIntensity: 0 });
    this.pool = new THREE.Mesh(new THREE.CircleGeometry(1, 48), this.poolMat); this.pool.rotation.x = -Math.PI / 2; this.group.add(this.pool);

    this.wick = new THREE.Mesh(new THREE.CylinderGeometry(0.006, 0.008, 1, 6), new THREE.MeshStandardMaterial({ color: '#1a120c', roughness: 0.9, emissive: '#ff5a1a', emissiveIntensity: 0 }));
    this.group.add(this.wick);

    // Drips: a tapered column plus a bead, one pair per planned drip, shown as the model says.
    const dripMat = new THREE.MeshPhysicalMaterial({ color: col(candle.melt), roughness: 0.25, clearcoat: 0.6, transparent: true, emissive: col(candle.melt), emissiveIntensity: 0 });
    this.drips = this.model.drips.map(() => {
      const g = new THREE.Group();
      const m = dripMat.clone();
      const col_ = new THREE.Mesh(new THREE.CylinderGeometry(0.75, 1, 1, 10, 1, true), m); col_.castShadow = true;
      const bead = new THREE.Mesh(new THREE.SphereGeometry(1, 12, 10), m);
      g.add(col_, bead); g.userData = { col: col_, bead, mat: m }; this.group.add(g); return g;
    });

    this.puddle = new THREE.Mesh(new THREE.CylinderGeometry(1, 1.05, 0.012, 48), new THREE.MeshPhysicalMaterial({ color: col(mixHex(candle.melt, candle.shadow, 0.45)), roughness: 0.3, clearcoat: 0.5 }));
    this.puddle.receiveShadow = true; this.group.add(this.puddle);

    if (shape === 'TAPER') {
      const brass = new THREE.MeshStandardMaterial({ color: '#c9a25a', metalness: 1, roughness: 0.32 });
      const pts = [[0, 0], [this.R * 3, 0], [this.R * 3.1, 0.02], [this.R * 2.9, 0.035], [this.R * 1.5, 0.03], [this.R * 1.35, 0.09], [this.R * 1.05, 0.095], [this.R * 1.0, 0.07]];
      const holder = new THREE.Mesh(new THREE.LatheGeometry(pts.map(p => new THREE.Vector2(p[0], p[1])), 64), brass);
      holder.castShadow = true; holder.receiveShadow = true; this.group.add(holder);
      if (!this.scene.environment) {
        const pm = new THREE.PMREMGenerator(this.renderer);
        const env = new THREE.Scene(); env.background = new THREE.Color('#1a120c');
        const lamp = new THREE.Mesh(new THREE.SphereGeometry(0.4), new THREE.MeshBasicMaterial({ color: '#ffb060' })); lamp.position.set(0, 2, 1); env.add(lamp);
        this.scene.environment = pm.fromScene(env, 0.04).texture; this.scene.environmentIntensity = 0.5;
      }
    }
    if (shape === 'JAR') {
      const gR = 0.3 * candle.w, gH = this.H * 0.9;
      const glass = new THREE.MeshPhysicalMaterial({ color: col(candle.glass), roughness: 0.05, metalness: 0, transparent: true, opacity: 0.22, side: THREE.DoubleSide, clearcoat: 1, depthWrite: false });
      const jar = new THREE.Mesh(new THREE.CylinderGeometry(gR, gR, gH, 64, 1, true), glass); jar.position.y = gH / 2; jar.renderOrder = 5; this.group.add(jar);
      const bottom = new THREE.Mesh(new THREE.CylinderGeometry(gR, gR, this.base, 48), glass); bottom.position.y = this.base / 2; this.group.add(bottom);
      this.sootMat = new THREE.MeshBasicMaterial({ color: '#140d08', transparent: true, opacity: 0, side: THREE.DoubleSide, depthWrite: false });
      const soot = new THREE.Mesh(new THREE.CylinderGeometry(gR * 1.001, gR * 1.001, gH * 0.3, 48, 1, true), this.sootMat); soot.position.y = gH * 0.85; this.group.add(soot);
    }
    this.lastP = -1;
  }

  // Rebuilds the wax shape for burn progress p (cheap: a lathe of ~12 profile points).
  shapeAt(st) {
    const R = this.R, shape = this.candle.shape;
    const poolY = this.base + st.height * this.usable;
    const rimTop = poolY + st.rim * this.H;
    const shl = R * (shape === 'TAPER' ? 0.32 : 0.16) * st.shoulder;
    const topR = R - shl;
    const Rp = topR * st.poolWidth * 0.94;
    const pts = [[0, this.base], [R, this.base], [R, Math.max(this.base, rimTop - shl)], [R - shl * 0.3, rimTop - shl * 0.3], [topR, rimTop],
      [Rp + (topR - Rp) * 0.3, rimTop - 0.004], [Rp, poolY + 0.002], [0, poolY]];
    const g = new THREE.LatheGeometry(pts.map(p => new THREE.Vector2(p[0], p[1])), 72);
    this.body.geometry.dispose(); this.body.geometry = g;
    this.pool.position.y = poolY + 0.003; this.pool.scale.setScalar(Math.max(0.001, Rp));
    this.waxMat.userData.uniforms.uGlowTop.value = rimTop;
    return { poolY, rimTop, topR };
  }

  render(progress, lit, time) {
    const c = this.candle, st = this.model.stateAt(progress);
    if (Math.abs(progress - this.lastP) > 1e-5) { this.geo = this.shapeAt(st); this.lastP = progress; }
    const { poolY } = this.geo;
    const R = this.R;
    const burning = lit && st.flame > 0;
    const n = (t, s) => Math.sin(t + s) * 0.5 + Math.sin(t * 2.31 + s * 1.7) * 0.3 + Math.sin(t * 5.13 + s * 0.3) * 0.2;
    this.gust = Math.max(0, this.gust - 0.012);
    const flick = burning ? 1 + 0.05 * n(time * 9, 1) + 0.03 * n(time * 23, 2) - 0.15 * this.gust * Math.abs(n(time * 13, 4)) : 0;
    const sway = burning ? n(time * 1.6, 3) * 0.06 + this.gust * n(time * 7, 5) * 0.3 : 0;

    // Wick.
    const wickH = Math.max(0.03, st.wick * 1.1);
    this.wick.scale.y = wickH; this.wick.position.set(0, poolY + wickH / 2, 0); this.wick.rotation.z = 0.12;
    this.wick.material.emissiveIntensity = burning ? 1.5 : 0;

    // Flame faces the camera.
    const fh = 0.27 * st.flame * flick * (c.shape === 'TAPER' ? 0.85 : 1);
    const fy = poolY + wickH * 0.85;
    this.flame.visible = burning && fh > 0.001;
    this.flame.position.set(0.004, fy - fh * 0.06, 0);
    this.flame.scale.set(fh * 0.55, fh, 1);
    this.flame.quaternion.copy(this.camera.quaternion);
    this.flameMat.uniforms.uCore.value.set(c.core); this.flameMat.uniforms.uOuter.value.set(c.outer);
    this.flameMat.uniforms.uSway.value = sway; this.flameMat.uniforms.uFlick.value = Math.min(1, flick);
    this.glow.visible = this.flame.visible;
    this.glow.position.set(0, fy + fh * 0.4, 0); this.glow.scale.setScalar(fh * 4.5); this.glow.quaternion.copy(this.camera.quaternion);
    this.glowMat.uniforms.uColor.value.set(c.outer); this.glowMat.uniforms.uStrength.value = 0.35 * flick;

    // Light from the flame: it moves with the flame and flickers, so shadows and highlights breathe.
    this.light.position.set(sway * fh * 0.6, fy + fh * 0.45, 0);
    this.light.intensity = burning ? 2.2 * flick * st.flame : 0;
    this.waxMat.userData.uniforms.uGlowStrength.value = burning ? 0.7 * flick : 0;
    this.waxMat.userData.uniforms.uGlowDepth.value = 0.05 + R * 0.25;
    this.poolMat.emissiveIntensity = burning ? 0.25 * flick : 0;
    if (this.sootMat) this.sootMat.opacity = 0.5 * st.soot;

    // Drips: positioned on the side facing the viewer (x = -1 .. 1 across the visible face).
    const byX = new Map(st.drips.map(d => [d.x, d]));
    this.model.drips.forEach((plan, i) => {
      const g = this.drips[i], d = byX.get(plan.x);
      g.visible = !!d;
      if (!d) return;
      const theta = Math.asin(Math.max(-1, Math.min(1, d.x * 0.92)));
      const top = this.base + d.top * this.usable, bot = this.base + d.bottom * this.usable;
      const len = Math.max(0.001, top - bot);
      const r = d.width * R * (c.shape === 'TAPER' ? 0.85 : 0.6);
      const bead = r * 1.25 * Math.min(1, len / (r * 3));
      g.position.set(Math.sin(theta) * (R + r * 0.25), 0, Math.cos(theta) * (R + r * 0.25));
      g.rotation.y = theta;
      const { col: cm, bead: bm, mat } = g.userData;
      cm.scale.set(r, len, r * 0.6); cm.position.y = bot + len / 2;
      bm.scale.set(bead, bead, bead * 0.7); bm.position.y = bot + bead * 0.5;
      mat.opacity = d.alpha;
      mat.emissiveIntensity = burning ? 0.35 * flick * Math.exp(-Math.max(0, this.geo.rimTop - top) / 0.2) : 0;
      mat.color.set(mixHex(c.melt, c.wax, 1 - d.fresh * 0.6));
    });

    const pr = c.shape === 'JAR' ? 0 : R * (1.05 + 0.7 * st.basePuddle) * (c.shape === 'TAPER' ? 1.4 : 1);
    this.puddle.visible = st.basePuddle > 0.01 && c.shape !== 'JAR';
    this.puddle.scale.set(pr, 1, pr); this.puddle.position.y = this.base + 0.006;

    // Camera: slight orbit you can drag; always looks at the middle of the candle.
    const w = this.canvas.clientWidth, h = this.canvas.clientHeight;
    if (this.canvas.width !== Math.round(w * this.renderer.getPixelRatio())) { this.renderer.setSize(w, h, false); this.camera.aspect = w / h; this.camera.updateProjectionMatrix(); }
    const dist = 2.6 + c.h * 0.6, target = new THREE.Vector3(0, this.H * 0.5, 0);
    this.camera.position.set(Math.sin(this.yaw) * dist * Math.cos(this.pitch), target.y + Math.sin(this.pitch) * dist, Math.cos(this.yaw) * dist * Math.cos(this.pitch));
    this.camera.lookAt(target);
    this.fill.position.copy(this.camera.position).add(new THREE.Vector3(1, 1.5, 0)); this.fill.target.position.copy(target);
    this.renderer.render(this.scene, this.camera);
  }
}
