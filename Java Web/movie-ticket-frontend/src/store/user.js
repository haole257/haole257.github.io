import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { loginApi, registerApi, logoutApi, getProfileApi } from '@/api/auth'
import { getToken, setToken, removeToken } from '@/utils/auth'

export const useUserStore = defineStore('user', () => {
  const token = ref(getToken())
  const userInfo = ref(null)
  const roles = ref([])

  const isLogin = computed(() => Boolean(token.value))
  const isAdmin = computed(() => roles.value.includes('ADMIN'))

  function applyLoginResult(data) {
    token.value = data.token
    setToken(data.token)
    userInfo.value = data.user || null
    roles.value = data.user?.roles || []
  }

  async function login(data) {
    const result = await loginApi(data)
    applyLoginResult(result)
    return result
  }

  async function register(data) {
    const result = await registerApi(data)
    applyLoginResult(result)
    return result
  }

  async function fetchProfile() {
    const data = await getProfileApi()
    userInfo.value = data
    roles.value = data?.roles || []
    return data
  }

  async function logout() {
    try {
      await logoutApi()
    } catch (e) {
      // 退出时即使后端请求失败，也需清除本地登录态
    } finally {
      token.value = ''
      userInfo.value = null
      roles.value = []
      removeToken()
    }
  }

  return { token, userInfo, roles, isLogin, isAdmin, login, register, fetchProfile, logout }
})
