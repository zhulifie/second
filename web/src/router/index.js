import { createRouter, createWebHistory } from 'vue-router'
import Login from '../views/Login.vue'
import Layout from '../layouts/MainLayout.vue'
import Users from '../views/Users.vue'
import Roles from '../views/Roles.vue'
import ExportPage from '../views/ExportPage.vue'
import MobileLayout from '../layouts/MobileLayout.vue'
import MobileTodos from '../views/mobile/MobileTodos.vue'
import MobileApproval from '../views/mobile/MobileApproval.vue'
import HandlingList from '../views/handling/HandlingList.vue'
import HandlingDetail from '../views/handling/HandlingDetail.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', component: Login },
    {
      path: '/m',
      component: MobileLayout,
      redirect: '/m/todos',
      children: [
        { path: 'todos', component: MobileTodos, meta: { perm: 'approval:todo', title: '我的待办' } },
        { path: 'approvals/:flowId', component: MobileApproval, meta: { perm: 'approval:todo', title: '审批详情' } }
      ]
    },
    {
      path: '/',
      component: Layout,
      redirect: '/users',
      children: [
        { path: 'users', component: Users, meta: { perm: 'user:list' } },
        { path: 'roles', component: Roles, meta: { perm: 'role:list' } },
        { path: 'export', component: ExportPage, meta: { perm: 'export:employee' } },
        { path: 'handling', component: HandlingList, meta: { perm: 'approval:todo' } },
        { path: 'handling/:flowId', component: HandlingDetail, meta: { perm: 'approval:todo' } }
      ]
    }
  ]
})

router.beforeEach((to) => {
  if (to.path === '/login') return true
  const token = localStorage.getItem('token')
  if (token && localStorage.getItem('mustChangePassword') === 'true') return '/login'
  if (!token) return { path: '/login', query: { redirect: to.fullPath } }
  const perms = JSON.parse(localStorage.getItem('permissions') || '[]')
  const superAdmin = localStorage.getItem('superAdmin') === 'true'
  if (to.meta.perm && !superAdmin && !perms.includes(to.meta.perm)) {
    return '/login'
  }
  return true
})

export default router
