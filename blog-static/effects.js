/* ============================================================
   烧冻鸡翅的小站 · 音乐播放器
   （背景线条 / 雪花 / 飘字 / 彩虹字 / 标题恶搞 / 弹幕已移除）
   ============================================================ */
(function () {
  'use strict';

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
      if (playBtn) playBtn.textContent = playing ? '⏸' : '▶';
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
        if (p && p.catch) p.catch(function () { pendingAuto = true; setPlayingUI(); });
        else disarm();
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
      if (durEl) durEl.textContent = fmt(audio.duration);
      if (savedPos > 0 && savedPos < audio.duration - 1) {
        try { audio.currentTime = savedPos; } catch (e) {}
      }
      savedPos = 0;
    });
    audio.addEventListener('timeupdate', function () {
      if (fill && audio.duration) fill.style.width = ((audio.currentTime / audio.duration) * 100).toFixed(2) + '%';
      if (curEl) curEl.textContent = fmt(audio.currentTime);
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
    audio.addEventListener('error', function () { if (durEl) durEl.textContent = '加载失败'; });

    if (playBtn) playBtn.addEventListener('click', function () {
      if (audio.paused) {
        clearStopFlag();
        pendingAuto = false;
        var p = audio.play();
        if (p && p.catch) p.catch(function () { pendingAuto = true; setPlayingUI(); });
      } else {
        audio.pause();
      }
    });
    if (stopBtn) stopBtn.addEventListener('click', function () {
      setStopFlag();
      pendingAuto = false;
      audio.pause();
      audio.currentTime = 0;
      try { sessionStorage.setItem(POS_KEY, '0'); } catch (e) {}
      if (fill) fill.style.width = '0%';
      if (curEl) curEl.textContent = '0:00';
      setPlayingUI();
    });
    if (backBtn) backBtn.addEventListener('click', function () {
      clearStopFlag();
      audio.currentTime = 0;
      pendingAuto = false;
      var p = audio.play();
      if (p && p.catch) p.catch(function () { pendingAuto = true; setPlayingUI(); });
    });
    if (vol) vol.addEventListener('input', function () { audio.volume = parseFloat(vol.value); });
    if (bar) bar.addEventListener('click', function (e) {
      var r = bar.getBoundingClientRect();
      if (!audio.duration) return;
      audio.currentTime = Math.max(0, Math.min(1, (e.clientX - r.left) / r.width)) * audio.duration;
    });

    // 只负责开合面板，不会暂停音乐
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
    if (!manualStopped) tryAutoPlay();
  }

  function boot() {
    try { initMusicPlayer(); } catch (e) { console.error('initMusicPlayer', e); }
  }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', boot);
  else boot();
})();