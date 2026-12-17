<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h1 class="page-title">{{ $t('操作日志') }}</h1>
        <p class="page-desc">{{ $t('查询管理端操作审计记录，支持按操作人、动作、IP 与时间筛选') }}</p>
      </div>
    </div>

    <div class="panel">
      <div class="toolbar">
        <el-input v-model="query.userId" :placeholder="$t('操作人 ID')" clearable style="width: 150px" @keyup.enter="onSearch" />
        <el-input v-model="query.action" :placeholder="$t('操作动作')" clearable style="width: 160px" @keyup.enter="onSearch" />
        <el-input v-model="query.ip" :placeholder="$t('来源 IP')" clearable style="width: 160px" @keyup.enter="onSearch" />
        <el-date-picker
          v-model="timeRange"
          type="datetimerange"
          :range-separator="$t('至')"
          :start-placeholder="$t('开始时间')"
          :end-placeholder="$t('结束时间')"
          value-format="YYYY-MM-DD HH:mm:ss"
          style="width: 360px"
          @change="onTimeChange"
        />
        <el-button type="primary" @click="onSearch">{{ $t('查询') }}</el-button>
        <el-button @click="onReset">{{ $t('重置') }}</el-button>
      </div>

      <el-table :data="list" border v-loading="loading">
        <el-table-column prop="userId" :label="$t('操作人 ID')" width="110" />
        <el-table-column prop="action" :label="$t('动作')" width="150">
          <template #default="{ row }"><el-tag size="small" type="info">{{ actionText(row.action) }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="target" :label="$t('目标')" width="150" />
        <el-table-column prop="detail" :label="$t('详情')" min-width="220" show-overflow-tooltip />
        <el-table-column prop="ip" :label="$t('来源 IP')" width="140" />
        <el-table-column :label="$t('操作时间')" width="180" header-align="center" align="center">
          <template #default="{ row }">{{ formatDate(row.createTime) }}</template>
        </el-table-column>
        <el-table-column :label="$t('操作')" width="90" header-align="center" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="view(row)">{{ $t('详情') }}</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination class="pager" layout="total, sizes, prev, pager, next, jumper" :total="total"
        :page-sizes="[10, 20, 50, 100]" :page-size="query.size"
        :current-page="query.page" @current-change="onPage" @size-change="onSizeChange" />

      <el-dialog v-model="detailVisible" :title="$t('操作日志详情')" width="520px">
        <el-descriptions :column="1" border v-if="current">
          <el-descriptions-item :label="$t('操作人 ID')">{{ current.userId || '—' }}</el-descriptions-item>
          <el-descriptions-item :label="$t('动作')">{{ actionText(current.action) }}</el-descriptions-item>
          <el-descriptions-item :label="$t('目标')">{{ current.target || '—' }}</el-descriptions-item>
          <el-descriptions-item :label="$t('详情')">{{ current.detail || '—' }}</el-descriptions-item>
          <el-descriptions-item :label="$t('来源 IP')">{{ current.ip || '—' }}</el-descriptions-item>
          <el-descriptions-item :label="$t('操作时间')">{{ formatDate(current.createTime) }}</el-descriptions-item>
        </el-descriptions>
      </el-dialog>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import request from '@/utils/request'
import { tr } from '@/i18n'

const list = ref([])
const total = ref(0)
const loading = ref(false)
const timeRange = ref([])
const detailVisible = ref(false)
const current = ref(null)
const query = reactive({
  page: 1,
  size: 10,
  userId: '',
  action: '',
  ip: '',
  startTime: '',
  endTime: ''
})

const actionNames = {
  LOGIN: tr('登录'),
  LOGOUT: tr('登出'),
  LOG_QUERY: tr('日志查询'),
  PII_QUERY: tr('个人信息查询'),
  PASSWORD_CHANGE: tr('修改密码'),
  ORDER_CONFIRM: tr('订单确认'),
  ORDER_SHIP: tr('订单发货'),
  REFUND_AUDIT: tr('退款审核')
}

function actionText(action) {
  return actionNames[action] || action || '—'
}

function formatDate(value) {
  return value ? String(value).replace('T', ' ') : '—'
}

async function load() {
  loading.value = true
  try {
    const res = await request.get('/system/logs', { params: query })
    list.value = res.data?.list || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

function onSearch() {
  query.page = 1
  load()
}

function onReset() {
  query.page = 1
  query.userId = ''
  query.action = ''
  query.ip = ''
  query.startTime = ''
  query.endTime = ''
  timeRange.value = []
  load()
}

function onTimeChange(value) {
  query.startTime = value?.[0] || ''
  query.endTime = value?.[1] || ''
  onSearch()
}

function onPage(page) {
  query.page = page
  load()
}

function onSizeChange(size) {
  query.size = size
  query.page = 1
  load()
}

function view(row) {
  current.value = row
  detailVisible.value = true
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

.pager {
  margin-top: 16px;
  justify-content: flex-end;
}
</style>
