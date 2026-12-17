import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/store/auth'
import { tr } from '@/i18n'

const BUYER_LAYOUT_RETRY_KEY = 'kaka:buyer-layout-import-retry'

/** Vite 开发服务器热更新或重启后，浏览器可能短暂拿到旧模块地址而动态导入失败；自动重载一次即可恢复。 */
async function loadBuyerLayout() {
  try {
    const module = await import('@/layouts/BuyerLayout.vue')
    sessionStorage.removeItem(BUYER_LAYOUT_RETRY_KEY)
    return module
  } catch (error) {
    const message = error instanceof Error ? error.message : String(error)
    const isModuleFetchFailure = /Failed to fetch dynamically imported module|Importing a module script failed|ChunkLoadError/i.test(message)
    if (!isModuleFetchFailure) {
      throw error
    }
    if (sessionStorage.getItem(BUYER_LAYOUT_RETRY_KEY)) {
      sessionStorage.removeItem(BUYER_LAYOUT_RETRY_KEY)
      throw error
    }
    sessionStorage.setItem(BUYER_LAYOUT_RETRY_KEY, '1')
    const url = new URL(window.location.href)
    url.searchParams.set('_vite_retry', String(Date.now()))
    window.location.replace(url.toString())
    return new Promise(() => {})
  }
}

const routes = [
  { path: '/login', component: () => import('@/views/Login.vue'), meta: { public: true } },
  { path: '/register', component: () => import('@/views/Register.vue'), meta: { public: true } },
  { path: '/forgot-password', component: () => import('@/views/ForgotPassword.vue'), meta: { public: true, title: tr('忘记密码') } },
  { path: '/pay-confirm', component: () => import('@/views/PayConfirm.vue'), meta: { public: true, title: tr('线下支付确认') } },
  {
    path: '/',
    component: loadBuyerLayout,
    children: [
      { path: '', component: () => import('@/views/buyer/Shop.vue'), meta: { title: tr('商城') } },
      { path: 'order/query', component: () => import('@/views/buyer/OrderQuery.vue'), meta: { title: tr('订单找回') } },
      { path: 'order/:id', component: () => import('@/views/buyer/OrderDetail.vue'), meta: { title: tr('订单详情') } },
      { path: 'profile', component: () => import('@/views/buyer/Profile.vue'), meta: { title: tr('个人中心'), requiresAuth: true } }
    ]
  },
  {
    path: '/admin',
    component: () => import('@/layouts/AdminLayout.vue'),
    meta: { requiresAuth: true, roles: ['ADMIN', 'MERCHANT'] },
    children: [
      { path: 'dashboard', component: () => import('@/views/admin/Dashboard.vue'), meta: { title: tr('工作台') } },
      { path: 'products', component: () => import('@/views/admin/ProductList.vue'), meta: { title: tr('商品管理') } },
      { path: 'categories', component: () => import('@/views/admin/CategoryList.vue'), meta: { title: tr('分类管理') } },
      { path: 'cards', component: () => import('@/views/admin/CardList.vue'), meta: { title: tr('卡密管理') } },
      { path: 'orders', component: () => import('@/views/admin/OrderList.vue'), meta: { title: tr('订单管理') } },
      { path: 'tickets', component: () => import('@/views/admin/TicketList.vue'), meta: { title: tr('售后工单') } },
      { path: 'coupons', component: () => import('@/views/admin/CouponList.vue'), meta: { title: tr('优惠码') } },
      { path: 'coin-codes', component: () => import('@/views/admin/CoinRedeemCodeList.vue'), meta: { title: tr('卡币兑换码'), roles: ['ADMIN'] } },
      { path: 'members', component: () => import('@/views/admin/MemberList.vue'), meta: { title: tr('会员列表'), roles: ['ADMIN'] } },
      { path: 'member-stats', component: () => import('@/views/admin/MemberStats.vue'), meta: { title: tr('会员统计'), roles: ['ADMIN'] } },
      { path: 'shop-applications', component: () => import('@/views/admin/ShopApplicationList.vue'), meta: { title: tr('店铺管理'), roles: ['ADMIN'] } },
      { path: 'channels', component: () => import('@/views/admin/ChannelList.vue'), meta: { title: tr('支付通道') } },
      { path: 'announcements', component: () => import('@/views/admin/AnnouncementList.vue'), meta: { title: tr('公告管理') } },
      { path: 'withdraws', component: () => import('@/views/admin/WithdrawList.vue'), meta: { title: tr('提现审核') } },
      { path: 'templates', component: () => import('@/views/admin/TemplateList.vue'), meta: { title: tr('通知模板') } },
      { path: 'configs', component: () => import('@/views/admin/ConfigList.vue'), meta: { title: tr('系统配置') } },
      { path: 'operation-logs', component: () => import('@/views/admin/OperationLogList.vue'), meta: { title: tr('操作日志'), roles: ['ADMIN'] } },
      { path: 'login-logs', component: () => import('@/views/admin/LoginLogList.vue'), meta: { title: tr('登录日志'), roles: ['ADMIN'] } }
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to) => {
  const auth = useAuthStore()
  if (to.meta.requiresAuth) {
    if (!auth.isLoggedIn) return '/login'
    if (to.meta.roles && !to.meta.roles.includes(auth.role)) return '/'
  }
  if (to.path === '/login' && auth.isLoggedIn) return '/admin/dashboard'
  return true
})

export default router
