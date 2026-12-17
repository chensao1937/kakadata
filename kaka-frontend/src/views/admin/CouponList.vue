<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h1 class="page-title">{{ $t('优惠码') }}</h1>
        <p class="page-desc">{{ $t('创建与管理营销优惠码') }}</p>
      </div>
    </div>

    <div class="panel">
      <div class="toolbar">
        <el-button type="success" @click="openCreate">{{ $t('新增优惠码') }}</el-button>
      </div>
      <el-table :data="list" border v-loading="loading">
        <el-table-column prop="code" :label="$t('优惠码')" width="140" />
        <el-table-column prop="name" :label="$t('名称')" min-width="140" />
        <el-table-column :label="$t('类型')" width="100">
          <template #default="{ row }">{{ row.type === 'AMOUNT_OFF' ? $t('满减') : $t('折扣') }}</template>
        </el-table-column>
        <el-table-column prop="value" :label="$t('面值/比例')" width="100" />
        <el-table-column prop="minAmount" :label="$t('最低消费')" width="100" />
        <el-table-column prop="usedCount" :label="$t('已用/总量')" width="100">
          <template #default="{ row }">{{ row.usedCount }}/{{ row.totalCount }}</template>
        </el-table-column>
        <el-table-column :label="$t('状态')" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 'ENABLE' ? 'success' : 'info'">
              {{ row.status === 'ENABLE' ? $t('启用') : $t('禁用') }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column :label="$t('操作')" width="160" header-align="center" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">{{ $t('编辑') }}</el-button>
            <el-button link type="danger" @click="remove(row)">{{ $t('删除') }}</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-dialog v-model="visible" :title="form.id ? $t('编辑优惠码') : $t('新增优惠码')" width="800px">
        <el-form :model="form" label-position="top">
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item :label="$t('优惠码')" required><el-input v-model="form.code" /></el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item :label="$t('名称')"><el-input v-model="form.name" /></el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item :label="$t('类型')">
                <el-radio-group v-model="form.type">
                  <el-radio value="AMOUNT_OFF">{{ $t('满减') }}</el-radio>
                  <el-radio value="PERCENT_OFF">{{ $t('折扣') }}</el-radio>
                </el-radio-group>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item :label="$t('面值 / 折扣比例')">
                <el-input-number v-model="form.value" :min="0" :precision="2" style="width: 100%" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item :label="$t('最低消费')"><el-input-number v-model="form.minAmount" :min="0" :precision="2" style="width: 100%" /></el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item :label="$t('发放总量')"><el-input-number v-model="form.totalCount" :min="0" style="width: 100%" /></el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item :label="$t('有效期开始')">
                <el-date-picker
                  v-model="form.validStart"
                  type="date"
                  value-format="YYYY-MM-DD"
                  format="YYYY-MM-DD"
                  :placeholder="$t('选择开始日期')"
                  style="width: 100%"
                />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item :label="$t('有效期结束')">
                <el-date-picker
                  v-model="form.validEnd"
                  type="date"
                  value-format="YYYY-MM-DD"
                  format="YYYY-MM-DD"
                  :placeholder="$t('选择结束日期')"
                  style="width: 100%"
                />
              </el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item :label="$t('状态')">
                <el-radio-group v-model="form.status">
                  <el-radio value="ENABLE">{{ $t('启用') }}</el-radio>
                  <el-radio value="DISABLE">{{ $t('禁用') }}</el-radio>
                </el-radio-group>
              </el-form-item>
            </el-col>
          </el-row>
        </el-form>
        <template #footer>
          <el-button @click="visible = false">{{ $t('取消') }}</el-button>
          <el-button type="primary" @click="save">{{ $t('保存') }}</el-button>
        </template>
      </el-dialog>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/utils/request'
import { tr } from '@/i18n'

const list = ref([])
const loading = ref(false)
const visible = ref(false)
const form = reactive({ id: null, code: '', name: '', type: 'AMOUNT_OFF', value: 0, minAmount: 0, validStart: '', validEnd: '', totalCount: 0, status: 'ENABLE', scope: 'ALL' })

function toDateOnly(value) {
  return value ? String(value).slice(0, 10) : ''
}

function toDateTime(value, endOfDay) {
  if (!value) return null
  const day = String(value).slice(0, 10)
  return endOfDay ? `${day} 23:59:59` : `${day} 00:00:00`
}

async function load() {
  loading.value = true
  try {
    const res = await request.get('/marketing/coupons')
    list.value = res.data?.list || []
  } finally {
    loading.value = false
  }
}

function openCreate() {
  Object.assign(form, { id: null, code: '', name: '', type: 'AMOUNT_OFF', value: 0, minAmount: 0, validStart: '', validEnd: '', totalCount: 0, status: 'ENABLE', scope: 'ALL' })
  visible.value = true
}
function openEdit(row) {
  Object.assign(form, row, {
    validStart: toDateOnly(row.validStart),
    validEnd: toDateOnly(row.validEnd)
  })
  visible.value = true
}

async function save() {
  const payload = {
    ...form,
    validStart: toDateTime(form.validStart, false),
    validEnd: toDateTime(form.validEnd, true)
  }
  if (form.id) await request.put('/marketing/coupons', payload)
  else await request.post('/marketing/coupons', payload)
  ElMessage.success(tr('保存成功'))
  visible.value = false
  load()
}

async function remove(row) {
  await ElMessageBox.confirm(tr('确认删除该优惠码？'), tr('提示'), { type: 'warning' })
  await request.delete(`/marketing/coupons/${row.id}`)
  ElMessage.success(tr('已删除'))
  load()
}

onMounted(load)
</script>

<style scoped>
.toolbar { margin-bottom: 16px; }
</style>
