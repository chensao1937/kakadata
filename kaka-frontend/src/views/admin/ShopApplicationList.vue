<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h1 class="page-title">{{ $t('店铺管理') }}</h1>
        <p class="page-desc">{{ $t('管理店铺申请与店铺信息，支持后台直接新增店铺') }}</p>
      </div>
      <el-button type="primary" @click="openCreate">{{ $t('新增店铺') }}</el-button>
    </div>

    <div class="panel">
      <div class="toolbar">
        <el-input
          v-model="query.keyword"
          :placeholder="$t('账号 / 昵称 / 邮箱 / 店铺名称')"
          clearable
          style="width: 260px"
          @keyup.enter="search"
        />
        <el-select v-model="query.status" :placeholder="$t('状态')" clearable style="width: 130px">
          <el-option :label="$t('待审核')" value="PENDING" />
          <el-option :label="$t('已通过')" value="APPROVED" />
          <el-option :label="$t('已拒绝')" value="REJECTED" />
          <el-option :label="$t('已关闭')" value="CLOSED" />
        </el-select>
        <el-button type="primary" @click="search">{{ $t('查询') }}</el-button>
        <el-button @click="reset">{{ $t('重置') }}</el-button>
      </div>

      <el-table :data="list" border v-loading="loading">
        <el-table-column prop="userAccount" :label="$t('用户账号')" min-width="140" />
        <el-table-column prop="shopName" :label="$t('店铺名称')" min-width="150" />
        <el-table-column prop="contactName" :label="$t('联系人')" width="110" />
        <el-table-column prop="contactPhone" :label="$t('联系电话')" width="130" />
        <el-table-column prop="businessScope" :label="$t('经营范围')" min-width="160" show-overflow-tooltip />
        <el-table-column :label="$t('状态')" width="100">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column :label="$t('微信收款码')" width="100">
          <template #default="{ row }">
            <el-image
              v-if="row.wechatQr"
              :src="row.wechatQr"
              style="width: 56px; height: 56px"
              fit="contain"
              :preview-src-list="[row.wechatQr]"
            />
            <span v-else class="handled">—</span>
          </template>
        </el-table-column>
        <el-table-column :label="$t('支付宝收款码')" width="100">
          <template #default="{ row }">
            <el-image
              v-if="row.alipayQr"
              :src="row.alipayQr"
              style="width: 56px; height: 56px"
              fit="contain"
              :preview-src-list="[row.alipayQr]"
            />
            <span v-else class="handled">—</span>
          </template>
        </el-table-column>
        <el-table-column prop="rejectReason" :label="$t('状态原因')" min-width="160" show-overflow-tooltip />
        <el-table-column prop="createTime" :label="$t('申请时间')" width="170" align="center" />
        <el-table-column prop="auditTime" :label="$t('审核时间')" width="170" align="center" />
        <el-table-column :label="$t('操作')" width="200" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">{{ $t('详情') }}</el-button>
            <template v-if="row.status === 'PENDING'">
              <el-button link type="primary" @click="approve(row)">{{ $t('通过') }}</el-button>
              <el-button link type="danger" @click="openReject(row)">{{ $t('拒绝') }}</el-button>
            </template>
            <el-button
              v-else-if="row.status === 'APPROVED'"
              link
              type="danger"
              @click="openStatus(row, 'CLOSE')"
            >{{ $t('关闭') }}</el-button>
            <el-button
              v-else-if="row.status === 'CLOSED'"
              link
              type="success"
              @click="openStatus(row, 'OPEN')"
            >{{ $t('开启') }}</el-button>
            <span v-else-if="row.status === 'REJECTED'" class="handled">{{ $t('已拒绝') }}</span>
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

    <el-dialog v-model="rejectVisible" :title="$t('拒绝开铺申请')" width="440px">
      <p class="reject-target">{{ current?.userAccount }} · {{ current?.shopName }}</p>
      <el-input
        v-model="rejectReason"
        type="textarea"
        :rows="4"
        maxlength="500"
        :placeholder="$t('请填写拒绝原因，用户将在个人中心看到')"
      />
      <template #footer>
        <el-button @click="rejectVisible = false">{{ $t('取消') }}</el-button>
        <el-button type="danger" :loading="auditing" @click="submitReject">{{ $t('确认拒绝') }}</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="statusVisible" :title="statusAction === 'OPEN' ? $t('开启店铺') : $t('关闭店铺')" width="440px">
      <p class="reject-target">{{ current?.userAccount }} · {{ current?.shopName }}</p>
      <el-input
        v-model="statusReason"
        type="textarea"
        :rows="4"
        maxlength="500"
        :placeholder="statusAction === 'OPEN' ? $t('请填写开启原因，用于审计记录') : $t('请填写关闭原因，用于审计记录')"
      />
      <template #footer>
        <el-button @click="statusVisible = false">{{ $t('取消') }}</el-button>
        <el-button
          :type="statusAction === 'OPEN' ? 'primary' : 'danger'"
          :loading="statusSaving"
          @click="submitStatus"
        >{{ statusAction === 'OPEN' ? $t('确认开启') : $t('确认关闭') }}</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="detailVisible" :title="$t('开铺申请详情')" width="640px">
      <el-descriptions v-if="detailRow" :column="2" border>
        <el-descriptions-item :label="$t('用户账号')">{{ detailRow.userAccount || '—' }}</el-descriptions-item>
        <el-descriptions-item :label="$t('用户昵称')">{{ detailRow.userNickname || '—' }}</el-descriptions-item>
        <el-descriptions-item :label="$t('用户邮箱')">{{ detailRow.userEmail || '—' }}</el-descriptions-item>
        <el-descriptions-item :label="$t('店铺名称')">{{ detailRow.shopName || '—' }}</el-descriptions-item>
        <el-descriptions-item :label="$t('联系人')">{{ detailRow.contactName || '—' }}</el-descriptions-item>
        <el-descriptions-item :label="$t('联系电话')">{{ detailRow.contactPhone || '—' }}</el-descriptions-item>
        <el-descriptions-item :label="$t('经营范围')" :span="2">{{ detailRow.businessScope || '—' }}</el-descriptions-item>
        <el-descriptions-item :label="$t('补充说明')" :span="2">{{ detailRow.remark || '—' }}</el-descriptions-item>
        <el-descriptions-item :label="$t('微信收款码')">
          <el-image
            v-if="detailRow.wechatQr"
            :src="detailRow.wechatQr"
            style="width: 96px; height: 96px"
            fit="contain"
            :preview-src-list="[detailRow.wechatQr]"
          />
          <span v-else>—</span>
        </el-descriptions-item>
        <el-descriptions-item :label="$t('支付宝收款码')">
          <el-image
            v-if="detailRow.alipayQr"
            :src="detailRow.alipayQr"
            style="width: 96px; height: 96px"
            fit="contain"
            :preview-src-list="[detailRow.alipayQr]"
          />
          <span v-else>—</span>
        </el-descriptions-item>
        <el-descriptions-item :label="$t('申请状态')">
          <el-tag :type="statusType(detailRow.status)" size="small">{{ statusText(detailRow.status) }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item :label="detailRow.status === 'CLOSED' ? $t('关闭原因') : $t('状态原因')">
          {{ detailRow.rejectReason || '—' }}
        </el-descriptions-item>
        <el-descriptions-item :label="$t('申请时间')">{{ detailRow.createTime || '—' }}</el-descriptions-item>
        <el-descriptions-item :label="$t('审核时间')">{{ detailRow.auditTime || '—' }}</el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button @click="detailVisible = false">{{ $t('关闭') }}</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="createVisible" :title="$t('新增店铺')" width="640px">
      <el-form :model="createForm" :rules="createRules" ref="createFormRef" label-position="top">
        <el-form-item :label="$t('关联会员账号')" prop="account">
          <el-input v-model="createForm.account" :placeholder="$t('请输入已注册会员账号')" />
        </el-form-item>
        <el-form-item :label="$t('店铺名称')" prop="shopName">
          <el-input v-model="createForm.shopName" :placeholder="$t('请输入店铺名称')" />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :xs="24" :sm="12">
            <el-form-item :label="$t('联系人')" prop="contactName">
              <el-input v-model="createForm.contactName" :placeholder="$t('请输入联系人')" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item :label="$t('联系电话')" prop="contactPhone">
              <el-input v-model="createForm.contactPhone" :placeholder="$t('请输入联系电话')" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item :label="$t('经营范围')" prop="businessScope">
          <el-input v-model="createForm.businessScope" :placeholder="$t('例如：虚拟商品、充值卡密')" />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :xs="24" :sm="12">
            <el-form-item :label="$t('真实姓名')" prop="realName">
              <el-input v-model="createForm.realName" :placeholder="$t('请输入真实姓名')" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item :label="$t('身份证号')" prop="idCard">
              <el-input v-model="createForm.idCard" maxlength="18" :placeholder="$t('请输入身份证号')" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :xs="24" :sm="12">
            <el-form-item :label="$t('微信收款码')">
              <el-upload :show-file-list="false" :before-upload="file => uploadCreateQr(file, 'wechatQr')" accept=".jpg,.jpeg,.png,.gif,.webp">
                <el-button size="small">{{ createForm.wechatQr ? $t('重新上传') : $t('上传微信收款码') }}</el-button>
              </el-upload>
              <div v-if="createForm.wechatQr" class="qr-tip">{{ $t('已上传微信收款码') }}</div>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item :label="$t('支付宝收款码')">
              <el-upload :show-file-list="false" :before-upload="file => uploadCreateQr(file, 'alipayQr')" accept=".jpg,.jpeg,.png,.gif,.webp">
                <el-button size="small">{{ createForm.alipayQr ? $t('重新上传') : $t('上传支付宝收款码') }}</el-button>
              </el-upload>
              <div v-if="createForm.alipayQr" class="qr-tip">{{ $t('已上传支付宝收款码') }}</div>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item :label="$t('补充说明')">
          <el-input v-model="createForm.remark" type="textarea" :rows="3" :placeholder="$t('选填')" />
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
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/utils/request'
import { tr } from '@/i18n'

const list = ref([])
const total = ref(0)
const loading = ref(false)
const auditing = ref(false)
const query = reactive({ page: 1, size: 20, status: '', keyword: '' })
const rejectVisible = ref(false)
const rejectReason = ref('')
const statusVisible = ref(false)
const statusReason = ref('')
const statusAction = ref('CLOSE')
const statusSaving = ref(false)
const current = ref(null)
const detailVisible = ref(false)
const detailRow = ref(null)
const createVisible = ref(false)
const creating = ref(false)
const createFormRef = ref()
const createForm = reactive({
  account: '',
  shopName: '',
  contactName: '',
  contactPhone: '',
  businessScope: '',
  realName: '',
  idCard: '',
  remark: '',
  wechatQr: '',
  alipayQr: ''
})
const createRules = {
  account: [{ required: true, message: tr('请输入关联会员账号'), trigger: 'blur' }],
  shopName: [{ required: true, message: tr('请输入店铺名称'), trigger: 'blur' }],
  contactName: [{ required: true, message: tr('请输入联系人'), trigger: 'blur' }],
  contactPhone: [{ required: true, message: tr('请输入联系电话'), trigger: 'blur' }],
  businessScope: [{ required: true, message: tr('请输入经营范围'), trigger: 'blur' }],
  realName: [{ required: true, message: tr('请输入真实姓名'), trigger: 'blur' }],
  idCard: [{ required: true, message: tr('请输入身份证号'), trigger: 'blur' }]
}

const statusTypeMap = { PENDING: 'warning', APPROVED: 'success', REJECTED: 'danger', CLOSED: 'info' }

function statusText(status) {
  return { PENDING: tr('待审核'), APPROVED: tr('已通过'), REJECTED: tr('已拒绝'), CLOSED: tr('已关闭') }[status] || status || '—'
}

function statusType(status) {
  return statusTypeMap[status] || 'info'
}

async function load() {
  loading.value = true
  try {
    const res = await request.get('/shops/applications/admin', { params: { ...query } })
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

async function approve(row) {
  try {
    await ElMessageBox.confirm(
      tr('通过后「{shopName}」将自动升级为商户，是否继续？', { shopName: row.shopName }),
      tr('审核确认'),
      { type: 'warning' }
    )
  } catch {
    return
  }
  await submitAudit(row, true, '')
}

function openDetail(row) {
  detailRow.value = row
  detailVisible.value = true
}

function openReject(row) {
  current.value = row
  rejectReason.value = ''
  rejectVisible.value = true
}

async function submitReject() {
  if (!rejectReason.value.trim()) {
    ElMessage.warning(tr('请填写拒绝原因'))
    return
  }
  await submitAudit(current.value, false, rejectReason.value.trim())
  rejectVisible.value = false
}

function openStatus(row, action) {
  current.value = row
  statusAction.value = action
  statusReason.value = ''
  statusVisible.value = true
}

async function submitStatus() {
  const reason = statusReason.value.trim()
  if (!reason) {
    ElMessage.warning(tr('请填写操作原因'))
    return
  }
  statusSaving.value = true
  try {
    await request.post(`/shops/applications/admin/${current.value.id}/status`, {
      enabled: statusAction.value === 'OPEN',
      reason
    })
    ElMessage.success(statusAction.value === 'OPEN' ? tr('店铺已开启') : tr('店铺已关闭'))
    statusVisible.value = false
    await load()
  } catch {
    // 请求拦截器已展示错误提示
  } finally {
    statusSaving.value = false
  }
}

async function submitAudit(row, approve, rejectReason) {
  auditing.value = true
  try {
    await request.post(`/shops/applications/admin/${row.id}/audit`, {
      approve,
      rejectReason
    })
    ElMessage.success(approve ? tr('已通过开铺申请') : tr('已拒绝开铺申请'))
    await load()
  } finally {
    auditing.value = false
  }
}

function openCreate() {
  Object.assign(createForm, {
    account: '',
    shopName: '',
    contactName: '',
    contactPhone: '',
    businessScope: '',
    realName: '',
    idCard: '',
    remark: '',
    wechatQr: '',
    alipayQr: ''
  })
  createVisible.value = true
}

async function uploadCreateQr(file, field) {
  const formData = new FormData()
  formData.append('file', file)
  try {
    const res = await request.post('/files/upload', formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
    createForm[field] = res.data?.url || ''
    ElMessage.success(tr('收款码已上传'))
  } catch {
    // 错误由请求拦截器统一提示
  }
  return false
}

async function submitCreate() {
  const valid = await createFormRef.value?.validate().catch(() => false)
  if (!valid) return
  creating.value = true
  try {
    await request.post('/shops/applications/admin/create', { ...createForm })
    ElMessage.success(tr('店铺已新增并开通'))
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

.handled {
  color: var(--color-text-muted);
  font-size: 12px;
}

.reject-target {
  margin: 0 0 12px;
  color: var(--color-text-secondary);
  font-size: 13px;
}

.qr-tip {
  margin-top: 6px;
  font-size: 12px;
  color: var(--color-text-muted);
}
</style>
