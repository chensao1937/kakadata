<template>
  <div class="auth-shell">
    <div class="auth-form-side">
      <div class="auth-card">
        <div class="auth-card-brand">
          <span class="brand-mark">K</span>
          <span>KakaData</span>
        </div>
        <h2 class="title">{{ $t('重置密码') }}</h2>
        <p class="subtitle">{{ $t('通过注册邮箱验证码重置登录密码') }}</p>
        <el-form
          :model="form"
          :rules="rules"
          ref="formRef"
          label-position="top"
          size="large"
          autocomplete="off"
          @submit.prevent="onSubmit"
        >
          <el-form-item :label="$t('注册邮箱')" prop="email">
            <el-input v-model="form.email" :placeholder="$t('请输入注册邮箱')" autocomplete="off" :prefix-icon="Message" />
          </el-form-item>
          <el-form-item :label="$t('邮箱验证码')" prop="emailCode">
            <el-input
              v-model="form.emailCode"
              :name="codeFieldName"
              :placeholder="$t('请输入邮箱验证码')"
              autocomplete="off"
              inputmode="numeric"
              maxlength="6"
              data-lpignore="true"
              data-1p-ignore="true"
            >
              <template #append>
                <el-button :disabled="codeDisabled || sendingCode" @click="sendCode">
                  {{ codeButtonText }}
                </el-button>
              </template>
            </el-input>
          </el-form-item>
          <el-form-item :label="$t('新密码')" prop="password">
            <el-input v-model="form.password" type="password" show-password :placeholder="$t('请输入新密码')" autocomplete="new-password" :prefix-icon="Lock" />
          </el-form-item>
          <el-form-item :label="$t('确认新密码')" prop="confirmPassword">
            <el-input v-model="form.confirmPassword" type="password" show-password :placeholder="$t('请再次输入新密码')" autocomplete="new-password" :prefix-icon="Lock" />
          </el-form-item>
          <el-button type="primary" class="btn" :loading="loading" @click="onSubmit">{{ $t('确认重置') }}</el-button>
        </el-form>
        <div class="link">
          <router-link to="/login">{{ $t('返回登录') }}</router-link>
          <router-link to="/">{{ $t('返回商城') }}</router-link>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { Lock, Message } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'
import { tr } from '@/i18n'

const router = useRouter()
const formRef = ref()
const loading = ref(false)
const sendingCode = ref(false)
const countdown = ref(0)
let codeTimer = null
const form = reactive({ email: '', emailCode: '', password: '', confirmPassword: '' })
const emailPattern = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
// 一次性字段名 + 忽略标记，避免浏览器或密码管理器把验证码回填到该输入框
const codeFieldName = `kaka-reset-code-${Date.now()}-${Math.random().toString(36).slice(2)}`

watch(() => form.email, () => {
  form.emailCode = ''
})

const validateConfirm = (rule, value, callback) => {
  if (value !== form.password) {
    callback(new Error(tr('两次输入的密码不一致')))
  } else {
    callback()
  }
}

const rules = {
  email: [
    { required: true, message: tr('请输入注册邮箱'), trigger: 'blur' },
    { pattern: emailPattern, message: tr('邮箱格式不正确'), trigger: ['blur', 'change'] }
  ],
  emailCode: [{ required: true, message: tr('请输入邮箱验证码'), trigger: 'blur' }],
  password: [{ required: true, message: tr('请输入新密码'), trigger: 'blur' }],
  confirmPassword: [
    { required: true, message: tr('请再次输入新密码'), trigger: 'blur' },
    { validator: validateConfirm, trigger: ['blur', 'change'] }
  ]
}
const codeDisabled = computed(() => countdown.value > 0)
const codeButtonText = computed(() => countdown.value > 0
  ? tr('{seconds}s 后重发', { seconds: countdown.value })
  : tr('获取验证码'))

async function sendCode() {
  try {
    await formRef.value.validateField('email')
  } catch {
    return
  }
  sendingCode.value = true
  try {
    await request.post('/auth/email-code', { email: form.email.trim(), scene: 'RESET_PASSWORD' })
    ElMessage.success(tr('验证码已发送，请查收邮件'))
    form.emailCode = ''
    countdown.value = 60
    codeTimer = setInterval(() => {
      countdown.value -= 1
      if (countdown.value <= 0) {
        clearInterval(codeTimer)
        codeTimer = null
      }
    }, 1000)
  } finally {
    sendingCode.value = false
  }
}

async function onSubmit() {
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  loading.value = true
  try {
    await request.post('/auth/reset-password', {
      email: form.email.trim(),
      emailCode: form.emailCode.trim(),
      password: form.password
    })
    ElMessage.success(tr('密码重置成功，请使用新密码登录'))
    router.push('/login')
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  form.emailCode = ''
})

onUnmounted(() => {
  if (codeTimer) {
    clearInterval(codeTimer)
    codeTimer = null
  }
})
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
</style>
