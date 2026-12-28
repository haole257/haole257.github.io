<template>
  <div class="page-container profile-page">
    <PageHeader title="个人中心" description="管理个人信息、查看订单统计与账户权益" :back="false" />

    <!-- 用户卡 -->
    <section class="ui-surface user-card">
      <div class="uc-avatar">
        <AppImage v-if="userStore.userInfo?.avatar" :src="userStore.userInfo.avatar" :alt="displayName" ratio="1 / 1" radius="50%" />
        <span v-else class="uc-avatar-text">{{ avatarText }}</span>
      </div>
      <div class="uc-info">
        <h2>{{ displayName }}</h2>
        <p class="ui-text-muted">@{{ userStore.userInfo?.username || '-' }} · {{ maskPhone(userStore.userInfo?.phone) }}</p>
        <p class="ui-text-dim">注册于 {{ date(userStore.userInfo?.createTime) }} · {{ memberInfo.levelName || '普通会员' }} · 成长值 {{ memberInfo.growthValue }} · 积分 {{ memberInfo.balance }}</p>
      </div>
      <div class="uc-actions">
        <el-button class="ui-btn-md" @click="router.push('/orders')">我的订单</el-button>
        <el-button class="ui-btn-md" @click="router.push('/showtimes')">去购票</el-button>
      </div>
    </section>

    <!-- 订单统计：由现有 /api/orders 分页接口聚合，不新增接口 -->
    <div class="stat-grid">
      <div v-for="s in statCards" :key="s.label" class="ui-surface stat-card">
        <span class="sc-label">{{ s.label }}</span>
        <b class="sc-value ui-tabular">{{ s.value }}</b>
        <span class="sc-hint">{{ s.hint }}</span>
      </div>
    </div>

    <!-- 账户权益：优惠券 / 收藏与想看已接入（M5）；会员等级、积分、消息中心属后续批次 -->
    <section class="ui-surface planned-section">
      <div class="ui-section-head">
        <h2 class="ui-section-title">账户权益</h2>
        <span class="ui-section-sub">优惠券与收藏已开放，其余权益规划中</span>
      </div>
      <div class="planned-grid">
        <div v-for="p in rightsItems" :key="p.title" class="planned-card" :class="{ 'is-ready': p.ready }"
          @click="p.ready && (p.openMember ? openMemberDialog(p.openMember) : router.push(p.to))">
          <div class="pc-icon"><el-icon :size="20"><component :is="p.icon" /></el-icon></div>
          <div class="pc-body">
            <b>{{ p.title }}</b>
            <span class="ui-ellipsis-2">{{ p.desc }}</span>
          </div>
          <span class="pc-tag" :class="{ 'is-ready': p.ready }">{{ p.tag }}</span>
        </div>
      </div>
    </section>

    <div class="profile-grid">
      <section class="ui-surface form-section">
        <div class="ui-section-head"><h2 class="ui-section-title">个人信息</h2></div>
        <el-form ref="profileFormRef" :model="profileForm" :rules="profileRules" label-width="80px">
          <el-form-item label="用户名">
            <el-input :model-value="userStore.userInfo?.username" disabled />
          </el-form-item>
          <el-form-item label="昵称" prop="nickname">
            <el-input v-model="profileForm.nickname" placeholder="请输入昵称" maxlength="50" />
          </el-form-item>
          <el-form-item label="手机号" prop="phone">
            <el-input v-model="profileForm.phone" placeholder="请输入手机号" maxlength="11" />
          </el-form-item>
          <el-form-item label="邮箱" prop="email">
            <el-input v-model="profileForm.email" placeholder="请输入邮箱" />
          </el-form-item>
          <el-form-item label="性别" prop="gender">
            <el-radio-group v-model="profileForm.gender">
              <el-radio :value="0">未知</el-radio>
              <el-radio :value="1">男</el-radio>
              <el-radio :value="2">女</el-radio>
            </el-radio-group>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :loading="savingProfile" @click="saveProfile">保存修改</el-button>
          </el-form-item>
        </el-form>
      </section>

      <div class="right-col">
        <section class="ui-surface form-section">
          <div class="ui-section-head"><h2 class="ui-section-title">修改密码</h2></div>
          <el-form ref="pwdFormRef" :model="pwdForm" :rules="pwdRules" label-width="80px">
            <el-form-item label="原密码" prop="oldPassword">
              <el-input v-model="pwdForm.oldPassword" type="password" show-password />
            </el-form-item>
            <el-form-item label="新密码" prop="newPassword">
              <el-input v-model="pwdForm.newPassword" type="password" show-password />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="savingPwd" @click="savePassword">修改密码</el-button>
            </el-form-item>
          </el-form>
        </section>

        <section class="ui-surface form-section">
          <div class="ui-section-head"><h2 class="ui-section-title">电子票与检票</h2></div>
          <p class="tip-text">支付成功后系统自动出票，可在「我的订单 → 订单详情」查看二维码与核销码；开场前出示二维码即可检票。</p>
          <el-button class="ui-btn-md" @click="router.push('/orders')">查看我的电子票</el-button>
        </section>
      </div>
    </div>

    <!-- 会员等级与积分明细（点击账户权益卡片打开，不新增页面模块） -->
    <el-dialog class="pf-dialog" v-model="memberDialogVisible" :title="memberDialogTab === 'level' ? '会员等级与权益' : '积分与积分流水'" width="min(640px, 92vw)">
      <div class="member-summary">
        <div><span>当前等级</span><b>{{ memberInfo.levelName || '普通会员' }}</b></div>
        <div><span>购票折扣</span><b>{{ memberInfo.discountRate == null ? '-' : `${memberInfo.discountRate} 折` }}</b></div>
        <div><span>成长值</span><b>{{ memberInfo.growthValue }}</b></div>
        <div><span>可用积分</span><b class="member-points">{{ memberInfo.balance }}</b></div>
      </div>
      <p v-if="memberDialogTab === 'level'" class="member-benefits">{{ memberInfo.benefits || '持续购票累计成长值可解锁更高等级与专属权益' }}</p>
      <el-table v-else :data="memberInfo.recentRecords || []" border size="small" empty-text="暂无积分流水">
        <el-table-column prop="createTime" label="时间" width="165" :formatter="(v) => v ? String(v).replace('T', ' ').slice(0, 19) : '-'" />
        <el-table-column prop="changeType" label="类型" width="90" :formatter="(v) => ({ 1: '获取', 2: '消耗', 3: '过期', 4: '退款扣回' }[v] || '-')" />
        <el-table-column prop="changeValue" label="变动" width="90" align="right" />
        <el-table-column prop="balanceAfter" label="余额" width="90" align="right" />
        <el-table-column prop="remark" label="说明" min-width="150" show-overflow-tooltip />
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, reactive, ref, watch, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/store/user'
import { updateProfileApi, changePasswordApi } from '@/api/auth'
import { getOrders } from '@/api/order'
import { getMyCoupons } from '@/api/coupon'
import { getFavorites, getWishes } from '@/api/favorite'
import { getMyMember } from '@/api/member'
import { getMyUnreadCount } from '@/api/message'
import PageHeader from '@/components/PageHeader.vue'
import AppImage from '@/components/AppImage.vue'
import { amount, date, maskPhone } from '@/utils/format'

const router = useRouter()
const userStore = useUserStore()
const profileFormRef = ref()
const pwdFormRef = ref()
const savingProfile = ref(false)
const savingPwd = ref(false)
const orderStats = reactive({ total: 0, paid: 0, pending: 0, spent: 0 })
const couponCount = ref(0)
const favoriteCount = ref(0)
const wishCount = ref(0)
const unreadMessages = ref(0)
const memberInfo = reactive({ levelName: '', discountRate: null, benefits: '', growthValue: 0, balance: 0, recentRecords: [] })
const memberDialogVisible = ref(false)
const memberDialogTab = ref('level')

function openMemberDialog(tab) {
  memberDialogTab.value = tab
  memberDialogVisible.value = true
  loadMember()
}

const profileForm = reactive({ nickname: '', phone: '', email: '', gender: 0 })
const pwdForm = reactive({ oldPassword: '', newPassword: '' })

const profileRules = {
  phone: [{ pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }]
}
const pwdRules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 64, message: '新密码长度须为 6-64 个字符', trigger: 'blur' }
  ]
}

const displayName = computed(() => userStore.userInfo?.nickname || userStore.userInfo?.username || '用户')
const avatarText = computed(() => displayName.value.charAt(0).toUpperCase())

const statCards = computed(() => [
  { label: '累计订单', value: orderStats.total, hint: '全部历史订单' },
  { label: '已支付 / 完成', value: orderStats.paid, hint: '有效支付订单' },
  { label: '待支付', value: orderStats.pending, hint: '需尽快完成付款' },
  { label: '累计消费', value: amount(orderStats.spent), hint: '有效支付金额' }
])

const plannedItems = [
  { title: '会员等级与权益', desc: '普通 / 银卡 / 金卡，折扣、优先购票、退票手续费减免', icon: 'Medal' },
  { title: '积分与积分流水', desc: '支付得积分、积分抵扣、退款扣回与过期记录', icon: 'Coin' },
  { title: '优惠券', desc: '满减 / 折扣 / 代金 / 限时券，领券与下单抵扣', icon: 'Ticket' },
  { title: '收藏与想看', desc: '收藏影片、标记想看，个人中心统一查看', icon: 'Star' },
  { title: '消息中心', desc: '支付 / 出票 / 退票 / 开场提醒与未读数量', icon: 'Bell' }
]

// 优惠券、收藏与想看已接入（M5），其余权益保留「规划中」占位
const rightsItems = computed(() => [
  {
    title: '优惠券',
    desc: '领券中心、我的券包与下单自动抵扣',
    icon: 'Ticket',
    ready: true,
    to: '/coupons',
    tag: couponCount.value > 0 ? `可用 ${couponCount.value} 张` : '去领券'
  },
  {
    title: '收藏与想看',
    desc: '收藏影片、标记想看，随时回来购票',
    icon: 'Star',
    ready: true,
    to: '/favorites',
    tag: `收藏 ${favoriteCount.value} · 想看 ${wishCount.value}`
  },
  {
    title: '会员等级与权益',
    desc: '普通 / 银卡 / 金卡，折扣、优先购票、退票手续费减免',
    icon: 'Medal', ready: true, openMember: 'level', to: '',
    tag: memberInfo.levelName || '普通会员'
  },
  {
    title: '积分与积分流水',
    desc: '支付得积分、积分抵扣、退款扣回与过期记录',
    icon: 'Coin', ready: true, openMember: 'points', to: '',
    tag: `积分 ${memberInfo.balance}`
  },
  {
    title: '消息中心',
    desc: '支付 / 出票 / 退票 / 开场提醒与未读数量',
    icon: 'Bell', ready: true, to: '/messages',
    tag: unreadMessages.value ? `未读 ${unreadMessages.value}` : '查看消息'
  }
])

async function loadMember() {
  try {
    Object.assign(memberInfo, await getMyMember())
  } catch (e) {
    // 会员信息加载失败不阻断个人中心主流程
  }
}

async function loadRights() {
  try {
    const [unusedCoupons, favPage, wishPage, unreadRes] = await Promise.all([
      getMyCoupons(0),
      getFavorites({ pageNum: 1, pageSize: 1 }),
      getWishes({ pageNum: 1, pageSize: 1 }),
      getMyUnreadCount()
    ])
    couponCount.value = (unusedCoupons || []).length
    favoriteCount.value = favPage?.total || 0
    wishCount.value = wishPage?.total || 0
    unreadMessages.value = unreadRes?.unreadCount || 0
  } catch (e) {
    // 权益统计失败不影响个人中心主流程
  }
}

function syncProfile() {
  const u = userStore.userInfo
  if (!u) return
  profileForm.nickname = u.nickname || ''
  profileForm.phone = u.phone || ''
  profileForm.email = u.email || ''
  profileForm.gender = u.gender ?? 0
}

async function loadOrderStats() {
  try {
    const data = await getOrders({ pageNum: 1, pageSize: 100 })
    const records = data?.records || []
    orderStats.total = data?.total || records.length
    orderStats.paid = records.filter(o => o.orderStatus === 2 || o.orderStatus === 5).length
    orderStats.pending = records.filter(o => o.orderStatus === 1).length
    orderStats.spent = records
      .filter(o => o.orderStatus === 2 || o.orderStatus === 5 || o.payStatus === 1)
      .reduce((sum, o) => sum + Number(o.payAmount || 0), 0)
  } catch (e) {
    // 统一由响应拦截器提示
  }
}

async function saveProfile() {
  await profileFormRef.value.validate()
  savingProfile.value = true
  try {
    const updated = await updateProfileApi(profileForm)
    userStore.userInfo = updated
    ElMessage.success('个人信息已更新')
  } catch (e) {
    // 统一由响应拦截器提示
  } finally {
    savingProfile.value = false
  }
}

async function savePassword() {
  await pwdFormRef.value.validate()
  savingPwd.value = true
  try {
    await changePasswordApi(pwdForm)
    ElMessage.success('密码修改成功，请使用新密码重新登录')
    pwdForm.oldPassword = ''
    pwdForm.newPassword = ''
  } catch (e) {
    // 统一由响应拦截器提示
  } finally {
    savingPwd.value = false
  }
}

watch(() => userStore.userInfo, syncProfile, { immediate: true })
onMounted(async () => {
  if (!userStore.userInfo) {
    try {
      await userStore.fetchProfile()
    } catch (e) {
      // 统一由响应拦截器提示
    }
  }
  loadOrderStats()
  loadRights()
  loadMember()
})
</script>

<style scoped>
/* ==========================================================================
   个人中心 · 深蓝影院配色
   仅覆盖颜色 / 圆角 / 阴影；布局、文案、模块顺序与功能结构保持不变。
   页面作用域重定义 --ui-* 与 --el-* 变量，全局深色规则自动取本页色板，
   不影响其他路由页面。
   ========================================================================== */
.profile-page {
  /* ---------- 页面调色板 ---------- */
  --pf-bg: #0B1220;
  --pf-card: #141D2F;
  --pf-card-deep: #0E1626;
  --pf-border: #26324A;
  --pf-input: #101827;
  --pf-text: #F8FAFC;
  --pf-text-2: #C7D2E1;
  --pf-text-3: #8FA0B8;
  --pf-disabled: #64748B;
  --pf-primary: #6366F1;
  --pf-primary-hover: #4F46E5;
  --pf-primary-active: #4338CA;
  --pf-primary-soft: #232A4D;
  --pf-focus: #7C8CFF;
  --pf-amber: #FBBF24;
  --pf-amber-bg: #3A2A12;
  --pf-amber-border: #6B4A1D;
  --pf-success: #22C55E;
  --pf-danger: #F87171;
  --pf-info: #38BDF8;
  --pf-btn-border: #35445F;
  --pf-radius-card: 16px;
  --pf-radius-control: 10px;
  --pf-shadow: 0 12px 32px rgba(2, 6, 23, 0.40);
  --pf-shadow-hover: 0 18px 44px rgba(2, 6, 23, 0.55);

  /* ---------- 全局 --ui-* 兼容别名（就近覆盖） ---------- */
  --ui-bg: var(--pf-bg);
  --ui-surface: var(--pf-card);
  --ui-surface-2: var(--pf-input);
  --ui-surface-3: var(--pf-primary-soft);
  --ui-text: var(--pf-text);
  --ui-muted: var(--pf-text-2);
  --ui-dim: var(--pf-text-3);
  --ui-disabled: var(--pf-disabled);
  --ui-border: var(--pf-border);
  --ui-primary: var(--pf-primary);
  --ui-primary-hover: var(--pf-primary-hover);
  --ui-primary-active: var(--pf-primary-active);
  --ui-primary-light: var(--pf-primary-soft);
  --ui-accent: var(--pf-amber);
  --ui-success: var(--pf-success);
  --ui-danger: var(--pf-danger);
  --ui-info: var(--pf-info);
  --text-secondary: var(--pf-text-2);
  --text-muted: var(--pf-text-3);
  --border-focus: var(--pf-focus);
  --color-error: var(--pf-danger);
  --color-price: var(--pf-amber);
  --color-price-dark: var(--pf-amber);
  --brand-gradient: linear-gradient(135deg, #6366F1 0%, #8B5CF6 100%);
  --radius-md: var(--pf-radius-card);
  --shadow-card: var(--pf-shadow);
  --shadow-hover: var(--pf-shadow-hover);

  /* ---------- Element Plus 组件变量 ---------- */
  --el-border-radius-base: var(--pf-radius-control);
  --el-color-primary: var(--pf-primary);
  --el-color-primary-light-3: #818CF8;
  --el-color-primary-light-5: #A5B4FC;
  --el-color-primary-light-7: #C7D2FE;
  --el-color-primary-light-8: var(--pf-primary-soft);
  --el-color-primary-light-9: var(--pf-primary-soft);
  --el-color-primary-dark-2: var(--pf-primary-hover);
  --el-color-success: var(--pf-success);
  --el-color-success-light-9: #14291E;
  --el-color-danger: var(--pf-danger);
  --el-color-danger-light-9: #2A171B;
  --el-color-info: var(--pf-info);
  --el-color-info-light-9: #102A3A;
  --el-bg-color: var(--pf-card);
  --el-bg-color-page: var(--pf-bg);
  --el-bg-color-overlay: var(--pf-card);
  --el-text-color-primary: var(--pf-text);
  --el-text-color-regular: var(--pf-text-2);
  --el-text-color-secondary: var(--pf-text-3);
  --el-text-color-placeholder: var(--pf-text-3);
  --el-text-color-disabled: var(--pf-disabled);
  --el-border-color: var(--pf-border);
  --el-border-color-light: var(--pf-border);
  --el-border-color-lighter: var(--pf-border);
  --el-border-color-extra-light: var(--pf-border);
  --el-fill-color-blank: var(--pf-input);
  --el-fill-color-light: var(--pf-primary-soft);
  --el-fill-color-lighter: var(--pf-card);
  --el-fill-color-extra-light: var(--pf-card);
  --el-fill-color: var(--pf-primary-soft);
  --el-fill-color-dark: var(--pf-primary-soft);
  --el-disabled-bg-color: var(--pf-input);
  --el-disabled-border-color: var(--pf-border);
  --el-disabled-text-color: var(--pf-disabled);
  --el-box-shadow: var(--pf-shadow);
  --el-box-shadow-light: var(--pf-shadow);

  padding-bottom: var(--space-5);
}

/* 卡片统一 16px 圆角、清晰边框与柔和阴影，避免与背景融合 */
.profile-page .ui-surface {
  background: var(--pf-card);
  border: 1px solid var(--pf-border);
  border-radius: var(--pf-radius-card);
  box-shadow: var(--pf-shadow);
}

/* ---------- 用户卡 ---------- */
.user-card { display: flex; align-items: center; gap: var(--space-4); padding: var(--space-5); margin-bottom: var(--space-4); }
.uc-avatar { width: 72px; height: 72px; flex: 0 0 72px; border-radius: 50%; overflow: hidden; }
.uc-avatar-text {
  display: flex; align-items: center; justify-content: center; width: 100%; height: 100%;
  border-radius: 50%; background: linear-gradient(135deg, #6366F1 0%, #8B5CF6 100%);
  color: #FFFFFF; font-size: 30px; font-weight: 800;
  box-shadow: 0 8px 22px rgba(99, 102, 241, 0.32);
}
.uc-info { flex: 1; min-width: 0; }
.uc-info h2 { margin: 0 0 4px; font-size: var(--font-xl); color: var(--pf-text); }
.uc-info p { margin: 3px 0; font-size: var(--font-sm); }
.uc-actions { display: flex; gap: var(--space-2); flex: 0 0 auto; }

/* ---------- 订单统计 ---------- */
.stat-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: var(--space-3); margin-bottom: var(--space-4); }
.stat-card { display: flex; flex-direction: column; gap: 6px; padding: var(--space-4); }
.sc-label { font-size: var(--font-xs); color: var(--pf-text-3); }
.sc-value { font-size: var(--font-xl); font-weight: 800; color: var(--pf-text); }
.sc-hint { font-size: 11px; color: var(--pf-text-3); }
/* 累计消费为价格信息，使用琥珀强调色 */
.stat-card:last-child .sc-value { color: var(--pf-amber); }

/* ---------- 账户权益 ---------- */
.planned-section { padding: var(--space-5); margin-bottom: var(--space-4); }
.planned-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(230px, 1fr)); gap: var(--space-3); }
.planned-card {
  position: relative; display: flex; gap: var(--space-3); padding: var(--space-3);
  border: 1px dashed var(--pf-border); border-radius: var(--pf-radius-card);
  background: var(--pf-card-deep);
  opacity: 0.72;
}
/* 规划中：更深的禁用样式，图标与文字统一 #64748B */
.planned-card:not(.is-ready) .pc-icon { background: #1A2233; color: var(--pf-disabled); }
.planned-card:not(.is-ready) .pc-body b,
.planned-card:not(.is-ready) .pc-body span,
.planned-card:not(.is-ready) .pc-tag { color: var(--pf-disabled); }
/* 已开放权益：卡片底 / 边框 / 图标底 / 图标色 */
.planned-card.is-ready {
  cursor: pointer; border-style: solid; border-color: var(--pf-border);
  background: var(--pf-card); opacity: 1;
  box-shadow: 0 6px 18px rgba(2, 6, 23, 0.28);
  transition: border-color 0.15s, transform 0.15s, box-shadow 0.15s;
}
.planned-card.is-ready:hover {
  border-color: var(--pf-primary); transform: translateY(-2px); box-shadow: var(--pf-shadow-hover);
}
.pc-icon {
  flex: 0 0 34px; height: 34px; display: flex; align-items: center; justify-content: center;
  border-radius: var(--pf-radius-control);
  background: var(--pf-primary-soft); color: #818CF8;
}
.pc-body { display: flex; flex-direction: column; gap: 4px; min-width: 0; }
.pc-body b { font-size: var(--font-sm); color: var(--pf-text); }
.pc-body span { font-size: 11px; color: var(--pf-text-2); line-height: 1.5; }
.pc-tag { position: absolute; top: 8px; right: 10px; font-size: 10px; color: var(--pf-disabled); }
.pc-tag.is-ready {
  color: var(--pf-amber); background: var(--pf-amber-bg);
  border: 1px solid var(--pf-amber-border); border-radius: 999px;
  padding: 2px 8px; font-weight: 700;
}

/* ---------- 表单区 ---------- */
.profile-grid { display: grid; grid-template-columns: 1.2fr 1fr; gap: var(--space-4); }
.right-col { display: flex; flex-direction: column; gap: var(--space-4); }
.form-section { padding: var(--space-5); }

.profile-page :deep(.ph-title) { color: var(--pf-text); }
.profile-page :deep(.ph-desc) { color: var(--pf-text-2); }
.profile-page :deep(.ui-section-title) { color: var(--pf-text); }
.profile-page :deep(.ui-section-title::before) { background: var(--pf-primary); }
.profile-page :deep(.ui-section-sub) { color: var(--pf-text-3); }
.profile-page :deep(.el-form-item__label),
.profile-page :deep(.el-radio__label) { color: var(--pf-text-2); }

/* 输入框背景 #101827；用户名禁用框与其他输入框保持一致 */
.profile-page :deep(.el-input__wrapper),
.profile-page :deep(.el-textarea__inner),
.profile-page :deep(.el-select__wrapper) {
  background: var(--pf-input);
  box-shadow: 0 0 0 1px var(--pf-border) inset;
  border-radius: var(--pf-radius-control);
}
.profile-page :deep(.el-input__wrapper:hover),
.profile-page :deep(.el-select__wrapper:hover) { box-shadow: 0 0 0 1px var(--pf-btn-border) inset; }
.profile-page :deep(.el-input__wrapper.is-focus),
.profile-page :deep(.el-select__wrapper.is-focused),
.profile-page :deep(.el-textarea__inner:focus) {
  box-shadow: 0 0 0 1px var(--pf-focus) inset, 0 0 0 3px rgba(124, 140, 255, 0.24) inset !important;
}
.profile-page :deep(.el-input__inner),
.profile-page :deep(.el-textarea__inner) { color: var(--pf-text); }
.profile-page :deep(.el-input__inner::placeholder),
.profile-page :deep(.el-textarea__inner::placeholder) { color: var(--pf-text-3); }
.profile-page :deep(.el-input.is-disabled .el-input__wrapper),
.profile-page :deep(.el-input__wrapper.is-disabled) {
  background: var(--pf-input);
  box-shadow: 0 0 0 1px var(--pf-border) inset;
  opacity: 1;
}
.profile-page :deep(.el-input.is-disabled .el-input__inner) {
  color: var(--pf-disabled);
  -webkit-text-fill-color: var(--pf-disabled);
}
.profile-page :deep(.el-radio__inner) { border-color: var(--pf-btn-border); background: var(--pf-input); }
.profile-page :deep(.el-radio__input.is-checked .el-radio__inner) {
  border-color: var(--pf-primary); background: var(--pf-primary);
}
.profile-page :deep(.el-radio__input.is-checked .el-radio__inner::after) { background: #FFFFFF; }
.profile-page :deep(.el-form-item.is-error .el-input__wrapper) {
  box-shadow: 0 0 0 1px var(--pf-danger) inset, 0 0 0 3px rgba(248, 113, 113, 0.18) inset !important;
}
.profile-page :deep(.el-form-item__error) { color: var(--pf-danger); }

/* 主按钮 #6366F1；次按钮透明底 + #35445F 边框；控件圆角 10px */
.profile-page :deep(.el-button--primary) {
  --el-button-bg-color: var(--pf-primary);
  --el-button-border-color: var(--pf-primary);
  --el-button-text-color: #FFFFFF;
  --el-button-hover-bg-color: var(--pf-primary-hover);
  --el-button-hover-border-color: var(--pf-primary-hover);
  --el-button-hover-text-color: #FFFFFF;
  --el-button-active-bg-color: var(--pf-primary-active);
  --el-button-active-border-color: var(--pf-primary-active);
  --el-button-active-text-color: #FFFFFF;
  border-radius: var(--pf-radius-control);
  font-weight: 600;
  box-shadow: 0 6px 18px rgba(99, 102, 241, 0.24);
}
.profile-page :deep(.el-button--primary:hover) { box-shadow: 0 8px 22px rgba(79, 70, 229, 0.34); }
.profile-page :deep(.el-button:not(.el-button--primary):not(.is-link)) {
  background: transparent;
  border: 1px solid var(--pf-btn-border);
  color: var(--pf-text-2);
  border-radius: var(--pf-radius-control);
}
.profile-page :deep(.el-button:not(.el-button--primary):not(.is-link):hover) {
  background: var(--pf-primary-soft);
  border-color: #818CF8;
  color: var(--pf-text);
}

/* 重要提示：琥珀文字 + 深色暖底 + 暖色边框 */
.tip-text {
  margin: 0 0 var(--space-4); padding: 12px 14px;
  font-size: var(--font-sm); color: var(--pf-amber); line-height: 1.8;
  background: var(--pf-amber-bg);
  border: 1px solid var(--pf-amber-border);
  border-radius: var(--pf-radius-control);
}

@media (max-width: 992px) { .stat-grid { grid-template-columns: repeat(2, 1fr); } }
@media (max-width: 768px) {
  .user-card { flex-wrap: wrap; padding: var(--space-4); }
  .uc-actions { width: 100%; }
  .planned-section, .form-section { padding: var(--space-4); }
  .profile-grid { grid-template-columns: 1fr; }
}
</style>

<!-- 仅在个人中心路由生效：顶部导航半透明深色、选中项 #818CF8 + #6366F1 下划线、页面底色 -->
<style>
body[data-theme='cinema']:has(.profile-page) {
  background: #0B1220;
  --el-color-success: #22C55E;
  --el-color-danger: #F87171;
  --el-color-info: #38BDF8;
}
body[data-theme='cinema']:has(.profile-page) .app-header {
  background: rgba(11, 18, 32, 0.82);
  border-bottom-color: #26324A;
  backdrop-filter: blur(14px);
  -webkit-backdrop-filter: blur(14px);
  box-shadow: 0 6px 26px rgba(2, 6, 23, 0.38);
}
body[data-theme='cinema']:has(.profile-page) .brand-text,
body[data-theme='cinema']:has(.profile-page) .nickname { color: #C7D2E1; }
/* Element Plus 的 --el-menu-* 在 :root 已解析为浅色，需在菜单自身重定义 */
body[data-theme='cinema']:has(.profile-page) .nav-menu {
  --el-menu-bg-color: transparent;
  --el-menu-hover-bg-color: #232A4D;
  --el-menu-text-color: #C7D2E1;
  --el-menu-hover-text-color: #F8FAFC;
  --el-menu-active-color: #818CF8;
  --el-menu-border-color: transparent;
  background-color: transparent;
}
body[data-theme='cinema']:has(.profile-page) .nav-menu > .el-menu-item { color: #C7D2E1; }
body[data-theme='cinema']:has(.profile-page) .nav-menu > .el-menu-item:not(.is-disabled):hover {
  background-color: #232A4D;
}
body[data-theme='cinema']:has(.profile-page) .nav-menu > .el-menu-item:hover { color: #F8FAFC; }
body[data-theme='cinema']:has(.profile-page) .el-menu--horizontal > .el-menu-item.is-active,
body[data-theme='cinema']:has(.profile-page) .nav-menu > .el-menu-item.is-active {
  color: #818CF8 !important;
  border-bottom-color: #6366F1 !important;
  background: transparent !important;
}
body[data-theme='cinema']:has(.profile-page) .el-avatar {
  background: linear-gradient(135deg, #6366F1 0%, #8B5CF6 100%);
  color: #FFFFFF;
}
body[data-theme='cinema']:has(.profile-page) .app-footer {
  background: #0B1220;
  border-top-color: #26324A;
  color: #8FA0B8;
}
body[data-theme='cinema']:has(.profile-page) .ui-bottom-nav {
  background: rgba(11, 18, 32, 0.94);
  border-top-color: #26324A;
}
body[data-theme='cinema']:has(.profile-page) .ui-bottom-nav-item.is-active { color: #818CF8; }
body[data-theme='cinema'] .pf-dialog.el-dialog {
  --el-dialog-bg-color: #141D2F;
  --el-text-color-primary: #F8FAFC;
  --el-text-color-regular: #C7D2E1;
  --el-border-color: #26324A;
  --el-fill-color-blank: #101827;
  --el-table-bg-color: #101827;
  --el-table-tr-bg-color: #101827;
  --el-table-header-bg-color: #1B2540;
  --el-table-border-color: #26324A;
  --el-table-text-color: #F8FAFC;
  --el-table-header-text-color: #C7D2E1;
  --el-table-row-hover-bg-color: #232A4D;
  background: #141D2F;
  border: 1px solid #26324A;
}
body[data-theme='cinema'] .pf-dialog .member-summary {
  display: grid; grid-template-columns: repeat(4, 1fr); gap: 10px; margin-bottom: 14px;
}
body[data-theme='cinema'] .pf-dialog .member-summary > div {
  padding: 12px; border-radius: 10px; background: #101827; border: 1px solid #26324A;
  display: flex; flex-direction: column; gap: 4px;
}
body[data-theme='cinema'] .pf-dialog .member-summary span { font-size: 12px; color: #8FA0B8; }
body[data-theme='cinema'] .pf-dialog .member-summary b { font-size: 17px; color: #F8FAFC; }
body[data-theme='cinema'] .pf-dialog .member-points { color: #FBBF24 !important; }
body[data-theme='cinema'] .pf-dialog .member-benefits {
  margin: 0; padding: 12px 14px; border-radius: 10px; background: #3A2A12;
  border: 1px solid #6B4A1D; color: #FBBF24; font-size: 13px; line-height: 1.7;
}
</style>
