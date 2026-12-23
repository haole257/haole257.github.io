/* 左下角「大肥鱼」实时形象（WebGL 网格变形） */
(function () {
  'use strict';
  if (window.__fishDockLoaded) return;
  window.__fishDockLoaded = true;

  function boot() {
    if (document.getElementById('fishDock')) return;
    var script = document.currentScript;
    var BASE = script && script.src ? script.src.replace(/[^/]*$/, '') : '';
    if (!BASE) {
      var ss = document.getElementsByTagName('script');
      for (var i = 0; i < ss.length; i++) {
        if (/fish\.js(\?|$)/.test(ss[i].src)) { BASE = ss[i].src.replace(/[^/]*$/, ''); break; }
      }
    }

    var dock = document.createElement('div');
    dock.id = 'fishDock';
    dock.className = 'fish-dock';
    dock.innerHTML =
      '<div class="fish-stage">' +
        '<canvas aria-label="大肥鱼"></canvas>' +
        '<div class="fish-bubble" role="status"></div>' +
      '</div>' +
      '<div class="fish-tip">戳一下大肥鱼</div>';
    document.body.appendChild(dock);
    document.body.classList.add('has-fish');

    var stage = dock.querySelector('.fish-stage');
    var canvas = dock.querySelector('canvas');
    var bubble = dock.querySelector('.fish-bubble');

    var clamp = function (v, a, b) { return Math.min(b, Math.max(a, v)); };
    var lerp = function (a, b, t) { return a + (b - a) * t; };
    var smooth = function (a, b, x) { var t = clamp((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t); };

    var VERT = [
      'attribute vec2 aPos;',
      'attribute vec2 aUv;',
      'uniform float uAr;',
      'uniform vec2 uFit;',
      'uniform vec2 uOffset;',
      'varying vec2 vUv;',
      'void main(){',
      '  vUv = aUv;',
      '  float nx = aPos.x * 2.0 - 1.0;',
      '  float ny = 1.0 - aPos.y * 2.0 / uAr;',
      '  gl_Position = vec4(nx * uFit.x + uOffset.x, ny * uFit.y + uOffset.y, 0.0, 1.0);',
      '}'
    ].join('\n');

    var FRAG = [
      'precision mediump float;',
      'varying vec2 vUv;',
      'uniform sampler2D uBase, uBlink, uHappy;',
      'uniform float uBlinkW, uHappyW;',
      'uniform vec4 uFace;',
      'void main(){',
      '  vec4 b = texture2D(uBase, vUv);',
      '  vec4 h = texture2D(uHappy, vUv);',
      '  vec4 k = texture2D(uBlink, vUv);',
      '  vec2 p = vec2(vUv.x, 1.0 - vUv.y);',
      '  vec2 d = (p - uFace.xy) / uFace.zw;',
      '  float q = length(d);',
      '  float m = 1.0 - smoothstep(0.62, 1.0, q);',
      '  vec4 c = mix(b, h, uHappyW * m);',
      '  c = mix(c, k, uBlinkW * m * (1.0 - uHappyW));',
      '  gl_FragColor = vec4(c.rgb * c.a, c.a);',
      '}'
    ].join('\n');

    var CFG = {
      W: 1197, H: 1850,
      face:  { cx: 435, cy: 252, rx: 118, ry: 100 },
      head:  { px: 435, py: 348, maxAng: 0.125, fade0: 365, fade1: 480 },
      eyeShift: [5.0, 2.5],
      chest: { cx: 430, cy: 520, rx: 185, ry: 178, sx: 0.016, sy: 0.020 },
      lift: 2.0,
      sway:  { amp: 0.0032, period: 5.8 },
      tail:  { x0: 533, x1: 718, y0: 1120, y1: 1255, amp: 19, freq: 0.50, phase: 0.0 },
      hair:  { cx: 443, dx0: 105, dx1: 255, y0: 415, y1: 505, y2: 705, y3: 815, amp: 5.0, freq: 0.30 },
      ahoge: { x0: 225, x1: 255, x2: 345, x3: 375, y0: 4, y1: 24, y2: 100, y3: 132, amp: 7, freq: 0.55 },
      bounceAmp: 24,
      lines: ['咕噜～主人今天也要加油呀。', '尾巴可以借你抱一下哦。', '海风…有点想游泳了呢。', '要喝一杯海盐气泡水吗？', '被、被戳到了…不过没关系。']
    };

    var gl = canvas.getContext('webgl', { alpha: true, premultipliedAlpha: true, antialias: true, depth: false, stencil: false }) ||
             canvas.getContext('experimental-webgl', { alpha: true, premultipliedAlpha: true, antialias: true, depth: false, stencil: false });
    if (!gl) {
      dock.classList.add('no-webgl');
      dock.querySelector('.fish-tip').textContent = '当前浏览器不支持 WebGL';
      return;
    }

    function compile(type, src) {
      var s = gl.createShader(type);
      gl.shaderSource(s, src); gl.compileShader(s);
      if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(s));
      return s;
    }
    var prog = gl.createProgram();
    gl.attachShader(prog, compile(gl.VERTEX_SHADER, VERT));
    gl.attachShader(prog, compile(gl.FRAGMENT_SHADER, FRAG));
    gl.linkProgram(prog);
    if (!gl.getProgramParameter(prog, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(prog));

    var aPos = gl.getAttribLocation(prog, 'aPos');
    var aUv = gl.getAttribLocation(prog, 'aUv');
    var uAr = gl.getUniformLocation(prog, 'uAr');
    var uFit = gl.getUniformLocation(prog, 'uFit');
    var uOffset = gl.getUniformLocation(prog, 'uOffset');
    var uBlinkW = gl.getUniformLocation(prog, 'uBlinkW');
    var uHappyW = gl.getUniformLocation(prog, 'uHappyW');
    var uFace = gl.getUniformLocation(prog, 'uFace');
    var uBase = gl.getUniformLocation(prog, 'uBase');
    var uBlink = gl.getUniformLocation(prog, 'uBlink');
    var uHappy = gl.getUniformLocation(prog, 'uHappy');
    gl.useProgram(prog);
    gl.uniform1i(uBase, 0); gl.uniform1i(uBlink, 1); gl.uniform1i(uHappy, 2);
    gl.uniform1f(uAr, CFG.H / CFG.W);
    gl.uniform4f(uFace, CFG.face.cx / CFG.W, CFG.face.cy / CFG.H, CFG.face.rx / CFG.W, CFG.face.ry / CFG.H);
    gl.disable(gl.BLEND);
    gl.clearColor(0, 0, 0, 0);
    gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL, false);

    /* 网格 */
    var W = CFG.W, H = CFG.H, cols = 46, rows = 70, vw = cols + 1;
    var n = vw * (rows + 1);
    var base = new Float32Array(n * 2), uv = new Float32Array(n * 2), pos = new Float32Array(n * 2);
    var wHead = new Float32Array(n), wLift = new Float32Array(n), wTail = new Float32Array(n);
    var wHair = new Float32Array(n), wAhoge = new Float32Array(n), wFace = new Float32Array(n);
    var j, i, k;
    for (j = 0; j <= rows; j++) {
      for (i = 0; i <= cols; i++) {
        k = j * vw + i;
        var x = (i / cols) * W, y = (j / rows) * H;
        base[k * 2] = x; base[k * 2 + 1] = y;
        uv[k * 2] = i / cols; uv[k * 2 + 1] = 1 - j / rows;
        wHead[k] = 1 - smooth(CFG.head.fade0, CFG.head.fade1, y);
        wLift[k] = 1 - smooth(H * 0.80, H * 0.975, y);
        wTail[k] = smooth(CFG.tail.x0, CFG.tail.x1, x) * smooth(CFG.tail.y0, CFG.tail.y1, y);
        var hw = smooth(CFG.hair.dx0, CFG.hair.dx1, Math.abs(x - CFG.hair.cx));
        wHair[k] = hw * smooth(CFG.hair.y0, CFG.hair.y1, y) * (1 - smooth(CFG.hair.y2, CFG.hair.y3, y));
        var a = CFG.ahoge;
        wAhoge[k] = smooth(a.x0, a.x1, x) * (1 - smooth(a.x2, a.x3, x)) * smooth(a.y0, a.y1, y) * (1 - smooth(a.y2, a.y3, y));
        var ex = (x - CFG.face.cx) / CFG.face.rx, ey = (y - CFG.face.cy) / CFG.face.ry;
        var q = Math.sqrt(ex * ex + ey * ey);
        wFace[k] = 1 - smooth(0.40, 1.0, q);
      }
    }
    var idx = new Uint16Array(cols * rows * 6), p = 0;
    for (j = 0; j < rows; j++) {
      for (i = 0; i < cols; i++) {
        var A = j * vw + i, B = A + 1, D = A + vw, E = D + 1;
        idx[p++] = A; idx[p++] = D; idx[p++] = B;
        idx[p++] = B; idx[p++] = D; idx[p++] = E;
      }
    }
    var count = p;
    var posBuf = gl.createBuffer();
    gl.bindBuffer(gl.ARRAY_BUFFER, posBuf);
    gl.bufferData(gl.ARRAY_BUFFER, pos, gl.DYNAMIC_DRAW);
    gl.enableVertexAttribArray(aPos);
    gl.vertexAttribPointer(aPos, 2, gl.FLOAT, false, 0, 0);
    var uvBuf = gl.createBuffer();
    gl.bindBuffer(gl.ARRAY_BUFFER, uvBuf);
    gl.bufferData(gl.ARRAY_BUFFER, uv, gl.STATIC_DRAW);
    gl.enableVertexAttribArray(aUv);
    gl.vertexAttribPointer(aUv, 2, gl.FLOAT, false, 0, 0);
    var idxBuf = gl.createBuffer();
    gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, idxBuf);
    gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, idx, gl.STATIC_DRAW);

    /* 贴图 */
    var ready = false;
    var tex = [];
    function loadImg(name) {
      return new Promise(function (res, rej) {
        var im = new Image();
        im.onload = function () { res(im); };
        im.onerror = function () { rej(new Error('load failed: ' + name)); };
        im.src = BASE + 'fish/' + name;
      });
    }
    Promise.all([loadImg('adult_base.webp'), loadImg('adult_blink.webp'), loadImg('adult_happy.webp')]).then(function (imgs) {
      tex = imgs.map(function (img, ti) {
        var t = gl.createTexture();
        gl.activeTexture(gl.TEXTURE0 + ti);
        gl.bindTexture(gl.TEXTURE_2D, t);
        gl.pixelStorei(gl.UNPACK_FLIP_Y_WEBGL, true);
        gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, img);
        gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR);
        gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.LINEAR);
        gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE);
        gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
        return t;
      });
      gl.pixelStorei(gl.UNPACK_FLIP_Y_WEBGL, false);
      for (var ti = 0; ti < 3; ti++) {
        gl.activeTexture(gl.TEXTURE0 + ti);
        gl.bindTexture(gl.TEXTURE_2D, tex[ti]);
      }
      gl.activeTexture(gl.TEXTURE0);
      ready = true;
      dock.classList.add('ready');
    }).catch(function (err) {
      console.warn('fish texture error', err);
      dock.querySelector('.fish-tip').textContent = '大肥鱼加载失败';
    });

    /* 尺寸 */
    var fit = [1, 1];
    function resize() {
      var rect = stage.getBoundingClientRect();
      if (!rect.width || !rect.height) return;
      var dpr = Math.min(2, window.devicePixelRatio || 1);
      var w = Math.max(1, Math.round(rect.width * dpr));
      var h = Math.max(1, Math.round(rect.height * dpr));
      if (canvas.width !== w || canvas.height !== h) { canvas.width = w; canvas.height = h; }
      gl.viewport(0, 0, w, h);
      var ar = CFG.H / CFG.W;
      var ia = 1 / ar, ca = w / h;
      var sx, sy;
      if (ca >= ia) { sy = 0.985; sx = sy * ia / ca; }
      else { sx = 0.985; sy = sx * ca / ia; }
      fit[0] = sx; fit[1] = sy;
    }
    resize();
    if (window.ResizeObserver) new ResizeObserver(resize).observe(stage);
    window.addEventListener('resize', resize);

    /* 交互与状态 */
    var pointer = { x: -9999, y: -9999, last: -1e9 };
    window.addEventListener('pointermove', function (e) {
      pointer.x = e.clientX; pointer.y = e.clientY; pointer.last = performance.now();
    }, { passive: true });

    var st = { gaze: true, blink: true, breath: true, tail: true };
    var gx = 0, gy = 0, blinkW = 0, blinkT = -1, nextBlink = 1.4, _dbl = false;
    var happyW = 0, happyUntil = -1, pokeT = -10, excite = 0, lineIdx = 0, clock = 0;
    function poke() {
      pokeT = clock;
      happyUntil = Math.max(happyUntil, clock + 1.7);
      excite = 1;
      nextBlink = clock + 4.5 + Math.random() * 2;
      lineIdx = (lineIdx + 1 + Math.floor(Math.random() * (CFG.lines.length - 1))) % CFG.lines.length;
      bubble.textContent = CFG.lines[lineIdx];
      bubble.classList.add('show');
      clearTimeout(bubble._t);
      bubble._t = setTimeout(function () { bubble.classList.remove('show'); }, 2600);
    }
    canvas.addEventListener('pointerdown', function (e) { e.preventDefault(); poke(); });

    var last = performance.now();
    function update(dt, t) {
      if (!ready) { last = performance.now(); return; }
      clock = t;
      var tx = 0, ty = 0;
      var nowMs = t * 1000;
      if (st.gaze && (nowMs - pointer.last) < 5000) {
        var r = canvas.getBoundingClientRect();
        var fx = r.left + r.width * 0.5, fy = r.top + r.height * 0.36;
        tx = clamp((pointer.x - fx) / (r.width * 0.74), -1, 1);
        ty = clamp((pointer.y - fy) / (r.height * 0.74), -1, 1);
      } else {
        tx = 0.38 * Math.sin(t * 0.42) + 0.16 * Math.sin(t * 0.93 + 1.1);
        ty = 0.24 * Math.sin(t * 0.31 + 1.3);
      }
      var kG = 1 - Math.exp(-dt * 7.5);
      gx = lerp(gx, tx, kG); gy = lerp(gy, ty, kG);

      if (blinkT < 0 && st.blink && t >= nextBlink && happyW < 0.5) blinkT = 0;
      var bw = 0;
      if (blinkT >= 0) {
        blinkT += dt;
        var bp = blinkT / 0.21;
        if (bp >= 1) {
          blinkT = -1;
          if (!_dbl && Math.random() < 0.22) { _dbl = true; nextBlink = t + 0.34; }
          else { _dbl = false; nextBlink = t + 2.3 + Math.random() * 3.4; }
        } else {
          bw = bp < 0.34 ? smooth(0, 0.34, bp) : (bp < 0.56 ? 1 : 1 - smooth(0.56, 1, bp));
        }
      }
      blinkW = bw;

      var wantHappy = t < happyUntil ? 1 : 0;
      happyW = lerp(happyW, wantHappy, 1 - Math.exp(-dt * 11));
      excite *= Math.exp(-dt * 1.9);
      if (excite < 0.001) excite = 0;

      var br = st.breath ? Math.sin(2 * Math.PI * t / 3.9) : 0;
      var swayA = st.breath ? CFG.sway.amp * Math.sin(2 * Math.PI * t / CFG.sway.period) : 0;
      var idleTilt = 0.022 * Math.sin(2 * Math.PI * t / 6.3);
      var headAng = (st.gaze ? gx * CFG.head.maxAng : 0) + idleTilt;
      var hop = 0, squash = 0, tc = t - pokeT;
      if (tc >= 0 && tc < 1.5) {
        hop = Math.abs(Math.sin(tc * 8.5)) * Math.exp(-tc * 3.4);
        squash = Math.sin(tc * 17) * Math.exp(-tc * 4.2);
      }
      var tailAmp = CFG.tail.amp * (st.tail ? (1 + 1.6 * excite) : 0);
      var tailPh = 2 * Math.PI * CFG.tail.freq * t + CFG.tail.phase;
      var cosH = Math.cos(headAng), sinH = Math.sin(headAng);
      var hpx = CFG.head.px, hpy = CFG.head.py;
      var cosS = Math.cos(swayA), sinS = Math.sin(swayA);
      var pivotX = W * 0.5, pivotY = H;
      var hopPx = hop * CFG.bounceAmp;
      var sq = squash * 0.045;
      var eyeX = CFG.eyeShift[0] * gx, eyeY = CFG.eyeShift[1] * gy;
      var chest = CFG.chest, brSx = chest.sx * br, brSy = chest.sy * br;
      var lift = CFG.lift * br;
      var hairAmp = CFG.hair.amp * (1 + 0.5 * excite);
      var hairPh0 = 2 * Math.PI * CFG.hair.freq * t;
      var ahogePh = 2 * Math.PI * CFG.ahoge.freq * t;

      for (var kk = 0; kk < n; kk++) {
        var x = base[kk * 2], y = base[kk * 2 + 1];
        if (br !== 0) {
          var wl = wLift[kk];
          var dxc = x - chest.cx, dyc = y - chest.cy;
          var r2 = (dxc * dxc) / (chest.rx * chest.rx) + (dyc * dyc) / (chest.ry * chest.ry);
          if (r2 < 1) {
            var wc = Math.pow(1 - r2, 1.6) * 2.2;
            x += dxc * brSx * wc; y += dyc * brSy * wc;
          }
          y -= lift * wl;
        }
        var wh = wHead[kk];
        if (wh > 0) {
          var dxh = x - hpx, dyh = y - hpy;
          x += (dxh * cosH - dyh * sinH - dxh) * wh;
          y += (dxh * sinH + dyh * cosH - dyh) * wh + gy * 3.2 * wh;
        }
        var wf = wFace[kk];
        if (wf > 0) { x += eyeX * wf; y += eyeY * wf; }
        var wt = wTail[kk];
        if (wt > 0) {
          var tp = tailPh - (x / W) * 4.2;
          x += tailAmp * wt * (Math.sin(tp) * 0.85 + 0.25 * Math.sin(2 * tp + 0.7));
        }
        var wr = wHair[kk];
        if (wr > 0) {
          var hp = hairPh0 - (y / W) * 4.6;
          x += wr * (hairAmp * Math.sin(hp) + gx * 6);
          y += wr * (hairAmp * 0.35 * Math.cos(hp));
        }
        var wa = wAhoge[kk];
        if (wa > 0) {
          x += wa * (CFG.ahoge.amp * Math.sin(ahogePh) + (st.gaze ? gx * 10 : 0));
          y += wa * CFG.ahoge.amp * 0.3 * Math.cos(ahogePh);
        }
        if (swayA !== 0) {
          var dxs = x - pivotX, dys = y - pivotY;
          x = pivotX + dxs * cosS - dys * sinS;
          y = pivotY + dxs * sinS + dys * cosS;
        }
        if (sq !== 0 || hopPx !== 0) {
          y = pivotY + (y - pivotY) * (1 - sq) - hopPx;
          x = pivotX + (x - pivotX) * (1 + sq * 0.75);
        }
        pos[kk * 2] = x / W;
        pos[kk * 2 + 1] = y / W;
      }

      gl.clear(gl.COLOR_BUFFER_BIT);
      gl.useProgram(prog);
      gl.bindBuffer(gl.ARRAY_BUFFER, posBuf);
      gl.bufferSubData(gl.ARRAY_BUFFER, 0, pos);
      gl.uniform2f(uFit, fit[0], fit[1]);
      gl.uniform2f(uOffset, 0, 0.012);
      gl.uniform1f(uBlinkW, blinkW);
      gl.uniform1f(uHappyW, happyW);
      gl.drawElements(gl.TRIANGLES, count, gl.UNSIGNED_SHORT, 0);
    }

    function frame(now) {
      var dt = Math.min(0.05, Math.max(0.001, (now - last) / 1000));
      last = now;
      update(dt, now / 1000);
      requestAnimationFrame(frame);
    }
    requestAnimationFrame(frame);
  }

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', boot);
  else boot();
})();