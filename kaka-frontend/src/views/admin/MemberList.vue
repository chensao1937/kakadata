<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h1 class="page-title">{{ $t('会员列表') }}</h1>
        <p class="page-desc">{{ $t('查询平台注册会员、订单数量与累计消费') }}</p>
      </div>
      <el-button type="primary" @click="openCreate">{{ $t('新增会员') }}</el-button>
    </div>

    <div class="panel">
      <div class="toolbar">
        <el-input
          v-model="query.keyword"
          :placeholder="$t('账号 / 用户名 / 手机号 / 邮箱')"
          clearable
          style="width: 260px"
          @keyup.enter="search"
        />
        <el-select v-model="query.status" :placeholder="$t('状态')" clearable style="width: 130px">
          <el-option :label="$t('启用')" value="ENABLE" />
          <el-option :label="$t('禁用')" value="DISABLE" />
        </el-select>
        <el-button type="primary" @click="search">{{ $t('查询') }}</el-button>
        <el-button @click="reset">{{ $t('重置') }}</el-button>
      </div>

      <el-table :data="list" border v-loading="loading">
        <el-table-column prop="account" :label="$t('用户账号')" min-width="140" align="center" header-align="center" />
        <el-table-column prop="nickname" :label="$t('用户名')" min-width="140" align="center" header-align="center" />
        <el-table-column prop="phone" :label="$t('手机号')" width="140" align="center" header-align="center" />
        <el-table-column prop="email" :label="$t('邮箱')" min-width="180" align="center" header-align="center" />
        <el-table-column :label="$t('状态')" width="90" align="center" header-align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 'ENABLE' ? 'success' : 'info'">
              {{ row.status === 'ENABLE' ? $t('启用') : $t('禁用') }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="orderCount" :label="$t('订单数')" width="90" align="center" header-align="center" />
        <el-table-column :label="$t('累计消费')" width="120" align="center" header-align="center">
          <template #default="{ row }">¥{{ row.totalSpend }}</template>
        </el-table-column>
        <el-table-column prop="lastOrderTime" :label="$t('最近下单')" width="170" align="center" header-align="center" />
        <el-table-column prop="createTime" :label="$t('注册时间')" width="170" align="center" header-align="center" />
        <el-table-column :label="$t('操作')" width="110" fixed="right" align="center" header-align="center">
          <template #default="{ row }">
            <el-button
              link
              :type="row.status === 'ENABLE' ? 'danger' : 'success'"
              @click="toggleStatus(row)"
            >
              {{ row.status === 'ENABLE' ? $t('禁用') : $t('开启') }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination">
        <el-pagination
          background
          layout="total, sizes, prev, pager, next"
          :total="total"
          v-model:current-page="query.page"
          v-model:page-size="query.size"
          :page-sizes="[10, 20, 50]"
          @current-change="load"
          @size-change="load"
        />
      </div>
    </div>

    <el-dialog v-model="createVisible" :title="$t('新增会员')" width="480px">
      <el-form :model="createForm" :rules="createRules" ref="createFormRef" label-position="top">
        <el-form-item :label="$t('登录账号')" prop="account">
          <el-input v-model="createForm.account" :placeholder="$t('请输入登录账号')" autocomplete="off" />
        </el-form-item>
        <el-form-item :label="$t('登录密码')" prop="password">
          <el-input v-model="createForm.password" type="password" show-password :placeholder="$t('至少 6 位')" autocomplete="new-password" />
        </el-form-item>
        <el-form-item :label="$t('用户昵称')">
          <el-input v-model="createForm.nickname" :placeholder="$t('选填')" />
        </el-form-item>
        <el-form-item :label="$t('手机号')" prop="phone">
          <el-input v-model="createForm.phone" :placeholder="$t('选填')" />
        </el-form-item>
        <el-form-item :label="$t('邮箱')" prop="email">
          <el-input v-model="createForm.email" :placeholder="$t('选填')" />
        </el-form-item>
        <el-form-item :label="$t('状态')">
          <el-radio-group v-model="createForm.status">
            <el-radio-button value="ENABLE">{{ $t('启用') }}</el-radio-button>
            <el-radio-button value="DISABLE">{{ $t('禁用') }}</el-radio-button>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">{{ $t('取消') }}</el-button>
        <el-button type="primary" :loading="creating" @click="submitCreate">{{ $t('确认新增') }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/utils/request'
import { tr } from '@/i18n'

const list = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ page: 1, size: 20, keyword: '', status: '' })
const createVisible = ref(false)
const creating = ref(false)
const createFormRef = ref()
const createForm = reactive({
  account: '',
  password: '',
  nickname: '',
  phone: '',
  email: '',
  status: 'ENABLE'
})
const createRules = {
  account: [{ required: true, message: tr('请输入登录账号'), trigger: 'blur' }],
  password: [{ required: true, min: 6, message: tr('密码至少 6 位'), trigger: 'blur' }]
}

async function load() {
  loading.value = true
  try {
    const res = await request.get('/members/admin/list', { params: { ...query } })
    list.value = res.data?.list || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

function search() {
  query.page = 1
  load()
}

function reset() {
  query.keyword = ''
  query.status = ''
  search()
}

async function toggleStatus(row) {
  const next = row.status === 'ENABLE' ? 'DISABLE' : 'ENABLE'
  const action = next === 'DISABLE' ? '禁用' : '开启'
  try {
    await ElMessageBox.confirm(
      tr('确认{action}会员「{account}」吗？', { action: tr(action), account: row.account }),
      tr('操作确认'),
      { type: 'warning' }
    )
  } catch {
    return
  }
  try {
    await request.post(`/members/admin/${row.id}/status`, { status: next })
    ElMessage.success(tr('已{action}会员', { action: tr(action) }))
    await load()
  } catch {
    // 请求拦截器已展示错误提示
  }
}

function openCreate() {
  createForm.account = ''
  createForm.password = ''
  createForm.nickname = ''
  createForm.phone = ''
  createForm.email = ''
  createForm.status = 'ENABLE'
  createVisible.value = true
}

async function submitCreate() {
  const valid = await createFormRef.value?.validate().catch(() => false)
  if (!valid) return
  creating.value = true
  try {
    await request.post('/members/admin/create', { ...createForm })
    ElMessage.success(tr('会员已创建'))
    createVisible.value = false
    await load()
  } finally {
    creating.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
  flex-wrap: wrap;
}

.pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
