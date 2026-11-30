import { createRouter, createWebHistory } from 'vue-router'
import { getToken } from '../api/http'
import { loadMe, session } from '../session'
import AppShell from '../components/AppShell.vue'
import LoginView from '../views/LoginView.vue'
import RegisterView from '../views/RegisterView.vue'
import StatsView from '../views/StatsView.vue'
import BillsView from '../views/BillsView.vue'
import ReviewView from '../views/ReviewView.vue'
import EntryView from '../views/EntryView.vue'
import UsersView from '../views/UsersView.vue'
import RolesView from '../views/RolesView.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', component: LoginView, meta: { public: true, guest: true, title: '登录' } },
    { path: '/register', component: RegisterView, meta: { public: true, guest: true, title: '注册' } },
    {
      path: '/',
      component: AppShell,
      children: [
        { path: '', name: 'stats', component: StatsView, props: { scope: 'mine' }, meta: { perm: 'stats', title: '我的统计' } },
        {
          path: 'stats/company',
          name: 'company-stats',
          component: StatsView,
          props: { scope: 'company' },
          meta: { perm: 'stats', requires: 'review', title: '全员统计' },
        },
        { path: 'bills', name: 'bills', component: BillsView, meta: { perm: 'bills', title: '我的账单' } },
        { path: 'review', name: 'review', component: ReviewView, meta: { perm: 'review', anyOf: ['review', 'pay'], title: '审核' } },
        { path: 'entry/:id?', name: 'entry', component: EntryView, meta: { title: '录入' } },
        { path: 'users', name: 'users', component: UsersView, meta: { perm: 'users', title: '用户' } },
        { path: 'roles', name: 'roles', component: RolesView, meta: { perm: 'roles', title: '权限' } },
      ],
    },
  ],
})

router.beforeEach(async (to) => {
  if (to.meta.public) {
    if (to.meta.guest && getToken()) return '/'
    return true
  }
  if (!getToken()) return '/login'
  if (!session.user) {
    try {
      await loadMe()
    } catch {
      return '/login'
    }
  }
  return true
})

router.afterEach((to) => {
  const title = to.meta.title ? `${to.meta.title} · 账单报销` : '账单报销'
  document.title = title
})

export default router
