<template>
  <!-- 管理端使用独立 Shell（侧边栏 + 顶栏 + 内容区），不渲染用户端导航/页脚/移动底栏 -->
  <router-view v-if="route.meta.adminLayout" />
  <div v-else class="app-shell">
    <el-header v-if="!route.meta.hideHeader" class="app-header">
      <div class="header-inner">
        <router-link to="/" class="brand">
          <span class="brand-mark">烧冻鸡翅</span>
          <span class="brand-text">在线购票</span>
        </router-link>
        <el-menu :default-active="route.path" mode="horizontal" :ellipsis="false" router class="nav-menu">
          <el-menu-item index="/">首页</el-menu-item>
          <el-menu-item index="/showtimes">排片场次</el-menu-item>
          <el-menu-item v-if="userStore.isLogin" index="/orders">我的订单</el-menu-item>
          <el-menu-item v-if="userStore.isLogin" index="/profile">个人中心</el-menu-item>
          <el-menu-item v-if="userStore.isAdmin" index="/admin/dashboard">管理后台</el-menu-item>
        </el-menu>
        <div class="header-actions">
          <template v-if="userStore.isLogin">
            <el-dropdown @command="handleCommand">
              <span class="user-trigger">
                <el-avatar :size="32">{{ avatarText }}</el-avatar>
                <span class="nickname">{{ userStore.userInfo?.nickname || userStore.userInfo?.username || '用户' }}</span>
                <el-icon><ArrowDown /></el-icon>
              </span>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item command="profile">个人中心</el-dropdown-item>
                  <el-dropdown-item v-if="userStore.isAdmin" command="admin">管理后台</el-dropdown-item>
                  <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
          <template v-else>
            <el-button link type="primary" @click="router.push('/login')">登录</el-button>
            <el-button type="primary" size="small" @click="router.push('/register')">注册</el-button>
          </template>
        </div>
      </div>
    </el-header>

    <el-main class="app-main">
      <router-view v-slot="{ Component }">
        <transition name="ui-fade" mode="out-in">
          <component :is="Component" :key="route.fullPath" />
        </transition>
      </router-view>
    </el-main>

    <el-footer v-if="!route.meta.hideHeader" class="app-footer">
      电影票在线购票系统 · Java 17 + Spring Boot 3.2 + Vue 3 前后端分离毕业设计
    </el-footer>

    <nav v-if="!route.meta.hideHeader" class="ui-bottom-nav" aria-label="移动端导航">
      <div class="ui-bottom-nav-inner">
        <div
          v-for="item in bottomNav"
          :key="item.path"
          class="ui-bottom-nav-item"
          :class="{ 'is-active': isActive(item) }"
          @click="goBottom(item)"
        >
          <el-icon><component :is="item.icon" /></el-icon>
          <span>{{ item.label }}</span>
        </div>
      </div>
    </nav>
  </div>
</template>

<script setup>
import { computed, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { useUserStore } from '@/store/user'
import { useAppStore } from '@/store/app'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const appStore = useAppStore()

const bottomNav = [
  { label: '首页', path: '/', icon: 'House' },
  { label: '场次', path: '/showtimes', icon: 'Calendar' },
  { label: '订单', path: '/orders', icon: 'Tickets', requiresAuth: true },
  { label: '我的', path: '/profile', icon: 'User', requiresAuth: true }
]

const avatarText = computed(() => {
  const name = userStore.userInfo?.nickname || userStore.userInfo?.username || 'U'
  return name.charAt(0).toUpperCase()
})

function isActive(item) {
  return item.path === '/' ? route.path === '/' : route.path.startsWith(item.path)
}

function goBottom(item) {
  if (item.requiresAuth && !userStore.isLogin) {
    router.push({ path: '/login', query: { redirect: item.path } })
    return
  }
  router.push(item.path)
}

// 用户端深色影院主题 / 管理端浅色专业主题，随路由切换且刷新后保持
watch(() => route.fullPath, () => appStore.syncThemeByRoute(route), { immediate: true })

onMounted(async () => {
  appStore.syncThemeByRoute(route)
  if (userStore.isLogin && !userStore.userInfo) {
    try {
      await userStore.fetchProfile()
    } catch (e) {
      // 401 已由 Axios 响应拦截器统一处理
    }
  }
})

async function handleCommand(command) {
  if (command === 'profile') {
    router.push('/profile')
  } else if (command === 'admin') {
    router.push('/admin/dashboard')
  } else if (command === 'logout') {
    try {
      await ElMessageBox.confirm('确认退出当前账号吗？', '提示', { type: 'warning' })
      await userStore.logout()
      router.push('/')
    } catch (e) {
      // 取消退出
    }
  }
}
</script>
