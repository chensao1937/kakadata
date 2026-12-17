<template>
  <el-dropdown trigger="click" @command="onCommand">
    <button type="button" class="language-switch" :aria-label="$t('切换语言')">
      <span class="language-label">{{ locale === 'en-US' ? 'EN' : '中' }}</span>
      <el-icon><ArrowDown /></el-icon>
    </button>
    <template #dropdown>
      <el-dropdown-menu>
        <el-dropdown-item command="zh-CN" :disabled="locale === 'zh-CN'">简体中文</el-dropdown-item>
        <el-dropdown-item command="en-US" :disabled="locale === 'en-US'">English</el-dropdown-item>
      </el-dropdown-menu>
    </template>
  </el-dropdown>
</template>

<script setup>
import { useI18n } from 'vue-i18n'
import { setLocale } from '@/i18n'

const { locale } = useI18n()

function onCommand(value) {
  setLocale(value)
}
</script>

<style scoped>
.language-switch {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 32px;
  padding: 0 10px;
  border: 1px solid var(--color-border, #e2e8f0);
  border-radius: 8px;
  background: transparent;
  color: var(--color-text, #0f172a);
  font-size: 13px;
  cursor: pointer;
}

.language-switch:hover {
  border-color: var(--color-primary, #4f46e5);
  color: var(--color-primary, #4f46e5);
}

.language-label {
  font-weight: 600;
}
</style>
