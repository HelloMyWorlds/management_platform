<script setup>
import { computed, nextTick, onMounted, ref } from 'vue'
import { request } from '../api/http'
import { formatDateTime } from '../format'
import { loadMe, session } from '../session'

const users = ref([])
const roles = ref([])
const error = ref('')
const note = ref('')
const statusDialog = ref(null)
const statusTarget = ref(null)
const changingStatus = ref(null)
const statusFilter = ref('enabled')
const statusFilterInput = ref(null)
const visibleUsers = computed(() => users.value.filter((user) => {
  if (statusFilter.value === 'all') return true
  return (user.enabled !== false) === (statusFilter.value === 'enabled')
}))

async function confirmStatus(user) {
  statusTarget.value = user
  await nextTick()
  statusDialog.value.returnValue = ''
  statusDialog.value.showModal()
}

async function applyStatus() {
  const user = statusTarget.value
  statusTarget.value = null
  if (!user || statusDialog.value.returnValue !== 'confirm') return

  const enabled = user.enabled === false
  changingStatus.value = user.id
  note.value = ''
  error.value = ''
  try {
    await request(`/api/users/${user.id}/status`, {
      method: 'PUT',
      body: JSON.stringify({ enabled }),
    })
    user.enabled = enabled
    note.value = `账号 ${user.account} 已${enabled ? '启用' : '停用'}。`
    if (statusFilter.value !== 'all') {
      await nextTick()
      statusFilterInput.value?.focus()
    }
  } catch (reason) {
    error.value = reason.message || '账号状态更新失败'
  } finally {
    changingStatus.value = null
  }
}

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
  <p class="lede">选择角色后会立即保存。停用账号后，历史报销记录仍可查询。</p>
  <p v-if="error" class="note" role="alert">{{ error }}</p>
  <p v-if="note" class="note" role="status">{{ note }}</p>
  <div class="field">
    <label for="account-status-filter">账号状态</label>
    <select id="account-status-filter" ref="statusFilterInput" v-model="statusFilter">
      <option value="enabled">已启用</option>
      <option value="disabled">已停用</option>
      <option value="all">全部</option>
    </select>
  </div>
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
          <th scope="col">状态</th>
          <th scope="col">操作</th>
        </tr>
      </thead>
      <tbody>
        <tr v-if="!visibleUsers.length">
          <td colspan="7">当前状态下没有账号。</td>
        </tr>
        <tr v-for="user in visibleUsers" :key="user.id">
          <th scope="row">{{ user.account }}</th>
          <td>{{ user.name }}</td>
          <td>{{ user.department }}</td>
          <td>
            <select :id="`assign-${user.id}`" :aria-label="`${user.name}的角色`" :value="user.roleId" :disabled="changingStatus === user.id" @change="assign(user, $event)">
              <option v-for="role in roles" :key="role.id" :value="role.id">{{ role.name }}</option>
            </select>
          </td>
          <td>{{ user.createdAt ? formatDateTime(user.createdAt) : '' }}</td>
          <td>{{ user.enabled === false ? '已停用' : '已启用' }}</td>
          <td>
            <span v-if="user.id === session.user?.id" class="hint">当前账号</span>
            <button v-else class="button" :class="{ 'button--danger': user.enabled !== false }" type="button" :disabled="changingStatus !== null"
              :aria-label="`${user.enabled === false ? '启用' : '停用'}账号 ${user.account}`"
              @click="confirmStatus(user)">{{ user.enabled === false ? '启用' : '停用' }}</button>
          </td>
        </tr>
      </tbody>
    </table>
  </div>
  <dialog ref="statusDialog" aria-labelledby="account-status-title" aria-describedby="account-status-impact" @close="applyStatus">
    <h2 id="account-status-title">{{ statusTarget?.enabled === false ? '启用账号' : '停用账号' }}</h2>
    <p id="account-status-impact">
      <template v-if="statusTarget?.enabled === false">启用「{{ statusTarget.account }}」后，该用户可以重新登录。</template>
      <template v-else>停用「{{ statusTarget?.account }}」会使该用户退出登录。历史报销记录会保留。</template>
    </p>
    <form class="actions" method="dialog">
      <button class="button" value="cancel" autofocus>取消</button>
      <button class="button button--primary" value="confirm">{{ statusTarget?.enabled === false ? '确认启用' : '确认停用' }}</button>
    </form>
  </dialog>
</template>
