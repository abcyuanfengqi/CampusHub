import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('../views/Login.vue'),
    meta: { title: '登录', public: true }
  },
  {
    path: '/register',
    name: 'Register',
    component: () => import('../views/Register.vue'),
    meta: { title: '注册', public: true }
  },
  {
    path: '/',
    component: () => import('../layouts/MainLayout.vue'),
    redirect: '/dashboard',
    children: [
      { path: 'dashboard', name: 'Dashboard', component: () => import('../views/Dashboard.vue'), meta: { title: '首页' } },
      { path: 'search', name: 'Search', component: () => import('../views/Search.vue'), meta: { title: '搜索' } },
      { path: 'club', name: 'ClubList', component: () => import('../views/ClubList.vue'), meta: { title: '社团' } },
      { path: 'club/:id', name: 'ClubDetail', component: () => import('../views/ClubDetail.vue'), meta: { title: '社团详情', activeMenu: '/club' } },
      { path: 'competition', name: 'CompetitionList', component: () => import('../views/CompetitionList.vue'), meta: { title: '竞赛组队' } },
      { path: 'competition/:id', name: 'CompetitionDetail', component: () => import('../views/CompetitionDetail.vue'), meta: { title: '竞赛详情', activeMenu: '/competition' } },
      { path: 'activity', name: 'ActivityList', component: () => import('../views/ActivityList.vue'), meta: { title: '活动' } },
      { path: 'activity/:id', name: 'ActivityDetail', component: () => import('../views/ActivityDetail.vue'), meta: { title: '活动详情', activeMenu: '/activity' } },
      { path: 'secondhand', name: 'SecondhandList', component: () => import('../views/SecondhandList.vue'), meta: { title: '二手闲置' } },
      { path: 'lostfound', name: 'LostFoundList', component: () => import('../views/LostFoundList.vue'), meta: { title: '失物招领' } },
      { path: 'notify', name: 'NotifyList', component: () => import('../views/NotifyList.vue'), meta: { title: '消息中心' } },
      { path: 'stat', name: 'StatDashboard', component: () => import('../views/StatDashboard.vue'), meta: { title: '数据看板', roles: ['ADMIN'] } },
      { path: 'admin', name: 'Admin', component: () => import('../views/Admin.vue'), meta: { title: '管理后台', roles: ['ADMIN'] } },
      { path: 'profile', name: 'Profile', component: () => import('../views/Profile.vue'), meta: { title: '个人中心' } }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    component: () => import('../views/NotFound.vue'),
    meta: { title: '页面不存在', public: true }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

// 路由守卫：登录校验 + 角色校验 + 页面标题
router.beforeEach((to, from, next) => {
  document.title = `${to.meta.title || 'CampusHub'} · CampusHub 校园服务中心`
  const token = localStorage.getItem('token')
  if (to.meta.public) {
    next()
    return
  }
  if (!token) {
    next({ path: '/login', query: { redirect: to.fullPath } })
    return
  }
  // 角色路由守卫：例如数据看板/管理后台仅 ADMIN 可访问
  if (to.meta.roles && !to.meta.roles.includes(localStorage.getItem('role'))) {
    next('/dashboard')
    return
  }
  next()
})

export default router