/*
MIT License

Copyright (c) 2017 Pavel Dobryakov

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
*/

// Faint fluid wisps for the sign-up page background.
// Adapted from https://github.com/PavelDoGreat/WebGL-Fluid-Simulation (script.js), MIT licence above.
// Kept: the simulation (splat, curl, vorticity, divergence, pressure, gradient subtract, advection).
// Removed: dat.gui, analytics, promo popup, app badges, keyboard shortcuts, screenshot capture,
// bloom, sunrays, shading and rainbow colours. The dye is a single "ink amount" that is drawn in
// one colour (pink on this page) on a transparent canvas, so the page's gradient shows through.

type GL = WebGL2RenderingContext;

interface FBO {
  texture: WebGLTexture;
  fbo: WebGLFramebuffer;
  width: number;
  height: number;
  texelSizeX: number;
  texelSizeY: number;
  attach(id: number): number;
}
interface DoubleFBO {
  width: number;
  height: number;
  texelSizeX: number;
  texelSizeY: number;
  read: FBO;
  write: FBO;
  swap(): void;
}
interface Format { internalFormat: number; format: number }

export interface FluidOptions {
  /** Ink colour as 0..1 RGB. */
  color: [number, number, number];
}

// Slow, soft "ink in still water" settings.
const config = {
  SIM_RESOLUTION: 64,
  DYE_RESOLUTION: 256, // low dye resolution keeps the wisp edges soft (and is cheaper)
  DENSITY_DISSIPATION: 0.28, // ink fades slowly
  VELOCITY_DISSIPATION: 0.9, // movement settles quickly
  PRESSURE: 0.8,
  PRESSURE_ITERATIONS: 16,
  CURL: 3, // barely any swirl
  SPLAT_RADIUS: 0.9, // wide splats
  POINTER_FORCE: 900, // low force
  POINTER_INK: 0.07,
  MAX_POINTER_DELTA: 0.012, // damp fast mouse movement
  AMBIENT_INK: 0.4,
  AMBIENT_FORCE: 90,
  MAX_ALPHA: 0.65,
};

/** Starts the fluid on the canvas. Returns a stop function, or null when WebGL can't be used. */
export function startFluid(canvas: HTMLCanvasElement, options: FluidOptions): (() => void) | null {
  const params = { alpha: true, depth: false, stencil: false, antialias: false, preserveDrawingBuffer: false, premultipliedAlpha: true };
  let gl = canvas.getContext("webgl2", params) as GL | null;
  const isWebGL2 = !!gl;
  if (!gl) gl = canvas.getContext("webgl", params) as unknown as GL | null;
  if (!gl) return null;
  const g: GL = gl;

  // ---- capabilities --------------------------------------------------------
  let halfFloatTexType: number;
  let supportLinearFiltering: unknown;
  if (isWebGL2) {
    g.getExtension("EXT_color_buffer_float");
    supportLinearFiltering = g.getExtension("OES_texture_float_linear");
    halfFloatTexType = g.HALF_FLOAT;
  } else {
    const halfFloat = g.getExtension("OES_texture_half_float");
    if (!halfFloat) return null;
    supportLinearFiltering = g.getExtension("OES_texture_half_float_linear");
    halfFloatTexType = halfFloat.HALF_FLOAT_OES;
  }

  function supportRenderTextureFormat(internalFormat: number, format: number, type: number): boolean {
    const texture = g.createTexture();
    g.bindTexture(g.TEXTURE_2D, texture);
    g.texParameteri(g.TEXTURE_2D, g.TEXTURE_MIN_FILTER, g.NEAREST);
    g.texParameteri(g.TEXTURE_2D, g.TEXTURE_MAG_FILTER, g.NEAREST);
    g.texParameteri(g.TEXTURE_2D, g.TEXTURE_WRAP_S, g.CLAMP_TO_EDGE);
    g.texParameteri(g.TEXTURE_2D, g.TEXTURE_WRAP_T, g.CLAMP_TO_EDGE);
    g.texImage2D(g.TEXTURE_2D, 0, internalFormat, 4, 4, 0, format, type, null);
    const fbo = g.createFramebuffer();
    g.bindFramebuffer(g.FRAMEBUFFER, fbo);
    g.framebufferTexture2D(g.FRAMEBUFFER, g.COLOR_ATTACHMENT0, g.TEXTURE_2D, texture, 0);
    return g.checkFramebufferStatus(g.FRAMEBUFFER) === g.FRAMEBUFFER_COMPLETE;
  }
  function getSupportedFormat(internalFormat: number, format: number, type: number): Format | null {
    if (!supportRenderTextureFormat(internalFormat, format, type)) {
      if (isWebGL2 && internalFormat === g.R16F) return getSupportedFormat(g.RG16F, g.RG, type);
      if (isWebGL2 && internalFormat === g.RG16F) return getSupportedFormat(g.RGBA16F, g.RGBA, type);
      return null;
    }
    return { internalFormat, format };
  }

  const formatRGBA = isWebGL2 ? getSupportedFormat(g.RGBA16F, g.RGBA, halfFloatTexType) : getSupportedFormat(g.RGBA, g.RGBA, halfFloatTexType);
  const formatRG = isWebGL2 ? getSupportedFormat(g.RG16F, g.RG, halfFloatTexType) : formatRGBA;
  const formatR = isWebGL2 ? getSupportedFormat(g.R16F, g.RED, halfFloatTexType) : formatRGBA;
  if (!formatRGBA || !formatRG || !formatR) return null;
  if (!supportLinearFiltering) config.DYE_RESOLUTION = 256;

  // ---- shaders -------------------------------------------------------------
  function compileShader(type: number, source: string, keywords?: string[]): WebGLShader {
    const shader = g.createShader(type)!;
    g.shaderSource(shader, (keywords ?? []).map((k) => `#define ${k}\n`).join("") + source);
    g.compileShader(shader);
    if (!g.getShaderParameter(shader, g.COMPILE_STATUS)) throw new Error(g.getShaderInfoLog(shader) ?? "shader");
    return shader;
  }
  class Program {
    program: WebGLProgram;
    uniforms: Record<string, WebGLUniformLocation | null> = {};
    constructor(vertexShader: WebGLShader, fragmentShader: WebGLShader) {
      this.program = g.createProgram()!;
      g.attachShader(this.program, vertexShader);
      g.attachShader(this.program, fragmentShader);
      g.linkProgram(this.program);
      if (!g.getProgramParameter(this.program, g.LINK_STATUS)) throw new Error(g.getProgramInfoLog(this.program) ?? "link");
      const count = g.getProgramParameter(this.program, g.ACTIVE_UNIFORMS) as number;
      for (let i = 0; i < count; i++) {
        const name = g.getActiveUniform(this.program, i)!.name;
        this.uniforms[name] = g.getUniformLocation(this.program, name);
      }
    }
    bind() { g.useProgram(this.program); }
  }

  const baseVertexShader = compileShader(g.VERTEX_SHADER, `
    precision highp float;
    attribute vec2 aPosition;
    varying vec2 vUv;
    varying vec2 vL;
    varying vec2 vR;
    varying vec2 vT;
    varying vec2 vB;
    uniform vec2 texelSize;
    void main () {
      vUv = aPosition * 0.5 + 0.5;
      vL = vUv - vec2(texelSize.x, 0.0);
      vR = vUv + vec2(texelSize.x, 0.0);
      vT = vUv + vec2(0.0, texelSize.y);
      vB = vUv - vec2(0.0, texelSize.y);
      gl_Position = vec4(aPosition, 0.0, 1.0);
    }`);

  const copyShader = compileShader(g.FRAGMENT_SHADER, `
    precision mediump float;
    precision mediump sampler2D;
    varying highp vec2 vUv;
    uniform sampler2D uTexture;
    void main () { gl_FragColor = texture2D(uTexture, vUv); }`);

  const clearShader = compileShader(g.FRAGMENT_SHADER, `
    precision mediump float;
    precision mediump sampler2D;
    varying highp vec2 vUv;
    uniform sampler2D uTexture;
    uniform float value;
    void main () { gl_FragColor = value * texture2D(uTexture, vUv); }`);

  // Ink amount -> one soft tint, premultiplied for the transparent canvas.
  const displayShader = compileShader(g.FRAGMENT_SHADER, `
    precision highp float;
    precision highp sampler2D;
    varying vec2 vUv;
    uniform sampler2D uTexture;
    uniform vec3 inkColor;
    uniform float maxAlpha;
    void main () {
      float ink = max(texture2D(uTexture, vUv).r, 0.0);
      float a = maxAlpha * (1.0 - exp(-ink * 2.5));
      gl_FragColor = vec4(inkColor * a, a);
    }`);

  const splatShader = compileShader(g.FRAGMENT_SHADER, `
    precision highp float;
    precision highp sampler2D;
    varying vec2 vUv;
    uniform sampler2D uTarget;
    uniform float aspectRatio;
    uniform vec3 color;
    uniform vec2 point;
    uniform float radius;
    void main () {
      vec2 p = vUv - point.xy;
      p.x *= aspectRatio;
      vec3 splat = exp(-dot(p, p) / radius) * color;
      vec3 base = texture2D(uTarget, vUv).xyz;
      gl_FragColor = vec4(base + splat, 1.0);
    }`);

  const advectionShader = compileShader(g.FRAGMENT_SHADER, `
    precision highp float;
    precision highp sampler2D;
    varying vec2 vUv;
    uniform sampler2D uVelocity;
    uniform sampler2D uSource;
    uniform vec2 texelSize;
    uniform vec2 dyeTexelSize;
    uniform float dt;
    uniform float dissipation;
    vec4 bilerp (sampler2D sam, vec2 uv, vec2 tsize) {
      vec2 st = uv / tsize - 0.5;
      vec2 iuv = floor(st);
      vec2 fuv = fract(st);
      vec4 a = texture2D(sam, (iuv + vec2(0.5, 0.5)) * tsize);
      vec4 b = texture2D(sam, (iuv + vec2(1.5, 0.5)) * tsize);
      vec4 c = texture2D(sam, (iuv + vec2(0.5, 1.5)) * tsize);
      vec4 d = texture2D(sam, (iuv + vec2(1.5, 1.5)) * tsize);
      return mix(mix(a, b, fuv.x), mix(c, d, fuv.x), fuv.y);
    }
    void main () {
    #ifdef MANUAL_FILTERING
      vec2 coord = vUv - dt * bilerp(uVelocity, vUv, texelSize).xy * texelSize;
      vec4 result = bilerp(uSource, coord, dyeTexelSize);
    #else
      vec2 coord = vUv - dt * texture2D(uVelocity, vUv).xy * texelSize;
      vec4 result = texture2D(uSource, coord);
    #endif
      float decay = 1.0 + dissipation * dt;
      gl_FragColor = result / decay;
    }`, supportLinearFiltering ? undefined : ["MANUAL_FILTERING"]);

  const divergenceShader = compileShader(g.FRAGMENT_SHADER, `
    precision mediump float;
    precision mediump sampler2D;
    varying highp vec2 vUv;
    varying highp vec2 vL;
    varying highp vec2 vR;
    varying highp vec2 vT;
    varying highp vec2 vB;
    uniform sampler2D uVelocity;
    void main () {
      float L = texture2D(uVelocity, vL).x;
      float R = texture2D(uVelocity, vR).x;
      float T = texture2D(uVelocity, vT).y;
      float B = texture2D(uVelocity, vB).y;
      vec2 C = texture2D(uVelocity, vUv).xy;
      if (vL.x < 0.0) { L = -C.x; }
      if (vR.x > 1.0) { R = -C.x; }
      if (vT.y > 1.0) { T = -C.y; }
      if (vB.y < 0.0) { B = -C.y; }
      float div = 0.5 * (R - L + T - B);
      gl_FragColor = vec4(div, 0.0, 0.0, 1.0);
    }`);

  const curlShader = compileShader(g.FRAGMENT_SHADER, `
    precision mediump float;
    precision mediump sampler2D;
    varying highp vec2 vUv;
    varying highp vec2 vL;
    varying highp vec2 vR;
    varying highp vec2 vT;
    varying highp vec2 vB;
    uniform sampler2D uVelocity;
    void main () {
      float L = texture2D(uVelocity, vL).y;
      float R = texture2D(uVelocity, vR).y;
      float T = texture2D(uVelocity, vT).x;
      float B = texture2D(uVelocity, vB).x;
      float vorticity = R - L - T + B;
      gl_FragColor = vec4(0.5 * vorticity, 0.0, 0.0, 1.0);
    }`);

  const vorticityShader = compileShader(g.FRAGMENT_SHADER, `
    precision highp float;
    precision highp sampler2D;
    varying vec2 vUv;
    varying vec2 vL;
    varying vec2 vR;
    varying vec2 vT;
    varying vec2 vB;
    uniform sampler2D uVelocity;
    uniform sampler2D uCurl;
    uniform float curl;
    uniform float dt;
    void main () {
      float L = texture2D(uCurl, vL).x;
      float R = texture2D(uCurl, vR).x;
      float T = texture2D(uCurl, vT).x;
      float B = texture2D(uCurl, vB).x;
      float C = texture2D(uCurl, vUv).x;
      vec2 force = 0.5 * vec2(abs(T) - abs(B), abs(R) - abs(L));
      force /= length(force) + 0.0001;
      force *= curl * C;
      force.y *= -1.0;
      vec2 velocity = texture2D(uVelocity, vUv).xy;
      velocity += force * dt;
      velocity = min(max(velocity, -1000.0), 1000.0);
      gl_FragColor = vec4(velocity, 0.0, 1.0);
    }`);

  const pressureShader = compileShader(g.FRAGMENT_SHADER, `
    precision mediump float;
    precision mediump sampler2D;
    varying highp vec2 vUv;
    varying highp vec2 vL;
    varying highp vec2 vR;
    varying highp vec2 vT;
    varying highp vec2 vB;
    uniform sampler2D uPressure;
    uniform sampler2D uDivergence;
    void main () {
      float L = texture2D(uPressure, vL).x;
      float R = texture2D(uPressure, vR).x;
      float T = texture2D(uPressure, vT).x;
      float B = texture2D(uPressure, vB).x;
      float divergence = texture2D(uDivergence, vUv).x;
      float pressure = (L + R + B + T - divergence) * 0.25;
      gl_FragColor = vec4(pressure, 0.0, 0.0, 1.0);
    }`);

  const gradientSubtractShader = compileShader(g.FRAGMENT_SHADER, `
    precision mediump float;
    precision mediump sampler2D;
    varying highp vec2 vUv;
    varying highp vec2 vL;
    varying highp vec2 vR;
    varying highp vec2 vT;
    varying highp vec2 vB;
    uniform sampler2D uPressure;
    uniform sampler2D uVelocity;
    void main () {
      float L = texture2D(uPressure, vL).x;
      float R = texture2D(uPressure, vR).x;
      float T = texture2D(uPressure, vT).x;
      float B = texture2D(uPressure, vB).x;
      vec2 velocity = texture2D(uVelocity, vUv).xy;
      velocity.xy -= vec2(R - L, T - B);
      gl_FragColor = vec4(velocity, 0.0, 1.0);
    }`);

  // ---- geometry ------------------------------------------------------------
  g.bindBuffer(g.ARRAY_BUFFER, g.createBuffer());
  g.bufferData(g.ARRAY_BUFFER, new Float32Array([-1, -1, -1, 1, 1, 1, 1, -1]), g.STATIC_DRAW);
  g.bindBuffer(g.ELEMENT_ARRAY_BUFFER, g.createBuffer());
  g.bufferData(g.ELEMENT_ARRAY_BUFFER, new Uint16Array([0, 1, 2, 0, 2, 3]), g.STATIC_DRAW);
  g.vertexAttribPointer(0, 2, g.FLOAT, false, 0, 0);
  g.enableVertexAttribArray(0);

  function blit(target: FBO | null, clear = false) {
    if (target == null) {
      g.viewport(0, 0, g.drawingBufferWidth, g.drawingBufferHeight);
      g.bindFramebuffer(g.FRAMEBUFFER, null);
    } else {
      g.viewport(0, 0, target.width, target.height);
      g.bindFramebuffer(g.FRAMEBUFFER, target.fbo);
    }
    if (clear) {
      g.clearColor(0, 0, 0, 0);
      g.clear(g.COLOR_BUFFER_BIT);
    }
    g.drawElements(g.TRIANGLES, 6, g.UNSIGNED_SHORT, 0);
  }

  const copyProgram = new Program(baseVertexShader, copyShader);
  const clearProgram = new Program(baseVertexShader, clearShader);
  const displayProgram = new Program(baseVertexShader, displayShader);
  const splatProgram = new Program(baseVertexShader, splatShader);
  const advectionProgram = new Program(baseVertexShader, advectionShader);
  const divergenceProgram = new Program(baseVertexShader, divergenceShader);
  const curlProgram = new Program(baseVertexShader, curlShader);
  const vorticityProgram = new Program(baseVertexShader, vorticityShader);
  const pressureProgram = new Program(baseVertexShader, pressureShader);
  const gradientSubtractProgram = new Program(baseVertexShader, gradientSubtractShader);

  // ---- framebuffers --------------------------------------------------------
  function createFBO(w: number, h: number, internalFormat: number, format: number, type: number, param: number): FBO {
    g.activeTexture(g.TEXTURE0);
    const texture = g.createTexture()!;
    g.bindTexture(g.TEXTURE_2D, texture);
    g.texParameteri(g.TEXTURE_2D, g.TEXTURE_MIN_FILTER, param);
    g.texParameteri(g.TEXTURE_2D, g.TEXTURE_MAG_FILTER, param);
    g.texParameteri(g.TEXTURE_2D, g.TEXTURE_WRAP_S, g.CLAMP_TO_EDGE);
    g.texParameteri(g.TEXTURE_2D, g.TEXTURE_WRAP_T, g.CLAMP_TO_EDGE);
    g.texImage2D(g.TEXTURE_2D, 0, internalFormat, w, h, 0, format, type, null);
    const fbo = g.createFramebuffer()!;
    g.bindFramebuffer(g.FRAMEBUFFER, fbo);
    g.framebufferTexture2D(g.FRAMEBUFFER, g.COLOR_ATTACHMENT0, g.TEXTURE_2D, texture, 0);
    g.viewport(0, 0, w, h);
    g.clearColor(0, 0, 0, 0);
    g.clear(g.COLOR_BUFFER_BIT);
    return {
      texture, fbo, width: w, height: h, texelSizeX: 1 / w, texelSizeY: 1 / h,
      attach(id: number) {
        g.activeTexture(g.TEXTURE0 + id);
        g.bindTexture(g.TEXTURE_2D, texture);
        return id;
      },
    };
  }
  function createDoubleFBO(w: number, h: number, internalFormat: number, format: number, type: number, param: number): DoubleFBO {
    let fbo1 = createFBO(w, h, internalFormat, format, type, param);
    let fbo2 = createFBO(w, h, internalFormat, format, type, param);
    return {
      width: w, height: h, texelSizeX: fbo1.texelSizeX, texelSizeY: fbo1.texelSizeY,
      get read() { return fbo1; },
      set read(v) { fbo1 = v; },
      get write() { return fbo2; },
      set write(v) { fbo2 = v; },
      swap() { const t = fbo1; fbo1 = fbo2; fbo2 = t; },
    };
  }
  function resizeFBO(target: FBO, w: number, h: number, internalFormat: number, format: number, type: number, param: number): FBO {
    const next = createFBO(w, h, internalFormat, format, type, param);
    copyProgram.bind();
    g.uniform1i(copyProgram.uniforms.uTexture, target.attach(0));
    blit(next);
    return next;
  }
  function resizeDoubleFBO(target: DoubleFBO, w: number, h: number, internalFormat: number, format: number, type: number, param: number): DoubleFBO {
    if (target.width === w && target.height === h) return target;
    target.read = resizeFBO(target.read, w, h, internalFormat, format, type, param);
    target.write = createFBO(w, h, internalFormat, format, type, param);
    target.width = w;
    target.height = h;
    target.texelSizeX = 1 / w;
    target.texelSizeY = 1 / h;
    return target;
  }
  function getResolution(resolution: number) {
    let aspectRatio = g.drawingBufferWidth / g.drawingBufferHeight;
    if (aspectRatio < 1) aspectRatio = 1 / aspectRatio;
    const min = Math.round(resolution);
    const max = Math.round(resolution * aspectRatio);
    return g.drawingBufferWidth > g.drawingBufferHeight ? { width: max, height: min } : { width: min, height: max };
  }

  let dye: DoubleFBO | undefined;
  let velocity: DoubleFBO | undefined;
  let divergence: FBO;
  let curl: FBO;
  let pressure: DoubleFBO;
  function initFramebuffers() {
    const simRes = getResolution(config.SIM_RESOLUTION);
    const dyeRes = getResolution(config.DYE_RESOLUTION);
    const texType = halfFloatTexType;
    const rgba = formatRGBA!, rg = formatRG!, r = formatR!;
    const filtering = supportLinearFiltering ? g.LINEAR : g.NEAREST;
    g.disable(g.BLEND);
    dye = dye == null
      ? createDoubleFBO(dyeRes.width, dyeRes.height, rgba.internalFormat, rgba.format, texType, filtering)
      : resizeDoubleFBO(dye, dyeRes.width, dyeRes.height, rgba.internalFormat, rgba.format, texType, filtering);
    velocity = velocity == null
      ? createDoubleFBO(simRes.width, simRes.height, rg.internalFormat, rg.format, texType, filtering)
      : resizeDoubleFBO(velocity, simRes.width, simRes.height, rg.internalFormat, rg.format, texType, filtering);
    divergence = createFBO(simRes.width, simRes.height, r.internalFormat, r.format, texType, g.NEAREST);
    curl = createFBO(simRes.width, simRes.height, r.internalFormat, r.format, texType, g.NEAREST);
    pressure = createDoubleFBO(simRes.width, simRes.height, r.internalFormat, r.format, texType, g.NEAREST);
  }

  // ---- simulation ----------------------------------------------------------
  function step(dt: number) {
    const v = velocity!, d = dye!;
    g.disable(g.BLEND);

    curlProgram.bind();
    g.uniform2f(curlProgram.uniforms.texelSize, v.texelSizeX, v.texelSizeY);
    g.uniform1i(curlProgram.uniforms.uVelocity, v.read.attach(0));
    blit(curl);

    vorticityProgram.bind();
    g.uniform2f(vorticityProgram.uniforms.texelSize, v.texelSizeX, v.texelSizeY);
    g.uniform1i(vorticityProgram.uniforms.uVelocity, v.read.attach(0));
    g.uniform1i(vorticityProgram.uniforms.uCurl, curl.attach(1));
    g.uniform1f(vorticityProgram.uniforms.curl, config.CURL);
    g.uniform1f(vorticityProgram.uniforms.dt, dt);
    blit(v.write);
    v.swap();

    divergenceProgram.bind();
    g.uniform2f(divergenceProgram.uniforms.texelSize, v.texelSizeX, v.texelSizeY);
    g.uniform1i(divergenceProgram.uniforms.uVelocity, v.read.attach(0));
    blit(divergence);

    clearProgram.bind();
    g.uniform1i(clearProgram.uniforms.uTexture, pressure.read.attach(0));
    g.uniform1f(clearProgram.uniforms.value, config.PRESSURE);
    blit(pressure.write);
    pressure.swap();

    pressureProgram.bind();
    g.uniform2f(pressureProgram.uniforms.texelSize, v.texelSizeX, v.texelSizeY);
    g.uniform1i(pressureProgram.uniforms.uDivergence, divergence.attach(0));
    for (let i = 0; i < config.PRESSURE_ITERATIONS; i++) {
      g.uniform1i(pressureProgram.uniforms.uPressure, pressure.read.attach(1));
      blit(pressure.write);
      pressure.swap();
    }

    gradientSubtractProgram.bind();
    g.uniform2f(gradientSubtractProgram.uniforms.texelSize, v.texelSizeX, v.texelSizeY);
    g.uniform1i(gradientSubtractProgram.uniforms.uPressure, pressure.read.attach(0));
    g.uniform1i(gradientSubtractProgram.uniforms.uVelocity, v.read.attach(1));
    blit(v.write);
    v.swap();

    advectionProgram.bind();
    g.uniform2f(advectionProgram.uniforms.texelSize, v.texelSizeX, v.texelSizeY);
    if (!supportLinearFiltering) g.uniform2f(advectionProgram.uniforms.dyeTexelSize, v.texelSizeX, v.texelSizeY);
    const velocityId = v.read.attach(0);
    g.uniform1i(advectionProgram.uniforms.uVelocity, velocityId);
    g.uniform1i(advectionProgram.uniforms.uSource, velocityId);
    g.uniform1f(advectionProgram.uniforms.dt, dt);
    g.uniform1f(advectionProgram.uniforms.dissipation, config.VELOCITY_DISSIPATION);
    blit(v.write);
    v.swap();

    if (!supportLinearFiltering) g.uniform2f(advectionProgram.uniforms.dyeTexelSize, d.texelSizeX, d.texelSizeY);
    g.uniform1i(advectionProgram.uniforms.uVelocity, v.read.attach(0));
    g.uniform1i(advectionProgram.uniforms.uSource, d.read.attach(1));
    g.uniform1f(advectionProgram.uniforms.dissipation, config.DENSITY_DISSIPATION);
    blit(d.write);
    d.swap();
  }

  function render() {
    g.disable(g.BLEND);
    displayProgram.bind();
    g.uniform1i(displayProgram.uniforms.uTexture, dye!.read.attach(0));
    g.uniform3f(displayProgram.uniforms.inkColor, ...options.color);
    g.uniform1f(displayProgram.uniforms.maxAlpha, config.MAX_ALPHA);
    blit(null, true);
  }

  function correctRadius(radius: number) {
    const aspectRatio = canvas.width / canvas.height;
    return aspectRatio > 1 ? radius * aspectRatio : radius;
  }
  function splat(x: number, y: number, dx: number, dy: number, ink: number, radiusScale = 1) {
    const v = velocity!, d = dye!;
    splatProgram.bind();
    g.uniform1i(splatProgram.uniforms.uTarget, v.read.attach(0));
    g.uniform1f(splatProgram.uniforms.aspectRatio, canvas.width / canvas.height);
    g.uniform2f(splatProgram.uniforms.point, x, y);
    g.uniform3f(splatProgram.uniforms.color, dx, dy, 0);
    g.uniform1f(splatProgram.uniforms.radius, correctRadius((config.SPLAT_RADIUS * radiusScale) / 100));
    blit(v.write);
    v.swap();
    g.uniform1i(splatProgram.uniforms.uTarget, d.read.attach(0));
    g.uniform3f(splatProgram.uniforms.color, ink, 0, 0);
    blit(d.write);
    d.swap();
  }

  /** One faint, wide, slow splash at a random spot. */
  function ambientSplat(ink = config.AMBIENT_INK) {
    const angle = Math.random() * Math.PI * 2;
    splat(0.15 + Math.random() * 0.7, 0.15 + Math.random() * 0.7,
      Math.cos(angle) * config.AMBIENT_FORCE, Math.sin(angle) * config.AMBIENT_FORCE, ink, 1.6);
  }

  // ---- sizing --------------------------------------------------------------
  function resizeCanvas(): boolean {
    const ratio = Math.min(window.devicePixelRatio || 1, 1.5); // cap for laptop performance
    const width = Math.floor(canvas.clientWidth * ratio);
    const height = Math.floor(canvas.clientHeight * ratio);
    if (canvas.width !== width || canvas.height !== height) {
      canvas.width = width;
      canvas.height = height;
      return true;
    }
    return false;
  }

  // ---- input: gentle, from anywhere on the page, never blocks the form ----
  const pointer = { x: 0, y: 0, prevX: 0, prevY: 0, has: false, moved: false };
  function onPointerMove(e: PointerEvent) {
    const rect = canvas.getBoundingClientRect();
    const x = (e.clientX - rect.left) / rect.width;
    const y = 1 - (e.clientY - rect.top) / rect.height;
    if (!pointer.has) {
      pointer.prevX = x;
      pointer.prevY = y;
      pointer.has = true;
    }
    pointer.x = x;
    pointer.y = y;
    pointer.moved = true;
  }
  function applyPointer() {
    if (!pointer.moved) return;
    pointer.moved = false;
    const aspectRatio = canvas.width / canvas.height;
    let dx = pointer.x - pointer.prevX;
    let dy = pointer.y - pointer.prevY;
    pointer.prevX = pointer.x;
    pointer.prevY = pointer.y;
    if (aspectRatio < 1) dx *= aspectRatio;
    if (aspectRatio > 1) dy /= aspectRatio;
    const len = Math.hypot(dx, dy);
    if (len === 0) return;
    if (len > config.MAX_POINTER_DELTA) {
      dx *= config.MAX_POINTER_DELTA / len;
      dy *= config.MAX_POINTER_DELTA / len;
    }
    splat(pointer.x, pointer.y, dx * config.POINTER_FORCE, dy * config.POINTER_FORCE, config.POINTER_INK);
  }

  // ---- loop ----------------------------------------------------------------
  resizeCanvas();
  initFramebuffers();
  for (let i = 0; i < 3; i++) ambientSplat(config.AMBIENT_INK * 0.8);

  let frame = 0;
  let last = performance.now();
  let ambientTimer: number | undefined;

  function scheduleAmbient() {
    ambientTimer = window.setTimeout(() => {
      if (!document.hidden) ambientSplat();
      scheduleAmbient();
    }, 6000 + Math.random() * 2000);
  }

  function update(now: number) {
    const dt = Math.min((now - last) / 1000, 1 / 60);
    last = now;
    if (resizeCanvas()) initFramebuffers();
    applyPointer();
    step(dt);
    render();
    frame = requestAnimationFrame(update);
  }

  function onVisibility() {
    if (document.hidden) {
      cancelAnimationFrame(frame);
      frame = 0;
    } else if (!frame) {
      last = performance.now();
      frame = requestAnimationFrame(update);
    }
  }

  window.addEventListener("pointermove", onPointerMove, { passive: true });
  document.addEventListener("visibilitychange", onVisibility);
  scheduleAmbient();
  frame = requestAnimationFrame(update);

  return () => {
    cancelAnimationFrame(frame);
    window.clearTimeout(ambientTimer);
    window.removeEventListener("pointermove", onPointerMove);
    document.removeEventListener("visibilitychange", onVisibility);
  };
}
