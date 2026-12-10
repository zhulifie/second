<template>
  <div class="m-shell">
    <header class="m-header">
      <div class="m-header-left">
        <el-button v-if="showBack" link class="m-back" @click="goBack">‹ 返回</el-button>
        <span class="m-title">{{ title }}</span>
      </div>
      <div class="m-header-right">
        <span class="m-user">{{ username }}</span>
        <el-button link class="m-logout" @click="logout">退出</el-button>
      </div>
    </header>
    <main class="m-body">
      <router-view />
    </main>
  </div>
</template>
<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { userHttp } from '../api/http'

const route = useRoute()
const router = useRouter()
const username = localStorage.getItem('username') || ''
const title = computed(() => route.meta.title || '移动端待办')
const showBack = computed(() => route.path !== '/m/todos')

function goBack() {
  if (window.history.state && window.history.state.back) {
    router.back()
  } else {
    router.push('/m/todos')
  }
}
async function logout() {
  try { await userHttp.post('/api/auth/logout', {}, { skipCrypto: true }) } catch (e) {}
  localStorage.clear()
  router.push({ path: '/login', query: { redirect: '/m/todos' } })
}
</script>
<style>
/* 移动端外壳：窄屏铺满，宽屏居中成手机宽度 */
.m-shell {
  min-height: 100vh;
  max-width: 480px;
  margin: 0 auto;
  background: #f5f6f8;
  display: flex;
  flex-direction: column;
  box-shadow: 0 0 12px rgba(0, 0, 0, 0.06);
}
.m-header {
  position: sticky;
  top: 0;
  z-index: 10;
  height: 48px;
  padding: 0 12px;
  background: #001529;
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.m-header-left, .m-header-right { display: flex; align-items: center; gap: 8px; min-width: 0; }
.m-title { font-weight: 700; font-size: 16px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.m-user { font-size: 13px; opacity: 0.85; max-width: 110px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.m-header .m-back, .m-header .m-logout { color: #fff; font-size: 14px; }
.m-body { flex: 1; padding: 12px; }
</style>
