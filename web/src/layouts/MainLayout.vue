<template>
  <el-container style="height:100vh">
    <el-aside width="220px" style="background:#001529;color:#fff">
      <div style="padding:16px;font-weight:700">后台管理脚手架</div>
      <el-menu background-color="#001529" text-color="#fff" active-text-color="#409EFF" router :default-active="activeMenu">
        <el-menu-item v-if="can('user:list')" index="/users">用户管理</el-menu-item>
        <el-menu-item v-if="can('role:list')" index="/roles">角色权限</el-menu-item>
        <el-menu-item v-if="can('export:employee')" index="/export">员工导出</el-menu-item>
        <el-menu-item v-if="can('approval:todo')" index="/handling">经办</el-menu-item>
        <el-menu-item v-if="can('approval:todo')" index="/m/todos">移动端待办</el-menu-item>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header style="display:flex;justify-content:space-between;align-items:center;border-bottom:1px solid #eee">
        <div>当前用户：{{ username }}</div>
        <el-button type="danger" link @click="logout">退出</el-button>
      </el-header>
      <el-main><router-view /></el-main>
    </el-container>
  </el-container>
</template>
<script setup>
import { computed } from 'vue'
import { userHttp } from '../api/http'
import { useRoute, useRouter } from 'vue-router'
const router = useRouter()
const route = useRoute()
// 经办详情 /handling/:flowId 时，左侧仍高亮「经办」
const activeMenu = computed(() => (route.path.startsWith('/handling') ? '/handling' : route.path))
const username = localStorage.getItem('username') || ''
const perms = JSON.parse(localStorage.getItem('permissions') || '[]')
const superAdmin = localStorage.getItem('superAdmin') === 'true'
function can(code) { return superAdmin || perms.includes(code) }
async function logout() {
  try { await userHttp.post('/api/auth/logout', {}, { skipCrypto: true }) } catch (e) {}
  localStorage.clear()
  router.push('/login')
}
</script>
