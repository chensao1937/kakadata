<template>
  <div class="shop">
    <section class="hero">
      <div class="hero-glow hero-glow-one"></div>
      <div class="hero-glow hero-glow-two"></div>
      <div class="hero-inner">
        <span class="hero-badge">{{ $t('安全交易 · 即时交付') }}</span>
        <h1>{{ $t('虚拟商品，即买即到') }}</h1>
        <p>{{ $t('账号点卡、软件会员、游戏充值、话费流量——支付完成后自动交付卡密，省去等待。') }}</p>
        <div class="hero-points">
          <span><el-icon><CircleCheck /></el-icon>{{ $t('自动发货') }}</span>
          <span><el-icon><CircleCheck /></el-icon>{{ $t('加密交易') }}</span>
          <span><el-icon><CircleCheck /></el-icon>{{ $t('售后无忧') }}</span>
        </div>
      </div>
    </section>

    <div class="market">
      <div class="filter-panel">
        <div class="category-tabs">
          <button class="chip" :class="{ active: !categoryId }" @click="selectCategory(null)">{{ $t('全部商品') }}</button>
          <button v-for="c in categories" :key="c.id" class="chip" :class="{ active: categoryId === c.id }" @click="selectCategory(c.id)">
            {{ c.name }}
          </button>
        </div>
        <div class="search-row">
          <el-input v-model="keyword" :placeholder="$t('搜索商品名称')" clearable class="search-input" @keyup.enter="loadProducts" @clear="loadProducts">
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
          <el-button type="primary" class="search-btn" @click="loadProducts">
            <el-icon><Search /></el-icon>{{ $t('搜索') }}
          </el-button>
        </div>
      </div>

      <div class="section-head">
        <div>
          <h2>{{ $t('精选商品') }}</h2>
          <p v-if="productsLoading">{{ $t('商品加载中...') }}</p>
          <p v-else>{{ $t('共') }} {{ products.length }} {{ $t('件商品在售') }}</p>
        </div>
      </div>

      <div v-if="productsLoading && !products.length" class="product-loading">
        <el-skeleton :rows="3" animated />
      </div>
      <div v-else-if="products.length" class="grid">
        <article v-for="p in products" :key="p.id" class="goods">
          <div class="goods-img">
            <img v-if="p.imageUrl" :src="p.imageUrl" :alt="p.name" />
            <span v-else class="goods-emoji">🎫</span>
            <span v-if="p.categoryName" class="goods-tag">{{ p.categoryName }}</span>
          </div>
          <div class="goods-body">
            <h3 class="goods-name" :title="p.name">{{ p.name }}</h3>
            <p class="goods-desc">{{ p.description || $t('优质虚拟商品，下单后自动交付') }}</p>
            <div class="goods-meta">
              <span>{{ $t('库存') }} {{ p.stock ?? '—' }}</span>
              <span>{{ $t('已售') }} {{ p.salesCount ?? 0 }}</span>
            </div>
            <div class="goods-bottom">
              <div class="price"><small>¥</small>{{ formatPrice(p.price) }}</div>
              <el-button type="primary" class="buy-btn" @click="openBuy(p)">
                <el-icon><ShoppingCart /></el-icon>{{ $t('立即购买') }}
              </el-button>
            </div>
          </div>
        </article>
      </div>
      <el-empty v-else-if="!productsLoading" :description="$t('暂无商品，换个条件试试')" class="empty" />
    </div>

    <el-dialog v-model="buyVisible" width="480px" class="buy-dialog">
      <template #header>
        <div class="dialog-head">
          <h3>{{ $t('确认下单') }}</h3>
          <p>{{ current?.name }}</p>
        </div>
      </template>
      <el-form :model="buyForm" label-position="top">
        <el-form-item :label="$t('购买数量')">
          <el-input-number v-model="buyForm.quantity" :min="1" :max="current?.stock || 1" />
        </el-form-item>
        <el-form-item :label="$t('联系方式（邮箱 / QQ / 手机号）')" required>
          <el-input v-model="buyForm.contact" :placeholder="$t('用于订单找回与售后联系')" />
        </el-form-item>
        <el-form-item :label="$t('优惠码（可选）')">
          <el-input v-model="buyForm.couponCode" :placeholder="$t('有优惠码可在此填写')" />
        </el-form-item>
        <el-form-item :label="$t('备注')">
          <el-input v-model="buyForm.remark" type="textarea" :rows="2" :placeholder="$t('选填')" />
        </el-form-item>
      </el-form>
      <el-alert
        class="refund-notice"
        type="warning"
        :closable="false"
        show-icon
        :title="$t('数字产品/应用软件一经交付不支持退款')"
        :description="$t('请确认商品信息后再支付；卡密、账号或软件交付后，因个人原因、重复购买等不予退款。')"
      />
      <el-checkbox v-model="buyForm.refundAcknowledged" class="refund-checkbox">
        {{ $t('我已阅读并同意上述不退换规则') }}
      </el-checkbox>
      <div class="total-row">
        <span>{{ $t('应付金额') }}</span>
        <strong>¥{{ totalAmount }}</strong>
      </div>
      <div class="payment-channel-hint">
        {{ $t('支付方式：') }}{{ coinPayEnabled ? $t('卡币支付（下单时从卡币余额预扣）') : (onlinePaymentEnabled ? $t('支持在线支付与线下转账') : $t('仅支持线下转账（在线支付已关闭）')) }}
      </div>
      <template #footer>
        <el-button @click="buyVisible = false">{{ $t('取消') }}</el-button>
        <el-button
          type="primary"
          :loading="submitting"
          :disabled="!buyForm.refundAcknowledged"
          @click="submitOrder"
        >
          {{ $t('提交订单') }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'
import { useAuthStore } from '@/store/auth'
import { readSystemConfig, syncPublicSystemConfig } from '@/utils/systemConfig'
import { tr } from '@/i18n'

const router = useRouter()
const auth = useAuthStore()

const CONSENT_SCENE = 'PURCHASE'
const CONSENT_POLICY_VERSION = '1.0'
const CONSENT_FALLBACK_KEY = 'kaka_consent_fallback'

const categories = ref([])
const products = ref([])
const productsLoading = ref(true)
let productsRequestSeq = 0
const categoryId = ref(null)
const keyword = ref('')
const systemConfig = ref(readSystemConfig())
const onlinePaymentEnabled = computed(() => systemConfig.value.onlinePaymentEnabled !== false)
const coinPayEnabled = computed(() => systemConfig.value.coinPayEnabled === true)

const buyVisible = ref(false)
const submitting = ref(false)
const current = ref(null)
const buyForm = reactive({
  quantity: 1,
  contact: '',
  couponCode: '',
  remark: '',
  refundAcknowledged: false
})

const totalAmount = computed(() => ((current.value?.price || 0) * buyForm.quantity).toFixed(2))

function formatPrice(value) {
  return Number(value || 0).toFixed(2)
}

function selectCategory(id) {
  categoryId.value = id
  loadProducts()
}

async function loadCategories() {
  const res = await request.get('/categories/public')
  categories.value = res.data || []
}

async function loadProducts() {
  const requestSeq = ++productsRequestSeq
  productsLoading.value = true
  try {
    const res = await request.get('/products/public', {
      params: { categoryId: categoryId.value, keyword: keyword.value, page: 1, size: 50 }
    })
    if (requestSeq !== productsRequestSeq) return
    products.value = res.data?.list || []
  } catch (error) {
    if (requestSeq !== productsRequestSeq) return
    products.value = []
    console.warn(tr('[shop] 商品列表加载失败'), error)
  } finally {
    if (requestSeq === productsRequestSeq) productsLoading.value = false
  }
}

function emailAccountOf(user) {
  const account = user?.account || ''
  return account.includes('@') ? account : ''
}

async function prefillContact() {
  if (!auth.isLoggedIn || buyForm.contact) return
  try {
    const res = await request.get('/auth/me/contact')
    const contact = res.data?.contact
    if (!buyForm.contact && contact) {
      buyForm.contact = contact
      return
    }
  } catch {
    // 登录信息失效时保持为空，不影响用户手动填写
  }
  const fallback = emailAccountOf(auth.user)
  if (!buyForm.contact && fallback) {
    buyForm.contact = fallback
  }
}

function recordConsentFallback(orderId, reason) {
  try {
    const raw = localStorage.getItem(CONSENT_FALLBACK_KEY)
    const parsed = raw ? JSON.parse(raw) : []
    const list = Array.isArray(parsed) ? parsed : []
    list.push({
      scene: CONSENT_SCENE,
      policyVersion: CONSENT_POLICY_VERSION,
      orderId: orderId || null,
      reason,
      at: new Date().toISOString()
    })
    localStorage.setItem(CONSENT_FALLBACK_KEY, JSON.stringify(list.slice(-20)))
  } catch (storageError) {
    console.warn(tr('[consent] 前端降级记录写入失败'), storageError)
  }
}

async function recordPurchaseConsent(orderId) {
  try {
    await request.post('/consents', {
      scene: CONSENT_SCENE,
      policyVersion: CONSENT_POLICY_VERSION,
      identifier: buyForm.contact
    })
  } catch (error) {
    const reason = error?.response?.data?.message || error?.message || 'consent request failed'
    console.warn(tr('[consent] 购买同意记录接口调用失败，已降级继续下单'), error)
    recordConsentFallback(orderId, reason)
  }
}

function openBuy(p) {
  if (p.externalLink) {
    window.open(p.externalLink, '_blank', 'noopener,noreferrer')
    return
  }
  if (coinPayEnabled.value && !auth.isLoggedIn) {
    ElMessage.warning(tr('卡币支付需先登录，请登录后购买'))
    router.push('/login')
    return
  }
  current.value = p
  buyForm.quantity = 1
  buyForm.contact = ''
  buyForm.couponCode = ''
  buyForm.remark = ''
  buyForm.refundAcknowledged = false
  buyVisible.value = true
  prefillContact()
}

async function submitOrder() {
  if (!buyForm.contact) {
    ElMessage.warning(tr('请填写联系方式'))
    return
  }
  if (!buyForm.refundAcknowledged) {
    ElMessage.warning(tr('请先确认数字产品/应用软件一经交付不支持退款'))
    return
  }
  submitting.value = true
  try {
    const payload = {
      productId: current.value.id,
      quantity: buyForm.quantity,
      contact: buyForm.contact,
      couponCode: buyForm.couponCode || undefined,
      remark: buyForm.remark || undefined
    }
    const url = auth.isLoggedIn ? '/orders/create' : '/orders/guest/create'
    const res = await request.post(url, payload)
    await recordPurchaseConsent(res.data?.id)
    ElMessage.success(tr('下单成功，请完成支付'))
    buyVisible.value = false
    router.push(`/order/${res.data.id}`)
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  loadCategories()
  loadProducts()
  syncPublicSystemConfig().then((config) => {
    systemConfig.value = config || systemConfig.value
  })
})
</script>

<style scoped>
.hero {
  position: relative;
  overflow: hidden;
  padding: 72px 24px 88px;
  color: #fff;
  background: linear-gradient(135deg, #312e81 0%, #4f46e5 48%, #7c3aed 100%);
}

.hero::after {
  content: "";
  position: absolute;
  inset: 0;
  background-image: radial-gradient(rgba(255, 255, 255, 0.12) 1px, transparent 1px);
  background-size: 22px 22px;
  mask-image: linear-gradient(to bottom, rgba(0, 0, 0, 0.5), transparent);
  pointer-events: none;
}

.hero-glow {
  position: absolute;
  border-radius: 50%;
  filter: blur(10px);
  pointer-events: none;
}

.hero-glow-one {
  width: 420px;
  height: 420px;
  top: -200px;
  right: 6%;
  background: radial-gradient(circle, rgba(6, 182, 212, 0.45), transparent 70%);
}

.hero-glow-two {
  width: 360px;
  height: 360px;
  bottom: -220px;
  left: 8%;
  background: radial-gradient(circle, rgba(236, 72, 153, 0.28), transparent 70%);
}

.hero-inner {
  position: relative;
  z-index: 1;
  max-width: 1200px;
  margin: 0 auto;
  text-align: center;
}

.hero-badge {
  display: inline-flex;
  align-items: center;
  height: 28px;
  padding: 0 14px;
  border: 1px solid rgba(255, 255, 255, 0.28);
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.1);
  font-size: 12px;
  letter-spacing: 0.04em;
}

.hero h1 {
  margin: 20px 0 12px;
  font-size: clamp(32px, 4.5vw, 48px);
  line-height: 1.2;
  font-weight: 700;
  letter-spacing: -0.03em;
}

.hero p {
  max-width: 620px;
  margin: 0 auto;
  font-size: 15px;
  line-height: 1.8;
  color: rgba(255, 255, 255, 0.8);
}

.hero-points {
  display: flex;
  justify-content: center;
  gap: 28px;
  margin-top: 28px;
  font-size: 13px;
  color: rgba(255, 255, 255, 0.9);
}

.hero-points span {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.market {
  max-width: 1200px;
  margin: -40px auto 0;
  padding: 0 24px 24px;
  position: relative;
  z-index: 2;
}

.filter-panel {
  padding: 18px 20px;
  background: #fff;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  box-shadow: var(--shadow-md);
}

.category-tabs {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  padding-bottom: 16px;
  border-bottom: 1px solid var(--color-border);
}

.chip {
  height: 32px;
  padding: 0 16px;
  border: 1px solid transparent;
  border-radius: 999px;
  background: #f1f5f9;
  color: var(--color-text-secondary);
  font-family: inherit;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.2s ease;
}

.chip:hover {
  background: #eef2ff;
  color: var(--brand-primary);
}

.chip.active {
  background: var(--brand-primary);
  color: #fff;
  box-shadow: 0 4px 10px rgba(79, 70, 229, 0.24);
}

.search-row {
  display: flex;
  gap: 12px;
  padding-top: 16px;
}

.search-input {
  max-width: 360px;
}

.search-btn {
  padding: 0 22px;
}

.section-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  margin: 32px 0 18px;
}

.section-head h2 {
  margin: 0;
  font-size: 20px;
  font-weight: 700;
  letter-spacing: -0.02em;
}

.section-head p {
  margin: 4px 0 0;
  font-size: 13px;
  color: var(--color-text-muted);
}

.product-loading {
  padding: 24px;
  background: #fff;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
}

.grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  gap: 20px;
}

.goods {
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background: #fff;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  box-shadow: var(--shadow-sm);
  transition: transform 0.25s ease, box-shadow 0.25s ease, border-color 0.25s ease;
}

.goods:hover {
  transform: translateY(-4px);
  border-color: #c7d2fe;
  box-shadow: var(--shadow-lg);
}

.goods-img {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  height: 132px;
  background: var(--brand-gradient-soft);
}

.goods-img img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.goods-emoji {
  font-size: 44px;
  filter: drop-shadow(0 6px 8px rgba(79, 70, 229, 0.18));
}

.goods-tag {
  position: absolute;
  top: 10px;
  left: 10px;
  padding: 2px 10px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.9);
  color: var(--brand-primary);
  font-size: 11px;
  font-weight: 600;
}

.goods-body {
  display: flex;
  flex-direction: column;
  flex: 1;
  padding: 16px;
}

.goods-name {
  margin: 0 0 6px;
  font-size: 15px;
  font-weight: 600;
  line-height: 1.5;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.goods-desc {
  height: 38px;
  margin: 0;
  overflow: hidden;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  color: var(--color-text-muted);
  font-size: 12px;
  line-height: 1.6;
}

.goods-meta {
  display: flex;
  gap: 14px;
  margin-top: 10px;
  color: var(--color-text-muted);
  font-size: 11px;
}

.goods-bottom {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: auto;
  padding-top: 16px;
}

.price {
  color: #ef4444;
  font-size: 21px;
  font-weight: 700;
  letter-spacing: -0.02em;
}

.price small {
  margin-right: 2px;
  font-size: 13px;
}

.buy-btn {
  height: 32px;
  padding: 0 13px;
}

.empty {
  padding: 60px 0;
  background: #fff;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
}

.dialog-head h3 {
  margin: 0 0 4px;
  font-size: 18px;
  font-weight: 700;
  color: var(--color-text);
}

.dialog-head p {
  margin: 0;
  font-size: 13px;
  color: var(--color-text-muted);
}

.total-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 8px;
  padding: 14px 16px;
  border-radius: var(--radius-sm);
  background: var(--brand-gradient-soft);
  font-size: 13px;
  color: var(--color-text-secondary);
}

.total-row strong {
  font-size: 22px;
  color: #ef4444;
}

.payment-channel-hint {
  margin-top: 10px;
  font-size: 12px;
  color: var(--color-text-muted);
}

.refund-notice {
  margin-top: 16px;
  text-align: left;
}

.refund-checkbox {
  display: flex;
  align-items: flex-start;
  margin-top: 12px;
  line-height: 1.5;
}

@media (max-width: 768px) {
  .hero {
    padding: 56px 20px 76px;
  }

  .hero-points {
    gap: 14px;
    flex-wrap: wrap;
  }

  .market {
    padding: 0 16px 24px;
  }

  .search-input {
    max-width: none;
    flex: 1;
  }
}
</style>
