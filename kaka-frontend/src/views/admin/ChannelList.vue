<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h1 class="page-title">{{ $t('支付通道') }}</h1>
        <p class="page-desc">{{ $t('配置平台支持的支付方式与网关参数') }}</p>
      </div>
    </div>

    <div class="panel">
      <div class="toolbar">
        <el-button type="success" @click="openCreate">{{ $t('新增通道') }}</el-button>
      </div>
      <el-table :data="list" border v-loading="loading">
        <el-table-column prop="code" :label="$t('编码')" width="120" />
        <el-table-column prop="name" :label="$t('名称')" width="140" />
        <el-table-column :label="$t('类型')" width="110">
          <template #default="{ row }">{{ row.type }}</template>
        </el-table-column>
        <el-table-column prop="gatewayUrl" :label="$t('网关地址')" min-width="200" />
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

      <el-dialog v-model="visible" :title="form.id ? $t('编辑通道') : $t('新增通道')" width="800px">
        <el-form :model="form" label-position="top">
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item :label="$t('编码')" required><el-input v-model="form.code" placeholder="ALIPAY / WECHAT / USDT" /></el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item :label="$t('名称')" required><el-input v-model="form.name" /></el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item :label="$t('类型')">
                <el-select v-model="form.type" style="width: 100%">
                  <el-option :label="$t('支付宝')" value="ALIPAY" />
                  <el-option :label="$t('微信支付')" value="WECHAT" />
                  <el-option label="PayPal" value="PAYPAL" />
                  <el-option label="USDT" value="USDT" />
                  <el-option :label="$t('其他')" value="OTHER" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="App ID"><el-input v-model="form.appId" /></el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item :label="$t('App Key / 密钥')"><el-input v-model="form.appKey" type="password" show-password style="width: 100%" /></el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item :label="$t('商户号')"><el-input v-model="form.merchantNo" /></el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item :label="$t('网关地址')"><el-input v-model="form.gatewayUrl" /></el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item :label="$t('扩展配置 JSON')">
                <el-input v-model="form.configJson" type="textarea" :rows="3" />
                <div class="form-tip">{{ $t('在线支付：mode=MOCK 使用内置测试收银台；mode=GATEWAY 使用网关地址，并读取 App ID / 商户号 / AppKey。') }}</div>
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
const form = reactive({ id: null, code: '', name: '', type: 'OTHER', gatewayUrl: '', appId: '', appKey: '', merchantNo: '', configJson: '', status: 'DISABLE', sort: 0 })

async function load() {
  loading.value = true
  try {
    const res = await request.get('/channels/admin')
    list.value = res.data?.list || []
  } finally {
    loading.value = false
  }
}

function openCreate() {
  Object.assign(form, { id: null, code: '', name: '', type: 'OTHER', gatewayUrl: '', appId: '', appKey: '', merchantNo: '', configJson: '', status: 'DISABLE', sort: 0 })
  visible.value = true
}
function openEdit(row) { Object.assign(form, row); visible.value = true }

async function save() {
  if (form.id) await request.put('/channels/admin', form)
  else await request.post('/channels/admin', form)
  ElMessage.success(tr('保存成功'))
  visible.value = false
  load()
}

async function remove(row) {
  await ElMessageBox.confirm(tr('确认删除该通道？'), tr('提示'), { type: 'warning' })
  await request.delete(`/channels/admin/${row.id}`)
  ElMessage.success(tr('已删除'))
  load()
}

onMounted(load)
</script>

<style scoped>
.toolbar { margin-bottom: 16px; }
.form-tip { margin-top: 4px; font-size: 12px; color: var(--color-text-muted); }
</style>
