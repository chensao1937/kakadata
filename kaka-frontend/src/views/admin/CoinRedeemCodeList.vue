<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h1 class="page-title">{{ $t('卡币兑换码') }}</h1>
        <p class="page-desc">{{ $t('维护卡币产品，并按产品生成、导出兑换码供链动小铺上货') }}</p>
      </div>
    </div>

    <div class="coin-layout">
      <aside class="panel product-panel">
        <div class="panel-title-row">
          <span class="panel-title">{{ $t('卡币产品') }}</span>
          <el-button type="primary" size="small" link @click="openProductCreate">{{ $t('新增产品') }}</el-button>
        </div>

        <div class="product-list" v-loading="productsLoading">
          <button class="product-item all-item" :class="{ active: !selectedProductId }" @click="selectProduct(null)">
            <span class="all-icon">{{ $t('全部') }}</span>
            <span class="product-main">
              <span class="product-name">{{ $t('全部兑换码') }}</span>
              <span class="product-meta">{{ $t('查看所有产品的兑换码') }}</span>
            </span>
          </button>

          <div
            v-for="product in products"
            :key="product.id"
            class="product-item"
            :class="{ active: selectedProductId === product.id }"
            role="button"
            tabindex="0"
            @click="selectProduct(product.id)"
            @keyup.enter="selectProduct(product.id)"
          >
            <div class="product-cover">
              <img v-if="product.cover" :src="product.cover" :alt="product.name" />
              <span v-else>{{ $t('封面') }}</span>
            </div>
            <div class="product-main">
              <div class="product-name-row">
                <span class="product-name">{{ product.name }}</span>
                <el-tag :type="product.status === 'ENABLE' ? 'success' : 'info'" size="small">
                  {{ product.status === 'ENABLE' ? $t('启用') : $t('禁用') }}
                </el-tag>
              </div>
              <div class="product-meta">{{ $t('售价 ¥') + formatMoney(product.price) }} · {{ formatMoney(product.coinAmount) + $t('卡币/张') }}</div>
              <div v-if="product.remark" class="product-remark">{{ product.remark }}</div>
              <div class="product-actions">
                <el-button link type="primary" size="small" @click.stop="openProductEdit(product)">{{ $t('编辑') }}</el-button>
                <el-button
                  link
                  size="small"
                  :type="product.status === 'ENABLE' ? 'warning' : 'success'"
                  @click.stop="toggleProductStatus(product)"
                >
                  {{ product.status === 'ENABLE' ? $t('禁用') : $t('启用') }}
                </el-button>
              </div>
            </div>
          </div>

          <el-empty v-if="!productsLoading && !products.length" :description="$t('暂无卡币产品')" :image-size="72" />
        </div>
      </aside>

      <section class="panel code-panel">
        <div class="panel-title-row">
          <div>
            <span class="panel-title">{{ $t('卡币兑换码') }}</span>
            <span class="selected-product">{{ selectedProduct ? '当前产品：' + selectedProduct.name : $t('当前查看：全部产品') }}</span>
          </div>
          <div class="head-actions">
            <el-button :disabled="!selectedProduct" @click="openExport">{{ $t('导出兑换码') }}</el-button>
            <el-button type="primary" :disabled="!selectedProduct" @click="openGenerate">{{ $t('生成兑换码') }}</el-button>
          </div>
        </div>

        <div class="toolbar">
          <el-select v-model="statusFilter" clearable :placeholder="$t('全部状态')" style="width: 140px" @change="reloadCodes">
            <el-option :label="$t('启用')" value="ENABLE" />
            <el-option :label="$t('禁用')" value="DISABLE" />
          </el-select>
          <el-select v-model="redeemedFilter" clearable :placeholder="$t('是否兑换')" style="width: 140px" @change="reloadCodes">
            <el-option :label="$t('已兑换')" value="REDEEMED" />
            <el-option :label="$t('未兑换')" value="UNREDEEMED" />
          </el-select>
          <span class="toolbar-tip">{{ $t('生成兑换码时以产品配置的卡币面额为准；导出仅包含未使用、未过期的码。') }}</span>
          <span class="result-count">{{ $t('共') + total + ' ' + $t('张') }}</span>
        </div>

        <el-table :data="list" border v-loading="loading" :empty-text="$t('暂无兑换码')">
          <el-table-column prop="code" :label="$t('兑换码')" width="170">
            <template #default="{ row }">
              <div class="code-cell">
                <span>{{ row.code }}</span>
                <el-button link type="primary" size="small" @click="copyText(row.code)">{{ $t('复制') }}</el-button>
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="productName" :label="$t('所属产品')" min-width="140">
            <template #default="{ row }">{{ row.productName || '—' }}</template>
          </el-table-column>
          <el-table-column :label="$t('卡币面额')" width="110">
            <template #default="{ row }">{{ formatMoney(row.coinAmount) }}</template>
          </el-table-column>
          <el-table-column :label="$t('已用/总量')" width="110">
            <template #default="{ row }">{{ row.usedCount || 0 }}/{{ row.totalCount || 0 }}</template>
          </el-table-column>
          <el-table-column :label="$t('是否已兑换')" width="110" header-align="center" align="center">
            <template #default="{ row }">
              <el-tag :type="row.redeemed || (row.usedCount || 0) > 0 ? 'success' : 'info'" size="small">
                {{ row.redeemed || (row.usedCount || 0) > 0 ? $t('已兑换') : $t('未兑换') }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column :label="$t('状态')" width="90">
            <template #default="{ row }">
              <el-tag :type="row.status === 'ENABLE' ? 'success' : 'info'">
                {{ row.status === 'ENABLE' ? $t('启用') : $t('禁用') }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column :label="$t('过期时间')" width="180">
            <template #default="{ row }">{{ row.expireTime || $t('长期有效') }}</template>
          </el-table-column>
          <el-table-column prop="remark" :label="$t('备注')" min-width="150">
            <template #default="{ row }">{{ row.remark || '—' }}</template>
          </el-table-column>
          <el-table-column :label="$t('操作')" width="90" header-align="center" align="center">
            <template #default="{ row }">
              <el-button link :type="row.status === 'ENABLE' ? 'danger' : 'primary'" @click="toggleCodeStatus(row)">
                {{ row.status === 'ENABLE' ? $t('禁用') : $t('启用') }}
              </el-button>
            </template>
          </el-table-column>
        </el-table>

        <el-pagination
          class="pager"
          background
          layout="total, prev, pager, next"
          :total="total"
          :page-size="size"
          v-model:current-page="page"
          @current-change="loadCodes"
        />
      </section>
    </div>

    <el-dialog v-model="productDialogVisible" :title="productForm.id ? $t('编辑卡币产品') : $t('新增卡币产品')" width="680px">
      <el-form :model="productForm" label-position="top">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item :label="$t('产品名称')" required>
              <el-input v-model="productForm.name" :placeholder="$t('例如：100 卡币礼包')" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item :label="$t('外部售价')" required>
              <el-input-number v-model="productForm.price" :min="0" :precision="2" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item :label="$t('每张兑换码面额（卡币）')" required>
              <el-input-number v-model="productForm.coinAmount" :min="0.01" :precision="2" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item :label="$t('封面')">
              <div class="cover-config">
                <div class="cover-preview">
                  <img v-if="productForm.cover" :src="productForm.cover" :alt="$t('产品封面')" />
                  <span v-else>{{ $t('封面') }}</span>
                </div>
                <div class="cover-field">
                  <el-input v-model="productForm.cover" :placeholder="$t('上传图片或填写图片地址')" />
                  <div class="cover-actions">
                    <el-upload
                      :show-file-list="false"
                      :before-upload="uploadCover"
                      accept=".jpg,.jpeg,.png,.gif,.webp"
                    >
                      <el-button size="small">{{ $t('上传图片') }}</el-button>
                    </el-upload>
                    <el-button size="small" @click="productForm.cover = ''">{{ $t('清空') }}</el-button>
                    <span class="form-tip">{{ $t('用于链动小铺等渠道上货展示') }}</span>
                  </div>
                </div>
              </div>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item :label="$t('备注')">
              <el-input v-model="productForm.remark" type="textarea" :rows="3" :placeholder="$t('例如：链动小铺 12 月主推产品')" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="productDialogVisible = false">{{ $t('取消') }}</el-button>
        <el-button type="primary" :loading="productSaving" @click="saveProduct">{{ $t('保存') }}</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="generateDialogVisible" :title="$t('生成卡币兑换码')" width="560px">
      <div v-if="selectedProduct" class="generate-product">
        <div class="generate-cover">
          <img v-if="selectedProduct.cover" :src="selectedProduct.cover" :alt="selectedProduct.name" />
          <span v-else>{{ $t('封面') }}</span>
        </div>
        <div>
          <div class="generate-name">{{ selectedProduct.name }}</div>
          <div class="generate-meta">{{ $t('每张') + formatMoney(selectedProduct.coinAmount) + ' ' + $t('卡币 · 售价 ¥') + formatMoney(selectedProduct.price) }}</div>
        </div>
      </div>
      <el-form :model="generateForm" label-position="top">
        <el-form-item :label="$t('生成数量')" required>
          <el-input-number v-model="generateForm.count" :min="1" :max="1000" style="width: 100%" />
        </el-form-item>
        <el-form-item :label="$t('过期时间')">
          <el-date-picker
            v-model="generateForm.expireTime"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            format="YYYY-MM-DD HH:mm:ss"
            :placeholder="$t('留空表示长期有效')"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item :label="$t('备注')">
          <el-input v-model="generateForm.remark" :placeholder="$t('例如：链动小铺 12 月批次')" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="generateDialogVisible = false">{{ $t('取消') }}</el-button>
        <el-button type="primary" :loading="generating" @click="saveCodes">{{ $t('生成') }}</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="exportDialogVisible" :title="exportTitle" width="680px">
      <div class="export-tip">
        {{ $t('共') + exportRows.length + ' ' + $t('个兑换码，已按一行一个排列，可直接复制到链动小铺上货。') }}
      </div>
      <el-input
        v-model="exportText"
        type="textarea"
        :rows="14"
        readonly
        resize="none"
        :placeholder="$t('暂无可导出的兑换码')"
      />
      <template #footer>
        <el-button @click="exportDialogVisible = false">{{ $t('关闭') }}</el-button>
        <el-button :disabled="!exportRows.length" @click="downloadCodes">{{ $t('下载 TXT') }}</el-button>
        <el-button type="primary" :disabled="!exportRows.length" @click="copyText(exportText)">{{ $t('复制兑换码') }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'
import { tr } from '@/i18n'

const products = ref([])
const productsLoading = ref(false)
const selectedProductId = ref(null)
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = 20
const statusFilter = ref('')
const redeemedFilter = ref('')
const loading = ref(false)

const productDialogVisible = ref(false)
const productSaving = ref(false)
const productForm = reactive({ id: null, name: '', cover: '', price: 0, coinAmount: 10, remark: '' })

const generateDialogVisible = ref(false)
const generating = ref(false)
const generateForm = reactive({ count: 10, expireTime: '', remark: '' })

const exportDialogVisible = ref(false)
const exportTitle = ref(tr('导出兑换码'))
const exportRows = ref([])
const exportText = computed(() => exportRows.value.map(row => row.code).join('\n'))
const selectedProduct = computed(() => products.value.find(item => item.id === selectedProductId.value) || null)

function formatMoney(value) {
  const amount = Number(value)
  return Number.isFinite(amount) ? amount.toFixed(2) : '—'
}

async function copyText(text) {
  if (!text) {
    ElMessage.warning(tr('没有可复制的兑换码'))
    return
  }
  try {
    if (navigator.clipboard && window.isSecureContext) {
      await navigator.clipboard.writeText(text)
    } else {
      const textarea = document.createElement('textarea')
      textarea.value = text
      textarea.style.position = 'fixed'
      textarea.style.opacity = '0'
      document.body.appendChild(textarea)
      textarea.select()
      const copied = document.execCommand('copy')
      document.body.removeChild(textarea)
      if (!copied) {
        throw new Error('copy failed')
      }
    }
    ElMessage.success(tr('已复制，可直接粘贴到链动小铺'))
  } catch {
    ElMessage.warning(tr('复制失败，请手动选择文本复制'))
  }
}

async function loadProducts() {
  productsLoading.value = true
  try {
    const res = await request.get('/coin/admin/products')
    products.value = res.data || []
    if (!selectedProductId.value && products.value.length) {
      selectedProductId.value = products.value[0].id
    }
    await loadCodes()
  } finally {
    productsLoading.value = false
  }
}

async function loadCodes() {
  loading.value = true
  try {
    const params = {
      page: page.value,
      size,
      status: statusFilter.value || undefined,
      redeemed: redeemedFilter.value === 'REDEEMED'
        ? true
        : (redeemedFilter.value === 'UNREDEEMED' ? false : undefined)
    }
    if (selectedProductId.value) {
      params.productId = selectedProductId.value
    }
    const res = await request.get('/coin/admin/redeem-codes', { params })
    list.value = res.data?.list || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

function reloadCodes() {
  page.value = 1
  loadCodes()
}

function selectProduct(id) {
  selectedProductId.value = id
  reloadCodes()
}

function openProductCreate() {
  Object.assign(productForm, { id: null, name: '', cover: '', price: 0, coinAmount: 10, remark: '' })
  productDialogVisible.value = true
}

function openProductEdit(product) {
  Object.assign(productForm, {
    id: product.id,
    name: product.name,
    cover: product.cover || '',
    price: Number(product.price || 0),
    coinAmount: Number(product.coinAmount || 0),
    remark: product.remark || ''
  })
  productDialogVisible.value = true
}

async function uploadCover(file) {
  const formData = new FormData()
  formData.append('file', file)
  try {
    const res = await request.post('/files/upload', formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
    productForm.cover = res.data?.url || ''
    ElMessage.success(tr('封面已上传'))
  } catch {
    // 错误由请求拦截器统一提示
  }
  return false
}

async function saveProduct() {
  if (!productForm.name?.trim()) {
    ElMessage.warning(tr('请输入产品名称'))
    return
  }
  if (!Number(productForm.coinAmount) || Number(productForm.coinAmount) <= 0) {
    ElMessage.warning(tr('每张兑换码面额必须大于 0'))
    return
  }
  productSaving.value = true
  try {
    const res = await request.post('/coin/admin/products', {
      id: productForm.id || undefined,
      name: productForm.name.trim(),
      cover: productForm.cover || null,
      price: productForm.price,
      coinAmount: productForm.coinAmount,
      remark: productForm.remark || null
    })
    const savedId = res.data?.id
    productDialogVisible.value = false
    await loadProducts()
    if (savedId) {
      selectedProductId.value = savedId
      await reloadCodes()
    }
    ElMessage.success(productForm.id ? tr('卡币产品已更新') : tr('卡币产品已新增'))
  } finally {
    productSaving.value = false
  }
}

async function toggleProductStatus(product) {
  const status = product.status === 'ENABLE' ? 'DISABLE' : 'ENABLE'
  await request.put(`/coin/admin/products/${product.id}/status`, { status })
  product.status = status
  ElMessage.success(status === 'ENABLE' ? tr('卡币产品已启用') : tr('卡币产品已禁用'))
}

async function toggleCodeStatus(row) {
  const status = row.status === 'ENABLE' ? 'DISABLE' : 'ENABLE'
  await request.put(`/coin/admin/redeem-codes/${row.id}/status`, { status })
  ElMessage.success(status === 'ENABLE' ? tr('兑换码已启用') : tr('兑换码已禁用'))
  await loadCodes()
}

function openGenerate() {
  if (!selectedProduct.value) {
    ElMessage.warning(tr('请先选择卡币产品'))
    return
  }
  Object.assign(generateForm, { count: 10, expireTime: '', remark: '' })
  generateDialogVisible.value = true
}

async function saveCodes() {
  generating.value = true
  try {
    const res = await request.post('/coin/admin/redeem-codes', {
      productId: selectedProductId.value,
      count: generateForm.count,
      expireTime: generateForm.expireTime || null,
      remark: generateForm.remark || null
    })
    generateDialogVisible.value = false
    exportRows.value = res.data || []
    exportTitle.value = tr('本次生成的兑换码')
    exportDialogVisible.value = true
    await reloadCodes()
  } finally {
    generating.value = false
  }
}

async function openExport() {
  if (!selectedProductId.value) {
    ElMessage.warning(tr('请先选择卡币产品'))
    return
  }
  const res = await request.get('/coin/admin/redeem-codes/export', {
    params: { productId: selectedProductId.value }
  })
  exportRows.value = res.data || []
  exportTitle.value = tr('导出兑换码') + ' - ' + (selectedProduct.value?.name || '')
  exportDialogVisible.value = true
}

function downloadCodes() {
  const blob = new Blob([exportText.value], { type: 'text/plain;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  const name = (selectedProduct.value?.name || tr('卡币兑换码')).replace(/[\\/:*?"<>|]/g, '_')
  link.href = url
  link.download = `${name}-${tr('兑换码')}.txt`
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  URL.revokeObjectURL(url)
}

onMounted(loadProducts)
</script>

<style scoped>
.coin-layout {
  display: grid;
  grid-template-columns: 280px minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}

.panel-title-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 16px;
}

.panel-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--color-text-primary);
}

.selected-product {
  margin-left: 12px;
  font-size: 12px;
  color: var(--color-text-muted);
}

.product-panel {
  padding: 16px 12px;
}

.product-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-height: calc(100vh - 220px);
  overflow-y: auto;
}

.product-item {
  display: flex;
  gap: 10px;
  width: 100%;
  padding: 10px;
  border: 1px solid transparent;
  border-radius: 10px;
  background: transparent;
  color: var(--color-text-secondary);
  font-family: inherit;
  text-align: left;
  cursor: pointer;
  transition: all 0.2s ease;
}

.product-item:hover {
  background: #f1f5f9;
}

.product-item.active {
  border-color: #c7d2fe;
  background: #eef2ff;
}

.product-cover {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  width: 58px;
  height: 58px;
  border-radius: 8px;
  background: var(--color-bg);
  color: var(--color-text-muted);
  font-size: 12px;
  overflow: hidden;
}

.product-cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.product-main {
  flex: 1;
  min-width: 0;
}

.product-name-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
}

.product-name {
  overflow: hidden;
  color: var(--color-text-primary);
  font-size: 13px;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.product-meta {
  margin-top: 4px;
  color: var(--color-text-muted);
  font-size: 12px;
}

.product-remark {
  margin-top: 4px;
  overflow: hidden;
  color: var(--color-text-muted);
  font-size: 11px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.product-actions {
  display: flex;
  gap: 8px;
  margin-top: 6px;
}

.all-item {
  align-items: center;
}

.all-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  width: 58px;
  height: 38px;
  border-radius: 8px;
  background: #e2e8f0;
  color: var(--color-text-secondary);
  font-size: 12px;
}

.code-panel {
  min-width: 0;
}

.head-actions {
  display: flex;
  gap: 8px;
}

.toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
  flex-wrap: wrap;
}

.toolbar-tip {
  font-size: 12px;
  color: var(--color-text-muted);
}

.result-count {
  margin-left: auto;
  color: var(--color-text-muted);
  font-size: 13px;
}

.code-cell {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
}

.pager {
  justify-content: flex-end;
  margin-top: 16px;
}

.cover-config {
  display: flex;
  align-items: flex-start;
  gap: 16px;
  width: 100%;
}

.cover-field {
  flex: 1;
  min-width: 0;
}

.cover-preview,
.generate-cover {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  width: 96px;
  height: 72px;
  border: 1px dashed var(--color-border);
  border-radius: 8px;
  background: var(--color-bg);
  color: var(--color-text-muted);
  font-size: 13px;
  overflow: hidden;
}

.cover-preview img,
.generate-cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.cover-actions {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 8px;
}

.form-tip {
  font-size: 12px;
  color: var(--color-text-muted);
}

.generate-product {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 18px;
  padding: 12px;
  border-radius: 10px;
  background: var(--color-bg);
}

.generate-name {
  color: var(--color-text-primary);
  font-size: 15px;
  font-weight: 600;
}

.generate-meta {
  margin-top: 6px;
  color: var(--color-text-muted);
  font-size: 12px;
}

.export-tip {
  margin-bottom: 12px;
  color: var(--color-text-secondary);
  font-size: 13px;
}

@media (max-width: 900px) {
  .coin-layout {
    grid-template-columns: 1fr;
  }

  .product-list {
    max-height: 320px;
  }

  .head-actions {
    flex-wrap: wrap;
  }
}
</style>
