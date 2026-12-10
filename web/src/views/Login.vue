<template>
  <div style="max-width:360px;margin:120px auto">
    <h2>登录</h2>
    <el-form @submit.prevent>
      <el-form-item label="用户名"><el-input v-model="form.username" /></el-form-item>
      <el-form-item label="密码"><el-input v-model="form.password" type="password" show-password /></el-form-item>
      <el-button type="primary" style="width:100%" :loading="loading" @click="login">登录</el-button>
    </el-form>
  </div>
</template>
<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { userHttp } from '../api/http'
const router = useRouter()
const loading = ref(false)
const form = reactive({ username: 'admin', password: 'Admin@123' })
async function login() {
  loading.value = true
  try {
    const { data } = await userHttp.post('/api/auth/login', form, { skipCrypto: !import.meta.env.VITE_CRYPTO_ENABLED })
    if (data.code !== 0) {
      ElMessage.error(data.message || '登录失败')
      return
    }
    localStorage.setItem('token', data.data.token)
    localStorage.setItem('userId', data.data.userId != null ? String(data.data.userId) : '')
    localStorage.setItem('username', data.data.username)
    localStorage.setItem('superAdmin', String(!!data.data.superAdmin))
    localStorage.setItem('permissions', JSON.stringify(data.data.permissions || []))
    const redirect = typeof router.currentRoute.value.query.redirect === 'string' ? router.currentRoute.value.query.redirect : ''
    router.push(redirect.startsWith('/') && !redirect.startsWith('//') ? redirect : '/')
  } catch (e) {
    ElMessage.error(e?.response?.data?.message || e.message)
  } finally {
    loading.value = false
  }
}
</script>
