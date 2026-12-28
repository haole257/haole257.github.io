<template>
  <div class="page-container coupons-page">
    <PageHeader title="优惠券中心" description="领取优惠券，下单结算时自动抵扣">
      <el-button class="ui-btn-md" @click="router.push('/orders')">我的订单</el-button>
    </PageHeader>

    <el-tabs v-model="activeTab" class="coupon-tabs" @tab-change="handleTabChange">
      <el-tab-pane label="领券中心" name="center" />
      <el-tab-pane :label="walletBadge ? `我的券包（${walletBadge}）` : '我的券包'" name="wallet" />
    </el-tabs>

    <!-- 领券中心 -->
    <template v-if="activeTab === 'center'">
      <LoadingSkeleton v-if="centerLoading && !centerList.length" type="card" :count="6" />
      <template v-else>
        <div v-if="centerList.length" class="coupon-grid">
          <CouponCard
            v-for="c in centerList"
            :key="c.id"
            :coupon="c"
            mode="center"
            :loading="claimingId === c.id"
            @claim="handleClaim"
          />
        </div>
        <EmptyState
          v-else
          type="empty"
          title="暂无可领取的优惠券"
          description="活动上新后会第一时间展示在这里"
          retry-text="刷新"
          @retry="loadCenter"
        />
        <div v-if="centerTotal > centerQuery.pageSize" class="pager">
          <el-pagination
            background
            layout="prev, pager, next"
            :total="centerTotal"
            :current-page="centerQuery.pageNum"
            :page-size="centerQuery.pageSize"
            @current-change="onCenterPage"
          />
        </div>
      </template>
    </template>

    <!-- 我的券包 -->
    <template v-else>
      <div class="wallet-filter ui-surface">
        <el-radio-group v-model="walletStatus" @change="loadWallet">
          <el-radio-button :value="''">全部</el-radio-button>
          <el-radio-button :value="0">未使用</el-radio-button>
          <el-radio-button :value="1">已使用</el-radio-button>
          <el-radio-button :value="2">已过期</el-radio-button>
        </el-radio-group>
        <span class="ui-text-dim">当前共 {{ walletList.length }} 张</span>
      </div>

      <LoadingSkeleton v-if="walletLoading && !walletList.length" type="list" :rows="4" />
      <template v-else>
        <div v-if="walletList.length" class="coupon-grid">
          <CouponCard v-for="c in walletList" :key="c.id" :coupon="c" mode="wallet" @use="handleUse" />
        </div>
        <EmptyState
          v-else
          type="empty"
          title="券包空空如也"
          :description="walletStatus === '' ? '去领券中心领取优惠券，下单即可抵扣' : '当前筛选条件下没有优惠券'"
          retry-text="去领券"
          @retry="goCenter"
        />
      </template>
    </template>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getCouponCenter, claimCoupon, getMyCoupons } from '@/api/coupon'
import PageHeader from '@/components/PageHeader.vue'
import CouponCard from '@/components/CouponCard.vue'
import EmptyState from '@/components/EmptyState.vue'
import LoadingSkeleton from '@/components/LoadingSkeleton.vue'

const router = useRouter()
const activeTab = ref('center')

// 领券中心
const centerLoading = ref(false)
const centerList = ref([])
const centerTotal = ref(0)
const centerQuery = reactive({ pageNum: 1, pageSize: 8 })
const claimingId = ref(null)

// 我的券包
const walletLoading = ref(false)
const walletLoaded = ref(false)
const walletList = ref([])
const walletStatus = ref('')
const walletBadge = ref(0)

async function loadCenter() {
  centerLoading.value = true
  try {
    const data = await getCouponCenter({ ...centerQuery })
    centerList.value = data?.records || []
    centerTotal.value = data?.total || 0
  } catch (e) {
    // 统一由响应拦截器提示
  } finally {
    centerLoading.value = false
  }
}

async function refreshBadge() {
  try {
    const list = await getMyCoupons(0)
    walletBadge.value = (list || []).length
  } catch (e) {
    // 静默失败，不影响主流程
  }
}

async function loadWallet() {
  walletLoading.value = true
  try {
    const list = await getMyCoupons(walletStatus.value === '' ? undefined : walletStatus.value)
    walletList.value = list || []
    walletLoaded.value = true
  } catch (e) {
    walletList.value = []
  } finally {
    walletLoading.value = false
  }
}

function handleTabChange(name) {
  if (name === 'wallet') {
    loadWallet()
  } else {
    loadCenter()
  }
}

function onCenterPage(page) {
  centerQuery.pageNum = page
  loadCenter()
}

async function handleClaim(coupon) {
  if (claimingId.value !== null) return
  claimingId.value = coupon.id
  try {
    await claimCoupon(coupon.id)
    ElMessage.success(`领取成功：${coupon.name}`)
    await Promise.all([loadCenter(), refreshBadge()])
    // 券包缓存失效，下次进入重新拉取
    walletLoaded.value = false
  } catch (e) {
    // 统一由响应拦截器提示（已达上限 / 已领完等）
    await loadCenter()
  } finally {
    claimingId.value = null
  }
}

function handleUse() {
  router.push('/showtimes')
}

function goCenter() {
  activeTab.value = 'center'
  loadCenter()
}

onMounted(() => {
  loadCenter()
  refreshBadge()
})
</script>

<style scoped>
.coupons-page { padding-bottom: var(--space-5); }
.coupon-tabs { margin-bottom: var(--space-2); }
.coupon-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(360px, 1fr));
  gap: var(--space-4);
}
.wallet-filter {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: var(--space-3);
  padding: var(--space-3) var(--space-4);
  margin-bottom: var(--space-4);
  font-size: var(--font-sm);
}
.pager { display: flex; justify-content: center; margin-top: var(--space-5); }

@media (max-width: 768px) {
  .coupon-grid { grid-template-columns: 1fr; }
}
</style>
