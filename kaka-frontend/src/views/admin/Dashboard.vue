<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h1 class="page-title">{{ $t('工作台') }}</h1>
        <p class="page-desc">{{ $t('欢迎回来，') + displayName + '。' + $t('以下是平台当前运营概况。') }}</p>
      </div>
      <el-tag type="success" effect="light" round><el-icon><CircleCheck /></el-icon> {{ $t('系统运行正常') }}</el-tag>
    </div>

    <el-row :gutter="16">
      <el-col v-for="card in statCards" :key="card.label" :xs="24" :sm="12" :lg="6">
        <div class="stat-card" :style="{ '--accent': card.color, '--accent-soft': card.soft }">
          <div class="stat-icon"><el-icon><component :is="card.icon" /></el-icon></div>
          <div class="stat-body">
            <div class="stat-value">{{ card.value }}</div>
            <div class="stat-label">{{ card.label }}</div>
          </div>
        </div>
      </el-col>
    </el-row>

    <div class="panel mt">
      <div class="panel-title">{{ $t('快捷入口') }}</div>
      <div class="shortcuts">
        <router-link v-for="item in shortcuts" :key="item.path" :to="item.path" class="shortcut">
          <span class="shortcut-icon" :style="{ color: item.color, background: item.soft }"><el-icon><component :is="item.icon" /></el-icon></span>
          <span class="shortcut-text"><strong>{{ item.title }}</strong><small>{{ item.desc }}</small></span>
          <el-icon class="shortcut-arrow"><ArrowRight /></el-icon>
        </router-link>
      </div>
    </div>

    <div class="panel">
      <div class="panel-title">{{ $t('平台说明') }}</div>
      <p>{{ $t('本平台为虚拟商品自动发货发卡系统，支持卡密导入、自动/人工发货、订单售后、优惠码与分销结算。') }}</p>
      <p>{{ $t('支付通道、抽成比例、退款规则等商务参数请在对应管理页面或系统配置中维护；统计口径与财务报表为二期细化内容。') }}</p>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import request from '@/utils/request'
import { useAuthStore } from '@/store/auth'
import { tr } from '@/i18n'

const auth = useAuthStore()
const displayName = computed(() => auth.user?.nickname || auth.user?.account || tr('用户'))
const stats = ref({ products: 0, orders: 0, pending: 0, amount: '0.00' })

const statCards = computed(() => [
  { label: tr('商品数'), value: stats.value.products, icon: 'Goods', color: '#4f46e5', soft: '#eef2ff' },
  { label: tr('订单数'), value: stats.value.orders, icon: 'List', color: '#0891b2', soft: '#ecfeff' },
  { label: tr('待处理售后'), value: stats.value.pending, icon: 'Service', color: '#d97706', soft: '#fffbeb' },
  { label: tr('累计销售额'), value: `¥${stats.value.amount}`, icon: 'Wallet', color: '#059669', soft: '#ecfdf5' }
])

const shortcuts = computed(() => [
  { path: '/admin/products', title: tr('商品管理'), desc: tr('上架商品与审核'), icon: 'Goods', color: '#4f46e5', soft: '#eef2ff' },
  { path: '/admin/cards', title: tr('卡密管理'), desc: tr('导入与管理库存'), icon: 'Ticket', color: '#0891b2', soft: '#ecfeff' },
  { path: '/admin/orders', title: tr('订单管理'), desc: tr('处理发货与退款'), icon: 'List', color: '#d97706', soft: '#fffbeb' },
  { path: '/admin/tickets', title: tr('售后工单'), desc: tr('回复客户诉求'), icon: 'Service', color: '#059669', soft: '#ecfdf5' }
])

onMounted(async () => {
  try {
    const [p, o, t] = await Promise.all([
      request.get('/products/admin', { params: { page: 1, size: 1 } }),
      request.get('/orders/admin', { params: { page: 1, size: 1 } }),
      request.get('/tickets/admin', { params: { page: 1, size: 1, status: 'PENDING' } })
    ])
    stats.value.products = p.data?.total || 0
    stats.value.orders = o.data?.total || 0
    stats.value.pending = t.data?.total || 0
  } catch (e) {
    /* 统计接口未就绪时保持占位 */
  }
})
</script>

<style scoped>
.stat-card {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 20px;
  background: #fff;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  box-shadow: var(--shadow-sm);
  transition: transform 0.2s ease, box-shadow 0.2s ease;
}

.stat-card:hover {
  transform: translateY(-3px);
  box-shadow: var(--shadow-md);
}

.stat-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 52px;
  height: 52px;
  border-radius: 14px;
  background: var(--accent-soft);
  color: var(--accent);
  font-size: 24px;
}

.stat-value {
  font-size: 26px;
  font-weight: 700;
  line-height: 1.2;
  letter-spacing: -0.02em;
  color: var(--color-text);
}

.stat-label {
  margin-top: 4px;
  font-size: 12px;
  color: var(--color-text-muted);
}

.shortcuts {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: 12px;
}

.shortcut {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  color: var(--color-text);
  transition: all 0.2s ease;
}

.shortcut:hover {
  border-color: #c7d2fe;
  background: #fafaff;
  transform: translateY(-2px);
  box-shadow: var(--shadow-sm);
}

.shortcut-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 38px;
  height: 38px;
  border-radius: 10px;
  font-size: 18px;
}

.shortcut-text {
  display: flex;
  flex-direction: column;
  flex: 1;
  min-width: 0;
}

.shortcut-text strong {
  font-size: 14px;
  font-weight: 600;
}

.shortcut-text small {
  font-size: 11px;
  color: var(--color-text-muted);
}

.shortcut-arrow {
  color: var(--color-text-muted);
}

.panel p {
  margin: 0 0 8px;
  font-size: 13px;
  line-height: 1.8;
  color: var(--color-text-secondary);
}

.panel p:last-child {
  margin-bottom: 0;
}

@media (max-width: 768px) {
  .stat-card {
    margin-bottom: 12px;
  }
}
</style>
