<template>
  <div class="auth-shell">
    <div class="auth-form-side">
      <div class="auth-card">
        <div class="auth-card-brand">
          <span class="brand-mark">K</span>
          <span>KakaData</span>
        </div>
        <h2 class="title">{{ $t('创建账号') }}</h2>
        <p class="subtitle">{{ $t('填写基本信息，快速开始使用') }}</p>
        <el-form :model="form" :rules="rules" ref="formRef" label-position="top" size="large" autocomplete="off" @submit.prevent="onSubmit">
          <el-form-item :label="$t('邮箱')" prop="email">
            <el-input v-model="form.email" :placeholder="$t('邮箱（作为登录账号）')" autocomplete="off" :prefix-icon="Message" />
          </el-form-item>
          <el-form-item :label="$t('邮箱验证码')" prop="emailCode">
            <el-input v-model="form.emailCode" :placeholder="$t('请输入邮箱验证码')" autocomplete="off">
              <template #append>
                <el-button :disabled="codeDisabled || sendingCode" @click="sendCode">
                  {{ codeButtonText }}
                </el-button>
              </template>
            </el-input>
          </el-form-item>
          <el-form-item :label="$t('密码')" prop="password">
            <el-input v-model="form.password" type="password" show-password :placeholder="$t('登录密码')" autocomplete="new-password" :prefix-icon="Lock" />
          </el-form-item>
          <el-button type="primary" class="btn" :loading="loading" @click="onSubmit">{{ $t('注 册') }}</el-button>
        </el-form>
        <div class="link">
          <span>{{ $t('已有账号？') }}<router-link to="/login">{{ $t('去登录') }}</router-link></span>
          <router-link to="/">{{ $t('返回商城') }}</router-link>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onUnmounted, reactive, ref } from 'vue'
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
const form = reactive({ email: '', emailCode: '', password: '' })
const emailPattern = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
const rules = {
  email: [
    { required: true, message: tr('请输入邮箱'), trigger: 'blur' },
    { pattern: emailPattern, message: tr('邮箱格式不正确'), trigger: ['blur', 'change'] }
  ],
  emailCode: [{ required: true, message: tr('请输入邮箱验证码'), trigger: 'blur' }],
  password: [{ required: true, message: tr('请输入密码'), trigger: 'blur' }]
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
    await request.post('/auth/email-code', { email: form.email.trim(), scene: 'REGISTER' })
    ElMessage.success(tr('验证码已发送，请查收邮件'))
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

onUnmounted(() => {
  if (codeTimer) {
    clearInterval(codeTimer)
    codeTimer = null
  }
})

async function onSubmit() {
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  loading.value = true
  try {
    await request.post('/auth/register', {
      ...form,
      email: form.email.trim(),
      emailCode: form.emailCode.trim()
    })
    ElMessage.success(tr('注册成功，请登录'))
    router.push('/login')
  } finally {
    loading.value = false
  }
}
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
