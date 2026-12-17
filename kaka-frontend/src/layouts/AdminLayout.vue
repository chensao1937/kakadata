<template>
  <el-container class="admin">
    <el-aside :width="collapsed ? '72px' : '232px'" class="aside">
      <div class="brand" :class="{ compact: collapsed }">
        <span class="brand-mark">K</span>
        <span v-if="!collapsed" class="brand-text">KakaData<small>{{ $t('管理控制台') }}</small></span>
      </div>

      <el-menu
        :default-active="activeMenu"
        :collapse="collapsed"
        router
        class="side-menu"
        background-color="transparent"
        text-color="#94a3b8"
        active-text-color="#ffffff"
      >
        <el-menu-item-group :title="$t('概览')">
          <el-menu-item index="/admin/dashboard"><el-icon><Odometer /></el-icon><span>{{ $t('工作台') }}</span></el-menu-item>
        </el-menu-item-group>
        <el-menu-item-group :title="$t('商品与库存')">
          <el-menu-item index="/admin/products"><el-icon><Goods /></el-icon><span>{{ $t('商品管理') }}</span></el-menu-item>
          <el-menu-item v-if="auth.isAdmin" index="/admin/categories"><el-icon><Folder /></el-icon><span>{{ $t('分类管理') }}</span></el-menu-item>
          <el-menu-item index="/admin/cards"><el-icon><Ticket /></el-icon><span>{{ $t('卡密管理') }}</span></el-menu-item>
        </el-menu-item-group>
        <el-menu-item-group :title="$t('交易与服务')">
          <el-menu-item index="/admin/orders"><el-icon><List /></el-icon><span>{{ $t('订单管理') }}</span></el-menu-item>
          <el-menu-item index="/admin/tickets"><el-icon><Service /></el-icon><span>{{ $t('售后工单') }}</span></el-menu-item>
          <el-menu-item index="/admin/coupons"><el-icon><Discount /></el-icon><span>{{ $t('优惠码') }}</span></el-menu-item>
          <el-menu-item v-if="auth.isAdmin && coinPayEnabled" index="/admin/coin-codes"><el-icon><Coin /></el-icon><span>{{ $t('卡币兑换码') }}</span></el-menu-item>
        </el-menu-item-group>
        <el-menu-item-group v-if="auth.isAdmin" :title="$t('会员管理')">
          <el-menu-item index="/admin/members"><el-icon><User /></el-icon><span>{{ $t('会员列表') }}</span></el-menu-item>
          <el-menu-item index="/admin/member-stats"><el-icon><TrendCharts /></el-icon><span>{{ $t('会员统计') }}</span></el-menu-item>
          <el-menu-item index="/admin/shop-applications"><el-icon><Shop /></el-icon><span>{{ $t('店铺管理') }}</span></el-menu-item>
        </el-menu-item-group>
        <el-menu-item-group v-if="auth.isAdmin" :title="$t('安全管控')">
          <el-menu-item index="/admin/operation-logs"><el-icon><Document /></el-icon><span>{{ $t('操作日志') }}</span></el-menu-item>
          <el-menu-item index="/admin/login-logs"><el-icon><User /></el-icon><span>{{ $t('登录日志') }}</span></el-menu-item>
        </el-menu-item-group>
        <el-menu-item-group v-if="auth.isAdmin" :title="$t('系统与财务')">
          <el-menu-item v-if="onlinePaymentEnabled" index="/admin/channels"><el-icon><CreditCard /></el-icon><span>{{ $t('支付通道') }}</span></el-menu-item>
          <el-menu-item index="/admin/announcements"><el-icon><Bell /></el-icon><span>{{ $t('公告管理') }}</span></el-menu-item>
          <el-menu-item v-if="fundPoolEnabled" index="/admin/withdraws"><el-icon><Wallet /></el-icon><span>{{ $t('提现审核') }}</span></el-menu-item>
          <el-menu-item index="/admin/templates"><el-icon><Message /></el-icon><span>{{ $t('通知模板') }}</span></el-menu-item>
          <el-menu-item index="/admin/configs"><el-icon><Setting /></el-icon><span>{{ $t('系统配置') }}</span></el-menu-item>
        </el-menu-item-group>
      </el-menu>

      <button v-if="auth.isAdmin" class="collapse-btn" @click="isCollapse = !isCollapse">
        <el-icon><Expand v-if="collapsed" /><Fold v-else /></el-icon>
        <span v-if="!collapsed">{{ $t('收起菜单') }}</span>
      </button>
    </el-aside>

    <el-container class="content-wrap">
      <el-header class="header">
        <div class="header-left">
          <span class="crumb">{{ route.meta.title || $t('工作台') }}</span>
          <el-tag v-if="roleText" size="small" type="info" effect="plain" class="role-tag">{{ roleText }}</el-tag>
        </div>
        <div class="header-right">
          <LanguageSwitch />
          <!-- v-if="!auth.isMerchant" -->
          <router-link  to="/" class="shop-link"  target="_blank"><el-icon><Shop /></el-icon>{{ $t('返回商城') }}</router-link>
          <el-dropdown @command="onCommand">
            <span class="user-chip">
              <el-avatar :size="32" class="avatar">{{ displayName.charAt(0).toUpperCase() }}</el-avatar>
              <span class="user-name">{{ displayName }}</span>
              <el-icon><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="password"><el-icon><Lock /></el-icon>{{ $t('修改密码') }}</el-dropdown-item>
                <el-dropdown-item command="logout" divided><el-icon><SwitchButton /></el-icon>{{ $t('退出登录') }}</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>
      <el-main class="main admin-main">
        <router-view />
      </el-main>
    </el-container>
    <ChangePasswordDialog v-model="passwordDialogVisible" @success="onPasswordChanged" />
  </el-container>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/store/auth'
import request from '@/utils/request'
import { readSystemConfig } from '@/utils/systemConfig'
import ChangePasswordDialog from '@/components/ChangePasswordDialog.vue'
import LanguageSwitch from '@/components/LanguageSwitch.vue'
import { tr } from '@/i18n'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const isCollapse = ref(false)
const systemConfig = ref(readSystemConfig())
const onlinePaymentEnabled = computed(() => systemConfig.value.onlinePaymentEnabled !== false)
const fundPoolEnabled = computed(() => systemConfig.value.fundPoolEnabled !== false)
const coinPayEnabled = computed(() => systemConfig.value.coinPayEnabled === true)
const collapsed = computed(() => auth.isAdmin && isCollapse.value)
const passwordDialogVisible = ref(false)
const activeMenu = computed(() => route.path)
const displayName = computed(() => {
  const nickname = auth.user?.nickname?.trim()
  return nickname || auth.user?.email || auth.user?.account || tr('用户')
})
const roleText = computed(() => {
  if (auth.isAdmin) return tr('管理员')
  if (auth.isMerchant) return tr('商户')
  return ''
})

function onCommand(command) {
  if (command === 'password') {
    passwordDialogVisible.value = true
  } else if (command === 'logout') {
    auth.logout()
    router.push('/login')
  }
}

function onPasswordChanged() {
  auth.logout()
  router.push('/login')
}

onMounted(async () => {
  if (!auth.isAdmin) {
    return
  }
  try {
    const res = await request.get('/system/config/detail')
    systemConfig.value = { ...systemConfig.value, ...(res.data || {}) }
  } catch {
    // 配置加载失败时沿用本地缓存
  }
})
</script>

<style scoped>
.admin {
  height: 100%;
}

.aside {
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background: #0f172a;
  transition: width 0.25s ease;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 68px;
  padding: 0 20px;
  flex-shrink: 0;
  color: #fff;
}

.brand.compact {
  justify-content: center;
  padding: 0;
}

.brand-mark {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 34px;
  height: 34px;
  border-radius: 10px;
  background: linear-gradient(135deg, #6366f1, #06b6d4);
  font-size: 17px;
  font-weight: 800;
  box-shadow: 0 6px 16px rgba(6, 182, 212, 0.25);
}

.brand-text {
  display: flex;
  flex-direction: column;
  font-size: 16px;
  font-weight: 700;
  line-height: 1.3;
  white-space: nowrap;
}

.brand-text small {
  font-size: 11px;
  font-weight: 400;
  color: #64748b;
}

.side-menu {
  flex: 1;
  border-right: none;
  padding: 8px 10px;
  overflow-x: hidden;
}

.side-menu :deep(.el-menu-item-group__title) {
  padding: 18px 12px 8px;
  font-size: 11px;
  letter-spacing: 0.08em;
  color: #475569;
}

.side-menu :deep(.el-menu-item) {
  height: 42px;
  margin-bottom: 4px;
  border-radius: 8px;
  font-size: 13px;
  font-weight: 500;
}

.side-menu :deep(.el-menu-item:hover) {
  background: rgba(148, 163, 184, 0.12) !important;
  color: #fff !important;
}

.side-menu :deep(.el-menu-item.is-active) {
  position: relative;
  background: linear-gradient(90deg, rgba(99, 102, 241, 0.9), rgba(124, 58, 237, 0.7)) !important;
  color: #fff !important;
  box-shadow: 0 4px 12px rgba(79, 70, 229, 0.25);
}

.collapse-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  height: 44px;
  margin: 8px 10px 16px;
  border: 1px solid rgba(148, 163, 184, 0.18);
  border-radius: 8px;
  background: rgba(148, 163, 184, 0.08);
  color: #94a3b8;
  font-family: inherit;
  font-size: 12px;
  cursor: pointer;
  transition: all 0.2s ease;
}

.collapse-btn:hover {
  background: rgba(148, 163, 184, 0.16);
  color: #fff;
}

.content-wrap {
  min-width: 0;
}

.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 68px;
  padding: 0 24px;
  background: #fff;
  border-bottom: 1px solid var(--color-border);
}

.header-left,
.header-right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.crumb {
  font-size: 17px;
  font-weight: 700;
  letter-spacing: -0.01em;
}

.role-tag {
  border-radius: 6px;
}

.shop-link {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: var(--color-text-secondary);
  font-size: 13px;
  font-weight: 500;
}

.user-chip {
  display: flex;
  align-items: center;
  gap: 8px;
  padding-left: 12px;
  border-left: 1px solid var(--color-border);
  cursor: pointer;
  color: var(--color-text-secondary);
  font-size: 13px;
  font-weight: 500;
  outline: none;
}

.user-chip:focus,
.user-chip:focus-visible {
  outline: none;
  box-shadow: none;
}

.avatar {
  background: linear-gradient(135deg, #6366f1, #06b6d4);
  color: #fff;
  font-weight: 700;
}

.main {
  padding: 24px;
  background: var(--color-bg);
}
</style>
