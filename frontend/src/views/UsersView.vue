<script setup>
import { onMounted, ref } from 'vue'
import { request } from '../api/http'
import { formatDateTime } from '../format'
import { loadMe, session } from '../session'

const users = ref([])
const roles = ref([])
const error = ref('')
const note = ref('')

async function load() {
  const data = await request('/api/users')
  users.value = data.users
  roles.value = data.roles
}

async function assign(user, event) {
  const roleId = Number(event.target.value)
  const previous = user.roleId
  if (roleId === previous) return
  const confirmSelf = user.id === session.user?.id
  if (confirmSelf && !window.confirm('你正在修改自己的角色。确认后侧栏会按新角色变化，确定继续？')) {
    event.target.value = String(previous)
    return
  }
  note.value = ''
  error.value = ''
  try {
    await request(`/api/users/${user.id}/role`, {
      method: 'PUT',
      body: JSON.stringify({ roleId, confirmSelf }),
    })
    user.roleId = roleId
    note.value = '角色已更新。对方重新打开页面后，侧栏会按新角色变化。'
    if (confirmSelf) await loadMe()
  } catch (reason) {
    event.target.value = String(previous)
    error.value = reason.message || '角色更新失败'
  }
}

onMounted(async () => {
  try {
    await load()
  } catch (reason) {
    error.value = reason.message || '用户加载失败'
  }
})
</script>

<template>
  <div class="page-head">
    <div>
      <p class="eyebrow">现有账号</p>
      <h1 id="page-title">用户列表</h1>
    </div>
  </div>
  <p class="lede">这里列出当前用户。选择角色后会立即保存。</p>
  <p v-if="error" class="note" role="alert">{{ error }}</p>
  <p v-if="note" class="note" role="status">{{ note }}</p>
  <div class="table-wrap table-wrap--fit" tabindex="0" role="region" aria-labelledby="user-caption">
    <table class="user-table">
      <caption id="user-caption">当前用户</caption>
      <thead>
        <tr>
          <th scope="col">账号</th>
          <th scope="col">姓名</th>
          <th scope="col">部门</th>
          <th scope="col">角色</th>
          <th scope="col">注册时间</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="user in users" :key="user.id">
          <th scope="row">{{ user.account }}</th>
          <td>{{ user.name }}</td>
          <td>{{ user.department }}</td>
          <td>
            <select :id="`assign-${user.id}`" :aria-label="`${user.name}的角色`" :value="user.roleId" @change="assign(user, $event)">
              <option v-for="role in roles" :key="role.id" :value="role.id">{{ role.name }}</option>
            </select>
          </td>
          <td>{{ user.createdAt ? formatDateTime(user.createdAt) : '' }}</td>
        </tr>
      </tbody>
    </table>
  </div>
</template>
