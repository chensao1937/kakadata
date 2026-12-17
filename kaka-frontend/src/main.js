import { createApp } from 'vue'
import { createPinia } from 'pinia'
import './styles/theme.css'
import {
  ArrowDown, ArrowLeft, ArrowRight, Bell, Box, CircleCheck, Coin, CreditCard,
  Discount, Document, DocumentChecked, Expand, Fold, Folder, Goods, List, Lock,
  Message, Monitor, Odometer, Phone, Plus, Search, Service, Setting, Shop,
  ShoppingCart, SwitchButton, Ticket, TrendCharts, User, Wallet
} from '@element-plus/icons-vue'
import App from './App.vue'
import router from './router'
import { i18n } from './i18n'
import { applySystemConfig, readSystemConfig } from './utils/systemConfig'

const app = createApp(App)
app.use(createPinia())
app.use(i18n)
app.use(router)
const appIcons = {
  ArrowDown, ArrowLeft, ArrowRight, Bell, Box, CircleCheck, Coin, CreditCard,
  Discount, Document, DocumentChecked, Expand, Fold, Folder, Goods, List, Lock,
  Message, Monitor, Odometer, Phone, Plus, Search, Service, Setting, Shop,
  ShoppingCart, SwitchButton, Ticket, TrendCharts, User, Wallet
}
for (const [name, comp] of Object.entries(appIcons)) {
  app.component(name, comp)
}
applySystemConfig(readSystemConfig())
app.mount('#app')
