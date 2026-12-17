<template>
  <div class="order-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">{{ $t('订单详情') }}</h1>
        <p class="page-desc">{{ $t('查看订单状态与发货内容，如有问题可申请售后。') }}</p>
      </div>
      <router-link to="/" class="back-link">
        <el-icon><ArrowLeft /></el-icon>{{ $t('返回商城') }}
      </router-link>
    </div>

    <template v-if="order">
      <div class="status-banner">
        <div class="status-icon"><el-icon><DocumentChecked /></el-icon></div>
        <div class="status-info">
          <h2>{{ order.productName }}</h2>
          <p>{{ $t('订单号') }} {{ order.orderNo }} · {{ $t('下单时间') }} {{ order.createTime }}</p>
        </div>
        <el-tag :type="statusType(order.status)" size="large" effect="dark">{{ statusText(order.status) }}</el-tag>
      </div>

      <div v-if="order.status === 'PENDING_PAY' && onlinePaymentEnabled && onlineChannels.length" class="panel online-pay-panel">
        <div class="panel-title">{{ $t('在线支付') }}</div>
        <div class="online-pay-list">
          <el-button
            v-for="channel in onlineChannels"
            :key="channel.code"
            type="primary"
            plain
            :loading="payingChannel === channel.code"
            @click="startOnlinePay(channel)"
          >
            {{ channel.name }}
          </el-button>
        </div>
        <div class="online-pay-actions">
          <el-button size="small" @click="load">{{ $t('查询支付结果') }}</el-button>
        </div>
        <p class="pay-method-tip">{{ $t('在线支付由运营平台启用的支付通道提供；支付完成后订单会自动更新。') }}</p>
      </div>

      <div
        v-if="order.status === 'PENDING_PAY' || order.status === 'WAIT_SELLER_CONFIRM'"
        class="offline-pay-card"
        :class="{ 'offline-pay-card-single': order.status !== 'PENDING_PAY' }"
      >
        <div v-if="order.status === 'PENDING_PAY'" class="offline-pay-section offline-qr-section" v-loading="qrLoading">
          <div class="offline-section-title">{{ $t('线下转账支付') }}</div>
          <div class="pay-method-list">
            <button
              v-if="payQr.wechatQr"
              type="button"
              class="pay-method"
              :class="{ active: payChannel === 'WECHAT' }"
              @click="selectPayChannel('WECHAT')"
            >
              <img :src="payQr.wechatQr" :alt="$t('微信收款码')" />
              <span>{{ $t('微信支付') }}</span>
            </button>
            <button
              v-if="payQr.alipayQr"
              type="button"
              class="pay-method"
              :class="{ active: payChannel === 'ALIPAY' }"
              @click="selectPayChannel('ALIPAY')"
            >
              <img :src="payQr.alipayQr" :alt="$t('支付宝收款码')" />
              <span>{{ $t('支付宝') }}</span>
            </button>
          </div>
          <div v-if="!payQr.wechatQr && !payQr.alipayQr && !qrLoading" class="pay-method-empty">
            {{ $t('卖家尚未配置收款码，请联系卖家后再付款。') }}
          </div>
          <p class="pay-method-tip">{{ $t('选择收款码扫码付款，并在转账备注中填写右侧备注码。') }}</p>
        </div>

        <div class="offline-pay-section offline-code-section">
          <div class="payment-code-head">
            <div class="payment-code-label">{{ $t('扫码付款备注码') }}</div>
            <el-tag v-if="order.status === 'WAIT_SELLER_CONFIRM'" type="warning" size="small" effect="light">
              {{ $t('已通知卖家确认') }}
            </el-tag>
          </div>
          <div class="payment-code-value">{{ order.paymentCode || '—' }}</div>
          <p>{{ $t('扫码转账时请填写此备注码，便于卖家快速确认收款。') }}</p>
          <div v-if="order.status === 'PENDING_PAY'" class="offline-code-actions">
            <el-button type="primary" @click="markOfflinePaid">{{ $t('已扫码付款') }}</el-button>
          </div>
          <div v-else-if="order.status === 'WAIT_SELLER_CONFIRM'" class="offline-code-actions remind-actions">
            <el-button
              plain
              :loading="remindLoading"
              :disabled="remindCooldown > 0"
              @click="remindSeller"
            >
              {{ remindCooldown > 0 ? $t('催商家（{seconds}s）', { seconds: remindCooldown }) : $t('催商家') }}
            </el-button>
            <span v-if="remindCooldown > 0" class="remind-tip">{{ $t('5 分钟内仅可发送一次，请稍后再试') }}</span>
            <span v-else class="remind-tip">{{ $t('长时间未确认？可再次提醒卖家查收邮件') }}</span>
          </div>
        </div>
      </div>

      <div class="panel">
        <div class="panel-title">{{ $t('订单信息') }}</div>
        <el-descriptions :column="2" border class="detail-table">
          <el-descriptions-item :label="$t('订单号')">{{ order.orderNo }}</el-descriptions-item>
          <el-descriptions-item :label="$t('商品')">{{ order.productName }}</el-descriptions-item>
          <el-descriptions-item :label="$t('数量')">{{ order.quantity }}</el-descriptions-item>
          <el-descriptions-item :label="$t('应付金额')" class-name="amount">¥{{ order.payAmount }}</el-descriptions-item>
          <el-descriptions-item :label="$t('支付方式')">{{ channelText(order.payChannel) }}</el-descriptions-item>
          <el-descriptions-item :label="$t('下单时间')">{{ order.createTime }}</el-descriptions-item>
          <el-descriptions-item :label="$t('支付时间')">{{ order.payTime || '—' }}</el-descriptions-item>
          <el-descriptions-item :label="$t('备注')" :span="2">{{ order.remark || '—' }}</el-descriptions-item>
        </el-descriptions>

        <div v-if="order.deliveredContent" class="delivery">
          <div class="delivery-title"><el-icon><Box /></el-icon>{{ $t('发货内容') }}</div>
          <pre class="content">{{ order.deliveredContent }}</pre>
        </div>

        <div v-if="canDownload || canRefund" class="actions">
          <el-button v-if="canDownload" type="primary" plain @click="downloadPackage">{{ $t('下载压缩包') }}</el-button>
          <el-button v-if="canRefund" type="warning" plain @click="applyRefund">{{ $t('申请退款') }}</el-button>
        </div>
      </div>
    </template>
    <div v-else class="panel loading-panel">
      <el-skeleton :rows="6" animated />
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/utils/request'
import { readSystemConfig, syncPublicSystemConfig } from '@/utils/systemConfig'
import { tr } from '@/i18n'

const route = useRoute()
const order = ref(null)
const payQr = ref({ wechatQr: '', alipayQr: '', shopName: '' })
const payChannel = ref('')
const qrLoading = ref(false)
const onlineChannels = ref([])
const payingChannel = ref('')
const systemConfig = ref(readSystemConfig())
const onlinePaymentEnabled = computed(() => systemConfig.value.onlinePaymentEnabled !== false)
const remindLoading = ref(false)
const remindCooldown = ref(0)
let payTimer = null
let remindTimer = null

const canRefund = computed(() => order.value?.refundable === true)
const canDownload = computed(() => !!order.value?.downloadUrl
  && ['TO_SHIP', 'SHIPPED', 'COMPLETED'].includes(order.value?.status))

function statusText(s) {
  const map = {
    PENDING_PAY: tr('待支付'), WAIT_SELLER_CONFIRM: tr('待卖家支付确认'), TO_SHIP: tr('待发货'), SHIPPED: tr('已发货'), COMPLETED: tr('已完成'),
    REFUNDING: tr('退款中'), REFUNDED: tr('已退款'), CLOSED: tr('已关闭'), ABNORMAL: tr('异常')
  }
  return map[s] || s
}

function statusType(s) {
  const map = { PENDING_PAY: 'warning', WAIT_SELLER_CONFIRM: 'warning', COMPLETED: 'success', REFUNDED: 'info', CLOSED: 'info' }
  return map[s] || 'primary'
}

function channelText(channel) {
  return {
    WECHAT: tr('微信支付'), ALIPAY: tr('支付宝'), PAYPAL: 'PayPal',
    OFFLINE_WECHAT: tr('微信支付（线下）'), OFFLINE_ALIPAY: tr('支付宝（线下）'),
    ONLINE_WECHAT: tr('微信支付（在线）'), ONLINE_ALIPAY: tr('支付宝（在线）'), ONLINE_PAYPAL: tr('PayPal（在线）')
  }[channel] || '—'
}

async function load() {
  const res = await request.get(`/orders/${route.params.id}`)
  order.value = res.data
  payChannel.value = ['WECHAT', 'ALIPAY'].includes(order.value?.payChannel)
    ? order.value.payChannel
    : ''
  await loadPayQr()
}

async function loadPayQr() {
  qrLoading.value = true
  try {
    const res = await request.get(`/orders/${route.params.id}/pay-qr`)
    payQr.value = res.data || {}
  } finally {
    qrLoading.value = false
  }
}

async function loadOnlineChannels() {
  if (!onlinePaymentEnabled.value) {
    onlineChannels.value = []
    return
  }
  const res = await request.get('/pay/channels')
  onlineChannels.value = res.data || []
}

function stopPolling() {
  if (payTimer) {
    clearInterval(payTimer)
    payTimer = null
  }
}

function startPolling() {
  stopPolling()
  payTimer = setInterval(async () => {
    if (!order.value || order.value.status !== 'PENDING_PAY') {
      stopPolling()
      return
    }
    try {
      await load()
    } catch {
      stopPolling()
    }
  }, 3000)
}

async function startOnlinePay(channel) {
  payingChannel.value = channel.code
  try {
    const res = await request.post(`/orders/${order.value.id}/online-pay`, { channelCode: channel.code })
    window.open(res.data.payUrl, '_blank', 'noopener,noreferrer')
    ElMessage.success(tr('已打开支付页面，完成支付后订单会自动更新'))
    startPolling()
  } finally {
    payingChannel.value = ''
  }
}

async function selectPayChannel(channel) {
  if (payChannel.value === channel) {
    return
  }
  await request.post(`/orders/${order.value.id}/pay-channel`, { payChannel: channel })
  payChannel.value = channel
  ElMessage.success(tr('支付方式已选择'))
}

async function markOfflinePaid() {
  if (!payChannel.value) {
    ElMessage.warning(tr('请先选择线下转账支付方式'))
    return
  }
  await ElMessageBox.confirm(
    tr('请确认已按所选收款码完成扫码付款，并在转账备注中填写备注码。确认后卖家会收到支付确认邮件。'),
    tr('扫码付款确认'),
    { type: 'warning' }
  )
  await request.post(`/orders/${order.value.id}/offline-paid`)
  ElMessage.success(tr('已通知卖家，请等待支付确认'))
  startRemindCooldown()
  await load()
}

function stopRemindCooldown() {
  if (remindTimer) {
    clearInterval(remindTimer)
    remindTimer = null
  }
}

function startRemindCooldown(seconds = 300) {
  stopRemindCooldown()
  remindCooldown.value = seconds
  remindTimer = setInterval(() => {
    remindCooldown.value -= 1
    if (remindCooldown.value <= 0) {
      remindCooldown.value = 0
      stopRemindCooldown()
    }
  }, 1000)
}

async function remindSeller() {
  try {
    await ElMessageBox.confirm(
      tr('确认再次发送支付确认邮件给卖家吗？5 分钟内仅可发送一次。'),
      tr('催商家确认'),
      { type: 'warning' }
    )
  } catch {
    return
  }
  remindLoading.value = true
  try {
    await request.post(`/orders/${order.value.id}/remind-seller`)
    ElMessage.success(tr('已再次通知卖家，请耐心等待'))
    startRemindCooldown()
  } catch {
    // 请求拦截器已展示错误提示
  } finally {
    remindLoading.value = false
  }
}

async function downloadPackage() {
  const res = await request.get('/orders/package/download', {
    params: { productId: order.value.productId },
    responseType: 'blob'
  })
  const disposition = res.headers?.['content-disposition'] || ''
  const match = disposition.match(/filename\*=UTF-8''([^;]+)/i)
  const fileName = match ? decodeURIComponent(match[1]) : (order.value.productName || 'package')
  const url = URL.createObjectURL(res.data)
  const link = document.createElement('a')
  link.href = url
  link.download = fileName
  document.body.appendChild(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(url)
}

async function applyRefund() {
  await ElMessageBox.confirm(tr('确认申请退款？售后人员将在后台审核处理。'), tr('退款申请'), { type: 'warning' })
  await request.post(`/orders/${order.value.id}/refund`)
  ElMessage.success(tr('已提交退款申请'))
  load()
}

onMounted(async () => {
  systemConfig.value = await syncPublicSystemConfig()
  load()
  loadOnlineChannels()
})

onUnmounted(() => {
  stopPolling()
  stopRemindCooldown()
})
</script>

<style scoped>
.order-page {
  max-width: 960px;
  margin: 0 auto;
  padding: 40px 24px 16px;
}

.back-link {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 13px;
  font-weight: 500;
}

.status-banner {
  display: flex;
  align-items: center;
  gap: 18px;
  margin-bottom: 16px;
  padding: 24px 28px;
  border: 1px solid #ddd6fe;
  border-radius: var(--radius-md);
  background: var(--brand-gradient-soft);
}

.offline-pay-card {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 280px;
  margin-top: 16px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface);
  overflow: hidden;
}

.offline-pay-card-single {
  grid-template-columns: minmax(0, 420px);
}

.offline-pay-section {
  padding: 18px 22px;
}

.offline-qr-section {
  border-right: 1px solid var(--color-border);
}

.offline-pay-card-single .offline-qr-section {
  display: none;
}

.offline-code-section {
  display: flex;
  flex-direction: column;
  justify-content: center;
  background: linear-gradient(180deg, #fffdf7 0%, #fffbeb 100%);
}

.offline-section-title {
  margin-bottom: 14px;
  font-size: 14px;
  font-weight: 600;
  color: var(--color-text-primary);
}

.payment-code-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  min-height: 22px;
}

.payment-code-label {
  font-size: 12px;
  color: #92400e;
}

.payment-code-value {
  margin: 8px 0;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 30px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  letter-spacing: 0.14em;
  color: #b45309;
}

.offline-code-section p {
  margin: 0;
  font-size: 12px;
  line-height: 1.6;
  color: #92400e;
}

.offline-code-actions {
  margin-top: 16px;
}

.offline-code-actions :deep(.el-button) {
  width: 100%;
}

.remind-actions {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.remind-actions :deep(.el-button) {
  width: auto;
  min-width: 120px;
}

.remind-tip {
  font-size: 12px;
  line-height: 1.6;
  color: var(--color-text-muted);
}

.online-pay-panel {
  margin-top: 16px;
}

.online-pay-list {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 12px;
}

.online-pay-actions {
  display: flex;
  justify-content: flex-end;
}

.pay-method-list {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
}

.pay-method {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  width: 148px;
  padding: 12px;
  border: 2px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface);
  color: var(--color-text-secondary);
  font-family: inherit;
  font-size: 13px;
  cursor: pointer;
  transition: border-color 0.2s ease, box-shadow 0.2s ease;
}

.pay-method:hover {
  border-color: #c7d2fe;
}

.pay-method.active {
  border-color: var(--brand-primary);
  box-shadow: var(--shadow-sm);
  color: var(--brand-primary);
  font-weight: 600;
}

.pay-method img {
  width: 108px;
  height: 108px;
  object-fit: contain;
  background: #fff;
}

.pay-method-empty {
  padding: 16px;
  color: var(--color-text-muted);
  font-size: 13px;
}

.pay-method-tip {
  margin: 12px 0 0;
  color: var(--color-text-muted);
  font-size: 12px;
}

.status-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 52px;
  height: 52px;
  border-radius: 14px;
  background: #fff;
  color: var(--brand-primary);
  font-size: 24px;
  box-shadow: var(--shadow-sm);
}

.status-info {
  flex: 1;
  min-width: 0;
}

.status-info h2 {
  margin: 0 0 4px;
  font-size: 18px;
  font-weight: 700;
}

.status-info p {
  margin: 0;
  font-size: 12px;
  color: var(--color-text-secondary);
}

.detail-table :deep(.amount) {
  color: #ef4444;
  font-weight: 700;
}

.delivery {
  margin-top: 20px;
  padding: 18px 20px;
  border: 1px dashed #c7d2fe;
  border-radius: var(--radius-sm);
  background: #fafaff;
}

.delivery-title {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 10px;
  font-size: 14px;
  font-weight: 600;
  color: var(--brand-primary);
}

.actions {
  display: flex;
  gap: 12px;
  margin-top: 24px;
  padding-top: 20px;
  border-top: 1px solid var(--color-border);
}

.loading-panel {
  padding: 32px;
}

@media (max-width: 768px) {
  .order-page {
    padding: 28px 16px 16px;
  }

  .status-banner {
    flex-wrap: wrap;
    padding: 20px;
  }

  .offline-pay-card,
  .offline-pay-card-single {
    grid-template-columns: 1fr;
  }

  .offline-qr-section {
    border-right: 0;
    border-bottom: 1px solid var(--color-border);
  }
}
</style>
