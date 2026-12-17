<template>
  <el-dialog
    :model-value="modelValue"
    :title="$t('修改密码')"
    width="420px"
    :close-on-click-modal="false"
    @update:model-value="onVisibleChange"
    @closed="resetForm"
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-position="top" size="large">
      <el-form-item :label="$t('当前密码')" prop="oldPassword">
        <el-input v-model="form.oldPassword" type="password" show-password :placeholder="$t('请输入当前密码')" :prefix-icon="Lock" />
      </el-form-item>
      <el-form-item :label="$t('新密码')" prop="newPassword">
        <el-input v-model="form.newPassword" type="password" show-password :placeholder="$t('6-64 位，建议使用字母与数字组合')" :prefix-icon="Lock" />
      </el-form-item>
      <el-form-item :label="$t('确认新密码')" prop="confirmPassword">
        <el-input v-model="form.confirmPassword" type="password" show-password :placeholder="$t('请再次输入新密码')" :prefix-icon="Lock" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="onVisibleChange(false)">{{ $t('取消') }}</el-button>
      <el-button type="primary" :loading="loading" @click="submit">{{ $t('确认修改') }}</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { Lock } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'
import { tr } from '@/i18n'

const props = defineProps({
  modelValue: { type: Boolean, default: false }
})
const emit = defineEmits(['update:modelValue', 'success'])

const formRef = ref()
const loading = ref(false)
const form = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })

const rules = {
  oldPassword: [{ required: true, message: tr('请输入当前密码'), trigger: 'blur' }],
  newPassword: [
    { required: true, message: tr('请输入新密码'), trigger: 'blur' },
    { min: 6, max: 64, message: tr('新密码长度须为 6-64 位'), trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: tr('请再次输入新密码'), trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        if (value !== form.newPassword) callback(new Error(tr('两次输入的密码不一致')))
        else callback()
      },
      trigger: 'blur'
    }
  ]
}

function onVisibleChange(value) {
  emit('update:modelValue', value)
}

function resetForm() {
  formRef.value?.resetFields()
  loading.value = false
}

async function submit() {
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  loading.value = true
  try {
    await request.post('/auth/change-password', {
      oldPassword: form.oldPassword,
      newPassword: form.newPassword
    })
    ElMessage.success(tr('密码修改成功，请重新登录'))
    emit('success')
    onVisibleChange(false)
  } finally {
    loading.value = false
  }
}
</script>
