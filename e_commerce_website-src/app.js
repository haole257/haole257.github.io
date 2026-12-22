/* 极客选品 · 前端（前后端分离版）
 * 商品、账号、购物车全部来自 C 后端 API；浏览器只保存登录 token 与优惠券状态。
 */

(function () {
  'use strict';

  const $ = (sel) => document.querySelector(sel);
  const $$ = (sel) => Array.from(document.querySelectorAll(sel));
  const money = (n) => '¥' + Number(n).toLocaleString('zh-CN');
  const API_BASE = String((window.ECOM_CONFIG && window.ECOM_CONFIG.apiBaseUrl) || 'http://127.0.0.1:8080').replace(/\/+$/, '');
  const TOKEN_KEY = 'geekselect_token_v1';
  const SESSION_KEY = 'geekselect_session_v1';
  const COUPON_KEY = 'geekselect_coupons_v1';

  let products = [];
  let cart = { items: [], total: 0, count: 0 };
  let currentCategory = 'all';
  let currentQuery = '';

  /* ---------------------- 基础工具 ---------------------- */
  let toastTimer;
  function toast(message) {
    const el = $('#toast');
    el.textContent = message;
    el.classList.add('show');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => el.classList.remove('show'), 2800);
  }

  function localRead(key, fallback) {
    try { const raw = localStorage.getItem(key); return raw ? JSON.parse(raw) : fallback; }
    catch (e) { return fallback; }
  }
  function localWrite(key, value) {
    try { localStorage.setItem(key, JSON.stringify(value)); } catch (e) { /* noop */ }
  }
  function getToken() { try { return localStorage.getItem(TOKEN_KEY) || ''; } catch (e) { return ''; } }
  function getSession() { return localRead(SESSION_KEY, null); }

  /* ---------------------- API 客户端 ---------------------- */
  async function api(path, options) {
    const opts = options || {};
    const headers = {};
    if (opts.body) headers['Content-Type'] = 'application/json';
    if (opts.auth && getToken()) headers['Authorization'] = 'Bearer ' + getToken();

    let res;
    try {
      res = await fetch(API_BASE + path, {
        method: opts.method || 'GET',
        headers: headers,
        body: opts.body ? JSON.stringify(opts.body) : undefined
      });
    } catch (e) {
      toast('无法连接后端服务，请检查 config.js 中的 API 地址');
      throw new Error('无法连接后端服务');
    }

    let data = {};
    try { data = await res.json(); } catch (e) { /* 空响应 */ }
    if (!res.ok) {
      if (res.status === 401 && opts.auth) {
        try { localStorage.removeItem(TOKEN_KEY); localStorage.removeItem(SESSION_KEY); } catch (e) { /* noop */ }
        updateAuthUI();
        updateCartBadge();
      }
      throw new Error(data.error || ('请求失败（' + res.status + '）'));
    }
    return data;
  }

  /* ---------------------- 分类与商品 ---------------------- */
  const categoryIcons = {
    phone: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><rect x="6" y="2.5" width="12" height="19" rx="2.5"/><path d="M10 18.5h4"/></svg>',
    audio: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M4 14v-2a8 8 0 0 1 16 0v2"/><rect x="2.5" y="13" width="4" height="7" rx="2"/><rect x="17.5" y="13" width="4" height="7" rx="2"/></svg>',
    computer: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="4" width="18" height="12" rx="2"/><path d="M2 19h20M8 20h8"/></svg>',
    wearable: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><rect x="7" y="6" width="10" height="12" rx="3"/><path d="M9 6V3h6v3M9 18v3h6v-3M12 10v3l2 1"/></svg>',
    accessory: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><rect x="2" y="6" width="20" height="12" rx="2"/><path d="M6 10h.01M10 10h.01M14 10h.01M18 10h.01M6 14h12"/></svg>',
    camera: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M3 8h4l1.5-2h7L17 8h4v11H3z"/><circle cx="12" cy="13" r="4"/></svg>'
  };

  const CATEGORIES = [
    { id: 'phone', name: '手机通讯', desc: '旗舰 · 5G 新品', color: '#eef4ff', ink: '#2563eb' },
    { id: 'audio', name: '影音耳机', desc: '降噪 · 沉浸音质', color: '#fff1e8', ink: '#ea580c' },
    { id: 'computer', name: '电脑办公', desc: '轻薄 · 高效生产力', color: '#ecfdf5', ink: '#059669' },
    { id: 'wearable', name: '智能穿戴', desc: '运动 · 健康管理', color: '#f5f0ff', ink: '#7c3aed' },
    { id: 'accessory', name: '键鼠配件', desc: '手感 · 桌面美学', color: '#fffbeb', ink: '#d97706' },
    { id: 'camera', name: '摄影摄像', desc: '影像 · 记录生活', color: '#f1f5f9', ink: '#334155' }
  ];

  const FLASH_ITEMS = [
    { id: 'p2', progress: 78 },
    { id: 'p5', progress: 64 },
    { id: 'p8', progress: 86 }
  ];

  function renderCategories() {
    $('#categoryGrid').innerHTML = CATEGORIES.map((c) => `
      <button class="category-card" data-category="${c.id}">
        <span class="category-icon" style="background:${c.color};color:${c.ink}">${categoryIcons[c.id]}</span>
        <strong>${c.name}</strong>
        <small>${c.desc}</small>
      </button>`).join('');
  }

  function getVisibleProducts() {
    const q = currentQuery.trim().toLowerCase();
    return products.filter((p) => {
      const categoryOk = currentCategory === 'all' || p.category === currentCategory;
      const catName = (CATEGORIES.find((c) => c.id === p.category) || {}).name || '';
      const queryOk = !q || (p.name + p.desc + catName).toLowerCase().includes(q);
      return categoryOk && queryOk;
    });
  }

  function renderProducts() {
    const list = getVisibleProducts();
    $('#productGrid').innerHTML = list.map((p) => `
      <article class="product-card">
        <div class="product-media">
          <img src="${p.image}" alt="${p.name}" loading="lazy">
          ${p.badge ? `<span class="product-badge ${p.badgeType || ''}">${p.badge}</span>` : ''}
        </div>
        <div class="product-body">
          <span class="product-cat">${(CATEGORIES.find((c) => c.id === p.category) || {}).name || '数码好物'}</span>
          <h3 class="product-name" title="${p.name}">${p.name}</h3>
          <p class="product-desc" title="${p.desc}">${p.desc}</p>
          <div class="product-meta">
            <div><span class="price"><small>¥</small>${Number(p.price).toLocaleString('zh-CN')}</span><span class="price-old">${money(p.oldPrice)}</span></div>
            <span class="product-sales">已售 ${p.sales}</span>
          </div>
          <button class="add-cart" data-id="${p.id}">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"><path d="M2.5 3h2.2l2.2 12.2a2 2 0 0 0 2 1.7h8.6a2 2 0 0 0 2-1.6L21 7H6"/><circle cx="9" cy="20" r="1.3"/><circle cx="18" cy="20" r="1.3"/></svg>
            加入购物车
          </button>
        </div>
      </article>`).join('');
    $('#emptyState').classList.toggle('hidden', list.length > 0);
  }

  function showApiError() {
    $('#productGrid').innerHTML = '<div class="api-error">商品数据加载失败，请确认 C 后端已启动且 config.js 中的 API 地址正确。</div>';
    $('#flashGrid').innerHTML = '<div class="api-error">活动商品加载失败</div>';
  }

  function setCategory(id) {
    currentCategory = id;
    $$('.filter-chip').forEach((btn) => btn.classList.toggle('active', btn.dataset.category === id));
    renderProducts();
    $('#products').scrollIntoView({ behavior: 'smooth', block: 'start' });
  }

  /* ---------------------- 轮播与倒计时 ---------------------- */
  function initHero() {
    const slides = $$('.hero-slide');
    const dotsBox = $('#heroDots');
    let index = 0;
    let timer;

    dotsBox.innerHTML = slides.map((_, i) => `<button type="button" aria-label="第 ${i + 1} 张" data-index="${i}" class="${i === 0 ? 'active' : ''}"></button>`).join('');
    const dots = $$('#heroDots button');
    function show(i) {
      index = (i + slides.length) % slides.length;
      slides.forEach((s, n) => s.classList.toggle('active', n === index));
      dots.forEach((d, n) => d.classList.toggle('active', n === index));
    }
    function start() { stop(); timer = setInterval(() => show(index + 1), 5200); }
    function stop() { clearInterval(timer); }

    $('#heroPrev').addEventListener('click', () => { show(index - 1); start(); });
    $('#heroNext').addEventListener('click', () => { show(index + 1); start(); });
    dotsBox.addEventListener('click', (e) => {
      const btn = e.target.closest('button[data-index]');
      if (btn) { show(Number(btn.dataset.index)); start(); }
    });
    const hero = $('#hero');
    hero.addEventListener('mouseenter', stop);
    hero.addEventListener('mouseleave', start);
    document.addEventListener('visibilitychange', () => document.hidden ? stop() : start());
    start();
  }

  function initCountdown() {
    const $h = $('#cdHour'), $m = $('#cdMin'), $s = $('#cdSec');
    let end = Date.now() + 8 * 3600 * 1000;
    function tick() {
      if (end <= Date.now()) end = Date.now() + 8 * 3600 * 1000;
      const left = Math.max(0, end - Date.now());
      const pad = (n) => String(n).padStart(2, '0');
      $h.textContent = pad(Math.floor(left / 3600000));
      $m.textContent = pad(Math.floor((left % 3600000) / 60000));
      $s.textContent = pad(Math.floor((left % 60000) / 1000));
    }
    tick();
    setInterval(tick, 1000);
  }

  function renderFlash() {
    $('#flashGrid').innerHTML = FLASH_ITEMS.map((f) => {
      const p = products.find((item) => item.id === f.id);
      if (!p) return '';
      return `<div class="flash-item">
        <div class="flash-media"><img src="${p.image}" alt="${p.name}"></div>
        <div class="flash-info">
          <h4 title="${p.name}">${p.name}</h4>
          <span class="price"><small>¥</small>${Number(p.price).toLocaleString('zh-CN')}</span>
          <div class="progress"><i style="width:${f.progress}%"></i></div>
          <small>已抢 ${f.progress}% · 限量出售</small>
        </div>
      </div>`;
    }).join('');
  }

  /* ---------------------- 购物车（后端） ---------------------- */
  function updateCartBadge() {
    $('#cartCount').textContent = cart.count || 0;
    $('#drawerCount').textContent = '(' + (cart.count || 0) + ')';
  }

  function renderCart() {
    const items = cart.items || [];
    const box = $('#cartItems');
    if (!items.length) {
      box.innerHTML = `<div class="cart-empty">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.4" stroke-linecap="round" stroke-linejoin="round"><circle cx="9" cy="20" r="1.5"/><circle cx="18" cy="20" r="1.5"/><path d="M2.5 3h2.2l2.2 12.2a2 2 0 0 0 2 1.7h8.6a2 2 0 0 0 2-1.6L21 7H6"/></svg>
        <p>购物车还是空的，去挑选几件好物吧</p>
        <a href="#products" class="btn btn-outline" id="goShoppingBtn">去逛逛</a>
      </div>`;
      $('#cartTotal').textContent = money(0);
      return;
    }
    box.innerHTML = items.map((item) => `
      <div class="cart-item">
        <img src="${item.image}" alt="${item.name}">
        <div class="cart-item-info">
          <h4 title="${item.name}">${item.name}</h4>
          <span class="price"><small>¥</small>${Number(item.price).toLocaleString('zh-CN')}</span>
          <div class="qty-row">
            <button class="qty-btn" data-act="minus" data-id="${item.id}" aria-label="减少数量">−</button>
            <span class="qty-num">${item.qty}</span>
            <button class="qty-btn" data-act="plus" data-id="${item.id}" aria-label="增加数量">+</button>
            <button class="remove-btn" data-act="remove" data-id="${item.id}">移除</button>
          </div>
        </div>
      </div>`).join('');
    $('#cartTotal').textContent = money(cart.total || 0);
  }

  async function refreshCart(silent) {
    if (!getToken()) {
      cart = { items: [], total: 0, count: 0 };
      updateCartBadge();
      renderCart();
      return;
    }
    try {
      cart = await api('/api/cart', { auth: true });
      updateCartBadge();
      renderCart();
    } catch (e) {
      if (!silent) toast(e.message);
    }
  }

  async function changeCart(id, delta) {
    if (!getToken()) { toast('请先登录后再操作购物车'); openAuth('login'); return; }
    try {
      cart = await api('/api/cart', { method: 'POST', auth: true, body: { id: id, delta: delta } });
      updateCartBadge();
      renderCart();
    } catch (e) { toast(e.message); }
  }

  async function removeCartItem(id) {
    try {
      cart = await api('/api/cart?id=' + encodeURIComponent(id), { method: 'DELETE', auth: true });
      updateCartBadge();
      renderCart();
      toast('已移除商品');
    } catch (e) { toast(e.message); }
  }

  function openDrawer() { renderCart(); $('#drawerOverlay').classList.remove('hidden'); document.body.style.overflow = 'hidden'; }
  function closeDrawer() { $('#drawerOverlay').classList.add('hidden'); document.body.style.overflow = ''; }

  /* ---------------------- 登录 / 注册（后端） ---------------------- */
  let authMode = 'login';

  function openAuth(mode) {
    authMode = mode || 'login';
    $$('.auth-tabs button').forEach((b) => b.classList.toggle('active', b.dataset.mode === authMode));
    $('#authTitle').textContent = authMode === 'login' ? '欢迎回来' : '创建账号';
    $('#authSubtitle').textContent = authMode === 'login' ? '登录后即可享受专属优惠与购物车同步' : '注册即可领取新人专享 100 元礼包';
    $('#authSubmit').textContent = authMode === 'login' ? '登录' : '注册并登录';
    $('#authError').classList.add('hidden');
    $('#authOverlay').classList.remove('hidden');
    document.body.style.overflow = 'hidden';
    setTimeout(() => $('#authAccount').focus(), 80);
  }
  function closeAuth() { $('#authOverlay').classList.add('hidden'); document.body.style.overflow = ''; }

  function updateAuthUI() {
    const session = getSession();
    $('#loginBtn').classList.toggle('hidden', !!session);
    $('#userMenu').classList.toggle('hidden', !session);
    if (session) {
      $('#userAvatar').textContent = (session.name || session.account || 'G').slice(0, 1).toUpperCase();
      $('#userName').textContent = session.name || session.account;
      $('#dropdownName').textContent = '你好，' + (session.name || session.account);
      $('#dropdownPhone').textContent = session.phone || '已登录';
    }
  }

  async function submitAuth(e) {
    e.preventDefault();
    const account = $('#authAccount').value.trim();
    const password = $('#authPassword').value;
    const err = $('#authError');
    if (!account || password.length < 6) {
      err.textContent = '请输入账号与至少 6 位密码';
      err.classList.remove('hidden');
      return;
    }
    try {
      const data = await api('/api/auth/' + authMode, { method: 'POST', body: { account: account, password: password } });
      try {
        localStorage.setItem(TOKEN_KEY, data.token);
        localWrite(SESSION_KEY, data.user);
      } catch (e2) { /* noop */ }
      closeAuth();
      updateAuthUI();
      $('#authForm').reset();
      await refreshCart(true);
      toast(authMode === 'login' ? '登录成功，欢迎回来' : '注册成功，新人礼包已发放');
    } catch (error) {
      err.textContent = error.message || '操作失败';
      err.classList.remove('hidden');
    }
  }

  /* ---------------------- 事件绑定 ---------------------- */
  function bindEvents() {
    $('#categoryGrid').addEventListener('click', (e) => {
      const card = e.target.closest('[data-category]');
      if (card) setCategory(card.dataset.category);
    });
    $('#filterBar').addEventListener('click', (e) => {
      const chip = e.target.closest('[data-category]');
      if (chip) setCategory(chip.dataset.category);
    });
    $('#productGrid').addEventListener('click', (e) => {
      const btn = e.target.closest('.add-cart');
      if (!btn) return;
      if (!getToken()) { toast('请先登录后再加购'); openAuth('login'); return; }
      changeCart(btn.dataset.id, 1).then(() => openDrawer());
    });
    $('#searchInput').addEventListener('input', (e) => {
      currentQuery = e.target.value;
      renderProducts();
      if (currentQuery.trim()) $('#products').scrollIntoView({ behavior: 'smooth', block: 'start' });
    });
    $('#resetFilterBtn').addEventListener('click', () => {
      currentQuery = '';
      $('#searchInput').value = '';
      setCategory('all');
    });

    $('#couponGrid').addEventListener('click', (e) => {
      const btn = e.target.closest('.coupon-btn');
      if (!btn || btn.classList.contains('claimed')) return;
      if (!getToken()) { toast('请先登录后再领取优惠券'); openAuth('login'); return; }
      const coupons = localRead(COUPON_KEY, []);
      const name = btn.dataset.coupon;
      if (coupons.indexOf(name) === -1) { coupons.push(name); localWrite(COUPON_KEY, coupons); }
      btn.textContent = '已领取';
      btn.classList.add('claimed');
      toast('领取成功，已放入我的优惠券');
    });
    (function markClaimed() {
      const coupons = localRead(COUPON_KEY, []);
      $$('.coupon-btn').forEach((btn) => {
        if (coupons.indexOf(btn.dataset.coupon) !== -1) { btn.textContent = '已领取'; btn.classList.add('claimed'); }
      });
    })();

    $('#cartBtn').addEventListener('click', openDrawer);
    $('#drawerClose').addEventListener('click', closeDrawer);
    $('#drawerOverlay').addEventListener('click', (e) => { if (e.target === $('#drawerOverlay')) closeDrawer(); });
    $('#cartItems').addEventListener('click', (e) => {
      const btn = e.target.closest('button[data-act]');
      if (btn) {
        if (btn.dataset.act === 'remove') removeCartItem(btn.dataset.id);
        else changeCart(btn.dataset.id, btn.dataset.act === 'plus' ? 1 : -1);
        return;
      }
      if (e.target.closest('#goShoppingBtn')) closeDrawer();
    });
    $('#checkoutBtn').addEventListener('click', async () => {
      if (!cart.count) return toast('购物车还是空的');
      if (!getToken()) { closeDrawer(); toast('请先登录后再结算'); openAuth('login'); return; }
      try {
        const data = await api('/api/checkout', { method: 'POST', auth: true });
        toast(data.message || '演示站点暂不支持真实支付');
      } catch (e) { toast(e.message); }
    });

    $('#loginBtn').addEventListener('click', () => openAuth('login'));
    $('#authClose').addEventListener('click', closeAuth);
    $('#authOverlay').addEventListener('click', (e) => { if (e.target === $('#authOverlay')) closeAuth(); });
    $$('.auth-tabs button').forEach((b) => b.addEventListener('click', () => openAuth(b.dataset.mode)));
    $('#authForm').addEventListener('submit', submitAuth);

    $('#userTrigger').addEventListener('click', (e) => {
      e.stopPropagation();
      const menu = $('#userMenu');
      menu.classList.toggle('open');
      $('#userTrigger').setAttribute('aria-expanded', String(menu.classList.contains('open')));
    });
    document.addEventListener('click', () => $('#userMenu').classList.remove('open'));
    $('#userDropdown').addEventListener('click', (e) => {
      const btn = e.target.closest('button[data-action]');
      if (!btn) return;
      const action = btn.dataset.action;
      if (action === 'logout') {
        try { localStorage.removeItem(TOKEN_KEY); localStorage.removeItem(SESSION_KEY); } catch (e2) { /* noop */ }
        cart = { items: [], total: 0, count: 0 };
        updateAuthUI(); updateCartBadge(); renderCart();
        toast('已退出登录');
      } else if (action === 'coupons') {
        toast('已领取 ' + localRead(COUPON_KEY, []).length + ' 张优惠券');
      } else {
        toast('演示站点暂无订单数据');
      }
      $('#userMenu').classList.remove('open');
    });

    $('#mobileMenuBtn').addEventListener('click', () => $('#mainNav').classList.toggle('open'));
    $$('.main-nav a').forEach((a) => a.addEventListener('click', () => $('#mainNav').classList.remove('open')));

    const sections = ['products', 'categories', 'promotions'];
    window.addEventListener('scroll', () => {
      $('#siteHeader').classList.toggle('scrolled', window.scrollY > 12);
      let active = '';
      sections.forEach((id) => {
        const el = document.getElementById(id);
        if (el && el.getBoundingClientRect().top < 180) active = id;
      });
      $$('.main-nav a').forEach((a) => {
        const target = a.getAttribute('href').replace('#', '');
        a.classList.toggle('active', target === active || (!active && target === 'top'));
      });
    }, { passive: true });

    document.addEventListener('keydown', (e) => {
      if (e.key !== 'Escape') return;
      closeAuth(); closeDrawer();
      $('#userMenu').classList.remove('open');
    });
  }

  /* ---------------------- 启动 ---------------------- */
  async function init() {
    renderCategories();
    initHero();
    initCountdown();
    updateAuthUI();
    updateCartBadge();
    renderCart();
    bindEvents();

    try {
      const data = await api('/api/products');
      products = data.products || [];
      renderProducts();
      renderFlash();
    } catch (e) {
      showApiError();
    }
    if (getToken()) await refreshCart(true);
  }

  init();
})();
