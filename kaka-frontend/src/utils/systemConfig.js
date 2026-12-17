const STORAGE_KEY = 'kaka_system_config'

import request from '@/utils/request'
import { tr } from '@/i18n'

let pendingSync = null

export const DEFAULT_SYSTEM_CONFIG = {
  systemName: tr('KakaData 发卡平台'),
  siteName: '',
  logo: '',
  siteLogo: '',
  themeStyle: 'light',
  primaryColor: '#4f46e5',
  onlinePaymentEnabled: true,
  fundPoolEnabled: true,
  coinPayEnabled: false,
  coinPurchaseUrl: '',
  allowShopApplication: true,
  servicePhone: '',
  complaintPhone: '',
  serviceEmail: '',
  icpNo: '',
  policeNo: '',
  wechatQr: '',
  miniProgramQr: ''
}

function normalizeHex(value) {
  return typeof value === 'string' && /^#[0-9a-fA-F]{6}$/.test(value)
    ? value
    : DEFAULT_SYSTEM_CONFIG.primaryColor
}

function mix(hex, target, weight) {
  const value = normalizeHex(hex).slice(1)
  const channels = [0, 2, 4].map((i) => parseInt(value.slice(i, i + 2), 16))
  return `#${channels
    .map((channel) => Math.round(channel + (target - channel) * weight).toString(16).padStart(2, '0'))
    .join('')}`
}

export function readSystemConfig() {
  try {
    return { ...DEFAULT_SYSTEM_CONFIG, ...JSON.parse(localStorage.getItem(STORAGE_KEY) || '{}') }
  } catch {
    return { ...DEFAULT_SYSTEM_CONFIG }
  }
}

export function syncPublicSystemConfig() {
  if (pendingSync) {
    return pendingSync
  }
  const pending = (async () => {
    try {
      const res = await request.get('/system/public/config')
      if (res?.data) {
        const merged = { ...readSystemConfig(), ...res.data }
        localStorage.setItem(STORAGE_KEY, JSON.stringify(merged))
        return merged
      }
    } catch {
      // 前台配置同步失败时沿用本地缓存，避免影响页面加载
    }
    return readSystemConfig()
  })()
  pendingSync = pending
  pending.finally(() => {
    if (pendingSync === pending) {
      pendingSync = null
    }
  })
  return pending
}

export function applySystemConfig(config) {
  const merged = { ...DEFAULT_SYSTEM_CONFIG, ...(config || {}) }
  localStorage.setItem(STORAGE_KEY, JSON.stringify(merged))

  const primary = normalizeHex(merged.primaryColor)
  document.title = `${merged.systemName || DEFAULT_SYSTEM_CONFIG.systemName} - ${tr('管理控制台')}`

  const root = document.documentElement
  root.style.setProperty('--el-color-primary', primary)
  root.style.setProperty('--brand-primary', primary)
  root.style.setProperty('--brand-primary-dark', mix(primary, 0, 0.2))
  root.style.setProperty('--brand-primary-light', mix(primary, 255, 0.3))
  root.style.setProperty('--el-color-primary-dark-2', mix(primary, 0, 0.2))
  for (let i = 1; i <= 9; i++) {
    root.style.setProperty(`--el-color-primary-light-${i}`, mix(primary, 255, i / 10))
  }
  root.classList.toggle('theme-dark', merged.themeStyle === 'dark')

  return merged
}
