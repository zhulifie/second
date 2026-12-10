import { createRouter, createWebHistory } from 'vue-router'
import Login from '../views/Login.vue'
import Layout from '../layouts/MainLayout.vue'
import Users from '../views/Users.vue'
import Roles from '../views/Roles.vue'
import ExportPage from '../views/ExportPage.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', component: Login },
    {
      path: '/',
      component: Layout,
      redirect: '/users',
      children: [
        { path: 'users', component: Users, meta: { perm: 'user:list' } },
        { path: 'roles', component: Roles, meta: { perm: 'role:list' } },
        { path: 'export', component: ExportPage, meta: { perm: 'export:employee' } }
      ]
    }
  ]
})

router.beforeEach((to) => {
  if (to.path === '/login') return true
  const token = localStorage.getItem('token')
  if (!token) return '/login'
  const perms = JSON.parse(localStorage.getItem('permissions') || '[]')
  const superAdmin = localStorage.getItem('superAdmin') === 'true'
  if (to.meta.perm && !superAdmin && !perms.includes(to.meta.perm)) {
    return '/login'
  }
  return true
})

export default router
