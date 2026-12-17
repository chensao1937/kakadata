import { createI18n } from 'vue-i18n'
import { enUS, zhCN } from './messages'

const STORAGE_KEY = 'kaka-locale'

function readLocale() {
  try {
    const saved = localStorage.getItem(STORAGE_KEY)
    if (saved === 'zh-CN' || saved === 'en-US') return saved
  } catch {
    // localStorage 不可用时回退默认中文
  }
  return 'zh-CN'
}

export const i18n = createI18n({
  legacy: false,
  globalInjection: true,
  locale: readLocale(),
  fallbackLocale: 'zh-CN',
  messages: {
    'zh-CN': zhCN,
    'en-US': enUS
  }
})

export function setLocale(locale) {
  const next = locale === 'en-US' ? 'en-US' : 'zh-CN'
  i18n.global.locale.value = next
  try {
    localStorage.setItem(STORAGE_KEY, next)
  } catch {
    // 忽略存储失败
  }
  document.documentElement.lang = next === 'en-US' ? 'en' : 'zh-CN'
}

export function tr(key, params) {
  return params ? i18n.global.t(key, params) : i18n.global.t(key)
}

setLocale(i18n.global.locale.value)
