<script setup>
defineProps({ disabled: Boolean })
const emit = defineEmits(['choose'])
const accounts = [
  { account: 'ld', role: '领导' },
  { account: 'gly', role: '管理员' },
  { account: 'ptyh', role: '普通用户' },
]
const password = import.meta.env.VITE_LOCAL_DEMO_PASSWORD
</script>

<template>
  <h2>快速进入</h2>
  <ul class="personas">
    <li v-for="item in accounts" :key="item.account">
      <button type="button" :disabled="disabled" @click="emit('choose', item.account, password)">
        <code>{{ item.account }}</code>（{{ item.role }}）
      </button>
    </li>
  </ul>
</template>
