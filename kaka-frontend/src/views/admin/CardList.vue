<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h1 class="page-title">{{ $t('卡密管理') }}</h1>
        <p class="page-desc">{{ $t('导入卡密批次，查看库存明细与售出状态') }}</p>
      </div>
    </div>

    <div class="panel toolbar-panel">
      <div class="toolbar">
        <el-select v-model="productId" :placeholder="$t('选择商品')" clearable style="width: 220px" @change="onProductChange">
          <el-option v-for="p in products" :key="p.id" :label="p.name" :value="p.id" />
        </el-select>
        <el-button type="success" @click="openImport">{{ $t('导入卡密') }}</el-button>
      </div>
    </div>

    <el-row :gutter="16" class="card-layout">
      <el-col :xs="24" :sm="10" :md="9" :lg="8">
        <div class="panel batch-panel">
          <div class="panel-title">{{ $t('卡密批次') }}</div>
          <button
            class="batch-all"
            :class="{ active: !selectedBatchId }"
            type="button"
            @click="clearBatch"
          >
            {{ $t('全部批次') }}
          </button>
          <el-table
            :data="batches"
            border
            row-key="id"
            :row-class-name="batchRowClass"
            v-loading="loading"
            @row-click="onBatchClick"
          >
            <el-table-column prop="batchNo" :label="$t('批次号')" min-width="150" />
            <el-table-column prop="cardCount" :label="$t('数量')" width="80" />
            <el-table-column prop="createTime" :label="$t('导入时间')" min-width="150" />
          </el-table>
        </div>
      </el-col>

      <el-col :xs="24" :sm="14" :md="15" :lg="16">
        <div class="panel detail-panel">
          <div class="panel-title-row">
            <div>
              <div class="panel-title">{{ $t('卡密明细') }}</div>
              <div class="panel-sub">{{ $t('当前批次：') + selectedBatchNo }}</div>
            </div>
            <el-select v-model="status" :placeholder="$t('状态')" clearable style="width: 150px" @change="onStatusChange">
              <el-option :label="$t('待售')" value="UNSOLD" />
              <el-option :label="$t('已售')" value="SOLD" />
              <el-option :label="$t('已使用')" value="USED" />
              <el-option :label="$t('冻结')" value="FROZEN" />
              <el-option :label="$t('作废')" value="VOID" />
              <el-option :label="$t('退款回收')" value="REFUND_RECOVERED" />
            </el-select>
          </div>

          <el-table :data="cards" border v-loading="cardLoading">
            <el-table-column prop="cardCipher" :label="$t('卡密（脱敏）')" min-width="180" />
            <el-table-column :label="$t('状态')" width="120">
              <template #default="{ row }">
                <el-tag :type="cardType(row.status)">{{ cardText(row.status) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="orderNo" :label="$t('订单号')" min-width="180" />
            <el-table-column prop="soldTime" :label="$t('售出时间')" width="180" />
          </el-table>

          <el-pagination
            class="pager"
            layout="total, sizes, prev, pager, next, jumper"
            :total="cardTotal"
            :page-sizes="[10, 20, 50, 100]"
            :current-page="cardQuery.page"
            :page-size="cardQuery.size"
            @current-change="onCardPage"
            @size-change="onCardSizeChange"
          />
        </div>
      </el-col>
    </el-row>

    <el-dialog v-model="importVisible" :title="$t('导入卡密')" width="800px">
        <el-form label-position="top">
          <el-row :gutter="16">
            <el-col :span="24">
              <el-form-item :label="$t('商品')" required>
                <el-select v-model="importProductId" style="width: 100%">
                  <el-option v-for="p in products" :key="p.id" :label="p.name" :value="p.id" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item :label="$t('卡密内容（每行一个，自动去重）')" required>
                <el-input v-model="importContent" type="textarea" :rows="8" :placeholder="$t('账号----密码&amp;#10;或每行一条卡密').replace('&amp;#10;', '\n')" />
              </el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item :label="$t('备注')">
                <el-input v-model="importRemark" />
              </el-form-item>
            </el-col>
          </el-row>
        </el-form>
        <template #footer>
          <el-button @click="importVisible = false">{{ $t('取消') }}</el-button>
          <el-button type="primary" :loading="importing" @click="doImport">{{ $t('确认导入') }}</el-button>
        </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'
import { tr } from '@/i18n'

const products = ref([])
const batches = ref([])
const cards = ref([])
const loading = ref(false)
const cardLoading = ref(false)
const cardTotal = ref(0)
const cardQuery = reactive({ page: 1, size: 10 })
const productId = ref(null)
const status = ref('')
const selectedBatchId = ref(null)
const importVisible = ref(false)
const importing = ref(false)
const importProductId = ref(null)
const importContent = ref('')
const importRemark = ref('')

const selectedBatchNo = computed(() => {
  if (!selectedBatchId.value) return tr('全部批次')
  return batches.value.find(batch => batch.id === selectedBatchId.value)?.batchNo || tr('全部批次')
})

function cardText(s) {
  return { UNSOLD: tr('待售'), SOLD: tr('已售'), USED: tr('已使用'), FROZEN: tr('冻结'), VOID: tr('作废'), REFUND_RECOVERED: tr('退款回收') }[s] || s
}
function cardType(s) {
  return { UNSOLD: 'info', SOLD: 'success', USED: 'primary', REFUND_RECOVERED: 'warning' }[s] || 'info'
}

function batchRowClass({ row }) {
  return row.id === selectedBatchId.value ? 'selected-batch-row' : ''
}

async function loadProducts() {
  const res = await request.get('/products/admin', { params: { page: 1, size: 100 } })
  products.value = res.data?.list || []
}

async function loadBatches() {
  loading.value = true
  try {
    const res = await request.get('/cards/batches', { params: { productId: productId.value } })
    batches.value = res.data?.list || []
  } finally {
    loading.value = false
  }
}

async function loadCards() {
  cardLoading.value = true
  try {
    const res = await request.get('/cards', {
      params: {
        productId: productId.value,
        batchId: selectedBatchId.value,
        status: status.value,
        ...cardQuery
      }
    })
    cards.value = res.data?.list || []
    cardTotal.value = res.data?.total || 0
  } finally {
    cardLoading.value = false
  }
}

function loadAll() {
  loadBatches()
  loadCards()
}

function onProductChange() {
  selectedBatchId.value = null
  cardQuery.page = 1
  loadAll()
}

function onBatchClick(row) {
  selectedBatchId.value = row.id
  cardQuery.page = 1
  loadCards()
}

function clearBatch() {
  selectedBatchId.value = null
  cardQuery.page = 1
  loadCards()
}

function onStatusChange() {
  cardQuery.page = 1
  loadCards()
}

function onCardPage(page) {
  cardQuery.page = page
  loadCards()
}

function onCardSizeChange(size) {
  cardQuery.size = size
  cardQuery.page = 1
  loadCards()
}

function openImport() {
  importProductId.value = productId.value || products.value[0]?.id
  importContent.value = ''
  importRemark.value = ''
  importVisible.value = true
}

async function doImport() {
  if (!importProductId.value || !importContent.value.trim()) {
    ElMessage.warning(tr('请选择商品并填写卡密内容'))
    return
  }
  importing.value = true
  try {
    await request.post('/cards/import', {
      productId: importProductId.value,
      content: importContent.value,
      remark: importRemark.value
    })
    ElMessage.success(tr('导入成功'))
    importVisible.value = false
    loadAll()
  } finally {
    importing.value = false
  }
}

onMounted(() => {
  loadProducts()
  loadAll()
})
</script>

<style scoped>
.page-container {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
}

.page-header,
.toolbar-panel {
  flex-shrink: 0;
}

.toolbar {
  display: flex;
  gap: 12px;
}

.toolbar-panel {
  padding: 16px;
  margin-bottom: 16px;
}

.card-layout {
  flex: 1;
  min-height: 0;
  align-items: stretch;
}

.card-layout > :deep(.el-col) {
  height: 100%;
  min-height: 0;
}

.batch-panel,
.detail-panel {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
  padding: 16px;
}

.batch-panel :deep(.el-table),
.detail-panel :deep(.el-table) {
  flex: 1;
  min-height: 0;
  height: 100%;
}

.batch-panel :deep(.el-table__inner-wrapper),
.detail-panel :deep(.el-table__inner-wrapper) {
  height: 100%;
}

.batch-panel :deep(.el-table__header-wrapper),
.detail-panel :deep(.el-table__header-wrapper) {
  flex-shrink: 0;
}

.batch-panel :deep(.el-table__body-wrapper),
.detail-panel :deep(.el-table__body-wrapper) {
  flex: 1;
  min-height: 0;
}

.batch-panel :deep(.el-scrollbar),
.detail-panel :deep(.el-scrollbar) {
  height: 100%;
}

.batch-panel :deep(.el-scrollbar__wrap),
.detail-panel :deep(.el-scrollbar__wrap) {
  height: 100%;
}

.panel-title {
  margin-bottom: 12px;
  font-size: 16px;
  font-weight: 700;
  color: var(--color-text);
}

.panel-sub {
  margin-top: 4px;
  font-size: 12px;
  color: var(--color-text-muted);
}

.panel-title-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}

.batch-all {
  width: 100%;
  padding: 10px 12px;
  margin-bottom: 12px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface);
  color: var(--color-text-secondary);
  font-family: inherit;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.2s ease;
}

.batch-all:hover {
  border-color: #c7d2fe;
  color: var(--brand-primary);
}

.batch-all.active {
  border-color: #c7d2fe;
  background: var(--brand-gradient-soft);
  color: var(--brand-primary);
  font-weight: 600;
}

.batch-panel :deep(.el-table__row) {
  cursor: pointer;
}

.batch-panel :deep(.selected-batch-row) {
  background: var(--brand-gradient-soft);
  color: var(--brand-primary);
}

.pager {
  flex-shrink: 0;
  flex-wrap: wrap;
  row-gap: 6px;
  margin-top: 12px;
  padding: 12px 0 4px;
  background: var(--color-surface);
  border-top: 1px solid var(--color-border);
  box-shadow: 0 -6px 14px rgba(15, 23, 42, 0.04);
  justify-content: flex-end;
}

@media (max-width: 768px) {
  .panel-title-row {
    flex-direction: column;
  }
}
</style>
