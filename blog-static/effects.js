/* ============================================================
   烧冻鸡翅的小站 · 特效合集
   1) 动态线条背景 (canvas-nest)
   2) 雪花飘落（第二种：Canvas 飘雪 + 风向摆动）
   3) 鼠标点击彩色文字
   4) 彩色滚动渐变字体
   5) 浏览器标题恶搞
   6) 自定义音乐播放器（Wonderful U - AGA）
   ============================================================ */
(function () {
  'use strict';

  var dark = function () { return document.documentElement.classList.contains('dark'); };

  /* ---------- 1. 动态线条背景 ---------- */
  function initLines() {
    var canvas = document.createElement('canvas');
    canvas.id = 'lineBg';
    canvas.style.cssText = 'position:fixed;inset:0;width:100%;height:100%;z-index:0;pointer-events:none;opacity:.8';
    var anchor = document.querySelector('.wrap');
    if (anchor && anchor.parentNode) anchor.parentNode.insertBefore(canvas, anchor);
    else document.body.insertBefore(canvas, document.body.firstChild);

    var ctx = canvas.getContext('2d');
    var W = 0, H = 0, DPR = Math.min(window.devicePixelRatio || 1, 2);
    var points = [];
    var mouse = { x: -9999, y: -9999 };
    var LINK = 135;

    function resize() {
      W = window.innerWidth; H = window.innerHeight;
      canvas.width = W * DPR; canvas.height = H * DPR;
      ctx.setTransform(DPR, 0, 0, DPR, 0, 0);
      var count = Math.max(42, Math.min(105, Math.floor((W * H) / 16500)));
      points = [];
      for (var i = 0; i < count; i++) {
        points.push({
          x: Math.random() * W, y: Math.random() * H,
          vx: (Math.random() - 0.5) * 0.45, vy: (Math.random() - 0.5) * 0.45,
          r: Math.random() * 1.6 + 0.6
        });
      }
    }
    resize();
    window.addEventListener('resize', resize);
    window.addEventListener('mousemove', function (e) { mouse.x = e.clientX; mouse.y = e.clientY; });
    window.addEventListener('mouseout', function () { mouse.x = -9999; mouse.y = -9999; });

    function frame() {
      ctx.clearRect(0, 0, W, H);
      var isDark = dark();
      var dot = isDark ? 'rgba(192,132,252,0.9)' : 'rgba(124,58,237,0.75)';
      var lineR = isDark ? 167 : 124;
      var lineG = isDark ? 139 : 58;
      var lineB = isDark ? 250 : 237;
      for (var i = 0; i < points.length; i++) {
        var p = points[i];
        p.x += p.vx; p.y += p.vy;
        if (p.x < -20) p.x = W + 20; if (p.x > W + 20) p.x = -20;
        if (p.y < -20) p.y = H + 20; if (p.y > H + 20) p.y = -20;
        // 鼠标轻微吸引
        var mdx = mouse.x - p.x, mdy = mouse.y - p.y;
        var md = Math.sqrt(mdx * mdx + mdy * mdy);
        if (md < 160 && md > 1) { p.x += mdx / md * 0.25; p.y += mdy / md * 0.25; }
      }
      for (var a = 0; a < points.length; a++) {
        for (var b = a + 1; b < points.length; b++) {
          var dx = points[a].x - points[b].x, dy = points[a].y - points[b].y;
          var d = Math.sqrt(dx * dx + dy * dy);
          if (d < LINK) {
            var alpha = (1 - d / LINK) * (isDark ? 0.42 : 0.28);
            ctx.strokeStyle = 'rgba(' + lineR + ',' + lineG + ',' + lineB + ',' + alpha.toFixed(3) + ')';
            ctx.lineWidth = 0.8;
            ctx.beginPath(); ctx.moveTo(points[a].x, points[a].y); ctx.lineTo(points[b].x, points[b].y); ctx.stroke();
          }
        }
        // 与鼠标连线
        var mdx2 = points[a].x - mouse.x, mdy2 = points[a].y - mouse.y;
        var md2 = Math.sqrt(mdx2 * mdx2 + mdy2 * mdy2);
        if (md2 < 170) {
          ctx.strokeStyle = 'rgba(' + lineR + ',' + lineG + ',' + lineB + ',' + ((1 - md2 / 170) * 0.45).toFixed(3) + ')';
          ctx.lineWidth = 0.9;
          ctx.beginPath(); ctx.moveTo(points[a].x, points[a].y); ctx.lineTo(mouse.x, mouse.y); ctx.stroke();
        }
        ctx.fillStyle = dot;
        ctx.beginPath(); ctx.arc(points[a].x, points[a].y, points[a].r, 0, Math.PI * 2); ctx.fill();
      }
      requestAnimationFrame(frame);
    }
    frame();
  }

  /* ---------- 2. 雪花飘落（第二种） ---------- */
  function initSnow() {
    var canvas = document.createElement('canvas');
    canvas.id = 'snowCanvas';
    canvas.style.cssText = 'position:fixed;inset:0;width:100%;height:100%;z-index:30;pointer-events:none';
    document.body.appendChild(canvas);
    var ctx = canvas.getContext('2d');
    var W = 0, H = 0, DPR = Math.min(window.devicePixelRatio || 1, 2);
    var flakes = [];
    var wind = 0.25, windTarget = 0.25;

    function makeFlake(init) {
      var depth = Math.random();
      return {
        x: Math.random() * W,
        y: init ? Math.random() * H : -12,
        r: 1 + depth * 3.4,
        depth: depth,
        speed: 0.35 + depth * 1.15,
        sway: Math.random() * Math.PI * 2,
        swaySpeed: 0.008 + Math.random() * 0.018,
        swing: 0.25 + Math.random() * 0.85,
        alpha: 0.35 + depth * 0.55,
        rot: Math.random() * Math.PI,
        rotSpeed: (Math.random() - 0.5) * 0.02
      };
    }
    function resize() {
      W = window.innerWidth; H = window.innerHeight;
      canvas.width = W * DPR; canvas.height = H * DPR;
      ctx.setTransform(DPR, 0, 0, DPR, 0, 0);
      var count = Math.max(45, Math.min(110, Math.floor((W * H) / 12500)));
      flakes = [];
      for (var i = 0; i < count; i++) flakes.push(makeFlake(true));
    }
    resize();
    window.addEventListener('resize', resize);

    function drawFlake(f, x, y) {
      ctx.save();
      ctx.translate(x, y);
      ctx.rotate(f.rot);
      ctx.fillStyle = 'rgba(255,255,255,' + f.alpha.toFixed(2) + ')';
      ctx.shadowColor = 'rgba(200,225,255,0.85)';
      ctx.shadowBlur = f.depth > 0.6 ? 7 : 3;
      if (f.r > 2.9) {
        // 大雪花：六角星形
        ctx.strokeStyle = 'rgba(255,255,255,' + f.alpha.toFixed(2) + ')';
        ctx.lineWidth = 1;
        for (var k = 0; k < 3; k++) {
          var ang = (Math.PI / 3) * k;
          ctx.beginPath();
          ctx.moveTo(-f.r * Math.cos(ang), -f.r * Math.sin(ang));
          ctx.lineTo(f.r * Math.cos(ang), f.r * Math.sin(ang));
          ctx.stroke();
        }
        for (var j = 0; j < 6; j++) {
          var a2 = (Math.PI / 3) * j;
          var ex = f.r * Math.cos(a2), ey = f.r * Math.sin(a2);
          ctx.beginPath(); ctx.moveTo(ex, ey);
          ctx.lineTo(ex * 0.62 + f.r * 0.34 * Math.cos(a2 + 1.0), ey * 0.62 + f.r * 0.34 * Math.sin(a2 + 1.0));
          ctx.stroke();
        }
      } else {
        ctx.beginPath(); ctx.arc(0, 0, f.r, 0, Math.PI * 2); ctx.fill();
      }
      ctx.restore();
    }

    var last = 0;
    function frame(ts) {
      var dt = Math.min(32, ts - last || 16); last = ts;
      // 风向缓慢变化
      if (Math.random() < 0.005) windTarget = (Math.random() - 0.5) * 1.5;
      wind += (windTarget - wind) * 0.01;
      ctx.clearRect(0, 0, W, H);
      for (var i = 0; i < flakes.length; i++) {
        var f = flakes[i];
        f.sway += f.swaySpeed * dt;
        f.rot += f.rotSpeed * dt;
        f.y += f.speed * dt * 0.055;
        var dx = (wind * f.depth + Math.sin(f.sway) * f.swing) * dt * 0.05;
        f.x += dx;
        if (f.y > H + 15) { f.y = -15; f.x = Math.random() * (W + 120) - 60; }
        if (f.x < -25) f.x = W + 20;
        if (f.x > W + 25) f.x = -20;
        drawFlake(f, f.x, f.y);
      }
      requestAnimationFrame(frame);
    }
    frame(0);
  }

  /* ---------- 3. 鼠标点击彩色文字 ---------- */
  function initClickText() {
    var phrases = ['烧冻鸡翅 🍗', 'Wonderful U ♪', '✨ 抓到一颗星星', '鸡翅要趁热吃！', '❄️ 下雪啦', '代码无 Bug ✨', '今天也要开心~', '🎵 单曲循环中', '点我干嘛？🍗', '好运正在加载…'];
    var colors = ['#f472b6', '#c084fc', '#67e8f9', '#fbbf24', '#86efac', '#fb7185', '#a78bfa'];
    document.addEventListener('click', function (e) {
      var tag = (e.target && e.target.tagName || '').toLowerCase();
      if (tag === 'input' || tag === 'textarea' || tag === 'select' || tag === 'option') return;
      var el = document.createElement('span');
      el.className = 'click-float-text';
      el.textContent = phrases[Math.floor(Math.random() * phrases.length)];
      var color = colors[Math.floor(Math.random() * colors.length)];
      var rot = (Math.random() - 0.5) * 26;
      var drift = (Math.random() - 0.5) * 90;
      el.style.cssText = 'left:' + e.clientX + 'px;top:' + e.clientY + 'px;color:' + color + ';text-shadow:0 0 14px ' + color + 'aa,0 2px 6px rgba(0,0,0,.35);--rot:' + rot + 'deg;--drift:' + drift + 'px';
      document.body.appendChild(el);
      setTimeout(function () { if (el.parentNode) el.parentNode.removeChild(el); }, 1450);
    });
  }

  /* ---------- 4. 彩色滚动变换字体 ---------- */
  function initRainbowText() {
    // 自动把页面中出现的「烧冻鸡翅」包上彩色滚动渐变
    if (!document.body) return;
    var skip = { SCRIPT: 1, STYLE: 1, TEXTAREA: 1, INPUT: 1, OPTION: 1, TITLE: 1, SVG: 1 };
    function walk(node) {
      if (!node) return;
      if (node.nodeType === 1) {
        if (skip[node.tagName]) return;
        if (node.classList && (node.classList.contains('rainbow-text') || node.classList.contains('click-float-text'))) return;
        for (var i = node.childNodes.length - 1; i >= 0; i--) walk(node.childNodes[i]);
      } else if (node.nodeType === 3) {
        var text = node.nodeValue;
        var idx = text.indexOf('烧冻鸡翅');
        if (idx === -1) return;
        var frag = document.createDocumentFragment();
        var rest = text;
        while (rest.length) {
          var pos = rest.indexOf('烧冻鸡翅');
          if (pos === -1) { frag.appendChild(document.createTextNode(rest)); break; }
          if (pos > 0) frag.appendChild(document.createTextNode(rest.slice(0, pos)));
          var span = document.createElement('span');
          span.className = 'rainbow-text';
          span.textContent = '烧冻鸡翅';
          frag.appendChild(span);
          rest = rest.slice(pos + 4);
        }
        if (node.parentNode) node.parentNode.replaceChild(frag, node);
      }
    }
    walk(document.body);
  }
  window.__applyRainbow = initRainbowText;

  /* ---------- 5. 浏览器标题恶搞 ---------- */
  function initTitlePrank() {
    var baseTitle = document.title;
    window.__setBaseTitle = function (t) { baseTitle = t || ''; if (!document.hidden) document.title = baseTitle; };
    var hiddenMsgs = [
      '🍗 别走呀，鸡翅要凉了！',
      '👀 你去哪了？快回来看看',
      '♪ Wonderful U 还在播放中…',
      '✨ 你的博客在等你回来',
      '😴 挂机中…偷偷摸鱼？'
    ];
    var visibleMsgs = [
      '🍗 烧冻鸡翅的小站',
      '✨ 今天也要开心呀',
      '🎵 单曲循环 Wonderful U',
      '🔥 鸡翅正在加热中…'
    ];
    var hiddenTimer = null, visibleTimer = null, flashTimer = null;
    function startHidden() {
      var i = 0;
      if (hiddenTimer) clearInterval(hiddenTimer);
      document.title = hiddenMsgs[0];
      hiddenTimer = setInterval(function () {
        i = (i + 1) % hiddenMsgs.length;
        document.title = hiddenMsgs[i];
      }, 2200);
    }
    function stopHidden() {
      if (hiddenTimer) { clearInterval(hiddenTimer); hiddenTimer = null; }
      document.title = baseTitle;
    }
    document.addEventListener('visibilitychange', function () {
      if (document.hidden) {
        if (visibleTimer) { clearInterval(visibleTimer); visibleTimer = null; }
        startHidden();
      } else {
        stopHidden();
        document.title = '🎉 欢迎回来，鸡翅还热乎着！';
        setTimeout(function () { document.title = baseTitle; }, 2600);
        startVisible();
      }
    });
    function startVisible() {
      if (visibleTimer) return;
      visibleTimer = setInterval(function () {
        if (document.hidden) return;
        var msg = visibleMsgs[Math.floor(Math.random() * visibleMsgs.length)];
        document.title = msg;
        if (flashTimer) clearTimeout(flashTimer);
        flashTimer = setTimeout(function () { if (!document.hidden) document.title = baseTitle; }, 2000);
      }, 9000);
    }
    startVisible();
  }

  /* ---------- 6. 自定义音乐播放器 ---------- */
  function initMusicPlayer() {
    var panel = document.getElementById('musicPanel');
    var toggle = document.getElementById('musicToggle');
    if (!panel) return;
    panel.innerHTML = '' +
      '<div class="mp-card">' +
      '  <div class="mp-disc" id="mpDisc"><div class="mp-disc-inner">🎵</div></div>' +
      '  <div class="mp-title">Wonderful U</div>' +
      '  <div class="mp-artist">AGA · Demo Version</div>' +
      '  <div class="mp-bar" id="mpBar"><div class="mp-fill" id="mpFill"></div></div>' +
      '  <div class="mp-time"><span id="mpCur">0:00</span><span id="mpDur">0:00</span></div>' +
      '  <div class="mp-ctrl">' +
      '    <button class="mp-btn mp-side" id="mpBack" title="从头播放">⏮</button>' +
      '    <button class="mp-btn mp-main" id="mpPlay" title="播放/暂停">▶</button>' +
      '    <button class="mp-btn mp-stop" id="mpStop" title="停止播放">⏹</button>' +
      '  </div>' +
      '  <div class="mp-hint" id="mpHint">点击页面任意位置开始播放</div>' +
      '  <div class="mp-vol"><span>🔊</span><input id="mpVol" type="range" min="0" max="1" step="0.01" value="0.7"></div>' +
      '</div>' +
      '<audio id="bgm" src="audio/wonderful-u.mp3" preload="auto" loop></audio>';

    var audio = document.getElementById('bgm');
    var playBtn = document.getElementById('mpPlay');
    var stopBtn = document.getElementById('mpStop');
    var fill = document.getElementById('mpFill');
    var bar = document.getElementById('mpBar');
    var curEl = document.getElementById('mpCur');
    var durEl = document.getElementById('mpDur');
    var vol = document.getElementById('mpVol');
    var disc = document.getElementById('mpDisc');
    var backBtn = document.getElementById('mpBack');
    var hint = document.getElementById('mpHint');

    var STOP_KEY = 'sdjz_bgm_stopped';
    var POS_KEY = 'sdjz_bgm_pos';
    var savedPos = 0;
    try { savedPos = parseFloat(sessionStorage.getItem(POS_KEY) || '0') || 0; } catch (e) {}
    var manualStopped = false;
    try { manualStopped = sessionStorage.getItem(STOP_KEY) === '1'; } catch (e) {}
    var pendingAuto = false;

    function fmt(t) {
      if (!isFinite(t) || t < 0) t = 0;
      var m = Math.floor(t / 60), s = Math.floor(t % 60);
      return m + ':' + (s < 10 ? '0' : '') + s;
    }
    function setPlayingUI() {
      var playing = !audio.paused && !audio.ended;
      playBtn.textContent = playing ? '⏸' : '▶';
      if (disc) disc.classList.toggle('spinning', playing);
      if (toggle) toggle.classList.toggle('playing', playing);
      if (hint) hint.style.display = (pendingAuto && audio.paused && !manualStopped) ? 'block' : 'none';
    }
    function clearStopFlag() {
      manualStopped = false;
      try { sessionStorage.removeItem(STOP_KEY); } catch (e) {}
    }
    function setStopFlag() {
      manualStopped = true;
      try { sessionStorage.setItem(STOP_KEY, '1'); } catch (e) {}
    }

    function armGestureStart() {
      var events = ['pointerdown', 'click', 'touchstart', 'keydown'];
      function onGesture() {
        if (manualStopped) { disarm(); return; }
        if (!audio.paused) { disarm(); return; }
        pendingAuto = false;
        var p = audio.play();
        if (p && p.catch) {
          p.catch(function () { pendingAuto = true; setPlayingUI(); });
        } else {
          disarm();
        }
        setPlayingUI();
      }
      function disarm() {
        events.forEach(function (ev) { document.removeEventListener(ev, onGesture, true); });
      }
      events.forEach(function (ev) { document.addEventListener(ev, onGesture, true); });
    }

    function tryAutoPlay() {
      if (manualStopped) return;
      pendingAuto = false;
      var p = audio.play();
      if (p && p.catch) {
        p.catch(function () {
          if (manualStopped) return;
          pendingAuto = true;
          setPlayingUI();
          armGestureStart();
        });
      }
    }

    audio.volume = 0.7;
    audio.loop = true;
    var lastPosSave = 0;
    audio.addEventListener('loadedmetadata', function () {
      durEl.textContent = fmt(audio.duration);
      if (savedPos > 0 && savedPos < audio.duration - 1) {
        try { audio.currentTime = savedPos; } catch (e) {}
      }
      savedPos = 0;
    });
    audio.addEventListener('timeupdate', function () {
      if (audio.duration) fill.style.width = ((audio.currentTime / audio.duration) * 100).toFixed(2) + '%';
      curEl.textContent = fmt(audio.currentTime);
      var now = Date.now();
      if (now - lastPosSave > 900) {
        lastPosSave = now;
        try { sessionStorage.setItem(POS_KEY, audio.currentTime.toFixed(2)); } catch (e) {}
      }
    });
    function savePosition() {
      try { sessionStorage.setItem(POS_KEY, audio.currentTime.toFixed(2)); } catch (e) {}
    }
    window.addEventListener('pagehide', savePosition);
    window.addEventListener('beforeunload', savePosition);
    audio.addEventListener('play', function () { pendingAuto = false; setPlayingUI(); });
    audio.addEventListener('pause', setPlayingUI);
    audio.addEventListener('ended', setPlayingUI);
    audio.addEventListener('error', function () { durEl.textContent = '加载失败'; });

    playBtn.addEventListener('click', function () {
      if (audio.paused) {
        clearStopFlag();
        pendingAuto = false;
        var p = audio.play();
        if (p && p.catch) p.catch(function () { pendingAuto = true; setPlayingUI(); });
      } else {
        audio.pause();
      }
    });
    stopBtn.addEventListener('click', function () {
      setStopFlag();
      pendingAuto = false;
      audio.pause();
      audio.currentTime = 0;
      try { sessionStorage.setItem(POS_KEY, '0'); } catch (e) {}
      fill.style.width = '0%';
      curEl.textContent = '0:00';
      setPlayingUI();
    });
    backBtn.addEventListener('click', function () {
      clearStopFlag();
      audio.currentTime = 0;
      pendingAuto = false;
      var p = audio.play();
      if (p && p.catch) p.catch(function () { pendingAuto = true; setPlayingUI(); });
    });
    vol.addEventListener('input', function () { audio.volume = parseFloat(vol.value); });
    bar.addEventListener('click', function (e) {
      var r = bar.getBoundingClientRect();
      if (!audio.duration) return;
      audio.currentTime = Math.max(0, Math.min(1, (e.clientX - r.left) / r.width)) * audio.duration;
    });

    // 覆盖模板原 toggleMusic：只负责开合面板，不会暂停音乐
    window.toggleMusic = function () {
      var open = !panel.classList.contains('open');
      panel.classList.toggle('open', open);
      if (open && !manualStopped && audio.paused) {
        pendingAuto = false;
        var p = audio.play();
        if (p && p.catch) p.catch(function () {
          if (manualStopped) return;
          pendingAuto = true;
          setPlayingUI();
          armGestureStart();
        });
      }
      setPlayingUI();
    };
    if (toggle) {
      toggle.onclick = function (e) { e.preventDefault(); window.toggleMusic(); };
    }

    setPlayingUI();
    // 一进页面就尝试自动播放；若被浏览器拦截，用户第一次点击/触摸/按键任意位置立即开播
    if (!manualStopped) tryAutoPlay();
  }
  function boot() {
    try { initLines(); } catch (e) { console.error('initLines', e); }
    try { initSnow(); } catch (e) { console.error('initSnow', e); }
    try { initClickText(); } catch (e) { console.error('initClickText', e); }
    try { initRainbowText(); } catch (e) { console.error('initRainbowText', e); }
    setTimeout(function () { try { initRainbowText(); } catch (e) {} }, 700);
    setTimeout(function () { try { initRainbowText(); } catch (e) {} }, 1800);
    try { initTitlePrank(); } catch (e) { console.error('initTitlePrank', e); }
    try { initMusicPlayer(); } catch (e) { console.error('initMusicPlayer', e); }
  }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', boot);
  else boot();
})();