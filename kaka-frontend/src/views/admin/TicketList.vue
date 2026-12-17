<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h1 class="page-title">{{ $t('售后工单') }}</h1>
        <p class="page-desc">{{ $t('处理客户退款、补发及其他售后诉求') }}</p>
      </div>
    </div>

    <div class="panel">
      <div class="toolbar">
        <el-input v-model="query.ticketNo" :placeholder="$t('工单号')" clearable style="width: 170px" @keyup.enter="onSearch" />
        <el-input v-model="query.orderNo" :placeholder="$t('订单号')" clearable style="width: 180px" @keyup.enter="onSearch" />
        <el-select v-model="query.type" :placeholder="$t('类型')" clearable style="width: 130px" @change="onSearch">
          <el-option :label="$t('退款')" value="REFUND" />
          <el-option :label="$t('补发')" value="REISSUE" />
          <el-option :label="$t('其他')" value="OTHER" />
        </el-select>
        <el-input v-model="query.reason" :placeholder="$t('原因')" clearable style="width: 180px" @keyup.enter="onSearch" />
        <el-select v-model="query.status" :placeholder="$t('状态')" clearable style="width: 130px" @change="onSearch">
          <el-option :label="$t('待处理')" value="PENDING" />
          <el-option :label="$t('处理中')" value="PROCESSING" />
          <el-option :label="$t('已解决')" value="RESOLVED" />
          <el-option :label="$t('已关闭')" value="CLOSED" />
        </el-select>
        <el-button type="primary" @click="onSearch">{{ $t('查询') }}</el-button>
      </div>

      <el-table :data="list" border v-loading="loading">
        <el-table-column prop="ticketNo" :label="$t('工单号')" width="160" />
        <el-table-column prop="orderNo" :label="$t('订单号')" width="180" />
        <el-table-column :label="$t('类型')" width="100">
          <template #default="{ row }">{{ typeText(row.type) }}</template>
        </el-table-column>
        <el-table-column prop="reason" :label="$t('原因')" min-width="180" />
        <el-table-column :label="$t('状态')" width="100">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column :label="$t('提交时间')" width="180" header-align="center" align="center">
          <template #default="{ row }">{{ formatDate(row.createTime) }}</template>
        </el-table-column>
        <el-table-column :label="$t('处理时间')" width="180" header-align="center" align="center">
          <template #default="{ row }">{{ formatDate(row.handleTime) }}</template>
        </el-table-column>
        <el-table-column :label="$t('操作')" width="120" header-align="center" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openReply(row)">{{ $t('回复') }}</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-dialog v-model="visible" :title="$t('工单回复')" width="480px">
        <el-input v-model="reply" type="textarea" :rows="4" :placeholder="$t('处理回复')" />
        <el-checkbox v-model="resolved" style="margin-top: 12px">{{ $t('标记为已解决') }}</el-checkbox>
        <template #footer>
          <el-button @click="visible = false">{{ $t('取消') }}</el-button>
          <el-button type="primary" @click="doReply">{{ $t('提交') }}</el-button>
        </template>
      </el-dialog>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'
import { tr } from '@/i18n'

const list = ref([])
const loading = ref(false)
const visible = ref(false)
const current = ref(null)
const reply = ref('')
const resolved = ref(false)
const query = reactive({ ticketNo: '', orderNo: '', type: '', reason: '', status: '' })

function typeText(t) {
  return { REFUND: tr('退款'), REISSUE: tr('补发'), OTHER: tr('其他') }[t] || t
}
function statusText(s) {
  return { PENDING: tr('待处理'), PROCESSING: tr('处理中'), RESOLVED: tr('已解决'), CLOSED: tr('已关闭') }[s] || s
}
function statusType(s) {
  return { PENDING: 'warning', PROCESSING: 'primary', RESOLVED: 'success', CLOSED: 'info' }[s] || 'info'
}
function formatDate(value) {
  return value ? String(value).replace('T', ' ') : '—'
}

async function load() {
  loading.value = true
  try {
    const res = await request.get('/tickets/admin', { params: query })
    list.value = res.data?.list || []
  } finally {
    loading.value = false
  }
}

function onSearch() {
  load()
}

function openReply(row) {
  current.value = row
  reply.value = row.reply || ''
  resolved.value = false
  visible.value = true
}

async function doReply() {
  await request.post(`/tickets/admin/${current.value.id}/reply`, { reply: reply.value, resolved: resolved.value })
  ElMessage.success(tr('回复成功'))
  visible.value = false
  load()
}

onMounted(load)
</script>

<style scoped>
.toolbar {
  display: flex;
  gap: 12px;
  margin-bottom: 16px;
  flex-wrap: wrap;
  align-items: center;
}
</style>
