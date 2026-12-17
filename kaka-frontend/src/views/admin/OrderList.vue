<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h1 class="page-title">{{ $t('订单管理') }}</h1>
        <p class="page-desc">{{ $t('查看订单状态，按条件筛选，处理发货与退款审核') }}</p>
      </div>
    </div>

    <div class="panel">
      <div class="toolbar">
        <el-input v-model="query.orderNo" :placeholder="$t('订单号')" clearable style="width: 190px" @keyup.enter="onSearch" />
        <el-input v-model="query.productName" :placeholder="$t('商品名称')" clearable style="width: 170px" @keyup.enter="onSearch" />
        <el-select v-model="query.payChannel" :placeholder="$t('支付渠道')" clearable style="width: 150px" @change="onSearch">
          <el-option v-for="c in channels" :key="c.code" :label="c.name || c.code" :value="c.code" />
        </el-select>
        <el-select v-model="query.status" :placeholder="$t('订单状态')" clearable style="width: 150px" @change="onSearch">
          <el-option :label="$t('待支付')" value="PENDING_PAY" />
          <el-option :label="$t('待卖家支付确认')" value="WAIT_SELLER_CONFIRM" />
          <el-option :label="$t('已支付')" value="TO_SHIP" />
          <el-option :label="$t('已发货')" value="SHIPPED" />
          <el-option :label="$t('已完成')" value="COMPLETED" />
          <el-option :label="$t('退款中')" value="REFUNDING" />
          <el-option :label="$t('已退款')" value="REFUNDED" />
          <el-option :label="$t('已关闭')" value="CLOSED" />
          <el-option :label="$t('异常')" value="ABNORMAL" />
        </el-select>
        <!-- 时间范围查询条件暂时隐藏；接口仍支持 startTime / endTime -->
        <el-button type="primary" @click="onSearch">{{ $t('查询') }}</el-button>
        <el-button @click="onReset">{{ $t('重置') }}</el-button>
      </div>

      <el-table :data="list" border v-loading="loading">
        <el-table-column prop="orderNo" :label="$t('订单号')" width="180" />
        <el-table-column prop="productName" :label="$t('商品')" min-width="150" />
        <el-table-column prop="quantity" :label="$t('数量')" width="70" />
        <el-table-column :label="$t('金额')" width="90">
          <template #default="{ row }">¥{{ row.payAmount }}</template>
        </el-table-column>
        <el-table-column :label="$t('支付码')" width="100">
          <template #default="{ row }">{{ row.paymentCode || '—' }}</template>
        </el-table-column>
        <el-table-column :label="$t('状态')" width="150">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column :label="$t('渠道')" width="130">
          <template #default="{ row }">{{ channelText(row.payChannel) }}</template>
        </el-table-column>
        <el-table-column :label="$t('下单时间')" width="180" header-align="center" align="center">
          <template #default="{ row }">{{ formatDate(row.createTime) }}</template>
        </el-table-column>
        <el-table-column :label="$t('操作')" width="300" fixed="right" header-align="center" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="view(row)">{{ $t('详情') }}</el-button>
            <el-button v-if="row.deliveredContent" link type="primary" @click="resendMail(row)">{{ $t('邮件') }}</el-button>
            <el-button v-if="row.status === 'WAIT_SELLER_CONFIRM'" link type="success" @click="confirmPaid(row)">{{ $t('已支付') }}</el-button>
            <el-button v-if="row.status === 'TO_SHIP'" link type="success" @click="openShip(row)">{{ $t('发货') }}</el-button>
            <template v-if="auth.isAdmin && row.status === 'REFUNDING'">
              <el-button link type="success" @click="auditRefund(row, true)">{{ $t('退款通过') }}</el-button>
              <el-button link type="danger" @click="auditRefund(row, false)">{{ $t('驳回') }}</el-button>
            </template>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination class="pager" layout="total, sizes, prev, pager, next, jumper" :total="total"
        :page-sizes="[10, 20, 50, 100]" :page-size="query.size"
        :current-page="query.page" @current-change="onPage" @size-change="onSizeChange" />

      <el-dialog v-model="detailVisible" :title="$t('订单详情')" width="520px">
        <el-descriptions :column="1" border v-if="current">
          <el-descriptions-item :label="$t('订单号')">{{ current.orderNo }}</el-descriptions-item>
          <el-descriptions-item :label="$t('商品')">{{ current.productName }}</el-descriptions-item>
          <el-descriptions-item :label="$t('数量')">{{ current.quantity }}</el-descriptions-item>
          <el-descriptions-item :label="$t('金额')">¥{{ current.payAmount }}</el-descriptions-item>
          <el-descriptions-item :label="$t('支付码')">{{ current.paymentCode || '—' }}</el-descriptions-item>
          <el-descriptions-item :label="$t('状态')">{{ statusText(current.status) }}</el-descriptions-item>
          <el-descriptions-item :label="$t('渠道')">{{ channelText(current.payChannel) }}</el-descriptions-item>
          <el-descriptions-item :label="$t('联系方式')">{{ current.guestContact || '—' }}</el-descriptions-item>
          <el-descriptions-item :label="$t('发货内容')" v-if="current.deliveredContent">
            <pre class="content">{{ current.deliveredContent }}</pre>
          </el-descriptions-item>
        </el-descriptions>
      </el-dialog>

      <el-dialog v-model="shipVisible" :title="$t('人工发货')" width="480px">
        <el-input v-model="shipContent" type="textarea" :rows="5" :placeholder="$t('填写卡密 / 充值账号 / 交付说明')" />
        <template #footer>
          <el-button @click="shipVisible = false">{{ $t('取消') }}</el-button>
          <el-button type="primary" @click="doShip">{{ $t('确认发货') }}</el-button>
        </template>
      </el-dialog>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/utils/request'
import { useAuthStore } from '@/store/auth'
import { tr } from '@/i18n'

const auth = useAuthStore()
const list = ref([])
const total = ref(0)
const loading = ref(false)
const channels = ref([])
const timeRange = ref([])
const query = reactive({
  page: 1,
  size: 10,
  orderNo: '',
  productName: '',
  payChannel: '',
  status: '',
  startTime: '',
  endTime: ''
})
const detailVisible = ref(false)
const shipVisible = ref(false)
const current = ref(null)
const shipContent = ref('')

function statusText(s) {
  return { PENDING_PAY: tr('待支付'), WAIT_SELLER_CONFIRM: tr('待卖家支付确认'), TO_SHIP: tr('已支付'), SHIPPED: tr('已发货'), COMPLETED: tr('已完成'), REFUNDING: tr('退款中'), REFUNDED: tr('已退款'), CLOSED: tr('已关闭'), ABNORMAL: tr('异常') }[s] || s
}
function statusType(s) {
  return { PENDING_PAY: 'warning', WAIT_SELLER_CONFIRM: 'warning', TO_SHIP: 'success', SHIPPED: 'primary', COMPLETED: 'success', REFUNDING: 'warning', REFUNDED: 'info', CLOSED: 'info' }[s] || 'info'
}
function channelText(code) {
  if (!code) return '—'
  const offlineMap = { OFFLINE_WECHAT: tr('微信支付（线下）'), OFFLINE_ALIPAY: tr('支付宝（线下）') }
  if (offlineMap[code]) return offlineMap[code]
  return channels.value.find((c) => c.code === code)?.name || code
}
function formatDate(value) {
  return value ? String(value).replace('T', ' ') : '—'
}

async function load() {
  loading.value = true
  try {
    const res = await request.get('/orders/admin', { params: query })
    list.value = res.data?.list || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

async function loadChannels() {
  const res = await request.get('/channels/dictionary')
  channels.value = Array.isArray(res.data) ? res.data : (res.data?.list || [])
}

function onSearch() {
  query.page = 1
  load()
}

function onReset() {
  query.page = 1
  query.orderNo = ''
  query.productName = ''
  query.payChannel = ''
  query.status = ''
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

function onPage(p) { query.page = p; load() }
function onSizeChange(size) { query.size = size; query.page = 1; load() }
function view(row) { current.value = row; detailVisible.value = true }

async function resendMail(row) {
  await ElMessageBox.confirm(
    tr('确认向 {contact} 重发订单 {orderNo} 的交付邮件？', {
      contact: row.guestContact || tr('买家'),
      orderNo: row.orderNo
    }),
    tr('重发交付邮件'),
    { type: 'warning' }
  )
  await request.post(`/orders/admin/${row.id}/resend-mail`)
  ElMessage.success(tr('交付邮件已发送'))
}

function openShip(row) {
  current.value = row
  shipContent.value = ''
  shipVisible.value = true
}

async function confirmPaid(row) {
  await ElMessageBox.confirm(
    tr('确认订单 {orderNo} 已收到线下付款？', { orderNo: row.orderNo }),
    tr('支付确认'),
    { type: 'warning' }
  )
  await request.post(`/orders/admin/${row.id}/confirm-pay`)
  ElMessage.success(tr('已确认支付'))
  load()
}

async function doShip() {
  await request.post(`/orders/admin/${current.value.id}/ship`, { content: shipContent.value })
  ElMessage.success(tr('已发货'))
  shipVisible.value = false
  load()
}

async function auditRefund(row, approve) {
  await ElMessageBox.confirm(approve ? tr('确认通过退款？') : tr('确认驳回退款申请？'), tr('退款审核'), { type: 'warning' })
  await request.post(`/orders/admin/${row.id}/refund/audit`, { approve })
  ElMessage.success(tr('审核完成'))
  load()
}

onMounted(() => {
  loadChannels()
  load()
})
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

.content {
  white-space: pre-wrap;
  margin: 0;
}
</style>
