<template>
  <div class="admin-shell">
    <aside class="admin-sidebar" :class="{ 'is-collapsed': collapsed, 'is-drawer-open': drawerOpen }">
      <div class="admin-brand">
        <span class="admin-brand-mark">烧冻鸡翅</span>
        <span v-if="!collapsed || drawerOpen" class="admin-brand-text">管理后台<span class="admin-brand-sub">/ Console</span></span>
      </div>

      <div class="admin-menu-wrap">
        <el-menu
          :default-active="route.path"
          :collapse="collapsed && !drawerOpen"
          :collapse-transition="false"
          router
          class="admin-menu"
          @select="handleSelect"
        >
          <template v-for="group in menu" :key="group.group">
            <div class="admin-menu-group-title">{{ group.group }}</div>
            <el-menu-item
              v-for="item in group.items"
              :key="item.path"
              :index="item.path"
              :disabled="!item.ready"
            >
              <el-icon><component :is="item.icon" /></el-icon>
              <template #title>
                <span>{{ item.title }}</span>
                <span v-if="!item.ready" class="menu-badge">{{ item.batch }}</span>
              </template>
            </el-menu-item>
          </template>
        </el-menu>
      </div>

      <div class="admin-sidebar-foot">
        <span v-if="!collapsed || drawerOpen">v2.0 · 烧冻鸡翅观影</span>
        <div
          class="admin-icon-btn"
          style="color: var(--text-muted); margin-left: auto"
          :title="collapsed ? '展开侧栏' : '收起侧栏'"
          @click="toggleCollapse"
        >
          <el-icon><component :is="collapsed ? 'Expand' : 'Fold'" /></el-icon>
        </div>
      </div>
    </aside>

    <div v-if="drawerOpen" class="admin-mask is-visible" @click="drawerOpen = false" />

    <div class="admin-main">
      <header class="admin-topbar">
        <div class="admin-topbar-left">
          <div class="admin-icon-btn" title="折叠菜单" @click="toggleSidebar">
            <el-icon><component :is="isMobile ? 'Menu' : (collapsed ? 'Expand' : 'Fold')" /></el-icon>
          </div>
          <div class="admin-breadcrumb">
            <span v-for="(crumb, i) in crumbs" :key="i">
              <span v-if="i > 0"> / </span>
              <span :class="{ 'is-current': i === crumbs.length - 1 }">{{ crumb }}</span>
            </span>
          </div>
        </div>
        <div class="admin-topbar-right">
          <div class="admin-icon-btn" title="刷新当前页" @click="reloadPage">
            <el-icon><Refresh /></el-icon>
          </div>
          <el-button size="small" text @click="router.push('/')">
            <el-icon><House /></el-icon>返回前台
          </el-button>
          <el-dropdown @command="handleCommand">
            <span class="admin-user-trigger">
              <el-avatar :size="28" style="background: var(--color-primary)">{{ avatarText }}</el-avatar>
              <span class="admin-user-name">{{ displayName }}</span>
              <el-icon><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">个人中心</el-dropdown-item>
                <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main class="admin-content">
        <div class="admin-content-inner">
          <router-view v-slot="{ Component }">
            <transition name="ui-fade" mode="out-in">
              <component :is="Component" :key="`${route.fullPath}-${reloadKey}`" />
            </transition>
          </router-view>
        </div>
      </main>
    </div>
  </div>
</template>

<script setup>
import { computed, ref, onMounted, onBeforeUnmount, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { useUserStore } from '@/store/user'
import { ADMIN_MENU, filterMenuByRoles } from '@/config/adminMenu'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const COLLAPSE_KEY = 'admin_sidebar_collapsed'
const collapsed = ref(localStorage.getItem(COLLAPSE_KEY) === '1')
const drawerOpen = ref(false)
const isMobile = ref(false)
const reloadKey = ref(0)

const menu = computed(() => filterMenuByRoles(ADMIN_MENU, userStore.roles || []))
const crumbs = computed(() => route.matched.map(r => r.meta?.title).filter(Boolean))
const displayName = computed(() => userStore.userInfo?.nickname || userStore.userInfo?.username || '管理员')
const avatarText = computed(() => displayName.value.charAt(0).toUpperCase())

function checkMobile() {
  isMobile.value = window.innerWidth < 768
  if (!isMobile.value) drawerOpen.value = false
}

function toggleCollapse() {
  collapsed.value = !collapsed.value
  localStorage.setItem(COLLAPSE_KEY, collapsed.value ? '1' : '0')
}

function toggleSidebar() {
  if (isMobile.value) drawerOpen.value = !drawerOpen.value
  else toggleCollapse()
}

function handleSelect() {
  if (isMobile.value) drawerOpen.value = false
}

function reloadPage() { reloadKey.value += 1 }

async function handleCommand(command) {
  if (command === 'profile') {
    router.push('/profile')
  } else if (command === 'logout') {
    try {
      await ElMessageBox.confirm('确认退出当前账号吗？', '提示', { type: 'warning' })
      await userStore.logout()
      router.push('/')
    } catch (e) { /* 取消退出 */ }
  }
}

// 移动端切换路由后自动收起抽屉
watch(() => route.fullPath, () => { if (isMobile.value) drawerOpen.value = false })

onMounted(() => {
  checkMobile()
  window.addEventListener('resize', checkMobile)
})
onBeforeUnmount(() => window.removeEventListener('resize', checkMobile))
</script>
