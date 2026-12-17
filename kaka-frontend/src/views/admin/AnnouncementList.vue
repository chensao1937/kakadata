<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h1 class="page-title">{{ $t('公告管理') }}</h1>
        <p class="page-desc">{{ $t('发布平台公告与资讯内容') }}</p>
      </div>
    </div>

    <div class="panel">
      <div class="toolbar">
        <el-button type="success" @click="openCreate">{{ $t('新增公告') }}</el-button>
      </div>
      <el-table :data="list" border v-loading="loading">
        <el-table-column prop="title" :label="$t('标题')" min-width="180" />
        <el-table-column :label="$t('类型')" width="100">
          <template #default="{ row }">{{ row.type === 'NEWS' ? $t('资讯') : $t('公告') }}</template>
        </el-table-column>
        <el-table-column :label="$t('状态')" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 'ENABLE' ? 'success' : 'info'">
              {{ row.status === 'ENABLE' ? $t('启用') : $t('禁用') }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="sort" :label="$t('排序')" width="80" />
        <el-table-column :label="$t('操作')" width="160" header-align="center" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">{{ $t('编辑') }}</el-button>
            <el-button link type="danger" @click="remove(row)">{{ $t('删除') }}</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-dialog v-model="visible" :title="form.id ? $t('编辑公告') : $t('新增公告')" width="800px">
        <el-form :model="form" label-position="top">
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item :label="$t('标题')" required><el-input v-model="form.title" /></el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item :label="$t('类型')">
                <el-radio-group v-model="form.type">
                  <el-radio value="NOTICE">{{ $t('公告') }}</el-radio>
                  <el-radio value="NEWS">{{ $t('资讯') }}</el-radio>
                </el-radio-group>
              </el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item :label="$t('内容')"><el-input v-model="form.content" type="textarea" :rows="5" /></el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item :label="$t('排序')"><el-input-number v-model="form.sort" :min="0" style="width: 100%" /></el-form-item>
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
const form = reactive({ id: null, title: '', content: '', type: 'NOTICE', status: 'ENABLE', sort: 0 })

async function load() {
  loading.value = true
  try {
    const res = await request.get('/system/announcements')
    list.value = res.data?.list || []
  } finally {
    loading.value = false
  }
}

function openCreate() {
  Object.assign(form, { id: null, title: '', content: '', type: 'NOTICE', status: 'ENABLE', sort: 0 })
  visible.value = true
}
function openEdit(row) { Object.assign(form, row); visible.value = true }

async function save() {
  if (form.id) await request.put('/system/announcements', form)
  else await request.post('/system/announcements', form)
  ElMessage.success(tr('保存成功'))
  visible.value = false
  load()
}

async function remove(row) {
  await ElMessageBox.confirm(tr('确认删除该公告？'), tr('提示'), { type: 'warning' })
  await request.delete(`/system/announcements/${row.id}`)
  ElMessage.success(tr('已删除'))
  load()
}

onMounted(load)
</script>

<style scoped>
.toolbar { margin-bottom: 16px; }
</style>
