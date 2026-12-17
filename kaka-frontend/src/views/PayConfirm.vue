<template>
  <div class="confirm-page">
    <div class="confirm-card panel">
      <div class="confirm-icon"><el-icon><CircleCheck /></el-icon></div>
      <h1>{{ $t('线下支付确认') }}</h1>
      <p class="confirm-desc">{{ $t('请核对买家填写的支付码与收款记录一致后确认') }}</p>

      <div v-loading="loading">
        <template v-if="info">
          <el-descriptions :column="1" border class="confirm-detail">
            <el-descriptions-item :label="$t('订单号')">{{ info.orderNo }}</el-descriptions-item>
            <el-descriptions-item :label="$t('商品')">{{ info.productName }}</el-descriptions-item>
            <el-descriptions-item :label="$t('应付金额')">¥{{ info.payAmount }}</el-descriptions-item>
            <el-descriptions-item :label="$t('支付方式')">{{ channelText(info.payChannel) }}</el-descriptions-item>
            <el-descriptions-item :label="$t('支付码')">
              <strong class="confirm-code">{{ info.paymentCode }}</strong>
            </el-descriptions-item>
            <el-descriptions-item :label="$t('订单状态')">
              <el-tag :type="statusType(info.status)" size="small">{{ statusText(info.status) }}</el-tag>
            </el-descriptions-item>
          </el-descriptions>

          <div v-if="confirmed" class="confirm-result">
            <el-alert
              type="success"
              :closable="false"
              show-icon
              :title="$t('支付确认成功')"
              :description="$t('订单已进入发货流程，卡密信息已发送给买家。')"
            />
          </div>
          <div v-else class="confirm-actions">
            <el-button
              type="primary"
              :loading="confirming"
              :disabled="info.status !== 'WAIT_SELLER_CONFIRM'"
              @click="confirmPayment"
            >
              {{ $t('确认已收到线下付款') }}
            </el-button>
          </div>
        </template>
        <el-empty v-else-if="!loading" :description="$t('支付确认链接无效或已失效')" :image-size="90" />
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, onUnmounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/utils/request'
import { tr } from '@/i18n'

const REFERRER_META_ID = 'pay-confirm-referrer-policy'
let referrerMeta = null
let referrerMetaCreated = false
let previousReferrerContent = null

const route = useRoute()
const router = useRouter()
const paymentCode = String(route.query.code || '')
const token = String(route.query.token || '')
if (token) {
  const safeQuery = { ...route.query }
  delete safeQuery.token
  router.replace({ query: safeQuery })
}

function applyReferrerPolicy() {
  const existing = document.head.querySelector('meta[name="referrer"]')
  if (existing) {
    referrerMeta = existing
    previousReferrerContent = existing.getAttribute('content')
    existing.setAttribute('content', 'no-referrer')
    return
  }
  referrerMeta = document.createElement('meta')
  referrerMeta.id = REFERRER_META_ID
  referrerMeta.setAttribute('name', 'referrer')
  referrerMeta.setAttribute('content', 'no-referrer')
  document.head.appendChild(referrerMeta)
  referrerMetaCreated = true
}

function restoreReferrerPolicy() {
  if (!referrerMeta) return
  if (referrerMetaCreated) {
    referrerMeta.remove()
  } else if (previousReferrerContent !== null) {
    referrerMeta.setAttribute('content', previousReferrerContent)
  }
  referrerMeta = null
  referrerMetaCreated = false
  previousReferrerContent = null
}

const info = ref(null)
const loading = ref(false)
const confirming = ref(false)
const confirmed = ref(false)

function channelText(channel) {
  return { WECHAT: tr('微信支付'), ALIPAY: tr('支付宝'), OFFLINE_WECHAT: tr('微信支付'), OFFLINE_ALIPAY: tr('支付宝') }[channel]
    || tr('微信支付')
}

function statusText(status) {
  return {
    PENDING_PAY: tr('待支付'),
    WAIT_SELLER_CONFIRM: tr('待卖家支付确认'),
    TO_SHIP: tr('待发货'),
    SHIPPED: tr('已发货'),
    COMPLETED: tr('已完成'),
    REFUNDING: tr('退款中'),
    REFUNDED: tr('已退款'),
    CLOSED: tr('已关闭')
  }[status] || status || '—'
}

function statusType(status) {
  if (status === 'WAIT_SELLER_CONFIRM') return 'warning'
  if (status === 'COMPLETED') return 'success'
  return 'info'
}

async function loadInfo() {
  loading.value = true
  try {
    const res = await request.post('/orders/offline/info', { paymentCode, token })
    info.value = res.data || null
    confirmed.value = info.value?.status === 'COMPLETED' || info.value?.status === 'TO_SHIP'
  } finally {
    loading.value = false
  }
}

async function confirmPayment() {
  try {
    await ElMessageBox.confirm(
      tr('请确认已收到与支付码一致的线下付款，确认后将自动发货。'),
      tr('支付确认'),
      { type: 'warning' }
    )
  } catch {
    return
  }
  confirming.value = true
  try {
    await request.post('/orders/offline/confirm', { paymentCode, token })
    confirmed.value = true
    ElMessage.success(tr('支付确认成功，卡密已发送给买家'))
    await loadInfo()
  } finally {
    confirming.value = false
  }
}

onMounted(() => {
  applyReferrerPolicy()
  loadInfo()
})

onUnmounted(restoreReferrerPolicy)
</script>

<style scoped>
.confirm-page {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100vh;
  padding: 32px 16px;
  background: var(--color-bg);
}

.confirm-card {
  width: 100%;
  max-width: 520px;
  padding: 32px;
  text-align: center;
}

.confirm-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 56px;
  height: 56px;
  margin: 0 auto 16px;
  border-radius: 50%;
  background: var(--brand-gradient-soft);
  color: var(--brand-primary);
  font-size: 26px;
}

.confirm-card h1 {
  margin: 0;
  font-size: 22px;
  color: var(--color-text);
}

.confirm-desc {
  margin: 8px 0 24px;
  font-size: 13px;
  color: var(--color-text-muted);
}

.confirm-detail {
  text-align: left;
}

.confirm-code {
  font-size: 20px;
  letter-spacing: 0.12em;
  color: #b45309;
}

.confirm-actions,
.confirm-result {
  margin-top: 24px;
}
</style>
