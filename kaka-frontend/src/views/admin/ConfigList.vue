<template>
  <div class="page-container config-page">
    <div class="page-header config-header">
      <div>
        <h1 class="page-title">{{ $t('系统配置') }}</h1>
        <p class="page-desc">{{ $t('集中管理品牌、业务开关与客服备案信息，保存后前台即时生效') }}</p>
      </div>
      <el-button type="primary" size="large" :loading="saving" @click="save">{{ $t('保存配置') }}</el-button>
    </div>

    <el-form :model="form" label-position="top" class="config-form">
      <div v-loading="loading" class="config-layout">
        <section class="config-section">
          <div class="section-head">
            <div>
              <h2>{{ $t('基础信息') }}</h2>
              <p>{{ $t('平台名称、标识与视觉风格') }}</p>
            </div>
            <el-tag type="info" effect="plain">{{ $t('品牌展示') }}</el-tag>
          </div>
          <el-row :gutter="24">
            <el-col :xs="24" :md="12">
              <el-form-item :label="$t('系统名称')">
                <el-input v-model="form.systemName" :placeholder="$t('例如：KakaData 发卡平台')" />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="12">
              <el-form-item :label="$t('网站名称')">
                <el-input v-model="form.siteName" :placeholder="$t('留空则商城端不显示')" />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="12">
              <el-form-item :label="$t('应用 Logo')">
                <div class="asset-config">
                  <div class="asset-preview logo-preview">
                    <img v-if="form.logo" :src="form.logo" :alt="$t('应用 Logo')" />
                    <span v-else>K</span>
                  </div>
                  <div class="asset-field">
                    <el-input v-model="form.logo" :placeholder="$t('上传图片或填写图片地址')" />
                    <div class="asset-actions">
                      <el-upload
                        :show-file-list="false"
                        :before-upload="file => uploadImage(file, 'logo')"
                        accept=".jpg,.jpeg,.png,.gif,.webp"
                      >
                        <el-button size="small">{{ $t('上传图片') }}</el-button>
                      </el-upload>
                      <el-button size="small" @click="form.logo = ''">{{ $t('清空') }}</el-button>
                    </div>
                  </div>
                </div>
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="12">
              <el-form-item :label="$t('网站 Logo')">
                <div class="asset-config">
                  <div class="asset-preview logo-preview">
                    <img v-if="form.siteLogo" :src="form.siteLogo" :alt="$t('网站 Logo')" />
                    <span v-else>{{ $t('网') }}</span>
                  </div>
                  <div class="asset-field">
                    <el-input v-model="form.siteLogo" :placeholder="$t('上传图片或填写图片地址')" />
                    <div class="asset-actions">
                      <el-upload
                        :show-file-list="false"
                        :before-upload="file => uploadImage(file, 'siteLogo')"
                        accept=".jpg,.jpeg,.png,.gif,.webp"
                      >
                        <el-button size="small">{{ $t('上传图片') }}</el-button>
                      </el-upload>
                      <el-button size="small" @click="form.siteLogo = ''">{{ $t('清空') }}</el-button>
                    </div>
                  </div>
                </div>
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="12">
              <el-form-item :label="$t('主题风格')">
                <el-radio-group v-model="form.themeStyle" @change="applyPreview">
                  <el-radio-button value="light">{{ $t('浅色') }}</el-radio-button>
                  <el-radio-button value="dark">{{ $t('深色') }}</el-radio-button>
                </el-radio-group>
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="12">
              <el-form-item :label="$t('系统主题色')">
                <div class="color-config">
                  <el-color-picker v-model="form.primaryColor" :predefine="presetColors" @change="applyPreview" />
                  <el-input v-model="form.primaryColor" class="color-input" @change="applyPreview" />
                </div>
                <div class="color-presets">
                  <span
                    v-for="color in presetColors"
                    :key="color"
                    class="color-dot"
                    :class="{ active: form.primaryColor === color }"
                    :style="{ background: color }"
                    @click="chooseColor(color)"
                  />
                </div>
              </el-form-item>
            </el-col>
          </el-row>
        </section>

        <section class="config-section">
          <div class="section-head">
            <div>
              <h2>{{ $t('业务开关') }}</h2>
              <p>{{ $t('控制平台功能是否对外可见') }}</p>
            </div>
            <el-tag type="warning" effect="plain">{{ $t('即时生效') }}</el-tag>
          </div>
          <el-row :gutter="24">
            <el-col :xs="24" :md="8">
              <div class="switch-card">
                <div class="switch-title">{{ $t('在线支付') }}</div>
                <el-switch v-model="form.onlinePaymentEnabled" :active-text="$t('开启')" :inactive-text="$t('关闭')" />
                <p>{{ $t('关闭后仅可使用线下转账，订单与结算页不再展示在线支付通道。') }}</p>
              </div>
            </el-col>
            <el-col :xs="24" :md="8">
              <div class="switch-card">
                <div class="switch-title">{{ $t('资金池') }}</div>
                <el-switch v-model="form.fundPoolEnabled" :active-text="$t('开启')" :inactive-text="$t('关闭')" />
                <p>{{ $t('关闭后不显示钱包与提现，在线支付款项直接进入卖家账户。') }}</p>
              </div>
            </el-col>
            <el-col :xs="24" :md="8">
              <div class="switch-card">
                <div class="switch-title">{{ $t('卡币支付') }}</div>
                <el-switch v-model="form.coinPayEnabled" :active-text="$t('开启')" :inactive-text="$t('关闭')" />
                <p>{{ $t('开启后登录用户下单统一使用卡币余额预额支付；关闭时保持原在线支付与线下转账流程。') }}</p>
              </div>
            </el-col>
            <el-col :xs="24" :md="8">
              <div class="switch-card">
                <div class="switch-title">{{ $t('允许开店') }}</div>
                <el-switch v-model="form.allowShopApplication" :active-text="$t('开启')" :inactive-text="$t('关闭')" />
                <p>{{ $t('关闭后个人中心隐藏开店入口，用户无法提交开铺申请。') }}</p>
              </div>
            </el-col>
          </el-row>
        </section>

        <section class="config-section">
          <div class="section-head">
            <div>
              <h2>{{ $t('卡币设置') }}</h2>
              <p>{{ $t('卡币对标积分，购买链接展示在个人中心卡币钱包') }}</p>
            </div>
            <el-tag type="warning" effect="plain">{{ $t('仅开关开启后生效') }}</el-tag>
          </div>
          <el-row :gutter="24">
            <el-col :xs="24">
              <el-form-item :label="$t('卡币购买链接')">
                <el-input v-model="form.coinPurchaseUrl" :placeholder="$t('例如：https://www.liandongxiaopu.com/...')" />
                <p class="field-tip">{{ $t('用于跳转链动小铺等外部渠道购买兑换码；留空则不展示入口。') }}</p>
              </el-form-item>
            </el-col>
          </el-row>
        </section>

        <section class="config-section">
          <div class="section-head">
            <div>
              <h2>{{ $t('客服与备案') }}</h2>
              <p>{{ $t('填写后展示在商城顶部导航与页面底部') }}</p>
            </div>
            <el-tag type="success" effect="plain">{{ $t('公开信息') }}</el-tag>
          </div>
          <el-row :gutter="24">
            <el-col :xs="24" :md="12">
              <el-form-item :label="$t('客服电话')">
                <el-input v-model="form.servicePhone" :placeholder="$t('例如：400-800-1234')" />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="12">
              <el-form-item :label="$t('投诉电话')">
                <el-input v-model="form.complaintPhone" :placeholder="$t('例如：010-12345678')" />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="12">
              <el-form-item :label="$t('客服邮箱')">
                <el-input v-model="form.serviceEmail" :placeholder="$t('例如：service@example.com')" />
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="12">
              <el-form-item :label="$t('ICP 备案号')">
                <el-input v-model="form.icpNo" :placeholder="$t('例如：京ICP备12345678号')" />
              </el-form-item>
            </el-col>
            <el-col :xs="24">
              <el-form-item :label="$t('公安备案号')">
                <el-input v-model="form.policeNo" :placeholder="$t('例如：京公网安备11010802012345号')" />
              </el-form-item>
            </el-col>
          </el-row>
        </section>

        <section class="config-section">
          <div class="section-head">
            <div>
              <h2>{{ $t('扫码关注') }}</h2>
              <p>{{ $t('上传后会展示在商城顶部微信悬浮层') }}</p>
            </div>
            <el-tag type="primary" effect="plain">{{ $t('图片上传') }}</el-tag>
          </div>
          <el-row :gutter="24">
            <el-col :xs="24" :md="12">
              <el-form-item :label="$t('微信公众号二维码')">
                <div class="asset-config">
                  <div class="asset-preview qr-preview">
                    <img v-if="form.wechatQr" :src="form.wechatQr" :alt="$t('微信公众号二维码')" />
                    <span v-else>{{ $t('微信') }}</span>
                  </div>
                  <div class="asset-field">
                    <el-input v-model="form.wechatQr" :placeholder="$t('上传图片或填写图片地址')" />
                    <div class="asset-actions">
                      <el-upload
                        :show-file-list="false"
                        :before-upload="file => uploadImage(file, 'wechatQr')"
                        accept=".jpg,.jpeg,.png,.gif,.webp"
                      >
                        <el-button size="small">{{ $t('上传图片') }}</el-button>
                      </el-upload>
                      <el-button size="small" @click="form.wechatQr = ''">{{ $t('清空') }}</el-button>
                    </div>
                  </div>
                </div>
              </el-form-item>
            </el-col>
            <el-col :xs="24" :md="12">
              <el-form-item :label="$t('小程序二维码')">
                <div class="asset-config">
                  <div class="asset-preview qr-preview">
                    <img v-if="form.miniProgramQr" :src="form.miniProgramQr" :alt="$t('小程序二维码')" />
                    <span v-else>{{ $t('小程序') }}</span>
                  </div>
                  <div class="asset-field">
                    <el-input v-model="form.miniProgramQr" :placeholder="$t('上传图片或填写图片地址')" />
                    <div class="asset-actions">
                      <el-upload
                        :show-file-list="false"
                        :before-upload="file => uploadImage(file, 'miniProgramQr')"
                        accept=".jpg,.jpeg,.png,.gif,.webp"
                      >
                        <el-button size="small">{{ $t('上传图片') }}</el-button>
                      </el-upload>
                      <el-button size="small" @click="form.miniProgramQr = ''">{{ $t('清空') }}</el-button>
                    </div>
                  </div>
                </div>
              </el-form-item>
            </el-col>
          </el-row>
          <p class="section-tip">{{ $t('支持 jpg / jpeg / png / gif / webp，建议上传正方形二维码图片。') }}</p>
        </section>
      </div>
    </el-form>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'
import { DEFAULT_SYSTEM_CONFIG, applySystemConfig } from '@/utils/systemConfig'
import { tr } from '@/i18n'

const loading = ref(false)
const saving = ref(false)
const form = reactive({ ...DEFAULT_SYSTEM_CONFIG })
const presetColors = ['#4f46e5', '#2563eb', '#0d9488', '#10b981', '#f59e0b', '#dc2626']

function applyPreview() {
  applySystemConfig(form)
}

function chooseColor(color) {
  form.primaryColor = color
  applyPreview()
}

async function uploadImage(file, field) {
  const formData = new FormData()
  formData.append('file', file)
  try {
    const res = await request.post('/files/upload', formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
    form[field] = res.data?.url || ''
    ElMessage.success(tr('图片已上传'))
  } catch {
    // 错误由请求拦截器统一提示
  }
  return false
}

async function load() {
  loading.value = true
  try {
    const res = await request.get('/system/config/detail')
    Object.assign(form, DEFAULT_SYSTEM_CONFIG, res.data || {})
    applyPreview()
  } finally {
    loading.value = false
  }
}

async function save() {
  if (!form.systemName || !form.systemName.trim()) {
    ElMessage.warning(tr('请输入系统名称'))
    return
  }
  if (!form.siteName || !form.siteName.trim()) {
    ElMessage.warning(tr('请输入网站名称'))
    return
  }
  saving.value = true
  try {
    await request.put('/system/config/detail', { ...form })
    applyPreview()
    ElMessage.success(tr('系统配置已保存'))
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.config-page {
  max-width: 1080px;
  margin: 0 auto;
  padding-bottom: 40px;
}

.config-header {
  align-items: center;
  margin-bottom: 24px;
}

.config-header .page-desc {
  margin-top: 6px;
}

.config-layout {
  display: flex;
  flex-direction: column;
  gap: 20px;
  min-height: 320px;
}

.config-section {
  padding: 24px 28px 8px;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: 14px;
  box-shadow: 0 2px 12px rgba(15, 23, 42, 0.04);
}

.section-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 20px;
  margin-bottom: 4px;
  border-bottom: 1px solid var(--color-border);
}

.section-head h2 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--color-text);
}

.section-head p {
  margin: 5px 0 0;
  font-size: 12px;
  color: var(--color-text-muted);
}

.config-form :deep(.el-form-item) {
  margin-bottom: 20px;
}

.config-form :deep(.el-form-item__label) {
  font-weight: 600;
  color: var(--color-text-secondary);
}

.asset-config {
  display: flex;
  align-items: flex-start;
  gap: 16px;
  width: 100%;
}

.asset-field {
  flex: 1;
  min-width: 0;
}

.asset-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 8px;
  flex-wrap: wrap;
}

.asset-preview {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  border: 1px dashed var(--color-border);
  border-radius: 12px;
  background: var(--color-bg);
  color: var(--color-text-muted);
  font-weight: 700;
  overflow: hidden;
}

.asset-preview img {
  width: 100%;
  height: 100%;
  object-fit: contain;
}

.logo-preview {
  width: 60px;
  height: 60px;
  font-size: 18px;
}

.qr-preview {
  width: 88px;
  height: 88px;
  font-size: 13px;
}

.switch-card {
  height: 100%;
  padding: 16px;
  border: 1px solid var(--color-border);
  border-radius: 12px;
  background: var(--color-bg);
}

.switch-title {
  margin-bottom: 12px;
  font-size: 14px;
  font-weight: 700;
  color: var(--color-text);
}

.switch-card p {
  margin: 12px 0 0;
  font-size: 12px;
  line-height: 1.7;
  color: var(--color-text-muted);
}

.field-tip {
  margin: 6px 0 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--color-text-muted);
}

.color-config {
  display: flex;
  align-items: center;
  gap: 12px;
}

.color-input {
  width: 150px;
}

.color-presets {
  display: flex;
  gap: 8px;
  margin-top: 10px;
}

.color-dot {
  width: 22px;
  height: 22px;
  border-radius: 50%;
  cursor: pointer;
  border: 2px solid transparent;
  box-shadow: 0 0 0 1px var(--color-border);
}

.color-dot.active {
  border-color: var(--color-surface);
  box-shadow: 0 0 0 2px var(--brand-primary);
}

.section-tip {
  margin: 0 0 20px;
  font-size: 12px;
  color: var(--color-text-muted);
}

@media (max-width: 768px) {
  .config-header {
    align-items: flex-start;
    flex-direction: column;
    gap: 12px;
  }

  .config-section {
    padding: 20px 18px 4px;
  }

  .asset-config {
    gap: 12px;
  }
}
</style>
