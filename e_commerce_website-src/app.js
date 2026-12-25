/* 极客选品 · 前端（前后端分离版）
 * 商品、账号、购物车、收货地址、订单全部来自 C 后端 API；浏览器只保存登录 token 与优惠券状态。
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
  const NOTIFY_SHIPPED_KEY = 'geekselect_shipping_notified_v1';
  const NOTIFY_UNREAD_KEY = 'geekselect_shipping_unread_v1';

  let products = [];
  let cart = { items: [], total: 0, count: 0 };
  let addresses = [];
  let orders = [];
  let accountInfo = null;
  let accountPanel = 'view'; // 'view' | 'edit' | 'recharge' | 'withdraw'
  let currentCategory = 'all';
  let currentQuery = '';

  let detailProductId = null;
  let detailQty = 1;
  let checkoutMode = null;      // { type: 'cart' } 或 { type: 'direct', id, qty }
  let checkoutAddrId = '';
  let checkoutPayMethod = 'alipay';
  let addressReturnTo = null;   // 'checkout' | null
  let payOrderId = '';
  let payPollTimer = null;
  let payChecking = false;
  let payMode = 'order'; // 'order' | 'recharge'
  let payRechargeAmount = 0;
  let orderNotifyTimer = null;
  let unreadShipped = (function () {
    const list = localRead(NOTIFY_UNREAD_KEY, []);
    return Array.isArray(list) ? list.filter((id) => typeof id === 'string') : [];
  })();

  const ORDER_STATUS = {
    pending: { text: '待发货', cls: 'pending' },
    shipped: { text: '已发货', cls: 'shipped' },
    done: { text: '已完成', cls: 'done' },
    cancelled: { text: '已取消', cls: 'cancelled' }
  };

  /* ---------------------- 基础工具 ---------------------- */
  let toastTimer;
  function toast(message) {
    const el = $('#toast');
    el.textContent = message;
    el.classList.add('show');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => el.classList.remove('show'), 2800);
  }

  function esc(v) {
    return String(v == null ? '' : v).replace(/[&<>"']/g, (c) => ({
      '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    }[c]));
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

  function syncBodyOverflow() {
    const anyOpen = $$('.modal-overlay, .drawer-overlay').some((el) => !el.classList.contains('hidden'));
    document.body.style.overflow = anyOpen ? 'hidden' : '';
  }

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
        clearSession();
        toast('登录已失效，请重新登录');
      }
      throw new Error(data.error || ('请求失败（' + res.status + '）'));
    }
    return data;
  }

  /* 清空登录态与界面上的账户数据（购物车 / 地址 / 订单） */
  function clearSession() {
    try { localStorage.removeItem(TOKEN_KEY); localStorage.removeItem(SESSION_KEY); } catch (e) { /* noop */ }
    cart = { items: [], total: 0, count: 0 };
    addresses = [];
    orders = [];
    accountInfo = null;
    accountPanel = 'view';
    stopOrderNotifyPolling();
    unreadShipped = [];
    localWrite(NOTIFY_UNREAD_KEY, unreadShipped);
    renderNotifyBadge();
    const accOverlay = $('#accountOverlay');
    if (accOverlay) accOverlay.classList.add('hidden');
    updateAuthUI();
    updateCartBadge();
    renderCart();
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

  function catName(id) {
    return (CATEGORIES.find((c) => c.id === id) || {}).name || '数码好物';
  }
  function findProduct(id) {
    return products.find((p) => p.id === id);
  }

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
      const cname = catName(p.category);
      const queryOk = !q || (p.name + p.desc + cname).toLowerCase().includes(q);
      return categoryOk && queryOk;
    });
  }

  function renderProducts() {
    const list = getVisibleProducts();
    $('#productGrid').innerHTML = list.map((p) => `
      <article class="product-card" data-id="${p.id}" tabindex="0" aria-label="${esc(p.name)}">
        <div class="product-media">
          <img src="${p.image}" alt="${p.name}" loading="lazy">
          ${p.badge ? `<span class="product-badge ${p.badgeType || ''}">${p.badge}</span>` : ''}
        </div>
        <div class="product-body">
          <span class="product-cat">${catName(p.category)}</span>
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
    const cfg = window.ECOM_CONFIG || {};
    const localUrl = cfg.localAppUrl || '';
    const tip = localUrl
      ? '<br><a href="' + localUrl + '" style="color:#2563eb;font-weight:600">点击进入可用地址 ' + localUrl + '</a>'
      : '';
    $('#productGrid').innerHTML = '<div class="api-error">商品数据加载失败，请确认 C 后端已启动且 config.js 中的 API 地址正确。' + tip + '</div>';
    $('#flashGrid').innerHTML = '<div class="api-error">活动商品加载失败' + tip + '</div>';
  }

  function setCategory(id) {
    currentCategory = id;
    $$('.filter-chip').forEach((btn) => btn.classList.toggle('active', btn.dataset.category === id));
    renderProducts();
    $('#products').scrollIntoView({ behavior: 'smooth', block: 'start' });
  }

  /* ---------------------- 商品详情弹窗 ---------------------- */
  function renderDetail(p) {
    const maxQty = Math.max(1, Math.min(99, Number(p.stock) || 99));
    if (detailQty > maxQty) detailQty = maxQty;
    const stock = Number(p.stock);
    const stockText = isFinite(stock) && stock > 0 ? ('库存 ' + stock + ' 件') : '库存紧张';
    const lowStock = isFinite(stock) && stock <= 20;
    $('#detailBody').innerHTML = `
      <div class="detail-media">
        <img src="${p.image}" alt="${esc(p.name)}">
        ${p.badge ? `<span class="product-badge ${p.badgeType || ''}">${esc(p.badge)}</span>` : ''}
      </div>
      <div class="detail-info">
        <span class="product-cat">${catName(p.category)}</span>
        <h2 class="detail-name">${esc(p.name)}</h2>
        <p class="detail-desc">${esc(p.desc)}</p>
        <div class="detail-price-row">
          <span class="price detail-price"><small>¥</small>${Number(p.price).toLocaleString('zh-CN')}</span>
          <span class="price-old">${money(p.oldPrice)}</span>
          <span class="detail-sales">已售 ${p.sales} 件</span>
        </div>
        <div class="detail-meta">
          <span class="stock-pill ${lowStock ? 'low' : ''}">${stockText}</span>
          <span class="muted">支持 7 天无理由退换 · 顺丰包邮</span>
        </div>
        <div class="detail-qty">
          <span class="detail-label">数量</span>
          <div class="stepper">
            <button type="button" data-detail-act="minus" aria-label="减少数量">−</button>
            <b id="detailQtyNum">${detailQty}</b>
            <button type="button" data-detail-act="plus" aria-label="增加数量">+</button>
          </div>
          <span class="muted" id="detailSubtotal">小计 ${money(Number(p.price) * detailQty)}</span>
        </div>
        <div class="detail-actions">
          <button type="button" class="btn btn-outline btn-lg" data-detail-act="add">加入购物车</button>
          <button type="button" class="btn btn-primary btn-lg" data-detail-act="buy">立即购买</button>
        </div>
        <ul class="detail-perks">
          <li>正品保障 · 官方授权</li>
          <li>当日下单 · 次日送达</li>
          <li>7 天无理由退换</li>
        </ul>
      </div>`;
  }

  function updateDetailQty(p) {
    const num = $('#detailQtyNum');
    const sub = $('#detailSubtotal');
    if (num) num.textContent = detailQty;
    if (sub) sub.textContent = '小计 ' + money(Number(p.price) * detailQty);
  }

  async function openDetail(id) {
    const local = findProduct(id);
    if (!local) return;
    detailProductId = id;
    detailQty = 1;
    renderDetail(local);
    $('#detailOverlay').classList.remove('hidden');
    document.body.style.overflow = 'hidden';
    try {
      const data = await api('/api/product?id=' + encodeURIComponent(id));
      if (data.product && detailProductId === id) {
        Object.assign(local, data.product);
        renderDetail(local);
      }
    } catch (e) { /* 拉取失败时沿用列表中的商品数据 */ }
  }

  function closeDetail() {
    $('#detailOverlay').classList.add('hidden');
    detailProductId = null;
    syncBodyOverflow();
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
      return `<div class="flash-item" data-id="${p.id}" role="button" tabindex="0" title="查看详情">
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
  function closeDrawer() { $('#drawerOverlay').classList.add('hidden'); syncBodyOverflow(); }

  /* ---------------------- 收货地址（后端） ---------------------- */
  async function loadAddresses() {
    if (!getToken()) { addresses = []; return addresses; }
    try {
      const data = await api('/api/addresses', { auth: true });
      addresses = data.addresses || [];
    } catch (e) { toast(e.message); }
    return addresses;
  }

  function renderAddressList() {
    const box = $('#addressList');
    if (!addresses.length) {
      box.innerHTML = '<div class="mini-empty">还没有收货地址，点击下方按钮新增一个吧</div>';
      return;
    }
    box.innerHTML = addresses.map((a) => `
      <div class="address-card ${a.isDefault ? 'active' : ''}" data-id="${esc(a.id)}">
        <div class="address-card-main">
          <div class="address-card-top">
            <strong>${esc(a.name)}</strong><span>${esc(a.phone)}</span>
            ${a.isDefault ? '<em class="tag-default">默认</em>' : ''}
          </div>
          <p>${esc(a.region)} ${esc(a.detail)}</p>
        </div>
        <div class="address-card-actions">
          ${a.isDefault ? '' : `<button type="button" class="link-btn" data-addr-act="default" data-id="${esc(a.id)}">设为默认</button>`}
          <button type="button" class="link-btn" data-addr-act="edit" data-id="${esc(a.id)}">编辑</button>
          <button type="button" class="link-btn danger" data-addr-act="delete" data-id="${esc(a.id)}">删除</button>
        </div>
      </div>`).join('');
  }

  function openAddressForm(addr) {
    $('#addrId').value = addr ? addr.id : '';
    $('#addrName').value = addr ? addr.name : '';
    $('#addrPhone').value = addr ? addr.phone : '';
    $('#addrRegion').value = addr ? addr.region : '';
    $('#addrDetail').value = addr ? addr.detail : '';
    $('#addrDefault').checked = addr ? !!addr.isDefault : addresses.length === 0;
    $('#addrError').classList.add('hidden');
    $('#addressListView').classList.add('hidden');
    $('#addressForm').classList.remove('hidden');
    setTimeout(() => $('#addrName').focus(), 60);
  }

  function closeAddressForm() {
    $('#addressForm').classList.add('hidden');
    $('#addressListView').classList.remove('hidden');
  }

  async function openAddresses(returnTo, startWithForm) {
    addressReturnTo = returnTo || null;
    $('#addressOverlay').classList.remove('hidden');
    document.body.style.overflow = 'hidden';
    closeAddressForm();
    $('#addressList').innerHTML = '<div class="mini-empty">正在加载地址…</div>';
    await loadAddresses();
    renderAddressList();
    if (startWithForm) openAddressForm(null);
  }

  function closeAddresses() {
    $('#addressOverlay').classList.add('hidden');
    closeAddressForm();
    syncBodyOverflow();
    if (addressReturnTo === 'checkout') renderCheckoutAddresses();
    addressReturnTo = null;
  }

  async function submitAddress(e) {
    e.preventDefault();
    const err = $('#addrError');
    const id = $('#addrId').value;
    const name = $('#addrName').value.trim();
    const phone = $('#addrPhone').value.trim();
    const region = $('#addrRegion').value.trim();
    const detail = $('#addrDetail').value.trim();
    const isDefault = $('#addrDefault').checked ? 1 : 0;
    if (!name || !region || !detail) {
      err.textContent = '请完整填写收货人、所在地区和详细地址';
      err.classList.remove('hidden');
      return;
    }
    if (!/^[\d+\-\s]{6,}$/.test(phone)) {
      err.textContent = '请填写正确的手机号';
      err.classList.remove('hidden');
      return;
    }
    try {
      const body = { name: name, phone: phone, region: region, detail: detail, isDefault: isDefault };
      if (id) body.id = id;
      const data = await api('/api/addresses', { method: 'POST', auth: true, body: body });
      addresses = data.addresses || [];
      closeAddressForm();
      renderAddressList();
      if (addressReturnTo === 'checkout') {
        const def = addresses.find((a) => a.isDefault) || addresses[0];
        if (def && !addresses.some((a) => a.id === checkoutAddrId)) checkoutAddrId = def.id;
        renderCheckoutAddresses();
      }
      toast('收货地址已保存');
    } catch (error) {
      err.textContent = error.message || '保存失败';
      err.classList.remove('hidden');
    }
  }

  async function addressAction(act, id) {
    if (act === 'edit') {
      const addr = addresses.find((a) => a.id === id);
      if (addr) openAddressForm(addr);
      return;
    }
    try {
      if (act === 'default') {
        const data = await api('/api/addresses/default', { method: 'POST', auth: true, body: { id: id } });
        addresses = data.addresses || [];
        renderAddressList();
        if (addressReturnTo === 'checkout') { checkoutAddrId = id; renderCheckoutAddresses(); }
        toast('已设为默认地址');
      } else if (act === 'delete') {
        if (!window.confirm('确定删除这个收货地址吗？')) return;
        const data = await api('/api/addresses?id=' + encodeURIComponent(id), { method: 'DELETE', auth: true });
        addresses = data.addresses || [];
        renderAddressList();
        if (addressReturnTo === 'checkout') {
          if (!addresses.some((a) => a.id === checkoutAddrId)) checkoutAddrId = '';
          renderCheckoutAddresses();
        }
        toast('收货地址已删除');
      }
    } catch (e) { toast(e.message); }
  }

  /* ---------------------- 确认订单 ---------------------- */
  function checkoutItems() {
    if (!checkoutMode) return [];
    if (checkoutMode.type === 'direct') {
      const p = findProduct(checkoutMode.id);
      return p ? [{ id: p.id, name: p.name, price: p.price, image: p.image, qty: checkoutMode.qty }] : [];
    }
    return (cart.items || []).map((it) => ({ id: it.id, name: it.name, price: it.price, image: it.image, qty: it.qty }));
  }

  function renderCheckoutItems() {
    const items = checkoutItems();
    const total = items.reduce((sum, it) => sum + it.price * it.qty, 0);
    const count = items.reduce((sum, it) => sum + it.qty, 0);
    $('#checkoutItems').innerHTML = items.length ? items.map((it) => `
      <div class="checkout-item">
        <img src="${it.image}" alt="">
        <div class="checkout-item-info">
          <strong>${esc(it.name)}</strong>
          <span class="muted">¥${Number(it.price).toLocaleString('zh-CN')} × ${it.qty}</span>
        </div>
        <b>${money(it.price * it.qty)}</b>
      </div>`).join('') : '<div class="mini-empty">没有可结算的商品</div>';
    $('#checkoutCount').textContent = '共 ' + count + ' 件';
    $('#checkoutTotal').textContent = money(total);
  }

  function renderCheckoutAddresses() {
    const box = $('#checkoutAddresses');
    if (!addresses.length) {
      checkoutAddrId = '';
      box.innerHTML = '<div class="mini-empty">还没有收货地址，请先新增一个 <button type="button" class="btn btn-outline btn-sm" id="checkoutAddAddr">新增地址</button></div>';
      return;
    }
    if (!addresses.some((a) => a.id === checkoutAddrId)) {
      const def = addresses.find((a) => a.isDefault) || addresses[0];
      checkoutAddrId = def.id;
    }
    box.innerHTML = addresses.map((a) => `
      <label class="address-option ${a.id === checkoutAddrId ? 'active' : ''}" data-id="${esc(a.id)}">
        <input type="radio" name="checkoutAddr" value="${esc(a.id)}" ${a.id === checkoutAddrId ? 'checked' : ''}>
        <div class="address-option-info">
          <div class="address-card-top">
            <strong>${esc(a.name)}</strong><span>${esc(a.phone)}</span>
            ${a.isDefault ? '<em class="tag-default">默认</em>' : ''}
          </div>
          <p>${esc(a.region)} ${esc(a.detail)}</p>
        </div>
      </label>`).join('');
  }

  function openCheckout(mode) {
    checkoutMode = mode;
    checkoutAddrId = '';
    checkoutPayMethod = 'alipay';
    $$('input[name="checkoutPay"]').forEach((r) => { r.checked = r.value === checkoutPayMethod; });
    $$('#checkoutPayMethods .pay-method-option').forEach((el) => el.classList.toggle('active', el.dataset.pay === checkoutPayMethod));
    $('#checkoutOverlay').classList.remove('hidden');
    document.body.style.overflow = 'hidden';
    renderCheckoutItems();
    renderCheckoutAddresses();
    loadAddresses().then(() => renderCheckoutAddresses());
  }

  function closeCheckout() {
    $('#checkoutOverlay').classList.add('hidden');
    checkoutMode = null;
    syncBodyOverflow();
  }

  async function submitOrder() {
    if (!checkoutMode) return;
    const items = checkoutItems();
    if (!items.length) return toast('没有可结算的商品');
    if (!checkoutAddrId) return toast('请先选择收货地址');
    const btn = $('#submitOrderBtn');
    const oldText = btn.textContent;
    btn.disabled = true;
    btn.textContent = '提交中...';
    try {
      const body = { addressId: checkoutAddrId, payMethod: checkoutPayMethod };
      if (checkoutMode.type === 'direct') {
        body.itemId = checkoutMode.id;
        body.qty = checkoutMode.qty;
      }
      const data = await api('/api/checkout', { method: 'POST', auth: true, body: body });
      const orderId = data.order ? data.order.id : '';
      const payQr = data.pay && data.pay.qrCode ? data.pay.qrCode : '';
      closeCheckout();
      toast(payQr ? '下单成功，请扫码完成支付宝支付' : '下单成功，订单号 ' + orderId);
      await refreshCart(true);
      await openOrders();
      if (payQr) openPayModal(orderId, payQr, data.order);
    } catch (e) {
      toast(e.message);
    } finally {
      btn.disabled = false;
      btn.textContent = oldText;
    }
  }

  /* ---------------------- 我的订单 ---------------------- */
  function renderOrders() {
    const box = $('#ordersList');
    if (!orders.length) {
      box.innerHTML = '<div class="mini-empty">还没有订单，去挑选喜欢的商品吧</div>';
      return;
    }
    const shippedOrders = orders.filter((o) => o.status === 'shipped');
    const notifyBar = shippedOrders.length
      ? '<div class="order-notify-bar">📦 发货通知：您有 ' + shippedOrders.length + ' 笔订单已发货，请及时查收并确认收货</div>'
      : '';
    box.innerHTML = notifyBar + orders.map((o) => {
      const isAlipay = o.payMethod === 'alipay';
      const unpaidAlipay = isAlipay && !o.paid && o.status === 'pending';
      const st = unpaidAlipay ? { text: '待支付', cls: 'unpaid' } : (ORDER_STATUS[o.status] || { text: o.status, cls: '' });
      const itemTotal = (o.items || []).reduce((sum, it) => sum + it.price * it.qty, 0);
      let actions = '';
      if (unpaidAlipay) {
        actions = `<button type="button" class="btn btn-primary btn-sm" data-order-act="pay" data-id="${esc(o.id)}">去支付</button>
                   <button type="button" class="btn btn-ghost btn-sm" data-order-act="cancel" data-id="${esc(o.id)}">取消订单</button>`;
      } else if (o.status === 'pending') {
        actions = `<button type="button" class="btn btn-ghost btn-sm" data-order-act="cancel" data-id="${esc(o.id)}">取消订单</button>`;
      } else if (o.status === 'shipped') {
        actions = `<button type="button" class="btn btn-primary btn-sm" data-order-act="receive" data-id="${esc(o.id)}">确认收货</button>`;
      }
      let payHint = '';
      if (unpaidAlipay) {
        payHint = '<p class="order-pay-hint">订单待支付，请点击“去支付”并扫码完成支付宝付款</p>';
      } else if (o.status === 'pending') {
        payHint = '<p class="order-pay-hint">等待商家后台发货，发货后可在订单中确认收货</p>';
      } else if (o.status === 'shipped') {
        payHint = '<p class="order-pay-hint shipped-hint">商家已发货，请收到商品后点击“确认收货”</p>' + (
          (isAlipay && o.paid)
            ? '<p class="order-pay-hint paid">支付宝已支付；确认收货后不再从账户余额扣款</p>'
            : `<p class="order-pay-hint">确认收货后将从账户余额扣除 ${money(itemTotal || o.total)}</p>`
        );
      } else if (o.status === 'done') {
        payHint = (isAlipay && o.paid)
          ? `<p class="order-pay-hint paid">已通过支付宝支付 ${money(itemTotal || o.total)}</p>`
          : `<p class="order-pay-hint paid">已从账户余额扣除 ${money(itemTotal || o.total)}</p>`;
      }
      const payTag = isAlipay ? (o.paid ? '支付宝已支付' : '支付宝待支付') : '余额支付';
      return `<article class="order-card">
        <header class="order-head">
          <span class="order-id">订单号 <b>${esc(o.id)}</b></span>
          <span class="order-status ${st.cls}">${esc(st.text)}</span>
        </header>
        <div class="order-items">
          ${(o.items || []).map((it) => `
            <div class="order-item">
              <img src="${it.image}" alt="">
              <div class="order-item-info"><strong>${esc(it.name)}</strong><span class="muted">¥${Number(it.price).toLocaleString('zh-CN')} × ${it.qty}</span></div>
              <b>${money(it.price * it.qty)}</b>
            </div>`).join('')}
        </div>
        <div class="order-addr">收货：${esc(o.address.name)} ${esc(o.address.phone)} · ${esc(o.address.region)} ${esc(o.address.detail)}</div>
        <footer class="order-foot">
          <span class="order-time">${esc(o.createdAt)}</span>
          <span class="order-pay-tag">${payTag}</span>
          <span class="order-total">共 ${o.count} 件 · 合计 <strong>${money(itemTotal || o.total)}</strong></span>
        </footer>
        ${payHint}
        ${actions ? `<div class="order-actions">${actions}</div>` : ''}
      </article>`;
    }).join('');
  }

  /* ---------------------- 发货通知 ---------------------- */
  function renderNotifyBadge() {
    const btn = $('#notifyBtn');
    if (!btn) return;
    const count = unreadShipped.length;
    btn.classList.toggle('hidden', count === 0 || !getToken());
    const badge = $('#notifyCount');
    if (badge) badge.textContent = count > 99 ? '99+' : String(count);
  }

  function markShippedNoticesRead() {
    if (!unreadShipped.length) return;
    unreadShipped = [];
    localWrite(NOTIFY_UNREAD_KEY, unreadShipped);
    renderNotifyBadge();
  }

  function stopOrderNotifyPolling() {
    if (orderNotifyTimer) {
      clearInterval(orderNotifyTimer);
      orderNotifyTimer = null;
    }
  }

  async function refreshOrderNotifications(showToast) {
    if (!getToken()) return;
    try {
      const data = await api('/api/orders', { auth: true });
      const list = data.orders || [];
      orders = list;
      const notifiedRaw = localRead(NOTIFY_SHIPPED_KEY, []);
      const notifiedSet = new Set(Array.isArray(notifiedRaw) ? notifiedRaw : []);
      const newly = [];
      list.forEach((o) => {
        if (o.status === 'shipped' && !notifiedSet.has(o.id)) {
          notifiedSet.add(o.id);
          newly.push(o);
        }
      });
      if (newly.length) {
        localWrite(NOTIFY_SHIPPED_KEY, Array.from(notifiedSet));
        newly.forEach((o) => {
          if (unreadShipped.indexOf(o.id) === -1) unreadShipped.push(o.id);
        });
        localWrite(NOTIFY_UNREAD_KEY, unreadShipped);
        if (showToast) {
          const extra = newly.length > 1 ? ' 等 ' + newly.length + ' 笔订单' : '';
          toast('发货通知：订单 ' + newly[0].id + extra + ' 已发货，请及时查收并确认收货');
        }
      }
      const shippedIds = new Set(list.filter((o) => o.status === 'shipped').map((o) => o.id));
      const filtered = unreadShipped.filter((id) => shippedIds.has(id));
      if (filtered.length !== unreadShipped.length) {
        unreadShipped = filtered;
        localWrite(NOTIFY_UNREAD_KEY, unreadShipped);
      }
      renderNotifyBadge();
      if (!$('#ordersOverlay').classList.contains('hidden')) renderOrders();
    } catch (e) { /* 网络异常时静默，避免打断用户操作 */ }
  }

  function startOrderNotifyPolling() {
    stopOrderNotifyPolling();
    renderNotifyBadge();
    if (!getToken()) return;
    refreshOrderNotifications(true);
    orderNotifyTimer = setInterval(() => {
      if (!document.hidden) refreshOrderNotifications(true);
    }, 8000);
  }

  async function openOrders() {
    $('#ordersOverlay').classList.remove('hidden');
    document.body.style.overflow = 'hidden';
    $('#ordersList').innerHTML = '<div class="mini-empty">正在加载订单…</div>';
    try {
      const data = await api('/api/orders', { auth: true });
      orders = data.orders || [];
      renderOrders();
      markShippedNoticesRead();
    } catch (e) {
      $('#ordersList').innerHTML = `<div class="mini-empty">${esc(e.message || '订单加载失败')}</div>`;
    }
  }

  function closeOrders() {
    $('#ordersOverlay').classList.add('hidden');
    syncBodyOverflow();
  }

  async function orderAction(id, action) {
    if (action === 'pay') { await openPayModal(id); return; }
    try {
      const target = orders.find((o) => o.id === id);
      const data = await api('/api/orders/action', { method: 'POST', auth: true, body: { id: id, action: action } });
      orders = data.orders || [];
      renderOrders();
      unreadShipped = unreadShipped.filter((x) => x !== id);
      localWrite(NOTIFY_UNREAD_KEY, unreadShipped);
      renderNotifyBadge();
      if (action === 'receive') {
        if (target && target.payMethod === 'alipay' && target.paid) {
          toast('已确认收货（支付宝已支付，未扣账户余额）');
        } else {
          const paid = money(target ? target.total : 0);
          toast('已确认收货，已从账户余额扣除 ' + paid);
          if (accountInfo) fetchAccount().catch(() => {});
        }
      } else {
        toast('订单已取消');
      }
    } catch (e) { toast(e.message); }
  }

  /* ---------------------- 支付宝扫码支付 ---------------------- */
  function renderQrCode(text) {
    const box = $('#payQrBox');
    try {
      if (typeof qrcode !== 'function') throw new Error('二维码库未加载');
      const qr = qrcode(0, 'M');
      qr.addData(text);
      qr.make();
      box.innerHTML = '<img alt="支付宝支付二维码" src="' + qr.createDataURL(6, 16) + '">';
    } catch (e) {
      box.innerHTML = '<div class="mini-empty">二维码生成失败，请点击刷新重试</div>';
    }
  }

  function stopPayPolling() {
    if (payPollTimer) { clearInterval(payPollTimer); payPollTimer = null; }
  }

  function closePayModal() {
    stopPayPolling();
    $('#payOverlay').classList.add('hidden');
    payOrderId = '';
    payChecking = false;
    payMode = 'order';
    payRechargeAmount = 0;
    syncBodyOverflow();
  }

  async function refreshOrdersSilent() {
    try {
      const data = await api('/api/orders', { auth: true });
      orders = data.orders || [];
      renderOrders();
    } catch (e) { /* noop */ }
  }

  async function handlePaySuccess() {
    if (!payOrderId) return;
    const id = payOrderId;
    stopPayPolling();
    await refreshOrdersSilent();
    closePayModal();
    toast('支付宝支付成功，订单 ' + id + ' 已进入待发货');
  }

  function handleRechargeSuccess(data) {
    const amount = payRechargeAmount;
    stopPayPolling();
    if (data && data.user) {
      accountInfo = data.user;
      localWrite(SESSION_KEY, accountInfo);
      updateAuthUI();
    }
    closePayModal();
    accountPanel = 'view';
    if (!$('#accountOverlay').classList.contains('hidden')) renderAccount();
    toast('充值成功，余额已到账 ' + money(amount));
  }

  async function checkPayStatus(silent) {
    if (!payOrderId || payChecking) return;
    payChecking = true;
    const id = payOrderId;
    const mode = payMode;
    try {
      const url = mode === 'recharge'
        ? '/api/wallet/recharge/status?id=' + encodeURIComponent(id)
        : '/api/pay/status?id=' + encodeURIComponent(id);
      const data = await api(url, { auth: true });
      if (payOrderId !== id || payMode !== mode) return;
      if (data.paid) {
        if (mode === 'recharge') handleRechargeSuccess(data);
        else await handlePaySuccess();
      } else if (!silent) {
        $('#payStatus').textContent = '尚未检测到支付，请在支付宝沙箱 App 中完成付款';
      }
    } catch (e) {
      if (!silent && payOrderId === id) toast(e.message);
    } finally {
      payChecking = false;
    }
  }

  function startPayPolling() {
    stopPayPolling();
    payPollTimer = setInterval(() => { checkPayStatus(true); }, 3000);
  }

  function setPayModalChrome(mode, refId, amountYuan) {
    $('#payTitle').textContent = mode === 'recharge' ? '支付宝扫码充值' : '支付宝扫码支付';
    $('#payRefLabel').textContent = mode === 'recharge' ? '充值单号' : '订单号';
    $('#payAmountLabel').textContent = mode === 'recharge' ? '充值金额' : '应付金额';
    $('#payOrderId').textContent = refId;
    $('#payAmount').textContent = money(amountYuan);
  }

  async function openPayModal(orderId, qrCode, orderObj) {
    const target = orderObj || orders.find((o) => o.id === orderId);
    payMode = 'order';
    payRechargeAmount = 0;
    payOrderId = orderId;
    setPayModalChrome('order', orderId, target ? target.total : 0);
    $('#payStatus').textContent = '请使用支付宝沙箱 App 扫码支付，支付成功后会自动确认';
    $('#payOverlay').classList.remove('hidden');
    document.body.style.overflow = 'hidden';
    const box = $('#payQrBox');
    if (qrCode) {
      renderQrCode(qrCode);
    } else {
      box.innerHTML = '<div class="mini-empty">正在生成支付宝二维码…</div>';
      try {
        const data = await api('/api/pay/qrcode', { method: 'POST', auth: true, body: { id: orderId } });
        if (payOrderId !== orderId) return;
        if (data.paid) { await handlePaySuccess(); return; }
        if (data.qrCode) renderQrCode(data.qrCode);
        else throw new Error('未获取到支付宝支付二维码');
      } catch (e) {
        box.innerHTML = '<div class="mini-empty">' + esc(e.message || '二维码生成失败') + '</div>';
      }
    }
    startPayPolling();
  }

  function openRechargePayModal(recharge) {
    const amountCents = Number(recharge.amountCents || 0);
    payMode = 'recharge';
    payRechargeAmount = amountCents / 100;
    payOrderId = recharge.id;
    setPayModalChrome('recharge', recharge.id, payRechargeAmount);
    $('#payStatus').textContent = '请使用支付宝沙箱 App 扫码支付，支付成功后余额会自动到账';
    $('#payOverlay').classList.remove('hidden');
    document.body.style.overflow = 'hidden';
    if (recharge.qrCode) renderQrCode(recharge.qrCode);
    else $('#payQrBox').innerHTML = '<div class="mini-empty">未获取到支付宝充值二维码</div>';
    startPayPolling();
  }

  /* ---------------------- 身份信息 / 账户余额 ---------------------- */
  function formatAmount(n) {
    return Number(n || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  }

  function maskIdNo(no) {
    const s = String(no || '');
    if (!s) return '';
    if (s.length <= 8) return s.slice(0, 2) + '****';
    return s.slice(0, 4) + new Array(s.length - 7).join('*') + s.slice(-4);
  }

  async function fetchAccount() {
    const data = await api('/api/auth/me', { auth: true });
    accountInfo = data.user || null;
    if (accountInfo) localWrite(SESSION_KEY, accountInfo);
    updateAuthUI();
    return accountInfo;
  }

  function openAccount() {
    accountPanel = 'view';
    $('#accountOverlay').classList.remove('hidden');
    document.body.style.overflow = 'hidden';
    $('#accountBody').innerHTML = '<div class="mini-empty">正在加载身份信息…</div>';
    fetchAccount().then(() => renderAccount()).catch((e) => {
      $('#accountBody').innerHTML = `<div class="mini-empty">${esc(e.message || '加载失败')}</div>`;
    });
  }

  function closeAccount() {
    $('#accountOverlay').classList.add('hidden');
    accountPanel = 'view';
    syncBodyOverflow();
  }

  function editFormHtml() {
    const a = accountInfo || {};
    return `
      <form class="account-form" id="accountEditForm" autocomplete="off">
        <div class="form-row">
          <label class="field"><span>用户名称</span><input id="accEditName" maxlength="20" value="${esc(a.name || '')}" placeholder="请输入用户名称" required></label>
          <label class="field"><span>手机号</span><input id="accEditPhone" maxlength="15" value="${esc(a.phone || '')}" placeholder="11 位手机号"></label>
        </div>
        <label class="field"><span>证件类型</span><input value="IDENTITY_CARD（居民身份证）" disabled></label>
        <label class="field"><span>证件号码</span><input id="accEditIdNo" maxlength="18" value="${esc(a.idNo || '')}" placeholder="18 位居民身份证号码"></label>
        <p class="form-error hidden" id="accEditError"></p>
        <div class="form-actions">
          <button type="button" class="btn btn-ghost" data-account-act="cancel">取消</button>
          <button type="submit" class="btn btn-primary">保存资料</button>
        </div>
      </form>`;
  }

  function walletFormHtml() {
    const isRecharge = accountPanel === 'recharge';
    const maxYuan = isRecharge ? '1000000' : String((accountInfo.balanceCents || 0) / 100);
    return `
      <form class="wallet-form" id="walletForm" autocomplete="off">
        <div class="wallet-presets">
          ${[100, 500, 1000, 5000].map((v) => `<button type="button" class="wallet-chip" data-wallet-amount="${v}">¥${v}</button>`).join('')}
        </div>
        <label class="field"><span>${isRecharge ? '充值金额（元）' : '提现金额（元）'}</span>
          <input id="walletAmount" type="number" min="0.01" step="0.01" max="${maxYuan}" placeholder="请输入金额，如 100" required>
        </label>
        ${isRecharge ? '<p class="wallet-hint">点击后将生成支付宝充值二维码，使用支付宝沙箱扫码支付成功后金额自动计入账户余额。</p>' : ''}
        <p class="form-error hidden" id="walletError"></p>
        <div class="form-actions">
          <button type="button" class="btn btn-ghost" data-account-act="cancel">取消</button>
          <button type="submit" class="btn btn-primary">${isRecharge ? '生成支付宝充值二维码' : '确认提现'}</button>
        </div>
      </form>`;
  }

  function renderAccount() {
    const a = accountInfo;
    const box = $('#accountBody');
    if (!a) return;
    if (accountPanel === 'edit') {
      box.innerHTML = editFormHtml();
      setTimeout(() => { const el = $('#accEditName'); if (el) el.focus(); }, 60);
      return;
    }
    const initial = (a.name || a.account || 'G').slice(0, 1).toUpperCase();
    const hasId = !!(a.idNo && a.idNo.length);
    box.innerHTML = `
      <div class="account-hero">
        <span class="account-avatar">${esc(initial)}</span>
        <div class="account-hero-info">
          <strong>${esc(a.name || a.account)} <em class="account-badge ${hasId ? 'verified' : ''}">${hasId ? '已实名' : '未实名'}</em></strong>
          <span>账号 ${esc(a.account)} · UID ${esc(a.uid || '—')}</span>
        </div>
        <button type="button" class="btn btn-outline btn-sm" data-account-act="edit">编辑身份资料</button>
      </div>
      <div class="account-section">
        <h3>账户信息</h3>
        <div class="account-rows">
          <div class="account-row"><span>登录账号</span><b>${esc(a.account)}</b></div>
          <div class="account-row"><span>用户UID</span><b>${esc(a.uid || '—')}</b></div>
          <div class="account-row"><span>用户名称</span><b>${esc(a.name || '—')}</b></div>
          <div class="account-row"><span>手机号</span><b>${esc(a.phone || '未绑定')}</b></div>
        </div>
      </div>
      <div class="account-section">
        <h3>身份信息</h3>
        <div class="account-rows">
          <div class="account-row"><span>证件类型</span><b>IDENTITY_CARD（居民身份证）</b></div>
          <div class="account-row"><span>证件号码</span><b>${hasId ? esc(maskIdNo(a.idNo)) : '未填写'}</b></div>
        </div>
      </div>
      <div class="account-section balance-section">
        <h3>账户余额</h3>
        <div class="balance-row">
          <div class="balance-amount"><small>¥</small>${formatAmount(a.balance)}</div>
          <div class="balance-actions">
            <button type="button" class="link-btn" data-account-act="recharge">充值</button>
            <button type="button" class="link-btn" data-account-act="withdraw">提现</button>
          </div>
        </div>
        ${(accountPanel === 'recharge' || accountPanel === 'withdraw') ? walletFormHtml() : ''}
        <p class="balance-note">充值使用支付宝沙箱扫码支付，不会产生真实扣款；提现为演示操作。新用户注册赠送 ¥100 新人礼金。</p>
      </div>`;
    if (accountPanel === 'recharge' || accountPanel === 'withdraw') {
      setTimeout(() => { const el = $('#walletAmount'); if (el) el.focus(); }, 60);
    }
  }

  async function submitAccountEdit(e) {
    e.preventDefault();
    const err = $('#accEditError');
    const name = $('#accEditName').value.trim();
    const phone = $('#accEditPhone').value.trim();
    const idNo = $('#accEditIdNo').value.trim();
    if (!name) { err.textContent = '请填写用户名称'; err.classList.remove('hidden'); return; }
    if (phone && !/^[\d+\-\s]{6,}$/.test(phone)) { err.textContent = '请填写正确的手机号'; err.classList.remove('hidden'); return; }
    if (idNo && !/^(\d{15}|\d{17}[\dXx])$/.test(idNo)) { err.textContent = '请输入正确的 15 位或 18 位居民身份证号码'; err.classList.remove('hidden'); return; }
    try {
      const data = await api('/api/account/profile', { method: 'POST', auth: true, body: { name: name, phone: phone, idNo: idNo } });
      accountInfo = data.user || accountInfo;
      localWrite(SESSION_KEY, accountInfo);
      updateAuthUI();
      accountPanel = 'view';
      renderAccount();
      toast('身份资料已保存');
    } catch (error) {
      err.textContent = error.message || '保存失败';
      err.classList.remove('hidden');
    }
  }

  async function submitWallet(e) {
    e.preventDefault();
    const isRecharge = accountPanel === 'recharge';
    const err = $('#walletError');
    const btn = e.target.querySelector('button[type="submit"]');
    const raw = $('#walletAmount').value.trim();
    const yuan = Number(raw);
    if (!raw || !isFinite(yuan) || yuan <= 0) { err.textContent = '请输入大于 0 的金额'; err.classList.remove('hidden'); return; }
    const cents = Math.round(yuan * 100);
    if (cents < 1 || cents > 100000000) { err.textContent = '单笔金额需在 0.01 ~ 1,000,000 元之间'; err.classList.remove('hidden'); return; }
    if (!isRecharge && cents > (accountInfo.balanceCents || 0)) { err.textContent = '提现金额不能超过账户余额'; err.classList.remove('hidden'); return; }
    err.classList.add('hidden');
    if (btn) btn.disabled = true;
    try {
      if (isRecharge) {
        const data = await api('/api/wallet/recharge/qrcode', { method: 'POST', auth: true, body: { amountCents: cents } });
        if (!data.recharge || !data.recharge.qrCode) throw new Error('未获取到支付宝充值二维码');
        openRechargePayModal(data.recharge);
        return;
      }
      const data = await api('/api/wallet/withdraw', { method: 'POST', auth: true, body: { amountCents: cents } });
      accountInfo = data.user || accountInfo;
      localWrite(SESSION_KEY, accountInfo);
      updateAuthUI();
      accountPanel = 'view';
      renderAccount();
      toast('提现成功，已转出 ¥' + formatAmount(cents / 100));
    } catch (error) {
      err.textContent = error.message || '操作失败';
      err.classList.remove('hidden');
    } finally {
      if (btn) btn.disabled = false;
    }
  }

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
  function closeAuth() { $('#authOverlay').classList.add('hidden'); syncBodyOverflow(); }

  function updateAuthUI() {
    const session = getSession();
    $('#loginBtn').classList.toggle('hidden', !!session);
    $('#userMenu').classList.toggle('hidden', !session);
    if (!session) $('#notifyBtn').classList.add('hidden');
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
      startOrderNotifyPolling();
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
      if (btn) {
        if (!getToken()) { toast('请先登录后再加购'); openAuth('login'); return; }
        changeCart(btn.dataset.id, 1).then(() => openDrawer());
        return;
      }
      const card = e.target.closest('.product-card');
      if (card && card.dataset.id) openDetail(card.dataset.id);
    });
    $('#productGrid').addEventListener('keydown', (e) => {
      if (e.key !== 'Enter') return;
      const card = e.target.closest('.product-card');
      if (card && card.dataset.id) openDetail(card.dataset.id);
    });
    $('#flashGrid').addEventListener('click', (e) => {
      const item = e.target.closest('.flash-item');
      if (item && item.dataset.id) openDetail(item.dataset.id);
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

    /* 商品详情 */
    $('#detailClose').addEventListener('click', closeDetail);
    $('#detailOverlay').addEventListener('click', (e) => { if (e.target === $('#detailOverlay')) closeDetail(); });
    $('#detailBody').addEventListener('click', (e) => {
      const btn = e.target.closest('[data-detail-act]');
      if (!btn || !detailProductId) return;
      const p = findProduct(detailProductId);
      if (!p) return;
      const act = btn.dataset.detailAct;
      const maxQty = Math.max(1, Math.min(99, Number(p.stock) || 99));
      if (act === 'minus') {
        detailQty = Math.max(1, detailQty - 1);
        updateDetailQty(p);
      } else if (act === 'plus') {
        if (detailQty >= maxQty) { toast('已达库存上限'); return; }
        detailQty = Math.min(maxQty, detailQty + 1);
        updateDetailQty(p);
      } else if (act === 'add') {
        if (!getToken()) { closeDetail(); toast('请先登录后再加购'); openAuth('login'); return; }
        changeCart(p.id, detailQty).then(() => toast('已加入购物车'));
      } else if (act === 'buy') {
        if (!getToken()) { closeDetail(); toast('请先登录后再购买'); openAuth('login'); return; }
        closeDetail();
        openCheckout({ type: 'direct', id: p.id, qty: detailQty });
      }
    });

    /* 购物车抽屉 */
    $('#notifyBtn').addEventListener('click', openOrders);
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
    $('#checkoutBtn').addEventListener('click', () => {
      if (!cart.count) return toast('购物车还是空的');
      if (!getToken()) { closeDrawer(); toast('请先登录后再结算'); openAuth('login'); return; }
      closeDrawer();
      openCheckout({ type: 'cart' });
    });

    /* 确认订单 */
    $('#checkoutClose').addEventListener('click', closeCheckout);
    $('#checkoutOverlay').addEventListener('click', (e) => { if (e.target === $('#checkoutOverlay')) closeCheckout(); });
    $('#checkoutManageAddr').addEventListener('click', () => openAddresses('checkout'));
    $('#checkoutAddresses').addEventListener('change', (e) => {
      const radio = e.target.closest('input[name="checkoutAddr"]');
      if (!radio) return;
      checkoutAddrId = radio.value;
      $$('#checkoutAddresses .address-option').forEach((el) => el.classList.toggle('active', el.dataset.id === checkoutAddrId));
    });
    $('#checkoutAddresses').addEventListener('click', (e) => {
      if (e.target.closest('#checkoutAddAddr')) openAddresses('checkout', true);
    });
    $('#checkoutPayMethods').addEventListener('change', (e) => {
      const radio = e.target.closest('input[name="checkoutPay"]');
      if (!radio) return;
      checkoutPayMethod = radio.value === 'alipay' ? 'alipay' : 'balance';
      $$('#checkoutPayMethods .pay-method-option').forEach((el) => el.classList.toggle('active', el.dataset.pay === checkoutPayMethod));
    });
    $('#submitOrderBtn').addEventListener('click', submitOrder);

    /* 支付宝扫码支付弹窗 */
    $('#payClose').addEventListener('click', closePayModal);
    $('#payCloseBtn').addEventListener('click', closePayModal);
    $('#payOverlay').addEventListener('click', (e) => { if (e.target === $('#payOverlay')) closePayModal(); });
    $('#payRefreshBtn').addEventListener('click', () => checkPayStatus(false));

    /* 收货地址管理 */
    $('#addressClose').addEventListener('click', closeAddresses);
    $('#addressOverlay').addEventListener('click', (e) => { if (e.target === $('#addressOverlay')) closeAddresses(); });
    $('#addAddressBtn').addEventListener('click', () => openAddressForm(null));
    $('#addrCancelBtn').addEventListener('click', closeAddressForm);
    $('#addressForm').addEventListener('submit', submitAddress);
    $('#addressList').addEventListener('click', (e) => {
      const btn = e.target.closest('[data-addr-act]');
      if (!btn) return;
      addressAction(btn.dataset.addrAct, btn.dataset.id);
    });

    /* 身份信息 / 账户余额 */
    $('#accountClose').addEventListener('click', closeAccount);
    $('#accountOverlay').addEventListener('click', (e) => { if (e.target === $('#accountOverlay')) closeAccount(); });
    $('#accountBody').addEventListener('click', (e) => {
      const chip = e.target.closest('.wallet-chip');
      if (chip) {
        const input = $('#walletAmount');
        if (input) input.value = chip.dataset.walletAmount;
        $$('#accountBody .wallet-chip').forEach((b) => b.classList.toggle('active', b === chip));
        return;
      }
      const btn = e.target.closest('[data-account-act]');
      if (!btn) return;
      const act = btn.dataset.accountAct;
      if (act === 'edit') { accountPanel = 'edit'; renderAccount(); }
      else if (act === 'recharge' || act === 'withdraw') { accountPanel = act; renderAccount(); }
      else { accountPanel = 'view'; renderAccount(); }
    });
    $('#accountBody').addEventListener('submit', (e) => {
      if (e.target.id === 'accountEditForm') submitAccountEdit(e);
      else if (e.target.id === 'walletForm') submitWallet(e);
    });

    /* 我的订单 */
    $('#ordersClose').addEventListener('click', closeOrders);
    $('#ordersOverlay').addEventListener('click', (e) => { if (e.target === $('#ordersOverlay')) closeOrders(); });
    $('#ordersList').addEventListener('click', (e) => {
      const btn = e.target.closest('[data-order-act]');
      if (!btn) return;
      btn.disabled = true;
      orderAction(btn.dataset.id, btn.dataset.orderAct).finally(() => { btn.disabled = false; });
    });

    /* 登录 / 注册 */
    $('#loginBtn').addEventListener('click', () => openAuth('login'));
    $('#authClose').addEventListener('click', closeAuth);
    $('#authOverlay').addEventListener('click', (e) => { if (e.target === $('#authOverlay')) closeAuth(); });
    $$('.auth-tabs button').forEach((b) => b.addEventListener('click', () => openAuth(b.dataset.mode)));
    $('#authForm').addEventListener('submit', submitAuth);

    /* 用户菜单 */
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
        if (getToken()) api('/api/auth/logout', { method: 'POST', auth: true }).catch(() => {});
        clearSession();
        toast('已退出登录');
      } else if (action === 'coupons') {
        toast('已领取 ' + localRead(COUPON_KEY, []).length + ' 张优惠券');
      } else if (action === 'account') {
        openAccount();
      } else if (action === 'orders') {
        openOrders();
      } else if (action === 'addresses') {
        openAddresses(null);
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
      if (!$('#addressOverlay').classList.contains('hidden') &&
          !$('#addressForm').classList.contains('hidden')) { closeAddressForm(); return; }
      closeAddresses(); closeOrders(); closeAccount(); closeCheckout(); closeDetail(); closeAuth(); closeDrawer();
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
    if (getToken()) {
      try {
        const me = await api('/api/auth/me', { auth: true });
        if (me && me.user) { localWrite(SESSION_KEY, me.user); updateAuthUI(); }
        await refreshCart(true);
        startOrderNotifyPolling();
      } catch (e) { /* 401 时 api() 已清空登录态与购物车界面 */ }
    } else {
      clearSession();
    }
  }

  init();
})();