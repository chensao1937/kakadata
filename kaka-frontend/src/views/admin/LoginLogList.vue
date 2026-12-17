<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h1 class="page-title">{{ $t('登录日志') }}</h1>
        <p class="page-desc">{{ $t('查询账号登录成功与失败记录，支持按账号、结果、IP 与时间筛选') }}</p>
      </div>
    </div>

    <div class="panel">
      <div class="toolbar">
        <el-input v-model="query.account" :placeholder="$t('登录账号')" clearable style="width: 170px" @keyup.enter="onSearch" />
        <el-select v-model="query.status" :placeholder="$t('登录结果')" clearable style="width: 140px" @change="onSearch">
          <el-option :label="$t('成功')" value="SUCCESS" />
          <el-option :label="$t('失败')" value="FAIL" />
        </el-select>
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
        <el-table-column prop="account" :label="$t('登录账号')" width="150" />
        <el-table-column :label="$t('角色')" width="110">
          <template #default="{ row }">{{ roleText(row.role) }}</template>
        </el-table-column>
        <el-table-column :label="$t('结果')" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 'SUCCESS' ? 'success' : 'danger'" size="small">
              {{ row.status === 'SUCCESS' ? $t('成功') : $t('失败') }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="reason" :label="$t('失败原因')" min-width="150">
          <template #default="{ row }">{{ row.reason || '—' }}</template>
        </el-table-column>
        <el-table-column prop="ip" :label="$t('来源 IP')" width="140" />
        <el-table-column label="User-Agent" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">{{ row.userAgent || '—' }}</template>
        </el-table-column>
        <el-table-column :label="$t('登录时间')" width="180" header-align="center" align="center">
          <template #default="{ row }">{{ formatDate(row.loginTime) }}</template>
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

      <el-dialog v-model="detailVisible" :title="$t('登录日志详情')" width="560px">
        <el-descriptions :column="1" border v-if="current">
          <el-descriptions-item :label="$t('登录账号')">{{ current.account || '—' }}</el-descriptions-item>
          <el-descriptions-item :label="$t('角色')">{{ roleText(current.role) }}</el-descriptions-item>
          <el-descriptions-item :label="$t('结果')">{{ current.status === 'SUCCESS' ? $t('成功') : $t('失败') }}</el-descriptions-item>
          <el-descriptions-item :label="$t('失败原因')">{{ current.reason || '—' }}</el-descriptions-item>
          <el-descriptions-item :label="$t('来源 IP')">{{ current.ip || '—' }}</el-descriptions-item>
          <el-descriptions-item label="User-Agent">{{ current.userAgent || '—' }}</el-descriptions-item>
          <el-descriptions-item :label="$t('登录时间')">{{ formatDate(current.loginTime) }}</el-descriptions-item>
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
  account: '',
  status: '',
  ip: '',
  startTime: '',
  endTime: ''
})

function roleText(role) {
  return { ADMIN: tr('管理员'), MERCHANT: tr('商户'), BUYER: tr('买家') }[role] || role || '—'
}

function formatDate(value) {
  return value ? String(value).replace('T', ' ') : '—'
}

async function load() {
  loading.value = true
  try {
    const res = await request.get('/system/login-logs', { params: query })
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
  query.account = ''
  query.status = ''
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
