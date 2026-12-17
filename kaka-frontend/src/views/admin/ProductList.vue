<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h1 class="page-title">{{ $t('商品管理') }}</h1>
        <p class="page-desc">{{ $t('按分类管理在售商品、库存、价格与审核状态') }}</p>
      </div>
    </div>

    <div class="product-layout">
      <aside class="panel category-panel">
        <div class="panel-title">{{ $t('商品分类') }}</div>
        <div class="category-list">
          <button class="category-item" :class="{ active: !query.categoryId }" @click="selectCategory(null)">
            <span>{{ $t('全部商品') }}</span>
          </button>
          <button
            v-for="c in categories"
            :key="c.id"
            class="category-item"
            :class="{ active: query.categoryId === c.id }"
            @click="selectCategory(c.id)"
          >
            <span>{{ c.name }}</span>
          </button>
        </div>
      </aside>

      <section class="panel product-panel">
        <div class="toolbar">
          <el-input v-model="query.keyword" :placeholder="$t('商品名称')" clearable style="width: 200px" @keyup.enter="load" @clear="load" />
          <el-select v-model="query.auditStatus" :placeholder="$t('审核状态')" clearable style="width: 160px" @change="load">
            <el-option :label="$t('待审核')" value="PENDING" />
            <el-option :label="$t('已通过')" value="APPROVED" />
            <el-option :label="$t('已驳回')" value="REJECTED" />
          </el-select>
          <el-button type="primary" @click="load">{{ $t('查询') }}</el-button>
          <el-button type="success" @click="openCreate">{{ $t('新增商品') }}</el-button>
          <span class="result-count">{{ $t('共') + total + $t('件商品') }}</span>
        </div>

        <el-table :data="list" border v-loading="loading">
          <el-table-column prop="name" :label="$t('商品名称')" min-width="180" />
          <el-table-column prop="groupName" :label="$t('分组')" width="110" />
          <el-table-column :label="$t('售价')" width="100">
            <template #default="{ row }">¥{{ row.price }}</template>
          </el-table-column>
          <el-table-column prop="stock" :label="$t('库存')" width="80" />
          <el-table-column prop="salesCount" :label="$t('销量')" width="80" />
          <el-table-column :label="$t('交付')" width="90">
            <template #default="{ row }">{{ row.deliverType === 'AUTO' ? $t('自动') : $t('人工') }}</template>
          </el-table-column>
          <el-table-column :label="$t('状态')" width="90">
            <template #default="{ row }">
              <el-tag :type="row.status === 'ON_SHELF' ? 'success' : 'info'">
                {{ row.status === 'ON_SHELF' ? $t('上架') : $t('下架') }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column :label="$t('审核')" width="90">
            <template #default="{ row }">
              <el-tag :type="auditType(row.auditStatus)">{{ auditText(row.auditStatus) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column :label="$t('操作')" width="260" fixed="right" header-align="center" align="center">
            <template #default="{ row }">
              <el-button link type="primary" @click="openEdit(row)">{{ $t('编辑') }}</el-button>
              <el-button link :type="row.status === 'ON_SHELF' ? 'warning' : 'success'" @click="toggleShelf(row)">
                {{ row.status === 'ON_SHELF' ? $t('下架') : $t('上架') }}
              </el-button>
              <el-button v-if="auth.isAdmin && row.auditStatus === 'PENDING'" link type="success" @click="audit(row, true)">{{ $t('通过') }}</el-button>
              <el-button v-if="auth.isAdmin && row.auditStatus === 'PENDING'" link type="danger" @click="audit(row, false)">{{ $t('驳回') }}</el-button>
              <el-button link type="danger" @click="remove(row)">{{ $t('删除') }}</el-button>
            </template>
          </el-table-column>
        </el-table>

        <el-pagination
          class="pager"
          layout="total, sizes, prev, pager, next, jumper"
          :total="total"
          :page-sizes="[10, 20, 50, 100]"
          :current-page="query.page"
          :page-size="query.size"
          @current-change="onPage"
          @size-change="onSizeChange"
        />

        <el-dialog v-model="dialogVisible" :title="form.id ? $t('编辑商品') : $t('新增商品')" width="800px">
          <el-form :model="form" label-position="top">
            <el-row :gutter="16">
              <el-col :span="12">
                <el-form-item :label="$t('商品名称')" required>
                  <el-input v-model="form.name" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item :label="$t('分类')">
                  <el-select v-model="form.categoryId" style="width: 100%">
                    <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item :label="$t('分组')">
                  <el-input v-model="form.groupName" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item :label="$t('售价')" required>
                  <el-input-number v-model="form.price" :min="0" :precision="2" style="width: 100%" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item :label="$t('面值')">
                  <el-input-number v-model="form.faceValue" :min="0" :precision="2" style="width: 100%" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item :label="$t('交付类型')">
                  <el-radio-group v-model="form.deliverType">
                    <el-radio value="AUTO">{{ $t('自动发货') }}</el-radio>
                    <el-radio value="MANUAL">{{ $t('人工处理') }}</el-radio>
                  </el-radio-group>
                </el-form-item>
              </el-col>
              <el-col :span="24">
                <el-form-item :label="$t('商品描述')">
                  <el-input v-model="form.description" type="textarea" :rows="3" />
                </el-form-item>
              </el-col>
              <el-col :span="24">
                <el-form-item :label="$t('封面图 URL')">
                  <div class="cover-config">
                    <div class="cover-preview">
                      <img v-if="form.imageUrl" :src="form.imageUrl" :alt="$t('商品封面')" />
                      <span v-else>{{ $t('封面') }}</span>
                    </div>
                    <div class="cover-field">
                      <el-input v-model="form.imageUrl" :placeholder="$t('上传图片或填写图片地址')" />
                      <div class="cover-actions">
                        <el-upload
                          :show-file-list="false"
                          :before-upload="uploadCover"
                          accept=".jpg,.jpeg,.png,.gif,.webp"
                        >
                          <el-button size="small">{{ $t('上传图片') }}</el-button>
                        </el-upload>
                        <el-button size="small" @click="form.imageUrl = ''">{{ $t('清空') }}</el-button>
                        <span class="form-tip">{{ $t('仅支持 jpg / jpeg / png / gif / webp，大小以服务端配置为准') }}</span>
                      </div>
                    </div>
                  </div>
                </el-form-item>
              </el-col>
              <el-col :span="24">
                <el-form-item :label="$t('外部购买链接')">
                  <el-input v-model="form.externalLink" :placeholder="$t('配置后商城点击购买将新窗口跳转该链接，留空则走平台下单')" />
                </el-form-item>
              </el-col>
              <el-col v-if="isPackageCategory" :span="24">
                <el-form-item :label="$t('交付压缩包')">
                  <el-input v-model="form.packageUrl" :placeholder="$t('上传压缩包后自动生成，留空则不提供压缩包下载')" />
                  <div class="cover-actions">
                    <el-upload
                      :show-file-list="false"
                      :before-upload="uploadPackage"
                      accept=".zip,.tar,.gz,.tgz,.7z,.rar"
                    >
                      <el-button size="small">{{ $t('上传压缩包') }}</el-button>
                    </el-upload>
                    <el-button size="small" @click="form.packageUrl = ''">{{ $t('清空') }}</el-button>
                    <span class="form-tip">{{ $t('仅支持 zip / tar / gz / tgz / 7z / rar，仅已购买并支付的用户可下载') }}</span>
                  </div>
                </el-form-item>
              </el-col>
            </el-row>
          </el-form>
          <template #footer>
            <el-button @click="dialogVisible = false">{{ $t('取消') }}</el-button>
            <el-button type="primary" :loading="saving" @click="save">{{ $t('保存') }}</el-button>
          </template>
        </el-dialog>
      </section>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/utils/request'
import { useAuthStore } from '@/store/auth'
import { tr } from '@/i18n'

const auth = useAuthStore()
const list = ref([])
const total = ref(0)
const loading = ref(false)
const saving = ref(false)
const categories = ref([])
const dialogVisible = ref(false)
const query = reactive({ page: 1, size: 10, keyword: '', auditStatus: '', categoryId: null })
const form = reactive({ id: null, categoryId: null, groupName: '', name: '', description: '', price: 0, faceValue: 0, deliverType: 'AUTO', imageUrl: '', externalLink: '', packageUrl: '' })

const isPackageCategory = computed(() => {
  const category = categories.value.find(c => c.id === form.categoryId)
  return !!category && ['数字产品', '应用软件'].includes(category.name)
})

function auditText(s) {
  return { PENDING: tr('待审核'), APPROVED: tr('已通过'), REJECTED: tr('已驳回') }[s] || s
}
function auditType(s) {
  return { PENDING: 'warning', APPROVED: 'success', REJECTED: 'danger' }[s] || 'info'
}

async function load() {
  loading.value = true
  try {
    const res = await request.get('/products/admin', { params: query })
    list.value = res.data?.list || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

async function loadCategories() {
  const res = await request.get('/categories/admin')
  categories.value = res.data || []
}

async function uploadCover(file) {
  const formData = new FormData()
  formData.append('file', file)
  try {
    const res = await request.post('/files/upload', formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
    form.imageUrl = res.data?.url || ''
    ElMessage.success(tr('封面已上传'))
  } catch {
    // 错误由请求拦截器统一提示
  }
  return false
}

async function uploadPackage(file) {
  const formData = new FormData()
  formData.append('categoryId', form.categoryId)
  formData.append('file', file)
  try {
    const res = await request.post('/products/admin/package/upload', formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
    form.packageUrl = res.data?.url || ''
    ElMessage.success(tr('压缩包已上传'))
  } catch {
    // 错误由请求拦截器统一提示
  }
  return false
}

function selectCategory(id) {
  query.categoryId = id
  query.page = 1
  load()
}

function onPage(p) {
  query.page = p
  load()
}

function onSizeChange(size) {
  query.size = size
  query.page = 1
  load()
}

function openCreate() {
  Object.assign(form, {
    id: null,
    categoryId: query.categoryId || categories.value[0]?.id,
    groupName: '',
    name: '',
    description: '',
    price: 0,
    faceValue: 0,
    deliverType: 'AUTO',
    imageUrl: '',
    externalLink: '',
    packageUrl: ''
  })
  dialogVisible.value = true
}

function openEdit(row) {
  Object.assign(form, row)
  dialogVisible.value = true
}

async function save() {
  saving.value = true
  try {
    if (form.id) {
      await request.put('/products/admin', form)
    } else {
      await request.post('/products/admin', form)
    }
    ElMessage.success(tr('保存成功'))
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function toggleShelf(row) {
  const status = row.status === 'ON_SHELF' ? 'OFF_SHELF' : 'ON_SHELF'
  await request.post(`/products/admin/${row.id}/status`, { status })
  ElMessage.success(tr('操作成功'))
  load()
}

async function audit(row, approve) {
  await request.post(`/products/admin/${row.id}/audit`, { approve })
  ElMessage.success(approve ? tr('已通过审核') : tr('已驳回'))
  load()
}

async function remove(row) {
  await ElMessageBox.confirm(tr('确认删除该商品？'), tr('提示'), { type: 'warning' })
  await request.delete(`/products/admin/${row.id}`)
  ElMessage.success(tr('已删除'))
  load()
}

onMounted(() => {
  loadCategories()
  load()
})
</script>

<style scoped>
.product-layout {
  display: grid;
  grid-template-columns: 220px minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}

.category-panel {
  padding: 16px 12px;
}

.category-panel .panel-title {
  padding: 0 8px;
  margin-bottom: 12px;
}

.category-list {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.category-item {
  display: flex;
  align-items: center;
  width: 100%;
  height: 38px;
  padding: 0 12px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--color-text-secondary);
  font-family: inherit;
  font-size: 13px;
  font-weight: 500;
  text-align: left;
  cursor: pointer;
  transition: all 0.2s ease;
}

.category-item:hover {
  background: #f1f5f9;
  color: var(--brand-primary);
}

.category-item.active {
  background: #eef2ff;
  color: var(--brand-primary);
  font-weight: 600;
}

.product-panel {
  min-width: 0;
}

.toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
  flex-wrap: wrap;
}

.result-count {
  margin-left: auto;
  color: var(--color-text-muted);
  font-size: 13px;
}

.pager {
  margin-top: 16px;
  justify-content: flex-end;
}

.cover-config {
  display: flex;
  gap: 16px;
  align-items: flex-start;
  width: 100%;
}

.cover-field {
  flex: 1;
  min-width: 0;
}

.cover-preview {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  width: 96px;
  height: 72px;
  border: 1px dashed var(--color-border);
  border-radius: 8px;
  background: var(--color-bg);
  color: var(--color-text-muted);
  font-size: 13px;
  overflow: hidden;
}

.cover-preview img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.cover-actions {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 8px;
}

.form-tip {
  font-size: 12px;
  color: var(--color-text-muted);
}

@media (max-width: 900px) {
  .product-layout {
    grid-template-columns: 1fr;
  }

  .category-list {
    flex-direction: row;
    overflow-x: auto;
  }

  .category-item {
    flex: 0 0 auto;
    width: auto;
  }
}
</style>
