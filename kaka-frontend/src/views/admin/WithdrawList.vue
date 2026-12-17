<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h1 class="page-title">{{ $t('提现审核') }}</h1>
        <p class="page-desc">{{ $t('审核商户提现申请与打款状态') }}</p>
      </div>
    </div>

    <div class="panel">
      <div class="toolbar">
        <el-select v-model="status" :placeholder="$t('状态')" clearable style="width: 150px" @change="load">
          <el-option :label="$t('待审核')" value="PENDING" />
          <el-option :label="$t('已通过')" value="APPROVED" />
          <el-option :label="$t('已驳回')" value="REJECTED" />
          <el-option :label="$t('已打款')" value="PAID" />
        </el-select>
      </div>
      <el-table :data="list" border v-loading="loading">
        <el-table-column prop="userAccount" :label="$t('用户账号')" min-width="140" />
        <el-table-column prop="userNickname" :label="$t('用户名')" min-width="140" />
        <el-table-column :label="$t('金额')" width="110">
          <template #default="{ row }">¥{{ row.amount }}</template>
        </el-table-column>
        <el-table-column :label="$t('状态')" width="100">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="accountInfo" :label="$t('收款账户')" min-width="180" />
        <el-table-column prop="applyTime" :label="$t('申请时间')" width="170" />
        <el-table-column prop="tradeNo" :label="$t('交易号')" width="150" />
        <el-table-column :label="$t('操作')" width="200" header-align="center" align="center">
          <template #default="{ row }">
            <template v-if="row.status === 'PENDING'">
              <el-button link type="success" @click="audit(row, true, false)">{{ $t('通过') }}</el-button>
              <el-button link type="warning" @click="audit(row, true, true)">{{ $t('通过并打款') }}</el-button>
              <el-button link type="danger" @click="audit(row, false, false)">{{ $t('驳回') }}</el-button>
            </template>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/utils/request'
import { tr } from '@/i18n'

const list = ref([])
const loading = ref(false)
const status = ref('')

function statusText(s) {
  return { PENDING: tr('待审核'), APPROVED: tr('已通过'), REJECTED: tr('已驳回'), PAID: tr('已打款') }[s] || s
}
function statusType(s) {
  return { PENDING: 'warning', APPROVED: 'primary', REJECTED: 'danger', PAID: 'success' }[s] || 'info'
}

async function load() {
  loading.value = true
  try {
    const res = await request.get('/settle/withdraws/admin', { params: { status: status.value } })
    list.value = res.data?.list || []
  } finally {
    loading.value = false
  }
}

async function audit(row, approve, paid) {
  await ElMessageBox.confirm(approve ? tr('确认审核通过该提现申请？') : tr('确认驳回该提现申请？'), tr('提现审核'), { type: 'warning' })
  await request.post(`/settle/withdraws/admin/${row.id}/audit`, { approve, paid })
  ElMessage.success(tr('审核完成'))
  load()
}

onMounted(load)
</script>

<style scoped>
.toolbar { margin-bottom: 16px; }
</style>
