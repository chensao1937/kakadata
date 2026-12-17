<template>
  <div class="buyer-layout">
    <header class="site-header">
      <div class="header-inner">
        <router-link to="/" class="brand">
          <span class="brand-mark">K</span>
          <span class="brand-name">{{ systemConfig.siteName || systemConfig.systemName || $t('KakaData 发卡平台') }}</span>
        </router-link>

        <nav class="main-nav">
          <router-link to="/">{{ $t('商城') }}</router-link>
          <router-link to="/order/query">{{ $t('订单找回') }}</router-link>
        </nav>

        <div class="header-actions">
          <LanguageSwitch />
          <a
            v-if="systemConfig.servicePhone"
            :href="`tel:${systemConfig.servicePhone}`"
            class="service-phone"
            :title="$t('客服电话') + '：' + systemConfig.servicePhone"
          >
            <el-icon><Phone /></el-icon>
            <span>{{ systemConfig.servicePhone }}</span>
          </a>
          <div
            v-if="systemConfig.wechatQr || systemConfig.miniProgramQr"
            class="wechat-entry"
            tabindex="0"
            :aria-label="$t('微信客服二维码')"
          >
            <span class="wechat-icon">
              <svg viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
                <path d="M9.2 3C5.2 3 2 5.7 2 9.1c0 1.9 1 3.6 2.7 4.8l-.7 2.1 2.4-1.2c.9.3 1.8.4 2.8.4h.7a5.3 5.3 0 0 1-.2-1.4c0-3.3 3.1-5.9 7-5.9h.5C16.1 4.8 12.9 3 9.2 3Zm-2.5 4a1 1 0 1 1 0 2 1 1 0 0 1 0-2Zm5 0a1 1 0 1 1 0 2 1 1 0 0 1 0-2Z" />
                <path d="M22 13.7c0-2.8-2.7-5-6-5s-6 2.2-6 5 2.7 5 6 5c.7 0 1.4-.1 2-.3l1.9 1-.5-1.7c1.6-.9 2.6-2.3 2.6-4Zm-8-1.4a.9.9 0 1 1 0 1.8.9.9 0 0 1 0-1.8Zm4 0a.9.9 0 1 1 0 1.8.9.9 0 0 1 0-1.8Z" />
              </svg>
            </span>
            <div class="wechat-popover">
              <div class="popover-title">{{ $t('扫码联系客服') }}</div>
              <div class="qr-list">
                <div v-if="systemConfig.wechatQr" class="qr-item">
                  <img :src="systemConfig.wechatQr" :alt="$t('微信公众号二维码')" />
                  <span>{{ $t('微信公众号') }}</span>
                </div>
                <div v-if="systemConfig.miniProgramQr" class="qr-item">
                  <img :src="systemConfig.miniProgramQr" :alt="$t('小程序二维码')" />
                  <span>{{ $t('小程序') }}</span>
                </div>
              </div>
            </div>
          </div>
          <template v-if="auth.isLoggedIn">
            <router-link v-if="auth.isMerchant" to="/admin/dashboard" class="workbench-link">{{ $t('工作台') }}</router-link>
            <el-dropdown @command="onCommand">
              <span class="user-chip">
                <el-avatar :size="30" class="avatar">{{ displayName.charAt(0).toUpperCase() }}</el-avatar>
                <span class="user-name">{{ displayName }}</span>
                <el-icon><ArrowDown /></el-icon>
              </span>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item v-if="auth.isAdmin" command="console">
                    <el-icon><Monitor /></el-icon>{{ $t('控制台') }}
                  </el-dropdown-item>
                  <el-dropdown-item command="profile">
                    <el-icon><User /></el-icon>{{ $t('个人中心') }}
                  </el-dropdown-item>
                  <el-dropdown-item command="password">
                    <el-icon><Lock /></el-icon>{{ $t('修改密码') }}
                  </el-dropdown-item>
                  <el-dropdown-item command="logout" divided>
                    <el-icon><SwitchButton /></el-icon>{{ $t('退出登录') }}
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
          <template v-else>
            <router-link to="/login" class="text-link">{{ $t('登录') }}</router-link>
            <router-link to="/register" class="signup-link">{{ $t('免费注册') }}</router-link>
          </template>
        </div>
      </div>
    </header>

    <main class="site-main">
      <router-view />
    </main>

    <footer class="site-footer">
      <div class="footer-inner">
        <div class="footer-brand">
          <div class="footer-logo">
            <span class="brand-mark">K</span>
            {{ systemConfig.siteName || systemConfig.systemName || 'KakaData' }}
          </div>
          <p>{{ $t('虚拟商品自动发货平台，让交易更简单、更可靠。') }}</p>
        </div>
        <div class="footer-links">
          <div>
            <h4>{{ $t('快速入口') }}</h4>
            <router-link to="/">{{ $t('商品商城') }}</router-link>
            <router-link to="/order/query">{{ $t('订单找回') }}</router-link>
          </div>
          <div>
            <h4>{{ $t('账户') }}</h4>
            <router-link to="/login">{{ $t('登录') }}</router-link>
            <router-link to="/register">{{ $t('注册账号') }}</router-link>
          </div>
          <div>
            <h4>{{ $t('服务支持') }}</h4>
            <span>{{ $t('7×24 在线客服') }}</span>
            <span>{{ $t('自动发货 · 即时到账') }}</span>
          </div>
        </div>
      </div>
      <div class="footer-bottom">
        <span>© {{ new Date().getFullYear() }} {{ systemConfig.siteName || systemConfig.systemName || 'KakaData' }}. All rights reserved.</span>
        <span v-if="systemConfig.icpNo" class="filing">{{ systemConfig.icpNo }}</span>
        <span v-if="systemConfig.policeNo" class="filing">{{ systemConfig.policeNo }}</span>
        <span v-if="systemConfig.complaintPhone" class="filing">{{ $t('投诉电话：') + systemConfig.complaintPhone }}</span>
        <span v-if="systemConfig.serviceEmail" class="filing">{{ $t('客服邮箱：') + systemConfig.serviceEmail }}</span>
      </div>
    </footer>
    <ChangePasswordDialog v-model="passwordDialogVisible" @success="onPasswordChanged" />
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/store/auth'
import ChangePasswordDialog from '@/components/ChangePasswordDialog.vue'
import LanguageSwitch from '@/components/LanguageSwitch.vue'
import { readSystemConfig, syncPublicSystemConfig } from '@/utils/systemConfig'
import { tr } from '@/i18n'

const router = useRouter()
const auth = useAuthStore()
const passwordDialogVisible = ref(false)
const systemConfig = ref(readSystemConfig())

onMounted(async () => {
  systemConfig.value = await syncPublicSystemConfig()
})
const displayName = computed(() => {
  const nickname = auth.user?.nickname?.trim()
  return nickname || auth.user?.email || auth.user?.account || tr('用户')
})

function onCommand(command) {
  if (command === 'console') {
    router.push('/admin/dashboard')
  } else if (command === 'profile') {
    router.push('/profile')
  } else if (command === 'password') {
    passwordDialogVisible.value = true
  } else if (command === 'logout') {
    auth.logout()
    router.push('/')
  }
}

function onPasswordChanged() {
  auth.logout()
  router.push('/login')
}
</script>

<style scoped>
.buyer-layout {
  display: flex;
  flex-direction: column;
  min-height: 100%;
  background: var(--color-bg);
}

.site-header {
  position: sticky;
  top: 0;
  z-index: 100;
  height: 68px;
  background: rgba(255, 255, 255, 0.92);
  backdrop-filter: saturate(180%) blur(12px);
  border-bottom: 1px solid var(--color-border);
}

.header-inner {
  display: flex;
  align-items: center;
  gap: 48px;
  max-width: 1200px;
  height: 100%;
  margin: 0 auto;
  padding: 0 24px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
  color: var(--color-text);
}

.brand:hover {
  color: var(--color-text);
}

.brand-name {
  max-width: 260px;
  overflow: hidden;
  font-size: 18px;
  font-weight: 700;
  letter-spacing: -0.02em;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.brand-name em {
  font-size: 12px;
  font-style: normal;
  font-weight: 500;
  color: var(--color-text-muted);
  margin-left: 2px;
}

.main-nav {
  display: flex;
  align-items: center;
  gap: 32px;
  height: 100%;
}

.main-nav a {
  position: relative;
  display: flex;
  align-items: center;
  height: 100%;
  font-size: 14px;
  font-weight: 500;
  color: var(--color-text-secondary);
  transition: color 0.2s ease;
}

.main-nav a::after {
  content: "";
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  height: 2px;
  border-radius: 2px 2px 0 0;
  background: var(--brand-primary);
  transform: scaleX(0);
  transition: transform 0.2s ease;
}

.main-nav a:hover,
.main-nav a.router-link-exact-active {
  color: var(--brand-primary);
}

.main-nav a.router-link-exact-active::after {
  transform: scaleX(1);
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 18px;
  margin-left: auto;
}

.service-phone {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: var(--color-text-secondary);
  font-size: 13px;
  font-weight: 600;
  white-space: nowrap;
}

.service-phone:hover {
  color: var(--brand-primary);
}

.wechat-entry {
  position: relative;
  display: inline-flex;
  align-items: center;
  outline: none;
}

.wechat-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: 50%;
  color: #fff;
  background: linear-gradient(135deg, #22c55e, #06b6d4);
  box-shadow: 0 4px 12px rgba(6, 182, 212, 0.24);
  cursor: pointer;
  transition: transform 0.2s ease, box-shadow 0.2s ease;
}

.wechat-icon svg {
  width: 19px;
  height: 19px;
}

.wechat-entry:hover .wechat-icon,
.wechat-entry:focus-within .wechat-icon {
  transform: translateY(-1px);
  box-shadow: 0 6px 16px rgba(6, 182, 212, 0.32);
}

.wechat-popover {
  position: absolute;
  top: calc(100% + 14px);
  right: -8px;
  z-index: 200;
  min-width: 220px;
  padding: 16px;
  border: 1px solid var(--color-border);
  border-radius: 14px;
  background: var(--color-surface);
  box-shadow: 0 16px 40px rgba(15, 23, 42, 0.16);
  opacity: 0;
  visibility: hidden;
  transform: translateY(8px) scale(0.96);
  transform-origin: top right;
  transition: opacity 0.22s ease, transform 0.22s ease, visibility 0.22s ease;
}

.wechat-popover::before {
  content: "";
  position: absolute;
  top: -6px;
  right: 18px;
  width: 10px;
  height: 10px;
  border-top: 1px solid var(--color-border);
  border-left: 1px solid var(--color-border);
  background: var(--color-surface);
  transform: rotate(45deg);
}

.wechat-entry:hover .wechat-popover,
.wechat-entry:focus-within .wechat-popover {
  opacity: 1;
  visibility: visible;
  transform: translateY(0) scale(1);
}

.popover-title {
  margin-bottom: 12px;
  font-size: 13px;
  font-weight: 700;
  text-align: center;
  color: var(--color-text);
}

.qr-list {
  display: flex;
  justify-content: center;
  gap: 14px;
}

.qr-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  color: var(--color-text-muted);
}

.qr-item img {
  width: 88px;
  height: 88px;
  border: 1px solid var(--color-border);
  border-radius: 8px;
  object-fit: contain;
  background: #fff;
}

.text-link {
  font-size: 14px;
  font-weight: 500;
  color: var(--color-text-secondary);
}

.workbench-link {
  flex-shrink: 0;
  color: var(--brand-primary);
  font-size: 14px;
  font-weight: 600;
  text-decoration: none;
  white-space: nowrap;
}

.workbench-link:hover {
  color: var(--brand-primary-dark);
}

.signup-link {
  display: inline-flex;
  align-items: center;
  height: 34px;
  padding: 0 16px;
  border-radius: var(--radius-sm);
  background: var(--brand-primary);
  color: #fff;
  font-size: 13px;
  font-weight: 600;
  box-shadow: 0 4px 12px rgba(79, 70, 229, 0.22);
  transition: all 0.2s ease;
}

.signup-link:hover {
  color: #fff;
  background: var(--brand-primary-dark);
  transform: translateY(-1px);
}

.user-chip {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  color: var(--color-text-secondary);
  font-size: 14px;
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

.site-main {
  flex: 1;
}

.site-footer {
  margin-top: 64px;
  background: #0f172a;
  color: #94a3b8;
}

.footer-inner {
  display: flex;
  justify-content: space-between;
  gap: 48px;
  max-width: 1200px;
  margin: 0 auto;
  padding: 52px 24px 36px;
}

.footer-logo {
  display: flex;
  align-items: center;
  gap: 10px;
  color: #fff;
  font-size: 18px;
  font-weight: 700;
}

.footer-brand p {
  margin: 14px 0 0;
  font-size: 13px;
  line-height: 1.8;
}

.footer-links {
  display: flex;
  gap: 72px;
}

.footer-links > div {
  display: flex;
  flex-direction: column;
  gap: 10px;
  font-size: 13px;
}

.footer-links h4 {
  margin: 0 0 4px;
  color: #fff;
  font-size: 14px;
  font-weight: 600;
}

.footer-links a {
  color: #94a3b8;
}

.footer-links a:hover {
  color: #fff;
}

.footer-bottom {
  display: flex;
  align-items: center;
  justify-content: center;
  flex-wrap: wrap;
  gap: 8px 18px;
  padding: 18px 24px;
  border-top: 1px solid rgba(255, 255, 255, 0.08);
  text-align: center;
  font-size: 12px;
}

.footer-bottom .filing::before {
  content: "·";
  margin-right: 18px;
  color: rgba(148, 163, 184, 0.6);
}

@media (max-width: 768px) {
  .header-inner {
    gap: 20px;
    padding: 0 16px;
  }

  .header-actions {
    gap: 12px;
  }

  .service-phone span,
  .brand-name em,
  .user-name {
    display: none;
  }

  .main-nav {
    gap: 16px;
  }

  .footer-inner {
    flex-direction: column;
    gap: 32px;
  }

  .footer-links {
    gap: 32px;
    flex-wrap: wrap;
  }
}
</style>
