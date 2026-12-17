<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h1 class="page-title">{{ $t('会员统计') }}</h1>
        <p class="page-desc">{{ $t('会员规模、成交转化与消费贡献概览') }}</p>
      </div>
    </div>

    <el-row :gutter="16">
      <el-col v-for="card in statCards" :key="card.label" :xs="24" :sm="12" :lg="8">
        <div class="stat-card" :style="{ '--accent': card.color, '--accent-soft': card.soft }">
          <div class="stat-icon"><el-icon><component :is="card.icon" /></el-icon></div>
          <div class="stat-body">
            <div class="stat-value">{{ card.value }}</div>
            <div class="stat-label">{{ card.label }}</div>
          </div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="mt">
      <el-col :xs="24" :lg="12">
        <div class="panel sub-panel">
          <div class="panel-title">{{ $t('订单状态分布') }}</div>
          <div v-for="item in statusRows" :key="item.name" class="dist-row">
            <span class="dist-name">{{ statusLabel(item.name) }}</span>
            <el-progress :percentage="item.percent" :stroke-width="10" :show-text="false" class="dist-progress" />
            <strong class="dist-value">{{ item.value }}</strong>
          </div>
          <el-empty v-if="!statusRows.length" :description="$t('暂无订单数据')" :image-size="60" />
        </div>
      </el-col>
      <el-col :xs="24" :lg="12">
        <div class="panel sub-panel">
          <div class="panel-title">{{ $t('支付方式分布') }}</div>
          <div v-for="item in channelRows" :key="item.name" class="dist-row">
            <span class="dist-name">{{ channelLabel(item.name) }}</span>
            <el-progress :percentage="item.percent" :stroke-width="10" :show-text="false" class="dist-progress" />
            <strong class="dist-value">{{ item.value }}</strong>
          </div>
          <el-empty v-if="!channelRows.length" :description="$t('暂无支付数据')" :image-size="60" />
        </div>
      </el-col>
    </el-row>

    <div class="panel mt">
      <div class="panel-title">{{ $t('会员消费排行') }}</div>
      <el-table :data="topMembers" border v-loading="loading">
        <el-table-column :label="$t('排名')" width="80" align="center">
          <template #default="{ $index }">{{ $index + 1 }}</template>
        </el-table-column>
        <el-table-column prop="account" :label="$t('用户账号')" min-width="160" />
        <el-table-column prop="nickname" :label="$t('用户名')" min-width="160" />
        <el-table-column prop="orderCount" :label="$t('订单数')" width="100" />
        <el-table-column :label="$t('累计消费')" width="140">
          <template #default="{ row }">¥{{ row.totalSpend }}</template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!topMembers.length && !loading" :description="$t('暂无消费记录')" :image-size="70" />
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import request from '@/utils/request'
import { tr } from '@/i18n'

const loading = ref(false)
const stats = ref({})
const channelNames = ref({})

const statCards = computed(() => [
  { label: tr('会员总数'), value: stats.value.totalMembers || 0, icon: 'User', color: '#4f46e5', soft: '#eef2ff' },
  { label: tr('启用会员'), value: stats.value.enabledMembers || 0, icon: 'CircleCheck', color: '#059669', soft: '#ecfdf5' },
  { label: tr('本月新增'), value: stats.value.newMembersThisMonth || 0, icon: 'Plus', color: '#0891b2', soft: '#ecfeff' },
  { label: tr('累计销售额'), value: `¥${stats.value.totalSales || '0.00'}`, icon: 'Wallet', color: '#d97706', soft: '#fffbeb' },
  { label: tr('已完成订单'), value: stats.value.completedOrders || 0, icon: 'List', color: '#7c3aed', soft: '#f5f3ff' },
  { label: tr('成交率'), value: `${stats.value.conversionRate || 0}%`, icon: 'TrendCharts', color: '#e11d48', soft: '#fff1f2' }
])

const statusRows = computed(() => toDistributionRows(stats.value.statusDistribution))
const channelRows = computed(() => toDistributionRows(stats.value.channelDistribution))
const topMembers = computed(() => stats.value.topMembers || [])

function toDistributionRows(source) {
  const entries = Object.entries(source || {})
  const total = entries.reduce((sum, entry) => sum + Number(entry[1] || 0), 0)
  return entries
    .map(([name, value]) => ({
      name,
      value: Number(value || 0),
      percent: total ? Math.round((Number(value || 0) * 100) / total) : 0
    }))
    .sort((a, b) => b.value - a.value)
}

function statusLabel(code) {
  return {
    PENDING_PAY: tr('待支付'),
    WAIT_SELLER_CONFIRM: tr('待卖家支付确认'),
    TO_SHIP: tr('待发货'),
    SHIPPED: tr('已发货'),
    COMPLETED: tr('已完成'),
    REFUNDING: tr('退款中'),
    REFUNDED: tr('已退款'),
    CLOSED: tr('已关闭'),
    ABNORMAL: tr('异常'),
    UNKNOWN: tr('未知')
  }[code] || code
}

function channelLabel(code) {
  return channelNames.value[code] || code
}

async function load() {
  loading.value = true
  try {
    const [statRes, channelRes] = await Promise.all([
      request.get('/members/admin/stats'),
      request.get('/channels/dictionary')
    ])
    stats.value = statRes.data || {}
    channelNames.value = Object.fromEntries((channelRes.data || []).map(item => [item.code, item.name]))
  } finally {
    loading.value = false
  }
}

onMounted(load)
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
  color: var(--color-text);
}

.stat-label {
  margin-top: 4px;
  font-size: 12px;
  color: var(--color-text-muted);
}

.sub-panel {
  min-height: 280px;
}

.dist-row {
  display: flex;
  align-items: center;
  gap: 12px;
  margin: 14px 0;
}

.dist-name {
  flex: 0 0 88px;
  font-size: 13px;
  color: var(--color-text-secondary);
}

.dist-progress {
  flex: 1;
}

.dist-value {
  flex: 0 0 40px;
  text-align: right;
  font-size: 13px;
}

@media (max-width: 768px) {
  .stat-card {
    margin-bottom: 12px;
  }
}
</style>
