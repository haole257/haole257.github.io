/* ============================================================
   站内 SPA 路由：切换页面时不重新加载整页，音乐/背景/雪花/动态线条持续运行
   ============================================================ */
(function () {
  'use strict';
  var navigating = false;

  function ensureExtras() {
    var box = document.getElementById('spaExtras');
    if (!box) {
      box = document.createElement('div');
      box.id = 'spaExtras';
      var anchor = document.getElementById('musicToggle') || document.getElementById('backTop') || document.body.lastChild;
      if (anchor && anchor.parentNode) anchor.parentNode.insertBefore(box, anchor);
      else document.body.appendChild(box);
    }
    return box;
  }

  function runInlineScripts(doc) {
    var scripts = doc.querySelectorAll('script:not([src])');
    if (!scripts.length) return;
    var captured = [];
    var origAdd = EventTarget.prototype.addEventListener;
    EventTarget.prototype.addEventListener = function (type, fn, opts) {
      if (type === 'DOMContentLoaded' && (this === document || this === window)) {
        captured.push(fn);
        return;
      }
      return origAdd.call(this, type, fn, opts);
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
    }
    captured.forEach(function (fn) {
      try { fn.call(document, { type: 'DOMContentLoaded', target: document }); }
      catch (e) { console.error('SPA page init error', e); }
    });
  }

  function swapPage(html, url, push) {
    var doc = new DOMParser().parseFromString(html, 'text/html');
    var fWrap = doc.querySelector('.wrap');
    if (!fWrap) { window.location.href = url; return; }
    var curWrap = document.querySelector('.wrap');
    if (!curWrap) { window.location.href = url; return; }
    var nav = curWrap.querySelector('.nav');
    var footer = curWrap.querySelector('.footer');
    if (!nav || !footer) { window.location.href = url; return; }

    // 1) 移除当前页面内容，保留导航、页脚、背景、音乐播放器
    Array.prototype.slice.call(curWrap.children).forEach(function (child) {
      if (child !== nav && child !== footer) child.parentNode.removeChild(child);
    });
    var extras = ensureExtras();
    extras.innerHTML = '';

    // 2) 插入新页面内容（保留 nav/footer 外壳）
    Array.prototype.slice.call(fWrap.children).forEach(function (child) {
      if (child.classList && (child.classList.contains('nav') || child.classList.contains('footer'))) return;
      var clone = document.importNode(child, true);
      if (clone.id === 'splash') {
        clone.classList.add('hide');
        clone.style.display = 'none';
      }
      curWrap.insertBefore(clone, footer);
    });

    // 3) 页面级浮层（发表文章弹窗、复制提示、阅读进度条等）
    ['#articleModal', '#shareToast', '#readProgress'].forEach(function (sel) {
      var el = doc.querySelector(sel);
      if (el) extras.appendChild(document.importNode(el, true));
    });

    // 4) 更新导航高亮与 body data-page
    var targetFile = new URL(url, location.href).pathname.split('/').pop() || 'index.html';
    var activeHref = targetFile === 'article.html' ? 'posts.html' : targetFile;
    nav.querySelectorAll('.nav-links a').forEach(function (a) {
      a.classList.toggle('active', a.getAttribute('href') === activeHref);
    });
    document.body.dataset.page = doc.body ? (doc.body.dataset.page || '') : '';

    // 5) 先更新地址栏，保证页面脚本读取 location.search（例如 article.html?id=22）拿到新参数
    var u = new URL(url, location.href);
    if (push) history.pushState({ spa: 1 }, '', u.href);
    window.__spaLastUrl = u.href;

    // 6) 更新标题（同时更新标题恶搞模块的 baseTitle）
    var newTitle = doc.title || '';
    if (window.__setBaseTitle) window.__setBaseTitle(newTitle);
    else document.title = newTitle;

    // 7) 执行目标页面内联脚本
    runInlineScripts(doc);
    // 页面脚本可能改了标题（如文章页用文章标题覆盖），同步给标题恶搞模块
    if (document.title && window.__setBaseTitle) window.__setBaseTitle(document.title);

    // 8) 滚动到顶部/锚点
    if (u.hash) {
      var anchor = document.querySelector(u.hash);
      if (anchor) anchor.scrollIntoView();
      else window.scrollTo(0, 0);
    } else {
      window.scrollTo(0, 0);
    }

    // 8) 延迟重新跑一遍彩虹字扫描（捕获动态渲染出来的内容）
    if (window.__applyRainbow) {
      setTimeout(window.__applyRainbow, 60);
      setTimeout(window.__applyRainbow, 500);
    }
    // 9) 关闭可能残留的移动端/桌面弹层状态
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
      .then(function (html) {
        swapPage(html, url, push);
      })
      .catch(function () {
        window.location.href = url;
      })
      .then(function () { navigating = false; });
  }

  function boot() {
    ensureExtras();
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
      e.preventDefault();
      navigate(u.href, true);
    });

    window.addEventListener('popstate', function () {
      navigate(location.href, false);
    });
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