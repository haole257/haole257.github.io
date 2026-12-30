/* ==================================================================
   Starry Night transparent glass UI — WebGL frame & interaction
   Matched to the approved starry-overview prototype and adapted for
   the blog SPA shell (5 static pages + router.js).
   ================================================================== */
(function () {
  'use strict';

  var canvas = document.getElementById('starryCanvas');
  var frame = document.getElementById('starryFrame');
  var textureImg = document.getElementById('starryTexture');
  var dock = document.getElementById('starryDock');
  var restoreChip = document.getElementById('starryRestoreChip');
  var scrollEl = document.getElementById('starryScroll');
  if (!canvas || !frame || !textureImg || !dock) return;

  var btnImmersive = frame.querySelector('[data-starry-immersive]');
  var btnTheme = frame.querySelector('[data-starry-theme]');
  var btnCollapse = frame.querySelector('[data-starry-collapse]');
  var scrollButtons = frame.querySelectorAll('.starry-side-btn[data-nav]');

  var PAGE_NAV = { index: 'home', home: 'home', posts: 'posts', article: 'posts', chatters: 'chatters', about: 'about' };

  var VERT_SRC = [
    'attribute vec2 aPos;',
    'varying vec2 vUv;',
    'void main(){',
    '  vUv = vec2(aPos.x * 0.5 + 0.5, 0.5 - aPos.y * 0.5);',
    '  gl_Position = vec4(aPos, 0.0, 1.0);',
    '}'
  ].join('\n');

  var FRAG_SRC = [
    'precision highp float;',
    'varying vec2 vUv;',
    'uniform vec4 uResTime;',    // xy viewport, z time, w collapse
    'uniform vec4 uMouseTheme;', // xy mouse parallax, z theme target, w wipe radius
    'uniform vec4 uWipeStars;',  // xy wipe center, z twinkle, w stardust
    'uniform vec4 uToggles;',    // x shooting, y flow, z parallax
    'uniform vec4 uPanel;',      // xy frame center uv, zw frame half uv (frame-normalized)
    'uniform sampler2D uTex;',
    '',
    'float hash21(vec2 p){',
    '  p = fract(p * vec2(123.34, 456.21));',
    '  p += dot(p, p + 45.32);',
    '  return fract(p.x * p.y);',
    '}',
    'float vnoise(vec2 p){',
    '  vec2 i = floor(p); vec2 f = fract(p);',
    '  f = f * f * (3.0 - 2.0 * f);',
    '  float a = hash21(i);',
    '  float b = hash21(i + vec2(1.0, 0.0));',
    '  float c = hash21(i + vec2(0.0, 1.0));',
    '  float d = hash21(i + vec2(1.0, 1.0));',
    '  return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);',
    '}',
    'float sdStar5(vec2 p, float r, float rf){',
    '  const vec2 k1 = vec2(0.809016994375, -0.587785252292);',
    '  const vec2 k2 = vec2(-k1.x, k1.y);',
    '  p.x = abs(p.x);',
    '  p -= 2.0 * max(dot(k1, p), 0.0) * k1;',
    '  p -= 2.0 * max(dot(k2, p), 0.0) * k2;',
    '  p.x = abs(p.x);',
    '  p.y -= r;',
    '  vec2 ba = rf * vec2(-k1.y, k1.x) - vec2(0.0, 1.0);',
    '  float h = clamp(dot(p, ba) / dot(ba, ba), 0.0, r);',
    '  return length(p - ba * h) * sign(p.y * ba.x - p.x * ba.y);',
    '}',
    'vec3 StarLayer(vec2 uv, float aspect, float time, float scale, float density, float twinkle){',
    '  vec2 g = vec2(uv.x * aspect, uv.y) * scale;',
    '  vec2 id = floor(g); vec2 f = fract(g) - 0.5;',
    '  float r1 = hash21(id);',
    '  vec2 off = (vec2(hash21(id + 3.1), hash21(id + 7.7)) - 0.5) * 0.72;',
    '  float d = length(f - off);',
    '  float present = step(1.0 - density, r1);',
    '  float tw = mix(1.0, 0.45 + 0.55 * sin(time * (1.2 + r1 * 3.0) + r1 * 57.0), twinkle);',
    '  float core = smoothstep(0.075, 0.0, d);',
    '  float halo = exp(-d * 18.0) * 0.35;',
    '  float b = (core + halo) * present * tw;',
    '  vec3 c = mix(vec3(0.72, 0.84, 1.0), vec3(1.0, 0.86, 0.45), smoothstep(0.55, 0.9, hash21(id + 11.3)));',
    '  return c * b;',
    '}',
    'vec3 ShootingStar(vec2 uv, float aspect, float time){',
    '  vec3 acc = vec3(0.0);',
    '  float period = 5.5;',
    '  for (int i = 0; i < 2; i++){',
    '    float tt = time + float(i) * 2.7;',
    '    float idx = floor(tt / period);',
    '    float ph = fract(tt / period);',
    '    float rnd = hash21(vec2(idx, 3.7 + float(i)));',
    '    if (rnd < 0.35) continue;',
    '    float life = smoothstep(0.0, 0.08, ph) * smoothstep(0.32, 0.08, ph);',
    '    vec2 start = vec2(0.12 + 0.60 * hash21(vec2(idx, 9.1)), 0.05 + 0.22 * hash21(vec2(idx, 4.4)));',
    '    vec2 dir = normalize(vec2(1.0, 0.45 + 0.30 * hash21(vec2(idx, 2.2))));',
    '    vec2 pos = start + dir * ph * 0.80;',
    '    vec2 p = (uv - pos) * vec2(aspect, 1.0);',
    '    vec2 tangent = normalize(dir * vec2(aspect, 1.0));',
    '    float along = dot(p, -tangent);',
    '    float across = abs(dot(p, vec2(-tangent.y, tangent.x)));',
    '    float head = exp(-dot(p, p) * 9000.0);',
    '    float tail = smoothstep(0.0, 0.14, along) * smoothstep(0.38, 0.0, along) * exp(-across * across * 9000.0);',
    '    acc += vec3(1.0, 0.90, 0.65) * (head * 1.5 + tail * 0.9 * life) * step(0.0, life);',
    '  }',
    '  return acc;',
    '}',
    'void over(inout vec4 dst, vec3 rgb, float a){',
    '  a = clamp(a, 0.0, 1.0);',
    '  dst.rgb = rgb * a + dst.rgb * (1.0 - a);',
    '  dst.a = a + dst.a * (1.0 - a);',
    '}',
    'void main(){',
    '  vec2 uv = vUv;',
    '  vec2 res = uResTime.xy;',
    '  float aspect = res.x / res.y;',
    '  float time = uResTime.z;',
    '  float collapse = clamp(uResTime.w, 0.0, 1.0);',
    '  float flowAmt = clamp(uToggles.y, 0.0, 1.0);',
    '  float parallax = clamp(uToggles.z, 0.0, 1.0);',
    '  float ft = time * flowAmt;',
    '',
    '  vec2 center = uPanel.xy;',
    '  vec2 halfSize = uPanel.zw;',
    '  float panelAspect = (halfSize.x * res.x) / (halfSize.y * res.y);',
    '  /* frame-normalized coordinates: +-1 exactly on the DOM frame edge */',
    '  vec2 Pfull = (uv - center) / halfSize;',
    '',
    '  /* theme wipe (Blue <-> Purple) */',
    '  float themeMix = uMouseTheme.z;',
    '  float wipeR = uMouseTheme.w;',
    '  vec2 wipeC = uWipeStars.xy;',
    '  float wipeDist = length((uv - wipeC) * vec2(aspect, 1.0));',
    '  float wipeIn = smoothstep(wipeR + 0.015, wipeR - 0.015, wipeDist);',
    '  float wipeActive = step(wipeR, 2.0);',
    '  float theme = mix(1.0 - themeMix, themeMix, mix(1.0, wipeIn, wipeActive));',
    '',
    '  /* collapse into a star: painting fades away first, then the star appears */',
    '  float shrink = mix(1.0, 0.10, smoothstep(0.0, 0.72, collapse));',
    '  vec2 P = Pfull / shrink;',
    '  float panelFade = 1.0 - smoothstep(0.14, 0.52, collapse);',
    '',
    '  /* organic rounded frame hugging the DOM frame tightly */',
    '  float ang = atan(P.y, P.x);',
    '  vec2 q = abs(P) - vec2(0.985, 0.945);',
    '  float d = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - 0.095;',
    '  float wav = 0.024 * sin(ang * 9.0 + ft * 0.8 + 0.4)',
    '            + 0.015 * sin(ang * 17.0 - ft * 1.15 + 1.7)',
    '            + 0.014 * sin(P.x * 4.5 + ft * 0.6) * cos(P.y * 3.6 - ft * 0.5);',
    '  float dBlob = d + wav;',
    '  float inside = smoothstep(0.018, -0.028, dBlob);',
    '',
    '  /* interior artwork: cover-fit the painting across the blob */',
    '  float imgAspect = 16.0 / 9.0;',
    '  vec2 Pimg = P * 0.93;',
    '  vec2 artUV;',
    '  if (panelAspect < imgAspect) {',
    '    artUV = vec2(0.5 + 0.5 * Pimg.x * (panelAspect / imgAspect), 0.5 + 0.5 * Pimg.y);',
    '  } else {',
    '    artUV = vec2(0.5 + 0.5 * Pimg.x, 0.5 + 0.5 * Pimg.y * (imgAspect / panelAspect));',
    '  }',
    '  vec2 flowWarp = vec2(vnoise(P * 1.6 + vec2(ft * 0.16, 0.3)), vnoise(P * 1.6 + vec2(5.2, -ft * 0.16))) - 0.5;',
    '  artUV += flowWarp * 0.010 * flowAmt;',
    '  artUV += uMouseTheme.xy * vec2(0.020, 0.016) * parallax;',
    '  artUV = clamp(artUV, 0.0, 1.0);',
    '  vec3 art = texture2D(uTex, artUV).rgb;',
    '  float lum = dot(art, vec3(0.299, 0.587, 0.114));',
    '  vec3 blueArt = art * vec3(0.93, 0.98, 1.08);',
    '  vec3 purpleArt = mix(vec3(lum) * vec3(0.92, 0.78, 1.12), art, 0.34);',
    '  purpleArt = purpleArt * vec3(1.10, 0.86, 1.28) + vec3(0.03, 0.0, 0.07);',
    '  art = mix(blueArt, purpleArt, theme);',
    '  /* very light right-side falloff so the glass panel border gains contrast */',
    '  float rightBias = smoothstep(0.10, 0.95, Pfull.x * 0.5 + 0.5);',
    '  art *= mix(1.0, 0.88, rightBias);',
    '',
    '  /* stars */',
    '  float twinkle = uWipeStars.z;',
    '  float stardust = uWipeStars.w;',
    '  vec3 dust = StarLayer(uv, aspect, time, 46.0, 0.34, twinkle) * (0.35 + 0.70 * stardust)',
    '            + StarLayer(uv, aspect, time, 21.0, 0.12, twinkle) * (0.40 + 0.85 * stardust);',
    '  vec3 shooting = ShootingStar(uv, aspect, time) * uToggles.x * 1.4;',
    '  vec3 interior = art + (dust + shooting) * 0.62;',
    '',
    '  vec4 col = vec4(0.0);',
    '  vec3 haloCol = mix(vec3(0.10, 0.32, 0.95), vec3(0.55, 0.32, 0.98), theme);',
    '  float halo = exp(-max(dBlob, 0.0) * 9.0) * 0.52 * (1.0 - inside) * panelFade;',
    '  over(col, haloCol, halo * 0.52);',
    '  over(col, interior, inside * panelFade);',
    '',
    '  /* crisp luminous rim right on the blob edge */',
    '  vec3 rimCol = mix(vec3(0.62, 0.82, 1.0), vec3(0.90, 0.78, 1.0), theme);',
    '  float rimSoft = exp(-abs(dBlob) * 22.0) * 0.55 * panelFade;',
    '  float rimCore = smoothstep(0.011, 0.0, abs(dBlob)) * 0.48 * panelFade;',
    '  over(col, rimCol, rimSoft);',
    '  over(col, mix(rimCol, vec3(1.0), 0.55), rimCore);',
    '',
    '  /* flowing ribbons hugging the frame border */',
    '  float rw = 0.024 * sin(ang * 10.0 + ft * 1.55) + 0.015 * sin(ang * 21.0 - ft * 2.05 + 0.8)',
    '           + 0.026 * (vnoise(P * 2.6 + vec2(ft * 0.32, -ft * 0.26)) - 0.5);',
    '  float sIn = smoothstep(0.024, 0.0, abs(dBlob + 0.016 + rw * 0.35)) * 0.42;',
    '  float s1 = smoothstep(0.024, 0.0, abs(dBlob - 0.026 + rw * 0.55));',
    '  float s2 = smoothstep(0.036, 0.0, abs(dBlob - 0.064 - rw)) * 0.80;',
    '  float s3 = smoothstep(0.016, 0.0, abs(dBlob - 0.104 + rw * 1.25)) * 0.46;',
    '  float strandMask = clamp(sIn + s1 + s2 + s3, 0.0, 1.0) * panelFade;',
    '  float goldN = vnoise(vec2(ang * 2.4 + ft * 0.28, dBlob * 5.0 - ft * 0.45));',
    '  float goldMask = smoothstep(0.50, 0.78, goldN);',
    '  float leftGlow = smoothstep(1.75, 2.55, abs(ang));',
    '  vec3 ribbonBase = mix(vec3(0.20, 0.46, 0.98), vec3(0.68, 0.40, 1.0), theme);',
    '  vec3 ribbonGold = mix(vec3(1.0, 0.78, 0.38), vec3(1.0, 0.88, 0.82), theme);',
    '  vec3 ribbonCol = mix(ribbonBase, ribbonGold, clamp(goldMask * 0.72 + leftGlow * 0.55, 0.0, 1.0));',
    '  ribbonCol = mix(ribbonCol, vec3(0.96, 0.98, 1.0), leftGlow * 0.32);',
    '  ribbonCol *= 0.88 + 0.30 * vnoise(P * 6.0 + ft * 0.6);',
    '  over(col, ribbonCol, strandMask);',
    '',
    '  /* stardust near the frame edge */',
    '  float nearBlob = 1.0 - smoothstep(0.06, 0.34, dBlob);',
    '  vec3 outerDust = (dust + shooting) * (1.0 - inside) * panelFade * nearBlob;',
    '  float dustAlpha = clamp(max(outerDust.r, max(outerDust.g, outerDust.b)), 0.0, 1.0) * 0.9;',
    '  over(col, outerDust * 1.5, dustAlpha);',
    '',
    '  /* faint far stars on the dark backdrop outside the painting */',
    '  vec3 farStars = StarLayer(uv, aspect, time, 31.0, 0.11, twinkle) * 0.55;',
    '  float farA = clamp(max(farStars.r, max(farStars.g, farStars.b)), 0.0, 1.0);',
    '  over(col, farStars, farA * 0.55 * (1.0 - inside) * panelFade);',
    '',
    '  /* collapsed state: glowing star */',
    '  vec2 Ps = vec2(Pfull.x * panelAspect, Pfull.y);',
    '  float pulse = 1.0 + 0.06 * sin(time * 2.6) + 0.03 * sin(time * 5.1);',
    '  float dStar = sdStar5(Ps, 0.150 * pulse, 0.46);',
    '  float starIn = smoothstep(0.34, 0.80, collapse);',
    '  float starBody = smoothstep(0.016, -0.010, dStar) * starIn;',
    '  float starCore = smoothstep(0.055, -0.020, dStar);',
    '  vec3 starCol = mix(vec3(1.0, 0.70, 0.26), vec3(1.0, 0.97, 0.86), starCore);',
    '  float starHalo = exp(-max(dStar, 0.0) * 10.0) * starIn * 0.75;',
    '  vec3 starHaloCol = mix(vec3(0.18, 0.42, 1.0), vec3(0.62, 0.36, 1.0), theme);',
    '  over(col, starHaloCol, starHalo * 0.65);',
    '  float rays = (exp(-abs(Ps.y) * 90.0) * exp(-abs(Ps.x) * 3.2) +',
    '                exp(-abs(Ps.x) * 90.0) * exp(-abs(Ps.y) * 3.2)) * 0.42 * smoothstep(0.45, 0.95, collapse);',
    '  over(col, vec3(1.0, 0.86, 0.55), clamp(rays, 0.0, 1.0));',
    '  over(col, starCol, clamp(starBody + rays * 0.45 * starIn, 0.0, 1.0));',
    '',
    '  /* theme wipe glowing edge */',
    '  float wipeRim = smoothstep(0.030, 0.0, abs(wipeDist - wipeR)) * wipeActive;',
    '  float wipeRimSoft = smoothstep(0.10, 0.0, abs(wipeDist - wipeR)) * wipeActive * 0.35;',
    '  vec3 rimW = mix(vec3(1.0, 0.82, 0.45), vec3(1.0, 0.92, 0.95), themeMix);',
    '  col.rgb += rimW * (wipeRim * 0.55 + wipeRimSoft * 0.30);',
    '  col.a = clamp(col.a + wipeRim * 0.18, 0.0, 1.0);',
    '  gl_FragColor = col;',
    '}'
  ].join('\n');

  var state = {
    theme: 0,
    wipeActive: false,
    wipeR: 10,
    wipeC: [0.5, 0.5],
    collapsed: false,
    collapseTarget: 0,
    collapseT: 0,
    mx: 0,
    my: 0,
    lastPointer: -1e9,
    gl: null,
    prog: null,
    uni: null,
    tex: null,
    blankTex: null,
    startTime: performance.now(),
    lastFrame: performance.now()
  };

  function safeStorageGet(key) {
    try { return window.localStorage.getItem(key); } catch (e) { return null; }
  }
  function safeStorageSet(key, value) {
    try { window.localStorage.setItem(key, value); } catch (e) {}
  }

  function applyThemeClass() {
    document.documentElement.classList.toggle('starry-purple', state.theme === 1);
    document.body.dataset.theme = state.theme ? 'purple' : 'blue';
    document.body.classList.toggle('theme-purple', state.theme === 1);
  }

  function compile(gl, type, src) {
    var sh = gl.createShader(type);
    gl.shaderSource(sh, src);
    gl.compileShader(sh);
    if (!gl.getShaderParameter(sh, gl.COMPILE_STATUS)) {
      console.error('[StarryUI] shader compile failed:', gl.getShaderInfoLog(sh));
      gl.deleteShader(sh);
      return null;
    }
    return sh;
  }

  function initGL() {
    var gl = canvas.getContext('webgl', {
      alpha: true,
      premultipliedAlpha: true,
      antialias: true,
      depth: false,
      stencil: false,
      powerPreference: 'high-performance'
    }) || canvas.getContext('experimental-webgl', { alpha: true, premultipliedAlpha: true, antialias: true });
    if (!gl) {
      document.body.classList.add('no-webgl');
      return false;
    }

    var vs = compile(gl, gl.VERTEX_SHADER, VERT_SRC);
    var fs = compile(gl, gl.FRAGMENT_SHADER, FRAG_SRC);
    if (!vs || !fs) {
      document.body.classList.add('no-webgl');
      return false;
    }

    var prog = gl.createProgram();
    gl.attachShader(prog, vs);
    gl.attachShader(prog, fs);
    gl.linkProgram(prog);
    if (!gl.getProgramParameter(prog, gl.LINK_STATUS)) {
      console.error('[StarryUI] program link failed:', gl.getProgramInfoLog(prog));
      document.body.classList.add('no-webgl');
      return false;
    }
    gl.useProgram(prog);

    var buf = gl.createBuffer();
    gl.bindBuffer(gl.ARRAY_BUFFER, buf);
    gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 3, -1, -1, 3]), gl.STATIC_DRAW);
    var aPos = gl.getAttribLocation(prog, 'aPos');
    gl.enableVertexAttribArray(aPos);
    gl.vertexAttribPointer(aPos, 2, gl.FLOAT, false, 0, 0);

    state.uni = {
      resTime: gl.getUniformLocation(prog, 'uResTime'),
      mouseTheme: gl.getUniformLocation(prog, 'uMouseTheme'),
      wipeStars: gl.getUniformLocation(prog, 'uWipeStars'),
      toggles: gl.getUniformLocation(prog, 'uToggles'),
      panel: gl.getUniformLocation(prog, 'uPanel'),
      tex: gl.getUniformLocation(prog, 'uTex')
    };

    var tex = gl.createTexture();
    gl.bindTexture(gl.TEXTURE_2D, tex);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.LINEAR);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, 1, 1, 0, gl.RGBA, gl.UNSIGNED_BYTE, new Uint8Array([12, 24, 56, 255]));
    state.blankTex = tex;

    var fallbackIndex = 0;
    var fallbackList = [];
    var initialSrc = textureImg.getAttribute('src') || 'assets/starry-panel.webp';
    fallbackList.push(initialSrc);
    if (initialSrc.indexOf('assets/') === 0) fallbackList.push(initialSrc.slice(7));
    if (initialSrc !== 'assets/starry-panel.webp') fallbackList.push('assets/starry-panel.webp');

    function uploadTexture() {
      if (state.tex || !textureImg.complete || textureImg.naturalWidth === 0) return;
      try {
        gl.bindTexture(gl.TEXTURE_2D, tex);
        gl.pixelStorei(gl.UNPACK_FLIP_Y_WEBGL, false);
        gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, textureImg);
        state.tex = tex;
      } catch (e) {
        console.warn('[StarryUI] texture upload failed, trying fallback:', e);
        nextTextureFallback();
      }
    }

    function nextTextureFallback() {
      if (state.tex || fallbackIndex >= fallbackList.length) {
        if (!state.tex) console.warn('[StarryUI] all texture sources failed');
        return;
      }
      var next = fallbackList[fallbackIndex++];
      if (next === initialSrc) nextTextureFallback();
      else {
        try { textureImg.src = next; } catch (e) { nextTextureFallback(); }
      }
    }

    textureImg.addEventListener('load', uploadTexture);
    textureImg.addEventListener('error', nextTextureFallback);
    if (textureImg.complete) {
      if (textureImg.naturalWidth > 0) uploadTexture();
      else nextTextureFallback();
    }

    gl.uniform1i(state.uni.tex, 0);
    gl.disable(gl.DEPTH_TEST);
    gl.disable(gl.BLEND);
    gl.clearColor(0, 0, 0, 0);

    state.gl = gl;
    state.prog = prog;
    resizeCanvas();
    return true;
  }

  function resizeCanvas() {
    if (!state.gl) return;
    var dpr = Math.min(window.devicePixelRatio || 1, window.innerWidth < 860 ? 1.5 : 2);
    var w = Math.max(1, Math.round(window.innerWidth * dpr));
    var h = Math.max(1, Math.round(window.innerHeight * dpr));
    if (canvas.width !== w || canvas.height !== h) {
      canvas.width = w;
      canvas.height = h;
    }
  }

  function setCollapsed(collapsed, instant) {
    state.collapsed = !!collapsed;
    document.body.dataset.starry = state.collapsed ? 'collapsed' : 'open';
    frame.setAttribute('aria-hidden', state.collapsed ? 'true' : 'false');
    dock.setAttribute('aria-expanded', state.collapsed ? 'true' : 'false');
    dock.setAttribute('aria-label', state.collapsed ? '展开星夜总览' : '收起星夜总览');
    state.collapseTarget = state.collapsed ? 1 : 0;
    if (instant) state.collapseT = state.collapseTarget;
    if (!state.collapsed) {
      // 展开后让内容区回到可读状态；若有待处理搜索聚焦，由 onNavigate/定时器负责
    }
  }

  function toggleTheme(btn) {
    state.theme = state.theme ? 0 : 1;
    applyThemeClass();
    safeStorageSet('starryTheme', state.theme ? 'purple' : 'blue');
    var r = btn.getBoundingClientRect();
    state.wipeC = [
      (r.left + r.width / 2) / Math.max(1, window.innerWidth),
      (r.top + r.height / 2) / Math.max(1, window.innerHeight)
    ];
    state.wipeActive = true;
    state.wipeR = 0.001;
  }

  function setImmersive(on) {
    document.body.classList.toggle('is-immersive', !!on);
    if (btnImmersive) btnImmersive.setAttribute('aria-pressed', on ? 'true' : 'false');
  }

  function toggleImmersive() {
    setImmersive(!document.body.classList.contains('is-immersive'));
  }

  function setActiveNav() {
    var pageKey = document.body.dataset.page || 'index';
    var nav = PAGE_NAV[pageKey] || 'home';
    var all = frame.querySelectorAll('.starry-side-btn[data-nav]');
    for (var i = 0; i < all.length; i++) {
      all[i].classList.remove('active');
      all[i].removeAttribute('aria-current');
    }
    var targets = frame.querySelectorAll('.starry-side-btn[data-nav="' + nav + '"]');
    for (var j = 0; j < targets.length; j++) {
      targets[j].classList.add('active');
      targets[j].setAttribute('aria-current', 'page');
    }
  }

  function maybeFocusSearch() {
    var focus = null;
    try { focus = window.sessionStorage.getItem('starryFocusSearch'); } catch (e) {}
    if (!focus) return;
    try { window.sessionStorage.removeItem('starryFocusSearch'); } catch (e) {}
    var input = document.getElementById('searchInput');
    if (!input) return;
    window.setTimeout(function () {
      if (!document.body.contains(input)) return;
      try {
        input.focus({ preventScroll: true });
        input.select();
        input.scrollIntoView({ block: 'center', behavior: 'smooth' });
      } catch (e) {
        try { input.focus(); } catch (e2) {}
      }
    }, 90);
  }

  function onNavigate() {
    setActiveNav();
    if (scrollEl) scrollEl.scrollTop = 0;
    var pageKey = document.body.dataset.page || 'index';
    // 文章详情页面：内联脚本已经渲染，这里只做焦点/滚动收尾
    if (pageKey === 'posts') maybeFocusSearch();
    // 如果页面切走时处于沉浸模式但无控件操作，可通过底部按钮或 Esc 退出
    if (scrollEl) {
      try { scrollEl.focus({ preventScroll: true }); } catch (e) {}
    }
  }

  function bindUI() {
    dock.addEventListener('click', function () { setCollapsed(false); });
    if (btnCollapse) btnCollapse.addEventListener('click', function () { setCollapsed(true); });
    if (btnTheme) btnTheme.addEventListener('click', function () { toggleTheme(btnTheme); });
    if (btnImmersive) btnImmersive.addEventListener('click', toggleImmersive);
    if (restoreChip) restoreChip.addEventListener('click', function () { setImmersive(false); });

    // 搜索图标：记住意图，spa 切到文章页后聚焦搜索框
    var searchBtn = frame.querySelector('.starry-side-btn[data-nav="search"]');
    if (searchBtn) {
      searchBtn.addEventListener('click', function () {
        try { window.sessionStorage.setItem('starryFocusSearch', '1'); } catch (e) {}
      });
    }

    window.addEventListener('keydown', function (e) {
      if (e.key !== 'Escape') return;
      var t = e.target;
      if (t && (t.tagName === 'INPUT' || t.tagName === 'TEXTAREA' || t.tagName === 'SELECT' || t.isContentEditable)) return;
      if (document.body.classList.contains('modal-open')) return;
      if (document.body.classList.contains('is-immersive')) {
        setImmersive(false);
      } else if (!state.collapsed) {
        setCollapsed(true);
      }
    });

    window.addEventListener('pointermove', function (e) {
      var vw = Math.max(1, window.innerWidth);
      var vh = Math.max(1, window.innerHeight);
      state.mx = Math.max(-1, Math.min(1, (e.clientX / vw - 0.5) * 2));
      state.my = Math.max(-1, Math.min(1, (e.clientY / vh - 0.5) * 2));
      state.lastPointer = performance.now();
    }, { passive: true });

    window.addEventListener('resize', resizeCanvas);
    window.addEventListener('orientationchange', function () { window.setTimeout(resizeCanvas, 120); });
    if (window.visualViewport) window.visualViewport.addEventListener('resize', resizeCanvas);

    // 音乐按钮：effects.js 负责状态；这里只同步图标状态类（可选）
    var musicBtn = frame.querySelector('#musicToggle');
    if (musicBtn) {
      musicBtn.addEventListener('click', function () {
        window.setTimeout(function () {
          var audio = document.getElementById('bgm');
          var panel = document.getElementById('musicPanel');
          var playing = (audio && !audio.paused) || (panel && panel.classList.contains('open') && panel.classList.contains('playing'));
          musicBtn.classList.toggle('playing', !!playing);
        }, 60);
      });
    }
  }

  function frameLoop(now) {
    requestAnimationFrame(frameLoop);
    if (!state.gl || !state.uni) return;

    var dt = Math.min(0.05, Math.max(0.001, (now - state.lastFrame) / 1000));
    state.lastFrame = now;
    var time = (now - state.startTime) / 1000;

    // collapse / expand easing
    var diff = state.collapseTarget - state.collapseT;
    if (Math.abs(diff) < 0.002) state.collapseT = state.collapseTarget;
    else state.collapseT += diff * Math.min(1, dt * 6.5);

    // theme wipe radius
    if (state.wipeActive) {
      state.wipeR += dt * 2.0;
      if (state.wipeR > 2.6) { state.wipeActive = false; state.wipeR = 10; }
    }

    var gl = state.gl;
    gl.viewport(0, 0, canvas.width, canvas.height);
    gl.clear(gl.COLOR_BUFFER_BIT);

    var vw = Math.max(1, window.innerWidth);
    var vh = Math.max(1, window.innerHeight);
    var rect = frame.getBoundingClientRect();
    var cx = (rect.left + rect.width / 2) / vw;
    var cy = (rect.top + rect.height / 2) / vh;
    var hx = Math.max(0.02, (rect.width / 2) / vw);
    var hy = Math.max(0.02, (rect.height / 2) / vh);

    var mx = state.mx, my = state.my;
    if (now - state.lastPointer > 2600) {
      mx = 0.22 * Math.sin(time * 0.37);
      my = 0.16 * Math.sin(time * 0.53 + 1.1);
    }

    gl.uniform4f(state.uni.resTime, vw, vh, time, state.collapseT);
    gl.uniform4f(state.uni.mouseTheme, mx, my, state.theme, state.wipeR);
    gl.uniform4f(state.uni.wipeStars, state.wipeC[0], state.wipeC[1], 1.0, 1.0);
    gl.uniform4f(state.uni.toggles, 1.0, 1.0, 1.0, 0.0);
    gl.uniform4f(state.uni.panel, cx, cy, hx, hy);

    gl.activeTexture(gl.TEXTURE0);
    gl.bindTexture(gl.TEXTURE_2D, state.tex || state.blankTex);
    gl.drawArrays(gl.TRIANGLES, 0, 3);
  }

  function readInitialState() {
    var savedTheme = safeStorageGet('starryTheme');
    if (savedTheme === 'purple') state.theme = 1;
    applyThemeClass();
  }

  function boot() {
    readInitialState();
    var glOK = initGL();
    bindUI();
    setActiveNav();
    setImmersive(false);

    var openParam = /[?&]starry=open(?:&|$)/.test(location.search);
    setCollapsed(!openParam, true);

    if (glOK) requestAnimationFrame(frameLoop);
  }

  window.StarryUI = {
    setPage: setActiveNav,
    onNavigate: onNavigate,
    expand: function () { setCollapsed(false); },
    collapse: function () { setCollapsed(true); },
    toggleTheme: function () { if (btnTheme) toggleTheme(btnTheme); },
    get expanded() { return !state.collapsed; }
  };

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', boot);
  else boot();
})();