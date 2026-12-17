<template>
  <div class="order-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">{{ $t('订单找回') }}</h1>
        <p class="page-desc">{{ $t('输入订单号与下单时填写的联系方式，找回您的订单与发货内容。') }}</p>
      </div>
      <router-link to="/" class="back-link">
        <el-icon><ArrowLeft /></el-icon>{{ $t('返回商城') }}
      </router-link>
    </div>

    <div class="panel query-panel">
      <div class="query-icon"><el-icon><Search /></el-icon></div>
      <el-form :model="form" label-position="top" class="query-form" @submit.prevent="query">
        <div class="form-grid">
          <el-form-item :label="$t('订单号')" required>
            <el-input v-model="form.orderNo" size="large" :placeholder="$t('下单后获得的订单号')">
              <template #prefix><el-icon><Document /></el-icon></template>
            </el-input>
          </el-form-item>
          <el-form-item :label="$t('联系方式')" required>
            <el-input v-model="form.contact" size="large" :placeholder="$t('下单时填写的邮箱 / QQ / 手机号')">
              <template #prefix><el-icon><Message /></el-icon></template>
            </el-input>
          </el-form-item>
        </div>
        <el-button type="primary" size="large" class="query-btn" :loading="loading" @click="query">
          {{ $t('查询订单') }}
        </el-button>
      </el-form>
    </div>

    <div v-if="order" class="panel result-panel">
      <div class="result-head">
        <div>
          <h2>{{ $t('订单信息') }}</h2>
          <p>{{ $t('订单号') }} {{ order.orderNo }}</p>
        </div>
        <el-tag :type="statusType(order.status)" size="large" effect="light">{{ statusText(order.status) }}</el-tag>
      </div>
      <el-descriptions :column="2" border class="detail-table">
        <el-descriptions-item :label="$t('商品')">{{ order.productName }}</el-descriptions-item>
        <el-descriptions-item :label="$t('数量')">{{ order.quantity }}</el-descriptions-item>
        <el-descriptions-item :label="$t('应付金额')" class-name="amount">¥{{ order.payAmount }}</el-descriptions-item>
        <el-descriptions-item :label="$t('联系方式')">{{ order.guestContact }}</el-descriptions-item>
        <el-descriptions-item :label="$t('状态')" :span="2">{{ statusText(order.status) }}</el-descriptions-item>
      </el-descriptions>
      <div v-if="order.deliveredContent" class="delivery">
        <div class="delivery-title"><el-icon><Box /></el-icon>{{ $t('发货内容') }}</div>
        <pre class="content">{{ order.deliveredContent }}</pre>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'
import { useAuthStore } from '@/store/auth'
import { tr } from '@/i18n'

const auth = useAuthStore()
const form = reactive({ orderNo: '', contact: '' })
const order = ref(null)
const loading = ref(false)

async function prefillContact() {
  if (!auth.isLoggedIn) return
  try {
    const res = await request.get('/auth/me/contact')
    const contact = res.data?.contact
    if (contact) {
      form.contact = contact
      return
    }
  } catch {
    // 登录信息失效时保持为空，不影响游客找回流程
  }
  const account = auth.user?.account || ''
  if (!form.contact && account.includes('@')) {
    form.contact = account
  }
}

function statusText(s) {
  const map = {
    PENDING_PAY: tr('待支付'), WAIT_SELLER_CONFIRM: tr('待卖家支付确认'), TO_SHIP: tr('待发货'), SHIPPED: tr('已发货'), COMPLETED: tr('已完成'),
    REFUNDING: tr('退款中'), REFUNDED: tr('已退款'), CLOSED: tr('已关闭'), ABNORMAL: tr('异常')
  }
  return map[s] || s
}

function statusType(s) {
  const map = { COMPLETED: 'success', PENDING_PAY: 'warning', WAIT_SELLER_CONFIRM: 'warning', TO_SHIP: 'warning', REFUNDED: 'info', CLOSED: 'info' }
  return map[s] || 'primary'
}

async function query() {
  if (!form.orderNo || !form.contact) {
    ElMessage.warning(tr('请填写订单号与联系方式'))
    return
  }
  loading.value = true
  try {
    const res = await request.post('/orders/guest/query', form)
    order.value = res.data
  } finally {
    loading.value = false
  }
}

onMounted(prefillContact)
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

.query-panel {
  display: flex;
  align-items: center;
  gap: 24px;
  padding: 28px 32px;
}

.query-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 60px;
  height: 60px;
  border-radius: 16px;
  background: var(--brand-gradient-soft);
  color: var(--brand-primary);
  font-size: 26px;
}

.query-form {
  flex: 1;
}

.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 20px;
}

.query-btn {
  width: 100%;
  height: 44px;
  font-size: 15px;
  font-weight: 600;
}

.result-panel {
  padding: 28px 32px;
}

.result-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 20px;
}

.result-head h2 {
  margin: 0;
  font-size: 18px;
  font-weight: 700;
}

.result-head p {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--color-text-muted);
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
  background: var(--brand-gradient-soft);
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

@media (max-width: 768px) {
  .order-page {
    padding: 28px 16px 16px;
  }

  .query-panel {
    flex-direction: column;
    align-items: stretch;
    padding: 24px 20px;
  }

  .form-grid {
    grid-template-columns: 1fr;
    gap: 0;
  }
}
</style>
