/* 极客选品 · 商家后台
 * 所有经营数据均来自 C 后端 /api/admin/* 接口，管理员登录态保存在 localStorage。
 */
(function () {
  'use strict';

  const $ = (sel) => document.querySelector(sel);
  const $$ = (sel) => Array.from(document.querySelectorAll(sel));

  const API_BASE = String((window.ECOM_CONFIG && window.ECOM_CONFIG.apiBaseUrl) || 'http://127.0.0.1:8080').replace(/\/+$/, '');
  const TOKEN_KEY = 'geekselect_admin_token_v1';
  const PAGE_SIZE = 10;

  const PAGE_META = {
    dashboard: { title: '数据看板', subtitle: '基于后端真实订单 / 用户 / 商品数据实时聚合' },
    orders: { title: '订单管理', subtitle: '查看全部用户订单，处理发货、完成与取消' },
    products: { title: '商品管理', subtitle: '维护商品价格与库存，修改后实时同步到商城前台' },
    users: { title: '用户管理', subtitle: '查看注册用户资料、账户余额与消费情况' },
    recharges: { title: '充值记录', subtitle: '查看支付宝扫码充值记录与到账状态' }
  };

  const STATUS_META = {
    unpaid: { text: '待支付', cls: 'unpaid' },
    pending_ship: { text: '待发货', cls: 'pending_ship' },
    shipped: { text: '已发货', cls: 'shipped' },
    done: { text: '已完成', cls: 'done' },
    cancelled: { text: '已取消', cls: 'cancelled' }
  };

  const CATEGORY_LABELS = {
    phone: '手机通讯',
    audio: '影音耳机',
    computer: '电脑办公',
    wearable: '智能穿戴',
    accessory: '键鼠配件',
    camera: '摄影摄像'
  };

  const DONUT_COLORS = {
    unpaid: '#f5a623',
    pending_ship: '#4f6ef7',
    shipped: '#22b8cf',
    done: '#22c55e',
    cancelled: '#94a3b8'
  };

  const state = {
    page: 'dashboard',
    days: 7,
    overview: null,
    orders: [],
    products: [],
    productSummary: null,
    users: [],
    userSummary: null,
    recharges: [],
    rechargeSummary: null,
    orderQuery: '',
    orderStatus: 'all',
    orderPage: 1,
    userQuery: '',
    confirmAction: null
  };

  let toastTimer = null;
  let balanceBaseCents = 0;

  /* ---------------------- 基础工具 ---------------------- */
  function esc(v) {
    return String(v == null ? '' : v).replace(/[&<>"']/g, (c) => ({
      '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    }[c]));
  }

  function moneyFromCents(cents) {
    const n = Number(cents || 0) / 100;
    return '¥' + n.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  }

  function moneyYuan(yuan) {
    const n = Number(yuan || 0);
    return '¥' + n.toLocaleString('zh-CN', { minimumFractionDigits: n % 1 ? 2 : 0, maximumFractionDigits: 2 });
  }

  function compactMoney(cents) {
    const yuan = Number(cents || 0) / 100;
    if (yuan >= 10000) {
      const w = yuan / 10000;
      return '¥' + (Math.round(w * 10) / 10) + '万';
    }
    return '¥' + Math.round(yuan).toLocaleString('zh-CN');
  }

  function toast(message, type) {
    const el = $('#toast');
    if (!el) return;
    el.textContent = message;
    el.className = 'toast show' + (type ? ' ' + type : '');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => { el.className = 'toast' + (type ? ' ' + type : ''); }, 2800);
  }

  function getToken() {
    try { return localStorage.getItem(TOKEN_KEY) || ''; } catch (e) { return ''; }
  }
  function setToken(token) {
    try { localStorage.setItem(TOKEN_KEY, token); } catch (e) { /* noop */ }
  }
  function clearToken() {
    try { localStorage.removeItem(TOKEN_KEY); } catch (e) { /* noop */ }
  }

  function openModal(id) {
    const el = document.getElementById(id);
    if (el) el.classList.remove('hidden');
  }
  function closeModal(id) {
    const el = document.getElementById(id);
    if (el) el.classList.add('hidden');
  }
  function closeAllModals() {
    $$('.modal-overlay').forEach((el) => el.classList.add('hidden'));
    $('#sidebar').classList.remove('open');
  }

  /* ---------------------- API ---------------------- */
  async function api(path, options) {
    const opts = options || {};
    const headers = {};
    if (opts.body) headers['Content-Type'] = 'application/json';
    if (opts.auth !== false && getToken()) headers['Authorization'] = 'Bearer ' + getToken();

    let res;
    try {
      res = await fetch(API_BASE + path, {
        method: opts.method || 'GET',
        headers: headers,
        body: opts.body ? JSON.stringify(opts.body) : undefined
      });
    } catch (e) {
      throw new Error('无法连接后端服务，请确认本地后端已启动，且 config.js 地址正确');
    }

    let data = {};
    try { data = await res.json(); } catch (e) { /* 空响应 */ }
    if (!res.ok) {
      if (res.status === 401 && opts.auth !== false) {
        clearToken();
        showLogin();
        toast('登录已失效，请重新登录', 'error');
      }
      throw new Error(data.error || ('请求失败（' + res.status + '）'));
    }
    return data;
  }

  /* ---------------------- 登录 / 退出 ---------------------- */
  function showLogin() {
    $('#appView').classList.add('hidden');
    $('#loginView').classList.remove('hidden');
    closeAllModals();
    const msg = $('#loginError');
    if (msg) msg.classList.add('hidden');
  }

  function showApp(admin) {
    $('#loginView').classList.add('hidden');
    $('#appView').classList.remove('hidden');
    $('#adminName').textContent = '管理员 ' + ((admin && admin.account) || 'admin');
    navigate('dashboard');
  }

  async function doLogin(e) {
    e.preventDefault();
    const btn = $('#loginSubmit');
    const err = $('#loginError');
    const account = $('#loginAccount').value.trim();
    const password = $('#loginPassword').value;
    err.classList.add('hidden');
    btn.disabled = true;
    btn.textContent = '正在登录…';
    try {
      const data = await api('/api/admin/login', { method: 'POST', auth: false, body: { account: account, password: password } });
      setToken(data.token);
      $('#loginPassword').value = '';
      showApp(data.admin);
      toast('登录成功', 'success');
    } catch (ex) {
      err.textContent = ex.message || '登录失败';
      err.classList.remove('hidden');
    } finally {
      btn.disabled = false;
      btn.textContent = '登录后台';
    }
  }

  async function doLogout() {
    try {
      if (getToken()) await api('/api/admin/logout', { method: 'POST' });
    } catch (e) { /* 即使后端不可达也清理本地登录态 */ }
    clearToken();
    showLogin();
    toast('已退出登录');
  }

  /* ---------------------- 导航与加载 ---------------------- */
  function navigate(page) {
    if (!PAGE_META[page]) page = 'dashboard';
    state.page = page;
    const meta = PAGE_META[page];
    $('#pageTitle').textContent = meta.title;
    $('#pageSubtitle').textContent = meta.subtitle;
    $$('.nav-item').forEach((btn) => btn.classList.toggle('active', btn.dataset.page === page));
    $$('.page').forEach((el) => el.classList.toggle('hidden', el.id !== 'page-' + page));
    $('#sidebar').classList.remove('open');
    loadCurrentPage();
  }

  async function loadCurrentPage() {
    try {
      if (state.page === 'dashboard') await loadOverview();
      else if (state.page === 'orders') await loadOrders();
      else if (state.page === 'products') await loadProducts();
      else if (state.page === 'users') await loadUsers();
      else if (state.page === 'recharges') await loadRecharges();
    } catch (ex) {
      toast(ex.message || '数据加载失败', 'error');
      showPageError(ex.message || '数据加载失败');
    }
  }

  function showPageError(message) {
    const map = {
      dashboard: ['#trendChart', '#statusChart', '#topProducts', '#topUsers', '#recentOrdersBody'],
      orders: ['#ordersBody'],
      products: ['#productsBody'],
      users: ['#usersBody'],
      recharges: ['#rechargesBody']
    };
    (map[state.page] || []).forEach((sel) => {
      const el = $(sel);
      if (!el) return;
      if (el.tagName === 'TBODY') {
        const cols = state.page === 'orders' ? 6 : state.page === 'products' ? 8 : state.page === 'users' ? 8 : state.page === 'recharges' ? 6 : 6;
        el.innerHTML = '<tr><td colspan="' + cols + '"><div class="error-box">' + esc(message) + '</div></td></tr>';
      } else {
        el.innerHTML = '<div class="error-box">' + esc(message) + '</div>';
      }
    });
  }

  function updatePendingBadge(summary) {
    const badge = $('#orderPendingBadge');
    if (!badge || !summary) return;
    const count = Number(summary.pendingShipCount || 0) + Number(summary.pendingPayCount || 0);
    badge.textContent = count > 99 ? '99+' : String(count);
    badge.classList.toggle('hidden', count === 0);
  }

  /* ---------------------- 数据看板 ---------------------- */
  async function loadOverview() {
    $('#trendChart').innerHTML = '<div class="loading-box">正在加载数据…</div>';
    $('#statusChart').innerHTML = '<div class="loading-box">正在加载数据…</div>';
    const data = await api('/api/admin/overview?days=' + state.days);
    state.overview = data;
    updatePendingBadge(data.summary);
    renderOverview(data);
  }

  function renderOverview(data) {
    const s = data.summary || {};
    $('#kpiOrders').textContent = Number(s.orderCount || 0).toLocaleString('zh-CN');
    $('#kpiOrdersSub').textContent = '已完成 ' + (s.doneCount || 0) + ' 笔 · 已取消 ' + (s.cancelledCount || 0) + ' 笔';
    $('#kpiPaid').textContent = moneyFromCents(s.paidAmountCents);
    $('#kpiPaidSub').textContent = '有效支付订单 ' + (s.paidOrderCount || 0) + ' 笔';
    $('#kpiPending').textContent = Number(s.pendingShipCount || 0).toLocaleString('zh-CN');
    $('#kpiPendingSub').textContent = '待支付 ' + (s.pendingPayCount || 0) + ' 笔 · 已发货 ' + (s.shippedCount || 0) + ' 笔';
    $('#kpiUsers').textContent = Number(s.userCount || 0).toLocaleString('zh-CN');
    $('#kpiUsersSub').textContent = '账户余额合计 ' + moneyFromCents(s.totalBalanceCents);

    renderTrendChart(data.trend || []);
    renderStatusDonut(data.statusDistribution || []);
    renderTopProducts(data.topProducts || []);
    renderTopUsers(data.topUsers || []);
    renderRecentOrders(data.recentOrders || []);
  }

  function niceCeil(v) {
    if (!v || v <= 0) return 1;
    const exp = Math.pow(10, Math.floor(Math.log10(v)));
    const frac = v / exp;
    let nice;
    if (frac <= 1) nice = 1;
    else if (frac <= 2) nice = 2;
    else if (frac <= 5) nice = 5;
    else nice = 10;
    return nice * exp;
  }

  function svgSmoothPath(pts) {
    if (!pts.length) return '';
    let d = 'M' + pts[0].x.toFixed(1) + ',' + pts[0].y.toFixed(1);
    for (let i = 1; i < pts.length; i++) {
      const prev = pts[i - 1];
      const cur = pts[i];
      const cx = ((prev.x + cur.x) / 2).toFixed(1);
      d += ' C' + cx + ',' + prev.y.toFixed(1) + ' ' + cx + ',' + cur.y.toFixed(1) + ' ' + cur.x.toFixed(1) + ',' + cur.y.toFixed(1);
    }
    return d;
  }

  function renderTrendChart(trend) {
    const box = $('#trendChart');
    if (!trend.length) {
      box.innerHTML = '<div class="empty-box">暂无趋势数据</div>';
      return;
    }
    const W = 760, H = 300, padL = 58, padR = 40, padT = 22, padB = 40;
    const cw = W - padL - padR, ch = H - padT - padB;
    const maxAmount = niceCeil(Math.max.apply(null, trend.map((d) => Number(d.paidAmountCents || 0) / 100)));
    const maxOrders = niceCeil(Math.max.apply(null, trend.map((d) => Number(d.orders || 0))));
    const n = trend.length;
    const xAt = (i) => padL + (n === 1 ? cw / 2 : (cw * i) / (n - 1));
    const baseY = padT + ch;

    let parts = [];
    parts.push('<svg viewBox="0 0 ' + W + ' ' + H + '" role="img" aria-label="销售趋势图">');
    parts.push('<defs>');
    parts.push('<linearGradient id="trendArea" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#3b5bdb" stop-opacity=".22"/><stop offset="1" stop-color="#3b5bdb" stop-opacity=".02"/></linearGradient>');
    parts.push('</defs>');

    // 横向网格与左右坐标轴刻度
    for (let i = 0; i <= 4; i++) {
      const y = padT + (ch * i) / 4;
      const amt = (maxAmount * (4 - i)) / 4;
      const ord = (maxOrders * (4 - i)) / 4;
      parts.push('<line x1="' + padL + '" y1="' + y.toFixed(1) + '" x2="' + (W - padR) + '" y2="' + y.toFixed(1) + '" stroke="#edf1f8" stroke-width="1"/>');
      parts.push('<text x="' + (padL - 10) + '" y="' + (y + 4).toFixed(1) + '" text-anchor="end" font-size="11" fill="#96a1b6">' + esc('¥' + Math.round(amt).toLocaleString('zh-CN')) + '</text>');
      parts.push('<text x="' + (W - padR + 10) + '" y="' + (y + 4).toFixed(1) + '" text-anchor="start" font-size="11" fill="#96a1b6">' + Math.round(ord) + '</text>');
    }

    // 柱状图：订单数
    const barW = Math.min(24, Math.max(8, (cw / n) * 0.34));
    trend.forEach((d, i) => {
      const x = xAt(i);
      const ord = Number(d.orders || 0);
      const h = ord <= 0 ? 0 : Math.max(2, (ord / maxOrders) * ch);
      if (h > 0) {
        parts.push('<rect x="' + (x - barW / 2).toFixed(1) + '" y="' + (baseY - h).toFixed(1) + '" width="' + barW.toFixed(1) + '" height="' + h.toFixed(1) + '" rx="' + Math.min(4, barW / 3).toFixed(1) + '" fill="#ffb6bf" opacity=".82"><title>' + esc(d.date + ' 订单数：' + ord) + '</title></rect>');
      }
    });

    // 折线与面积：支付金额
    const pts = trend.map((d, i) => ({
      x: xAt(i),
      y: baseY - (Number(d.paidAmountCents || 0) / 100 / maxAmount) * ch,
      raw: d
    }));
    const linePath = svgSmoothPath(pts);
    if (pts.length > 1) {
      const areaPath = linePath + ' L' + pts[pts.length - 1].x.toFixed(1) + ',' + baseY + ' L' + pts[0].x.toFixed(1) + ',' + baseY + ' Z';
      parts.push('<path d="' + areaPath + '" fill="url(#trendArea)"/>');
    }
    parts.push('<path d="' + linePath + '" fill="none" stroke="#3b5bdb" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"/>');
    pts.forEach((p) => {
      parts.push('<circle cx="' + p.x.toFixed(1) + '" cy="' + p.y.toFixed(1) + '" r="3.6" fill="#fff" stroke="#3b5bdb" stroke-width="2"><title>' + esc(p.raw.date + ' 支付金额：' + moneyFromCents(p.raw.paidAmountCents)) + '</title></circle>');
    });

    // X 轴日期
    const step = n > 15 ? 5 : n > 10 ? 2 : 1;
    trend.forEach((d, i) => {
      if (i % step !== 0 && i !== n - 1) return;
      parts.push('<text x="' + xAt(i).toFixed(1) + '" y="' + (H - 12) + '" text-anchor="middle" font-size="11" fill="#96a1b6">' + esc(d.label || d.date) + '</text>');
    });

    parts.push('</svg>');
    box.innerHTML = parts.join('');
  }

  function renderStatusDonut(dist) {
    const box = $('#statusChart');
    const total = dist.reduce((sum, x) => sum + Number(x.count || 0), 0);
    const r = 62, cx = 110, cy = 110, sw = 24;
    const circ = 2 * Math.PI * r;
    let offset = 0;
    let segments = '';
    if (total > 0) {
      dist.forEach((s) => {
        const count = Number(s.count || 0);
        if (count <= 0) return;
        const len = (count / total) * circ;
        const gap = len > 6 ? 2 : 0;
        const drawLen = Math.max(0, len - gap);
        segments += '<circle cx="' + cx + '" cy="' + cy + '" r="' + r + '" fill="none" stroke="' + (DONUT_COLORS[s.key] || '#94a3b8') + '" stroke-width="' + sw + '" stroke-dasharray="' + drawLen.toFixed(2) + ' ' + (circ - drawLen).toFixed(2) + '" stroke-dashoffset="' + (-offset).toFixed(2) + '" transform="rotate(-90 ' + cx + ' ' + cy + ')"><title>' + esc(s.label + '：' + count) + '</title></circle>';
        offset += len;
      });
    } else {
      segments = '<circle cx="' + cx + '" cy="' + cy + '" r="' + r + '" fill="none" stroke="#edf1f8" stroke-width="' + sw + '"/>';
    }

    let legend = '';
    dist.forEach((s) => {
      const count = Number(s.count || 0);
      const pct = total > 0 ? Math.round((count / total) * 100) : 0;
      legend += '<div class="donut-legend-item"><i style="background:' + (DONUT_COLORS[s.key] || '#94a3b8') + '"></i><span>' + esc(s.label) + '</span><b>' + count + ' · ' + pct + '%</b></div>';
    });

    box.innerHTML =
      '<svg class="donut-svg" viewBox="0 0 220 220" role="img" aria-label="订单状态分布">' +
        '<circle cx="110" cy="110" r="' + r + '" fill="none" stroke="#f1f4fa" stroke-width="' + sw + '"/>' +
        segments +
        '<text x="110" y="103" text-anchor="middle" font-size="12" fill="#8b96ac">订单总数</text>' +
        '<text x="110" y="131" text-anchor="middle" font-size="28" font-weight="800" fill="#1b2238">' + total + '</text>' +
      '</svg>' +
      '<div class="donut-legend">' + legend + '</div>';
  }

  function renderTopProducts(items) {
    const box = $('#topProducts');
    if (!items.length) {
      box.innerHTML = '<div class="empty-box">暂无有效支付订单</div>';
      return;
    }
    const max = Math.max.apply(null, items.map((x) => Number(x.amountCents || 0)).concat([1]));
    box.innerHTML = items.map((p, i) => {
      const pct = Math.max(3, Math.round((Number(p.amountCents || 0) / max) * 100));
      return '<div class="rank-item' + (i < 3 ? ' top' + (i + 1) : '') + '">' +
        '<span class="rank-no">' + (i + 1) + '</span>' +
        '<img class="rank-thumb" src="' + esc(p.image) + '" alt="' + esc(p.name) + '" loading="lazy">' +
        '<div class="rank-main"><span class="rank-title">' + esc(p.name) + '</span>' +
          '<span class="rank-sub">售出 ' + Number(p.qty || 0) + ' 件</span>' +
          '<div class="rank-bar-line"><i style="width:' + pct + '%"></i></div></div>' +
        '<div class="rank-value">' + moneyFromCents(p.amountCents) + '</div>' +
        '</div>';
    }).join('');
  }

  function renderTopUsers(items) {
    const box = $('#topUsers');
    if (!items.length) {
      box.innerHTML = '<div class="empty-box">暂无用户消费数据</div>';
      return;
    }
    const max = Math.max.apply(null, items.map((x) => Number(x.amountCents || 0)).concat([1]));
    box.innerHTML = items.map((u, i) => {
      const pct = Math.max(3, Math.round((Number(u.amountCents || 0) / max) * 100));
      const initial = String(u.name || u.account || 'U').trim().charAt(0).toUpperCase() || 'U';
      return '<div class="rank-item rank-user-bar' + (i < 3 ? ' top' + (i + 1) : '') + '">' +
        '<span class="rank-no">' + (i + 1) + '</span>' +
        '<span class="rank-avatar">' + esc(initial) + '</span>' +
        '<div class="rank-main"><span class="rank-title">' + esc(u.name || u.account) + '</span>' +
          '<span class="rank-sub">' + esc(u.account) + ' · ' + Number(u.orderCount || 0) + ' 笔有效支付订单</span>' +
          '<div class="rank-bar-line"><i style="width:' + pct + '%"></i></div></div>' +
        '<div class="rank-value">' + moneyFromCents(u.amountCents) + '</div>' +
        '</div>';
    }).join('');
  }

  function statusBadge(displayStatus) {
    const m = STATUS_META[displayStatus] || { text: displayStatus || '—', cls: '' };
    return '<span class="badge ' + m.cls + '">' + esc(m.text) + '</span>';
  }

  function payMethodBadge(method) {
    return method === 'alipay'
      ? '<span class="badge pay-alipay">支付宝</span>'
      : '<span class="badge pay-balance">余额</span>';
  }

  function renderRecentOrders(orders) {
    const body = $('#recentOrdersBody');
    if (!orders.length) {
      body.innerHTML = '<tr><td colspan="6"><div class="empty-box">暂无订单</div></td></tr>';
      return;
    }
    body.innerHTML = orders.map((o) => {
      const first = (o.items && o.items[0]) || {};
      return '<tr>' +
        '<td><span class="cell-strong cell-mono">' + esc(o.id) + '</span><span class="cell-sub">' + esc(o.createdAt) + '</span></td>' +
        '<td><div class="user-cell"><span class="avatar-mini">' + esc(String(o.buyerName || o.account || 'U').charAt(0)) + '</span><div><span class="cell-strong">' + esc(o.buyerName || o.account) + '</span><span class="cell-sub">' + esc(o.account) + '</span></div></div></td>' +
        '<td><div class="cell-strong ellipsis">' + esc(first.name || '—') + '</div><span class="cell-sub">共 ' + Number(o.count || 0) + ' 件</span></td>' +
        '<td><span class="money">' + moneyFromCents(Number(o.total || 0) * 100) + '</span><span class="cell-sub">' + payMethodBadge(o.payMethod) + '</span></td>' +
        '<td>' + statusBadge(o.displayStatus) + '</td>' +
        '<td><span class="muted">' + esc(o.createdAt) + '</span></td>' +
        '</tr>';
    }).join('');
  }

  /* ---------------------- 订单管理 ---------------------- */
  async function loadOrders() {
    $('#ordersBody').innerHTML = '<tr><td colspan="6"><div class="loading-box">正在加载订单…</div></td></tr>';
    const data = await api('/api/admin/orders');
    state.orders = data.orders || [];
    renderOrders();
  }

  function filteredOrders() {
    const q = state.orderQuery.trim().toLowerCase();
    return state.orders.filter((o) => {
      if (state.orderStatus !== 'all' && o.displayStatus !== state.orderStatus) return false;
      if (!q) return true;
      const hay = [o.id, o.account, o.buyerName, o.address && o.address.name, o.address && o.address.phone, o.tradeNo]
        .join(' ').toLowerCase();
      return hay.indexOf(q) !== -1;
    });
  }

  function renderOrders() {
    const list = filteredOrders();
    const total = list.length;
    const pages = Math.max(1, Math.ceil(total / PAGE_SIZE));
    if (state.orderPage > pages) state.orderPage = pages;
    if (state.orderPage < 1) state.orderPage = 1;
    const rows = list.slice((state.orderPage - 1) * PAGE_SIZE, state.orderPage * PAGE_SIZE);
    $('#orderCountText').textContent = '共 ' + total + ' 笔订单' + (state.orderQuery || state.orderStatus !== 'all' ? '（已筛选）' : '');
    const body = $('#ordersBody');
    if (!rows.length) {
      body.innerHTML = '<tr><td colspan="6"><div class="empty-box">没有符合筛选条件的订单</div></td></tr>';
    } else {
      body.innerHTML = rows.map((o) => {
        const items = o.items || [];
        const thumbs = items.slice(0, 2).map((it) => '<img src="' + esc(it.image) + '" alt="' + esc(it.name) + '" loading="lazy">').join('');
        const firstName = items[0] ? items[0].name : '—';
        const extra = items.length > 1 ? ' 等 ' + items.length + ' 种商品' : '';
        let actions = '<button type="button" class="action-btn" data-order-action="detail" data-id="' + esc(o.id) + '">详情</button>';
        if (o.displayStatus === 'pending_ship') {
          actions += '<button type="button" class="action-btn success" data-order-action="ship" data-id="' + esc(o.id) + '">发货</button>';
          actions += '<button type="button" class="action-btn danger" data-order-action="cancel" data-id="' + esc(o.id) + '">取消</button>';
        } else if (o.status === 'shipped') {
          actions += '<button type="button" class="action-btn success" data-order-action="receive" data-id="' + esc(o.id) + '">完成订单</button>';
        }
        return '<tr>' +
          '<td><span class="cell-strong cell-mono">' + esc(o.id) + '</span><span class="cell-sub">' + esc(o.createdAt) + '</span></td>' +
          '<td><div class="user-cell"><span class="avatar-mini">' + esc(String(o.buyerName || o.account || 'U').charAt(0)) + '</span><div><span class="cell-strong">' + esc(o.buyerName || o.account) + '</span><span class="cell-sub">账号：' + esc(o.account) + '</span></div></div></td>' +
          '<td><div class="item-stack"><div class="item-thumbs">' + thumbs + '</div><div class="item-summary"><b>' + esc(firstName + extra) + '</b><small>共 ' + Number(o.count || 0) + ' 件商品</small></div></div></td>' +
          '<td><span class="money">' + moneyFromCents(Number(o.total || 0) * 100) + '</span><span class="cell-sub">' + payMethodBadge(o.payMethod) + '</span></td>' +
          '<td>' + statusBadge(o.displayStatus) +
            (o.displayStatus === 'pending_ship'
              ? '<button type="button" class="quick-ship-btn" data-order-action="ship" data-id="' + esc(o.id) + '">立即发货</button>'
              : '') +
            '</td>' +
          '<td><div class="row-actions">' + actions + '</div></td>' +
          '</tr>';
      }).join('');
    }
    renderPagination($('#ordersPagination'), total, state.orderPage, pages, (p) => {
      state.orderPage = p;
      renderOrders();
    });
  }

  function renderPagination(container, total, page, pages, onChange) {
    if (!container) return;
    if (pages <= 1) {
      container.innerHTML = '<span>第 1 / 1 页</span>';
      return;
    }
    container.innerHTML =
      '<span>共 ' + total + ' 条，每页 ' + PAGE_SIZE + ' 条</span>' +
      '<button type="button" data-page-go="prev"' + (page <= 1 ? ' disabled' : '') + '>上一页</button>' +
      '<span class="page-indicator">' + page + ' / ' + pages + '</span>' +
      '<button type="button" data-page-go="next"' + (page >= pages ? ' disabled' : '') + '>下一页</button>';
    const prev = container.querySelector('[data-page-go="prev"]');
    const next = container.querySelector('[data-page-go="next"]');
    if (prev) prev.addEventListener('click', () => onChange(page - 1));
    if (next) next.addEventListener('click', () => onChange(page + 1));
  }

  function findOrder(id) {
    return state.orders.find((o) => o.id === id) || (state.overview && state.overview.recentOrders || []).find((o) => o.id === id);
  }

  function triggerOrderAction(order, action) {
    if (!order) return;
    const isShip = action === 'ship';
    const isCancel = action === 'cancel';
    const isReceive = action === 'receive';
    const title = isShip ? '确认发货' : isCancel ? '取消订单' : '完成订单';
    const msg = isShip
      ? '确认将订单 ' + order.id + ' 标记为已发货吗？'
      : isCancel
        ? '确认取消订单 ' + order.id + ' 吗？取消后订单库存会恢复，且不可撤销。'
        : '确认订单 ' + order.id + ' 已送达并完成吗？' + (order.payMethod === 'balance' ? '余额支付订单会在此刻扣除用户账户余额。' : '');
    state.confirmAction = async () => {
      await api('/api/admin/order/action', { method: 'POST', body: { id: order.id, action: action } });
      toast(isShip ? '订单已发货' : isCancel ? '订单已取消' : '订单已完成', 'success');
      closeModal('orderModal');
      if (state.page === 'orders') await loadOrders();
      else if (state.page === 'dashboard') await loadOverview();
    };
    $('#confirmTitle').textContent = title;
    $('#confirmMessage').textContent = msg;
    openModal('confirmModal');
  }

  function openOrderDetail(order) {
    if (!order) return;
    const itemsHtml = (order.items || []).map((it) => {
      return '<div class="detail-item">' +
        '<img src="' + esc(it.image) + '" alt="' + esc(it.name) + '" loading="lazy">' +
        '<div class="di-main"><b>' + esc(it.name) + '</b><small>¥' + Number(it.price || 0).toLocaleString('zh-CN') + ' × ' + Number(it.qty || 0) + '</small></div>' +
        '<span class="di-price">' + moneyFromCents(Number(it.price || 0) * Number(it.qty || 0) * 100) + '</span>' +
        '</div>';
    }).join('') || '<div class="empty-box">无商品明细</div>';

    const addr = order.address || {};
    const actions = [];
    if (order.displayStatus === 'pending_ship') {
      actions.push('<button type="button" class="btn btn-primary btn-sm" data-detail-action="ship">发货</button>');
      actions.push('<button type="button" class="btn btn-danger btn-sm" data-detail-action="cancel">取消订单</button>');
    } else if (order.status === 'shipped') {
      actions.push('<button type="button" class="btn btn-primary btn-sm" data-detail-action="receive">完成订单</button>');
    }

    $('#orderDetailBody').innerHTML =
      '<div class="order-detail-grid">' +
        '<div>' +
          '<div class="detail-block"><h4>商品清单</h4><div class="detail-items">' + itemsHtml + '</div>' +
            '<div class="detail-line" style="margin-top:10px;padding-top:10px;border-top:1px dashed #e7ecf5"><span>订单总额</span><b>' + moneyFromCents(Number(order.total || 0) * 100) + '</b></div>' +
          '</div>' +
          '<div class="detail-block" style="margin-top:14px"><h4>收货信息</h4><div class="detail-address"><b>' + esc(addr.name || '—') + ' ' + esc(addr.phone || '') + '</b>' + esc((addr.region || '') + ' ' + (addr.detail || '')) + '</div></div>' +
        '</div>' +
        '<div>' +
          '<div class="detail-block"><h4>订单信息</h4>' +
            '<div class="detail-line"><span>订单号</span><b class="cell-mono">' + esc(order.id) + '</b></div>' +
            '<div class="detail-line"><span>订单状态</span><b>' + statusBadge(order.displayStatus) + '</b></div>' +
            '<div class="detail-line"><span>下单时间</span><b>' + esc(order.createdAt) + '</b></div>' +
            '<div class="detail-line"><span>下单用户</span><b>' + esc(order.buyerName || order.account) + '（' + esc(order.account) + '）</b></div>' +
            '<div class="detail-line"><span>支付方式</span><b>' + (order.payMethod === 'alipay' ? '支付宝扫码' : '账户余额') + '</b></div>' +
            '<div class="detail-line"><span>支付状态</span><b>' + (order.payMethod === 'alipay' ? (order.paid ? '已支付' : '未支付') : (order.status === 'done' ? '已扣余额' : '收货时扣余额')) + '</b></div>' +
            '<div class="detail-line"><span>支付宝交易号</span><b class="cell-mono">' + esc(order.tradeNo || '—') + '</b></div>' +
          '</div>' +
        '</div>' +
      '</div>' +
      (actions.length ? '<div class="modal-actions">' + actions.join('') + '</div>' : '');
    $('#orderDetailBody').dataset.orderId = order.id;
    openModal('orderModal');
  }

  /* ---------------------- 商品管理 ---------------------- */
  async function loadProducts() {
    $('#productsBody').innerHTML = '<tr><td colspan="8"><div class="loading-box">正在加载商品…</div></td></tr>';
    const data = await api('/api/admin/products');
    state.products = data.products || [];
    state.productSummary = data.summary || {};
    renderProducts();
  }

  function renderProducts() {
    const s = state.productSummary || {};
    const totalSold = state.products.reduce((sum, p) => sum + Number(p.soldQty || 0), 0);
    $('#productStats').innerHTML =
      '<div class="mini-stat"><span>商品总数</span><strong>' + Number(s.productCount || state.products.length) + ' 款</strong></div>' +
      '<div class="mini-stat"><span>有效售出件数</span><strong>' + totalSold.toLocaleString('zh-CN') + ' 件</strong></div>' +
      '<div class="mini-stat"><span>库存货值 / 预警</span><strong>' + moneyFromCents(s.inventoryValueCents) + ' <small style="font-size:12px;color:' + (Number(s.lowStockCount || 0) ? '#e12c45' : '#8a94a9') + ';font-weight:500">· 预警 ' + Number(s.lowStockCount || 0) + ' 款</small></strong></div>';

    const body = $('#productsBody');
    if (!state.products.length) {
      body.innerHTML = '<tr><td colspan="8"><div class="empty-box">暂无商品</div></td></tr>';
      return;
    }
    body.innerHTML = state.products.map((p) => {
      const low = Number(p.stock) <= 20;
      return '<tr>' +
        '<td><div class="product-cell"><img class="product-thumb" src="' + esc(p.image) + '" alt="' + esc(p.name) + '" loading="lazy"><div><b>' + esc(p.name) + '</b><small>' + esc(p.desc) + '</small></div></div></td>' +
        '<td><span class="muted">' + esc(CATEGORY_LABELS[p.category] || p.category) + '</span></td>' +
        '<td><span class="money">' + moneyYuan(p.price) + '</span></td>' +
        '<td><span class="muted">' + (Number(p.oldPrice) > 0 ? moneyYuan(p.oldPrice) : '—') + '</span></td>' +
        '<td><span class="cell-strong">' + Number(p.stock).toLocaleString('zh-CN') + '</span> <span class="badge ' + (low ? 'low' : 'ok') + '">' + (low ? '库存预警' : '库存充足') + '</span></td>' +
        '<td>' + Number(p.soldQty || 0).toLocaleString('zh-CN') + ' 件</td>' +
        '<td><span class="money">' + moneyFromCents(p.salesAmountCents) + '</span></td>' +
        '<td><button type="button" class="action-btn" data-product-edit="' + esc(p.id) + '">编辑</button></td>' +
        '</tr>';
    }).join('');
  }

  function openProductEdit(id) {
    const p = state.products.find((x) => x.id === id);
    if (!p) return;
    $('#productEditId').value = p.id;
    $('#productPrice').value = p.price;
    $('#productOldPrice').value = p.oldPrice;
    $('#productStock').value = p.stock;
    $('#productError').classList.add('hidden');
    $('#productEditHead').innerHTML =
      '<img src="' + esc(p.image) + '" alt="' + esc(p.name) + '">' +
      '<div><b>' + esc(p.name) + '</b><small>' + esc(p.desc) + '</small></div>';
    openModal('productModal');
  }

  async function submitProductForm(e) {
    e.preventDefault();
    const id = $('#productEditId').value;
    const price = parseInt($('#productPrice').value, 10);
    const oldPrice = parseInt($('#productOldPrice').value, 10);
    const stock = parseInt($('#productStock').value, 10);
    const err = $('#productError');
    err.classList.add('hidden');
    if (!Number.isFinite(price) || !Number.isFinite(oldPrice) || !Number.isFinite(stock)) {
      err.textContent = '请填写有效的数字';
      err.classList.remove('hidden');
      return;
    }
    try {
      await api('/api/admin/product/update', { method: 'POST', body: { id: id, price: price, oldPrice: oldPrice, stock: stock } });
      closeModal('productModal');
      toast('商品信息已保存', 'success');
      await loadProducts();
    } catch (ex) {
      err.textContent = ex.message || '保存失败';
      err.classList.remove('hidden');
    }
  }

  /* ---------------------- 用户管理 ---------------------- */
  async function loadUsers() {
    $('#usersBody').innerHTML = '<tr><td colspan="8"><div class="loading-box">正在加载用户…</div></td></tr>';
    const data = await api('/api/admin/users');
    state.users = data.users || [];
    state.userSummary = { summary: data.summary || {}, totalSpentCents: data.totalSpentCents || 0 };
    renderUsers();
  }

  function maskId(id) {
    if (!id) return '';
    const s = String(id);
    if (s.length < 8) return s;
    return s.slice(0, 4) + '**********' + s.slice(-4);
  }

  function filteredUsers() {
    const q = state.userQuery.trim().toLowerCase();
    if (!q) return state.users;
    return state.users.filter((u) => {
      const hay = [u.account, u.name, u.phone, u.uid, u.idNo].join(' ').toLowerCase();
      return hay.indexOf(q) !== -1;
    });
  }

  function renderUsers() {
    const s = (state.userSummary && state.userSummary.summary) || {};
    const spent = (state.userSummary && state.userSummary.totalSpentCents) || 0;
    $('#userStats').innerHTML =
      '<div class="mini-stat"><span>注册用户</span><strong>' + Number(s.userCount || state.users.length).toLocaleString('zh-CN') + ' 人</strong></div>' +
      '<div class="mini-stat"><span>账户余额总额</span><strong>' + moneyFromCents(s.totalBalanceCents) + '</strong></div>' +
      '<div class="mini-stat"><span>累计消费金额</span><strong>' + moneyFromCents(spent) + '</strong></div>';

    const list = filteredUsers();
    $('#userCountText').textContent = '共 ' + list.length + ' 位用户' + (state.userQuery ? '（已筛选）' : '');
    const body = $('#usersBody');
    if (!list.length) {
      body.innerHTML = '<tr><td colspan="8"><div class="empty-box">没有符合条件的用户</div></td></tr>';
      return;
    }
    body.innerHTML = list.map((u) => {
      const initial = String(u.name || u.account || 'U').trim().charAt(0).toUpperCase() || 'U';
      return '<tr>' +
        '<td><div class="user-cell"><span class="avatar-mini">' + esc(initial) + '</span><div><span class="cell-strong">' + esc(u.name || u.account) + '</span><span class="cell-sub">' + (u.idNo ? '身份证：' + esc(maskId(u.idNo)) : '未填写身份证') + '</span></div></div></td>' +
        '<td><span class="cell-strong">' + esc(u.account) + '</span><span class="cell-sub cell-mono">UID ' + esc(u.uid || '—') + '</span></td>' +
        '<td>' + (u.phone ? esc(u.phone) : '<span class="muted">未填写</span>') + '</td>' +
        '<td><span class="money">' + moneyFromCents(u.balanceCents) + '</span></td>' +
        '<td>' + Number(u.orderCount || 0) + ' 笔</td>' +
        '<td><span class="money">' + moneyFromCents(u.spentCents) + '</span></td>' +
        '<td>' + (u.lastOrderAt ? '<span class="muted">' + esc(u.lastOrderAt) + '</span>' : '<span class="muted">—</span>') + '</td>' +
        '<td><div class="row-actions">' +
          '<button type="button" class="action-btn" data-user-edit="' + esc(u.account) + '">编辑资料</button>' +
          '<button type="button" class="action-btn success" data-user-balance="' + esc(u.account) + '">调整余额</button>' +
        '</div></td>' +
        '</tr>';
    }).join('');
  }

  function openUserEdit(account) {
    const u = state.users.find((x) => x.account === account);
    if (!u) return;
    $('#userEditAccount').value = u.account;
    $('#userEditAccountLabel').textContent = u.account;
    $('#userNameInput').value = u.name || '';
    $('#userPhoneInput').value = u.phone || '';
    $('#userIdNoInput').value = u.idNo || '';
    $('#userError').classList.add('hidden');
    openModal('userModal');
  }

  async function submitUserForm(e) {
    e.preventDefault();
    const account = $('#userEditAccount').value;
    const name = $('#userNameInput').value.trim();
    const phone = $('#userPhoneInput').value.trim();
    const idNo = $('#userIdNoInput').value.trim();
    const err = $('#userError');
    err.classList.add('hidden');
    try {
      await api('/api/admin/user/update', { method: 'POST', body: { account: account, name: name, phone: phone, idNo: idNo } });
      closeModal('userModal');
      toast('用户资料已保存', 'success');
      await loadUsers();
    } catch (ex) {
      err.textContent = ex.message || '保存失败';
      err.classList.remove('hidden');
    }
  }

  function openBalanceEdit(account) {
    const u = state.users.find((x) => x.account === account);
    if (!u) return;
    balanceBaseCents = Number(u.balanceCents || 0);
    $('#balanceAccount').value = u.account;
    $('#balanceUserLabel').textContent = (u.name || u.account) + '（' + u.account + '）';
    $('#balanceCurrent').textContent = moneyFromCents(balanceBaseCents);
    $('#balanceDelta').value = '';
    $('#balancePreview').textContent = '调整后余额：—';
    $('#balanceError').classList.add('hidden');
    openModal('balanceModal');
  }

  function updateBalancePreview() {
    const raw = Number($('#balanceDelta').value);
    if (!Number.isFinite(raw) || $('#balanceDelta').value.trim() === '') {
      $('#balancePreview').textContent = '调整后余额：—';
      return;
    }
    const delta = Math.round(raw * 100);
    const next = balanceBaseCents + delta;
    $('#balancePreview').textContent = '调整后余额：' + moneyFromCents(next) + (next < 0 ? '（余额不足）' : '');
  }

  async function submitBalanceForm(e) {
    e.preventDefault();
    const account = $('#balanceAccount').value;
    const raw = Number($('#balanceDelta').value);
    const err = $('#balanceError');
    err.classList.add('hidden');
    if (!Number.isFinite(raw) || Math.round(raw * 100) === 0) {
      err.textContent = '请输入非 0 的调整金额';
      err.classList.remove('hidden');
      return;
    }
    const deltaCents = Math.round(raw * 100);
    try {
      await api('/api/admin/user/balance', { method: 'POST', body: { account: account, deltaCents: deltaCents } });
      closeModal('balanceModal');
      toast('余额已调整', 'success');
      await loadUsers();
    } catch (ex) {
      err.textContent = ex.message || '调整失败';
      err.classList.remove('hidden');
    }
  }

  /* ---------------------- 充值记录 ---------------------- */
  async function loadRecharges() {
    $('#rechargesBody').innerHTML = '<tr><td colspan="6"><div class="loading-box">正在加载充值记录…</div></td></tr>';
    const data = await api('/api/admin/recharges');
    state.recharges = data.recharges || [];
    state.rechargeSummary = data.summary || {};
    renderRecharges();
  }

  function renderRecharges() {
    const s = state.rechargeSummary || {};
    $('#rechargeStats').innerHTML =
      '<div class="mini-stat"><span>充值记录</span><strong>' + Number(s.count || state.recharges.length) + ' 笔</strong></div>' +
      '<div class="mini-stat"><span>已到账笔数</span><strong>' + Number(s.paidCount || 0) + ' 笔</strong></div>' +
      '<div class="mini-stat"><span>已到账金额</span><strong>' + moneyFromCents(s.paidTotalCents) + '</strong></div>';
    const body = $('#rechargesBody');
    if (!state.recharges.length) {
      body.innerHTML = '<tr><td colspan="6"><div class="empty-box">暂无充值记录</div></td></tr>';
      return;
    }
    body.innerHTML = state.recharges.map((r) => {
      return '<tr>' +
        '<td><span class="cell-strong cell-mono">' + esc(r.id) + '</span></td>' +
        '<td><div><span class="cell-strong">' + esc(r.buyerName || r.account) + '</span><span class="cell-sub">账号：' + esc(r.account) + '</span></div></td>' +
        '<td><span class="money">' + moneyFromCents(r.amountCents) + '</span></td>' +
        '<td><span class="badge ' + (r.paid ? 'done' : 'unpaid') + '">' + (r.paid ? '已到账' : '待支付') + '</span></td>' +
        '<td><span class="cell-mono muted">' + esc(r.tradeNo || '—') + '</span></td>' +
        '<td><span class="muted">' + esc(r.createdAt) + '</span></td>' +
        '</tr>';
    }).join('');
  }

  /* ---------------------- 事件绑定 ---------------------- */
  function bindEvents() {
    $('#loginForm').addEventListener('submit', doLogin);
    $('#logoutBtn').addEventListener('click', doLogout);
    $('#logoutSideBtn').addEventListener('click', doLogout);
    $('#refreshBtn').addEventListener('click', loadCurrentPage);
    $('#dashboardRefreshBtn').addEventListener('click', loadCurrentPage);
    $('#daysSelect').addEventListener('change', (e) => {
      state.days = parseInt(e.target.value, 10) || 7;
      loadCurrentPage();
    });

    $$('.nav-item').forEach((btn) => {
      btn.addEventListener('click', () => navigate(btn.dataset.page));
    });
    $('#mobileMenuBtn').addEventListener('click', () => $('#sidebar').classList.toggle('open'));
    $('#viewAllOrdersBtn').addEventListener('click', () => navigate('orders'));

    // 关闭弹窗
    $$('[data-close]').forEach((btn) => {
      btn.addEventListener('click', () => closeModal(btn.dataset.close));
    });
    $$('.modal-overlay').forEach((overlay) => {
      overlay.addEventListener('click', (e) => {
        if (e.target === overlay) overlay.classList.add('hidden');
      });
    });
    document.addEventListener('keydown', (e) => {
      if (e.key === 'Escape') closeAllModals();
    });

    // 修改密码
    $('#passwordBtn').addEventListener('click', () => {
      $('#passwordForm').reset();
      $('#passwordError').classList.add('hidden');
      openModal('passwordModal');
    });
    $('#passwordForm').addEventListener('submit', async (e) => {
      e.preventDefault();
      const oldp = $('#oldPassword').value;
      const newp = $('#newPassword').value;
      const conf = $('#confirmPassword').value;
      const err = $('#passwordError');
      err.classList.add('hidden');
      if (newp !== conf) {
        err.textContent = '两次输入的新密码不一致';
        err.classList.remove('hidden');
        return;
      }
      try {
        await api('/api/admin/password', { method: 'POST', body: { oldPassword: oldp, newPassword: newp } });
        closeModal('passwordModal');
        toast('管理员密码已修改', 'success');
      } catch (ex) {
        err.textContent = ex.message || '修改失败';
        err.classList.remove('hidden');
      }
    });

    // 确认弹窗
    $('#confirmOkBtn').addEventListener('click', async () => {
      const fn = state.confirmAction;
      if (!fn) return;
      const btn = $('#confirmOkBtn');
      btn.disabled = true;
      try {
        await fn();
        closeModal('confirmModal');
      } catch (ex) {
        toast(ex.message || '操作失败', 'error');
      } finally {
        btn.disabled = false;
        state.confirmAction = null;
      }
    });

    // 看板最近订单点击查看详情
    $('#recentOrdersBody').addEventListener('click', (e) => {
      const tr = e.target.closest('tr');
      if (!tr) return;
      const id = tr.querySelector('.cell-mono') && tr.querySelector('.cell-mono').textContent;
      const order = id && state.overview && (state.overview.recentOrders || []).find((o) => o.id === id);
      if (order) openOrderDetail(order);
    });

    // 订单列表筛选与操作
    $('#orderSearch').addEventListener('input', (e) => {
      state.orderQuery = e.target.value;
      state.orderPage = 1;
      renderOrders();
    });
    $('#orderStatusFilter').addEventListener('change', (e) => {
      state.orderStatus = e.target.value;
      state.orderPage = 1;
      renderOrders();
    });
    $('#ordersRefreshBtn').addEventListener('click', loadOrders);
    $('#ordersBody').addEventListener('click', (e) => {
      const btn = e.target.closest('[data-order-action]');
      if (!btn) return;
      const order = findOrder(btn.dataset.id);
      if (!order) return;
      if (btn.dataset.orderAction === 'detail') openOrderDetail(order);
      else triggerOrderAction(order, btn.dataset.orderAction);
    });
    $('#orderDetailBody').addEventListener('click', (e) => {
      const btn = e.target.closest('[data-detail-action]');
      if (!btn) return;
      const order = findOrder($('#orderDetailBody').dataset.orderId);
      if (order) triggerOrderAction(order, btn.dataset.detailAction);
    });

    // 商品管理
    $('#productsRefreshBtn').addEventListener('click', loadProducts);
    $('#productsBody').addEventListener('click', (e) => {
      const btn = e.target.closest('[data-product-edit]');
      if (btn) openProductEdit(btn.dataset.productEdit);
    });
    $('#productForm').addEventListener('submit', submitProductForm);

    // 用户管理
    $('#usersRefreshBtn').addEventListener('click', loadUsers);
    $('#userSearch').addEventListener('input', (e) => {
      state.userQuery = e.target.value;
      renderUsers();
    });
    $('#usersBody').addEventListener('click', (e) => {
      const editBtn = e.target.closest('[data-user-edit]');
      if (editBtn) { openUserEdit(editBtn.dataset.userEdit); return; }
      const balBtn = e.target.closest('[data-user-balance]');
      if (balBtn) openBalanceEdit(balBtn.dataset.userBalance);
    });
    $('#userForm').addEventListener('submit', submitUserForm);
    $('#balanceDelta').addEventListener('input', updateBalancePreview);
    $$('.quick-amounts button').forEach((btn) => {
      btn.addEventListener('click', () => {
        $('#balanceDelta').value = btn.dataset.delta;
        updateBalancePreview();
      });
    });
    $('#balanceForm').addEventListener('submit', submitBalanceForm);

    // 充值记录
    $('#rechargesRefreshBtn').addEventListener('click', loadRecharges);
  }

  /* ---------------------- 初始化 ---------------------- */
  async function init() {
    bindEvents();
    if (!getToken()) {
      showLogin();
      return;
    }
    try {
      const data = await api('/api/admin/me');
      showApp(data.admin);
    } catch (e) {
      showLogin();
      if (e && e.message && e.message.indexOf('无法连接') !== -1) toast(e.message, 'error');
    }
  }

  document.addEventListener('DOMContentLoaded', init);
})();