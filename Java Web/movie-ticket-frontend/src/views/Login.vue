<template>
  <div class="auth-page">
    <div class="auth-deco auth-deco--left" />
    <div class="auth-deco auth-deco--right" />
    <div class="auth-card">
      <div class="auth-brand">
        <span class="brand-mark">烧冻鸡翅</span>
        <span class="brand-sub">MOVIE TICKET</span>
      </div>
      <h2>账号登录</h2>
      <p class="auth-sub">欢迎回到烧冻鸡翅观影</p>
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @keyup.enter="submit">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="form.username" placeholder="请输入用户名" size="large" clearable />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input v-model="form.password" type="password" placeholder="请输入密码" size="large" show-password />
        </el-form-item>
        <el-button type="primary" size="large" :loading="loading" class="submit-btn" @click="submit">
          登 录
        </el-button>
      </el-form>
      <div class="auth-footer">
        还没有账号？
        <router-link to="/register" class="link">立即注册</router-link>
      </div>
      <el-alert type="info" :closable="false" class="demo-tip"
        title="测试数据：管理员 admin / Admin@123；普通用户 zhangsan / 123456" />
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/store/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const formRef = ref()
const loading = ref(false)

const form = reactive({ username: '', password: '' })
const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

async function submit() {
  await formRef.value.validate()
  loading.value = true
  try {
    await userStore.login(form)
    ElMessage.success('登录成功')
    const redirect = route.query.redirect
    router.push(typeof redirect === 'string' && redirect.startsWith('/') ? redirect : '/')
  } catch (e) {
    // 错误信息由 Axios 响应拦截器统一提示
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.auth-page {
  position: relative;
  min-height: calc(100vh - 120px);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
  overflow: hidden;
}
.auth-deco { position: absolute; width: 420px; height: 420px; border-radius: 50%; filter: blur(80px); opacity: 0.35; }
.auth-deco--left { left: -160px; top: -120px; background: var(--ui-primary); }
.auth-deco--right { right: -180px; bottom: -160px; background: var(--color-primary-light); }
.auth-card {
  position: relative;
  z-index: 1;
  width: 100%;
  max-width: 420px;
  background: var(--ui-surface);
  border: 1px solid var(--ui-border);
  border-radius: var(--radius-lg);
  padding: 36px;
  box-shadow: var(--shadow-card);
}
.auth-brand { display: flex; align-items: baseline; gap: 10px; justify-content: center; margin-bottom: 18px; }
.brand-mark { font-size: 26px; font-weight: 800; color: var(--ui-primary); letter-spacing: 2px; }
.brand-sub { font-size: 10px; letter-spacing: 3px; color: var(--ui-dim); }
.auth-card h2 { margin: 0; font-size: var(--font-xl); text-align: center; color: var(--ui-text); }
.auth-sub { margin: 6px 0 24px; text-align: center; color: var(--ui-muted); font-size: var(--font-sm); }
.submit-btn { width: 100%; }
.auth-footer { text-align: center; margin-top: 16px; font-size: var(--font-sm); color: var(--ui-muted); }
.link { color: var(--ui-primary); font-weight: 600; }
.demo-tip { margin-top: 20px; font-size: var(--font-xs); }
</style>
