<template>
  <div class="auth-page">
    <div class="auth-deco auth-deco--left" />
    <div class="auth-deco auth-deco--right" />
    <div class="auth-card">
      <div class="auth-brand">
        <span class="brand-mark">烧冻鸡翅</span>
        <span class="brand-sub">MOVIE TICKET</span>
      </div>
      <h2>用户注册</h2>
      <p class="auth-sub">创建账号，开启在线选座购票</p>
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @keyup.enter="submit">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="form.username" placeholder="3-50 个字符" size="large" clearable />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input v-model="form.password" type="password" placeholder="6-64 位密码" size="large" show-password />
        </el-form-item>
        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input v-model="form.confirmPassword" type="password" placeholder="请再次输入密码" size="large" show-password />
        </el-form-item>
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="form.phone" placeholder="11 位手机号" size="large" maxlength="11" clearable />
        </el-form-item>
        <el-form-item label="昵称" prop="nickname">
          <el-input v-model="form.nickname" placeholder="选填，默认与用户名相同" size="large" clearable />
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="form.email" placeholder="选填" size="large" clearable />
        </el-form-item>
        <el-button type="primary" size="large" :loading="loading" class="submit-btn" @click="submit">
          注 册
        </el-button>
      </el-form>
      <div class="auth-footer">
        已有账号？
        <router-link to="/login" class="link">去登录</router-link>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/store/user'

const router = useRouter()
const userStore = useUserStore()
const formRef = ref()
const loading = ref(false)

const form = reactive({
  username: '',
  password: '',
  confirmPassword: '',
  phone: '',
  nickname: '',
  email: ''
})

const rules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 3, max: 50, message: '用户名长度须为 3-50 个字符', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 64, message: '密码长度须为 6-64 个字符', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== form.password) callback(new Error('两次输入的密码不一致'))
        else callback()
      },
      trigger: 'blur'
    }
  ],
  phone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }
  ],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }]
}

async function submit() {
  await formRef.value.validate()
  loading.value = true
  try {
    await userStore.register({
      username: form.username,
      password: form.password,
      phone: form.phone,
      nickname: form.nickname || undefined,
      email: form.email || undefined
    })
    ElMessage.success('注册成功，已自动登录')
    router.push('/')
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
  max-width: 460px;
  background: var(--ui-surface);
  border: 1px solid var(--ui-border);
  border-radius: var(--radius-lg);
  padding: 32px 36px;
  box-shadow: var(--shadow-card);
}
.auth-brand { display: flex; align-items: baseline; gap: 10px; justify-content: center; margin-bottom: 18px; }
.brand-mark { font-size: 26px; font-weight: 800; color: var(--ui-primary); letter-spacing: 2px; }
.brand-sub { font-size: 10px; letter-spacing: 3px; color: var(--ui-dim); }
.auth-card h2 { margin: 0; font-size: var(--font-xl); text-align: center; color: var(--ui-text); }
.auth-sub { margin: 6px 0 20px; text-align: center; color: var(--ui-muted); font-size: var(--font-sm); }
.submit-btn { width: 100%; }
.auth-footer { text-align: center; margin-top: 16px; font-size: var(--font-sm); color: var(--ui-muted); }
.link { color: var(--ui-primary); font-weight: 600; }
</style>
