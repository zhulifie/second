<template>
  <div style="max-width:360px;margin:120px auto">
    <template v-if="!mustChange">
      <h2>登录</h2>
      <el-form @submit.prevent>
        <el-form-item label="用户名"><el-input v-model="form.username" /></el-form-item>
        <el-form-item label="密码"><el-input v-model="form.password" type="password" show-password /></el-form-item>
        <el-button type="primary" style="width:100%" :loading="loading" @click="login">登录</el-button>
      </el-form>
    </template>
    <template v-else>
      <h2>请先修改初始密码</h2>
      <el-form @submit.prevent>
        <el-form-item label="旧密码"><el-input v-model="pwd.oldPassword" type="password" show-password /></el-form-item>
        <el-form-item label="新密码"><el-input v-model="pwd.newPassword" type="password" show-password /></el-form-item>
        <el-form-item label="确认新密码"><el-input v-model="pwd.confirmPassword" type="password" show-password /></el-form-item>
        <el-button type="primary" style="width:100%" :loading="loading" @click="changePassword">修改密码</el-button>
      </el-form>
    </template>
  </div>
</template>
<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { userHttp } from '../api/http'
const router = useRouter()
const loading = ref(false)
// 不预填任何账号口令；首启引导管理员口令见部署环境 BOOTSTRAP_ADMIN_PASSWORD，登录后强制改密
const form = reactive({ username: '', password: '' })
const pwd = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })
const mustChange = ref(localStorage.getItem('mustChangePassword') === 'true' && !!localStorage.getItem('token'))
function goHome() {
  const redirect = typeof router.currentRoute.value.query.redirect === 'string' ? router.currentRoute.value.query.redirect : ''
  router.push(redirect.startsWith('/') && !redirect.startsWith('//') ? redirect : '/')
}
async function login() {
  loading.value = true
  try {
    const { data } = await userHttp.post('/api/auth/login', form)
    if (data.code !== 0) {
      ElMessage.error(data.message || '登录失败')
      return
    }
    localStorage.setItem('token', data.data.token)
    localStorage.setItem('userId', data.data.userId != null ? String(data.data.userId) : '')
    localStorage.setItem('username', data.data.username)
    localStorage.setItem('superAdmin', String(!!data.data.superAdmin))
    localStorage.setItem('permissions', JSON.stringify(data.data.permissions || []))
    localStorage.setItem('mustChangePassword', String(!!data.data.mustChangePassword))
    if (data.data.mustChangePassword) {
      pwd.oldPassword = form.password
      mustChange.value = true
      ElMessage.warning('请先修改初始密码')
      return
    }
    goHome()
  } catch (e) {
    ElMessage.error(e?.response?.data?.message || e.message)
  } finally {
    loading.value = false
  }
}
async function changePassword() {
  if (pwd.newPassword !== pwd.confirmPassword) {
    ElMessage.error('两次输入的新密码不一致')
    return
  }
  loading.value = true
  try {
    const { data } = await userHttp.post('/api/auth/change-password', {
      oldPassword: pwd.oldPassword,
      newPassword: pwd.newPassword
    })
    if (data.code !== 0) {
      ElMessage.error(data.message || '修改密码失败')
      return
    }
    localStorage.setItem('mustChangePassword', 'false')
    mustChange.value = false
    ElMessage.success('密码已修改')
    goHome()
  } catch (e) {
    ElMessage.error(e?.response?.data?.message || e.message)
  } finally {
    loading.value = false
  }
}
</script>
