/* ============================================================
   站内 SPA 路由：只替换星夜导航壳里的 .wrap 内容，
   画布、星夜挂件、音乐播放器保持不重新加载。
   ============================================================ */
(function () {
  'use strict';
  var navigating = false;
  var activeIntervals = [];
  var activeListeners = [];

  // 初始页面（非 SPA 换页进入）创建的内联定时器也要纳入清理范围，
  // 否则从首页切走后 updateClock 仍会每 30 秒找已不存在的 #liveClock。
  var nativeSetInterval = window.setInterval;
  window.setInterval = function (fn, delay) {
    var id = nativeSetInterval.call(window, fn, delay);
    activeIntervals.push(id);
    return id;
  };

  // 清理上一页内联脚本留下的定时器和 window/document 监听，避免切页后继续运行
  function cleanupPageRuntime() {
    activeIntervals.forEach(function (id) { try { clearInterval(id); } catch (e) {} });
    activeIntervals = [];
    activeListeners.forEach(function (l) {
      try { l.target.removeEventListener(l.type, l.fn, l.opts); } catch (e) {}
    });
    activeListeners = [];
  }

  function runInlineScripts(doc) {
    var scripts = doc.querySelectorAll('script:not([src])');
    if (!scripts.length) return;
    var captured = [];
    var addedListeners = [];
    var addedIntervals = [];
    var origAdd = EventTarget.prototype.addEventListener;
    var origSetInterval = window.setInterval;
    EventTarget.prototype.addEventListener = function (type, fn, opts) {
      if (type === 'DOMContentLoaded' && (this === document || this === window)) {
        captured.push(fn);
        return;
      }
      if (this === window || this === document) {
        addedListeners.push({ target: this, type: type, fn: fn, opts: opts });
      }
      return origAdd.call(this, type, fn, opts);
    };
    window.setInterval = function (fn, delay) {
      var id = origSetInterval.call(window, fn, delay);
      addedIntervals.push(id);
      return id;
    };
    try {
      scripts.forEach(function (sc) {
        var code = sc.textContent || '';
        if (!code.trim()) return;
        var s = document.createElement('script');
        s.textContent = code;
        document.body.appendChild(s);
        s.parentNode.removeChild(s);
      });
    } catch (e) {
      console.error('SPA inline script error', e);
    } finally {
      EventTarget.prototype.addEventListener = origAdd;
      window.setInterval = origSetInterval;
    }
    activeIntervals = addedIntervals;
    activeListeners = addedListeners;
    captured.forEach(function (fn) {
      try { fn.call(document, { type: 'DOMContentLoaded', target: document }); }
      catch (e) { console.error('SPA page init error', e); }
    });
  }

  function swapPage(html, url, push) {
    var doc = new DOMParser().parseFromString(html, 'text/html');
    var newWrap = doc.querySelector('.wrap');
    var curWrap = document.querySelector('.starry-frame .wrap');
    if (!newWrap || !curWrap) { window.location.href = url; return; }

    // 0) 清理上一页内联脚本的定时器/全局监听
    cleanupPageRuntime();

    // 1) 只替换页面内容区（保留星夜外壳 / 侧栏 / 音乐播放器 / 画布）
    curWrap.innerHTML = newWrap.innerHTML;

    // 2) 更新 body data-page 与页面标题
    document.body.dataset.page = doc.body ? (doc.body.dataset.page || 'home') : 'home';
    var u = new URL(url, location.href);
    if (push) history.pushState({ spa: 1 }, '', u.href);
    window.__spaLastUrl = u.href;

    var newTitle = doc.title || document.title;
    document.title = newTitle;

    // 3) 执行目标页面内联脚本（页面脚本可以读取新的 location.search）
    runInlineScripts(doc);
    if (window.__setBaseTitle) window.__setBaseTitle(document.title);

    // 4) 通知星夜导航更新高亮、页码与滚动位置
    if (window.StarryUI && window.StarryUI.onNavigate) window.StarryUI.onNavigate();
    else {
      var sc = document.getElementById('starryScroll');
      if (sc) sc.scrollTop = 0;
    }

    // 5) 处理锚点
    if (u.hash) {
      var anchor = document.querySelector(u.hash);
      if (anchor && anchor.scrollIntoView) anchor.scrollIntoView();
    }

    document.documentElement.classList.remove('modal-open');
  }

  function navigate(url, push) {
    if (navigating) return;
    navigating = true;
    fetch(url, { headers: { 'X-Requested-With': 'spa' }, credentials: 'same-origin' })
      .then(function (res) {
        if (!res.ok) throw new Error('HTTP ' + res.status);
        return res.text();
      })
      .then(function (html) { swapPage(html, url, push); })
      .catch(function () { window.location.href = url; })
      .then(function () { navigating = false; });
  }

  function boot() {
    try { history.replaceState({ spa: 1 }, '', location.href); } catch (e) {}

    document.addEventListener('click', function (e) {
      if (e.defaultPrevented || e.button !== 0 || e.metaKey || e.ctrlKey || e.shiftKey || e.altKey) return;
      var a = e.target && e.target.closest ? e.target.closest('a[href]') : null;
      if (!a) return;
      if (a.target === '_blank' || a.hasAttribute('download')) return;
      var href = a.getAttribute('href');
      if (!href || href.charAt(0) === '#' || /^(mailto:|tel:|javascript:)/i.test(href)) return;
      var u;
      try { u = new URL(href, location.href); } catch (err) { return; }
      if (u.origin !== location.origin) return;
      if (!/\.html$/i.test(u.pathname)) return;
      // 外链或已指定新窗口的链接不拦截
      e.preventDefault();
      navigate(u.href, true);
    });

    window.addEventListener('popstate', function () { navigate(location.href, false); });
    window.__spaLastUrl = location.href;
    var _origPush = history.pushState.bind(history);
    history.pushState = function (state, title, url) {
      _origPush(state, title, url);
      window.__spaLastUrl = location.href;
    };
  }

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', boot);
  else boot();
})();