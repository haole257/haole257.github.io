import { createRouter, createWebHistory } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/store/user'

const routes = [
  {
    path: '/',
    name: 'Home',
    component: () => import('@/views/Home.vue'),
    meta: { title: '首页' }
  },
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/Login.vue'),
    meta: { title: '登录', hideHeader: true }
  },
  {
    path: '/register',
    name: 'Register',
    component: () => import('@/views/Register.vue'),
    meta: { title: '注册', hideHeader: true }
  },
  {
    path: '/movies/:id',
    name: 'MovieDetail',
    component: () => import('@/views/MovieDetail.vue'),
    meta: { title: '电影详情' }
  },
  {
    path: '/showtimes',
    name: 'Showtimes',
    component: () => import('@/views/Showtimes.vue'),
    meta: { title: '排片场次' }
  },
  {
    path: '/seat-select/:scheduleId',
    name: 'SeatSelect',
    component: () => import('@/views/SeatSelect.vue'),
    meta: { title: '在线选座', requiresAuth: true }
  },
  {
    path: '/orders',
    name: 'Orders',
    component: () => import('@/views/Orders.vue'),
    meta: { title: '我的订单', requiresAuth: true }
  },
  {
    path: '/orders/:orderNo',
    name: 'OrderDetail',
    component: () => import('@/views/OrderDetail.vue'),
    meta: { title: '订单详情', requiresAuth: true }
  },
  {
    path: '/alipay/cashier',
    name: 'AlipayCashier',
    component: () => import('@/views/AlipayCashier.vue'),
    meta: { title: '支付宝沙箱收银台', requiresAuth: true, hideHeader: true }
  },
  {
    path: '/pay/success',
    name: 'PaySuccess',
    component: () => import('@/views/PaySuccess.vue'),
    meta: { title: '支付成功', requiresAuth: true }
  },
  {
    path: '/profile',
    name: 'Profile',
    component: () => import('@/views/Profile.vue'),
    meta: { title: '个人中心', requiresAuth: true }
  },
  {
    path: '/coupons',
    name: 'Coupons',
    component: () => import('@/views/Coupons.vue'),
    meta: { title: '优惠券中心', requiresAuth: true }
  },
  {
    path: '/favorites',
    name: 'Favorites',
    component: () => import('@/views/Favorites.vue'),
    meta: { title: '我的收藏', requiresAuth: true }
  },
  {
    path: '/messages',
    name: 'Messages',
    component: () => import('@/views/Messages.vue'),
    meta: { title: '消息中心', requiresAuth: true }
  },
  {
    path: '/changes',
    name: 'Changes',
    component: () => import('@/views/Changes.vue'),
    meta: { title: '订单改签', requiresAuth: true }
  },
  {
    path: '/admin',
    name: 'Admin',
    redirect: '/admin/dashboard',
    component: () => import('@/views/admin/AdminLayout.vue'),
    meta: { title: '管理后台', requiresAuth: true, requiresAdmin: true, adminLayout: true },
    children: [
      {
        path: 'dashboard',
        name: 'AdminDashboard',
        component: () => import('@/views/admin/Dashboard.vue'),
        meta: { title: '数据统计' }
      },
      {
        path: 'users',
        name: 'AdminUsers',
        component: () => import('@/views/admin/AdminUsers.vue'),
        meta: { title: '用户管理' }
      },
      {
        path: 'orders',
        name: 'AdminOrders',
        component: () => import('@/views/admin/AdminOrders.vue'),
        meta: { title: '订单管理' }
      },
      {
        path: 'refunds',
        name: 'AdminRefunds',
        component: () => import('@/views/admin/Refunds.vue'),
        meta: { title: '退票审核' }
      },
      {
        path: 'coupons',
        name: 'AdminCoupons',
        component: () => import('@/views/admin/AdminCoupons.vue'),
        meta: { title: '优惠券活动' }
      },
      {
        path: 'schedules',
        name: 'AdminSchedules',
        component: () => import('@/views/admin/AdminSchedules.vue'),
        meta: { title: '排片管理' }
      },
      {
        path: 'movies',
        name: 'AdminMovies',
        component: () => import('@/views/admin/AdminMovies.vue'),
        meta: { title: '电影管理' }
      },
      {
        path: 'cinemas',
        name: 'AdminCinemas',
        component: () => import('@/views/admin/AdminCinemas.vue'),
        meta: { title: '影院影厅' }
      },
      {
        path: 'seats',
        name: 'AdminSeats',
        component: () => import('@/views/admin/AdminSeats.vue'),
        meta: { title: '座位管理' }
      },
      {
        path: 'members',
        name: 'AdminMembers',
        component: () => import('@/views/admin/AdminMembers.vue'),
        meta: { title: '会员与积分' }
      },
      {
        path: 'messages',
        name: 'AdminMessages',
        component: () => import('@/views/admin/AdminMessages.vue'),
        meta: { title: '消息通知' }
      },
      {
        path: 'reviews',
        name: 'AdminReviews',
        component: () => import('@/views/admin/AdminReviews.vue'),
        meta: { title: '评价审核' }
      },
      {
        path: 'changes',
        name: 'AdminChanges',
        component: () => import('@/views/admin/AdminChanges.vue'),
        meta: { title: '改签记录' }
      },
      {
        path: 'logs',
        name: 'AdminLogs',
        component: () => import('@/views/admin/AdminLogs.vue'),
        meta: { title: '操作日志' }
      },
      {
        path: 'statistics',
        name: 'AdminStatistics',
        component: () => import('@/views/admin/AdminStatistics.vue'),
        meta: { title: '统计与导出' }
      },
      {
        path: 'settings',
        name: 'AdminSettings',
        component: () => import('@/views/admin/AdminSettings.vue'),
        meta: { title: '权限与配置' }
      }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    component: () => import('@/views/NotFound.vue'),
    meta: { title: '页面不存在' }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior(to) {
    if (to.hash) {
      return new Promise(resolve => {
        setTimeout(() => {
          const el = document.getElementById(to.hash.slice(1))
          if (el) {
            el.scrollIntoView({ behavior: 'smooth', block: 'start' })
            resolve(false)
          } else {
            resolve({ top: 0 })
          }
        }, 350)
      })
    }
    return { top: 0 }
  }
})

router.beforeEach(async (to) => {
  document.title = `${to.meta.title || '烧冻鸡翅观影'} - 电影票在线购票系统`
  const userStore = useUserStore()

  if (to.meta.requiresAuth && !userStore.isLogin) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }

  if (to.meta.requiresAdmin) {
    if (!userStore.roles.length) {
      try {
        await userStore.fetchProfile()
      } catch (e) {
        await userStore.logout()
        return { path: '/login', query: { redirect: to.fullPath } }
      }
    }
    if (!userStore.isAdmin) {
      ElMessage.error('无权限访问管理后台')
      return { path: '/' }
    }
  }

  return true
})

export default router
