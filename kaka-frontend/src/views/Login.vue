<template>
  <div class="auth-shell">
    <div class="auth-form-side">
      <div class="auth-card">
        <div class="auth-card-brand">
          <span class="brand-mark">K</span>
          <span>KakaData</span>
        </div>
        <h2 class="title">{{ $t('欢迎回来') }}</h2>
        <p class="subtitle">{{ $t('登录账号，继续管理您的交易') }}</p>
        <el-form :model="form" :rules="rules" ref="formRef" label-position="top" size="large" @submit.prevent="onSubmit">
          <el-form-item :label="$t('账号')" prop="account">
            <el-input v-model="form.account" :placeholder="$t('请输入账号')" :prefix-icon="User" />
          </el-form-item>
          <el-form-item :label="$t('密码')" prop="password">
            <el-input v-model="form.password" type="password" show-password :placeholder="$t('请输入密码')" :prefix-icon="Lock" />
          </el-form-item>
          <el-alert
            v-if="loginError"
            class="login-error"
            type="error"
            :closable="false"
            show-icon
            :title="loginError"
          />
          <el-form-item :label="$t('安全验证')" prop="captchaAnswer">
            <div class="captcha-row">
              <span class="captcha-question">
                {{ captcha?.question || (captchaLoading ? $t('验证码加载中...') : $t('验证码暂不可用，请换一题')) }}
              </span>
              <el-button link type="primary" @click="loadCaptcha">{{ $t('换一题') }}</el-button>
            </div>
            <el-input
              :model-value="form.captchaAnswer"
              :placeholder="$t('请输入计算结果')"
              autocomplete="off"
              maxlength="6"
              inputmode="text"
              @input="onCaptchaInput"
              @keyup.enter="onSubmit"
            />
          </el-form-item>
          <el-button type="primary" class="btn" :loading="loading" @click="onSubmit">{{ $t('登 录') }}</el-button>
        </el-form>
        <div class="link">
          <span>{{ $t('还没有账号？') }}<router-link to="/register">{{ $t('立即注册') }}</router-link></span>
          <router-link to="/forgot-password">{{ $t('忘记密码？') }}</router-link>
          <router-link to="/">{{ $t('返回商城') }}</router-link>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { User, Lock } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'
import { useAuthStore } from '@/store/auth'
import { tr } from '@/i18n'

const router = useRouter()
const auth = useAuthStore()
const formRef = ref()
const loading = ref(false)
const captchaLoading = ref(false)
const loginError = ref('')
const form = reactive({ account: '', password: '', captchaAnswer: '' })
const captcha = ref(null)

function normalizeCaptchaAnswer(value) {
  return String(value ?? '')
    .replace(/[^A-Za-z0-9]/g, '')
    .slice(0, 6)
}

function onCaptchaInput(value) {
  const normalized = normalizeCaptchaAnswer(value)
  if (form.captchaAnswer !== normalized) {
    form.captchaAnswer = normalized
  }
}

async function loadCaptcha() {
  captchaLoading.value = true
  captcha.value = null
  form.captchaAnswer = ''
  try {
    const res = await request.get('/auth/captcha')
    const data = res.data || {}
    const question = data.question || data.captchaQuestion || ''
    const captchaId = data.captchaId || data.id || ''
    if (!question || !captchaId) {
      throw new Error(tr('验证码数据不完整'))
    }
    captcha.value = { captchaId, question }
  } catch {
    captcha.value = null
  } finally {
    captchaLoading.value = false
  }
}

const rules = {
  account: [{ required: true, message: tr('请输入账号'), trigger: 'blur' }],
  password: [{ required: true, message: tr('请输入密码'), trigger: 'blur' }],
  captchaAnswer: [
    { required: true, message: tr('请输入验证码计算结果'), trigger: 'blur' },
    { pattern: /^[A-Za-z0-9]{1,6}$/, message: tr('验证码答案仅支持 6 位以内数字或字母'), trigger: ['blur', 'change'] }
  ]
}

function friendlyLoginError(error) {
  const raw = String(error?.response?.data?.message || error?.message || '')
  if (/锁定|禁用|locked|too many|频繁|次数过多/i.test(raw)) {
    return tr('登录尝试次数过多，账号已临时保护。请稍后再试，或通过“忘记密码”重置密码。')
  }
  if (/验证码|captcha/i.test(raw)) {
    return tr('安全验证未通过，请输入题目答案后重新提交。')
  }
  return raw || tr('登录失败，请检查账号和密码后重试。')
}

async function onSubmit() {
  loginError.value = ''
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  if (!captcha.value) {
    loginError.value = tr('安全验证尚未加载完成，请点击“换一题”重试。')
    return
  }
  loading.value = true
  try {
    const res = await request.post('/auth/login', {
      account: form.account,
      password: form.password,
      captchaId: captcha.value.captchaId,
      captchaAnswer: form.captchaAnswer.trim()
    })
    auth.setLogin(res.data.token, res.data.user)
    ElMessage.success(tr('登录成功'))
    const role = res.data.user?.role
    router.push(role === 'BUYER' ? '/' : '/admin/dashboard')
  } catch (error) {
    loginError.value = friendlyLoginError(error)
    await loadCaptcha()
  } finally {
    loading.value = false
  }
}

onMounted(loadCaptcha)
</script>

<style scoped>
.auth-card-brand {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 24px;
  color: var(--color-text);
  font-size: 16px;
  font-weight: 700;
}

.auth-card-brand .brand-mark {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  font-size: 17px;
}

.captcha-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 8px;
}

.captcha-question {
  flex: 0 0 150px;
  width: 150px;
  min-height: 24px;
  color: var(--color-text-secondary, #606266);
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 0.04em;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  user-select: none;
}

.login-error {
  margin-bottom: 16px;
  text-align: left;
}
</style>
