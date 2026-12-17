<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h1 class="page-title">{{ $t('通知模板') }}</h1>
        <p class="page-desc">{{ $t('维护各渠道的消息通知模板') }}</p>
      </div>
    </div>

    <div class="panel">
      <div class="toolbar">
        <el-button type="success" @click="openCreate">{{ $t('新增模板') }}</el-button>
      </div>
      <el-table :data="list" border v-loading="loading">
        <el-table-column prop="code" :label="$t('编码')" width="150" />
        <el-table-column prop="name" :label="$t('名称')" min-width="140" />
        <el-table-column :label="$t('渠道')" width="110">
          <template #default="{ row }">{{ channelText(row.channel) }}</template>
        </el-table-column>
        <el-table-column prop="title" :label="$t('标题')" min-width="160" />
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

      <el-dialog v-model="visible" :title="form.id ? $t('编辑模板') : $t('新增模板')" width="800px">
        <el-form :model="form" label-position="top">
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item :label="$t('编码')" required><el-input v-model="form.code" /></el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item :label="$t('名称')" required><el-input v-model="form.name" /></el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item :label="$t('渠道')">
                <el-select v-model="form.channel" style="width: 100%">
                  <el-option :label="$t('站内信')" value="SITE" />
                  <el-option :label="$t('短信')" value="SMS" />
                  <el-option :label="$t('邮件')" value="EMAIL" />
                  <el-option label="Telegram" value="TELEGRAM" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item :label="$t('标题')"><el-input v-model="form.title" /></el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item :label="$t('内容（变量占位）')">
                <el-input v-model="form.content" type="textarea" :rows="5" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item :label="$t('可用变量（逗号分隔）')"><el-input v-model="form.variables" /></el-form-item>
            </el-col>
            <el-col :span="12">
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
const form = reactive({ id: null, code: '', name: '', channel: 'SITE', title: '', content: '', variables: '', status: 'ENABLE' })

function channelText(c) {
  return { SITE: tr('站内信'), SMS: tr('短信'), EMAIL: tr('邮件'), TELEGRAM: 'Telegram' }[c] || c
}

async function load() {
  loading.value = true
  try {
    const res = await request.get('/templates')
    list.value = res.data?.list || []
  } finally {
    loading.value = false
  }
}

function openCreate() {
  Object.assign(form, { id: null, code: '', name: '', channel: 'SITE', title: '', content: '', variables: '', status: 'ENABLE' })
  visible.value = true
}
function openEdit(row) { Object.assign(form, row); visible.value = true }

async function save() {
  if (form.id) await request.put('/templates', form)
  else await request.post('/templates', form)
  ElMessage.success(tr('保存成功'))
  visible.value = false
  load()
}

async function remove(row) {
  await ElMessageBox.confirm(tr('确认删除该模板？'), tr('提示'), { type: 'warning' })
  await request.delete(`/templates/${row.id}`)
  ElMessage.success(tr('已删除'))
  load()
}

onMounted(load)
</script>

<style scoped>
.toolbar { margin-bottom: 16px; }
</style>
