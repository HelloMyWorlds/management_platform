<script setup>
import { onMounted, reactive, ref } from 'vue'
import { request } from '../api/http'
import { DEPARTMENTS, EXPENSE_TYPES, EXTRA_PERMISSIONS, PERMISSION_NAV } from '../constants'
import { attachLightDismiss } from '../dialog'
import { loadMe, session } from '../session'

const roles = ref([])
const error = ref('')
const note = ref('')
const dialog = ref(null)
const dialogNote = ref('')
const name = ref('')
const checked = ref([])
const editingId = ref(null)
const nameInput = ref(null)

const permissionChoices = [...PERMISSION_NAV, ...EXTRA_PERMISSIONS]
const rules = ref([])
const policies = ref([])
const ruleForm = reactive({ department: '', minAmount: '0', levels: '1' })
const policyForm = reactive({ expenseType: '差旅', singleLimit: '', monthlyLimit: '', requireAttachment: false })

function names(permissions) {
  const labels = permissionChoices.filter((item) => permissions.includes(item.perm)).map((item) => item.label)
  return labels.length ? labels.join('、') : '未开放栏目'
}

async function load() {
  roles.value = await request('/api/roles')
  rules.value = await request('/api/settings/approval-rules')
  policies.value = await request('/api/settings/policies')
}

function openDialog(role) {
  editingId.value = role?.id || null
  name.value = role?.name || ''
  checked.value = role ? [...role.permissions] : ['stats', 'bills', 'entry']
  dialogNote.value = ''
  dialog.value?.showModal()
  nameInput.value?.focus()
}

async function save() {
  dialogNote.value = ''
  const trimmed = name.value.trim()
  if (!trimmed) {
    dialogNote.value = '角色名称不能为空。'
    nameInput.value?.focus()
    return
  }
  const body = JSON.stringify({ name: trimmed, permissions: checked.value })
  try {
    if (editingId.value) {
      await request(`/api/roles/${editingId.value}`, { method: 'PUT', body })
      note.value = `已保存「${trimmed}」。`
    } else {
      await request('/api/roles', { method: 'POST', body })
      note.value = `已新增「${trimmed}」。`
    }
    dialog.value?.close()
    await load()
    await loadMe()
  } catch (reason) {
    dialogNote.value = reason.message || '保存失败'
  }
}

async function remove(role) {
  note.value = ''
  error.value = ''
  let members = []
  try {
    members = await request(`/api/roles/${role.id}/users`)
  } catch (reason) {
    error.value = reason.message || '无法读取受影响的用户'
    return
  }
  const impact = members.length
    ? `以下 ${members.length} 名用户会改挂到其他角色：${members.join('、')}。`
    : '当前没有用户使用这个角色。'
  if (!window.confirm(`确定删除「${role.name}」？\n\n${impact}`)) return
  try {
    const result = await request(`/api/roles/${role.id}`, { method: 'DELETE' })
    note.value = `已删除该角色，原用户改到「${result.fallbackName}」。`
    await load()
    await loadMe()
  } catch (reason) {
    error.value = reason.message || '删除失败'
  }
}

async function addRule() {
  await request('/api/settings/approval-rules', {
    method: 'POST',
    body: JSON.stringify({
      department: ruleForm.department,
      minAmount: ruleForm.minAmount,
      levels: Number(ruleForm.levels),
    }),
  })
  rules.value = await request('/api/settings/approval-rules')
}

async function removeRule(rule) {
  await request(`/api/settings/approval-rules/${rule.id}`, { method: 'DELETE' })
  rules.value = rules.value.filter((item) => item.id !== rule.id)
}

async function savePolicy() {
  await request('/api/settings/policies', {
    method: 'POST',
    body: JSON.stringify({
      expenseType: policyForm.expenseType,
      singleLimit: policyForm.singleLimit === '' ? null : policyForm.singleLimit,
      monthlyLimit: policyForm.monthlyLimit === '' ? null : policyForm.monthlyLimit,
      requireAttachment: policyForm.requireAttachment ? 1 : 0,
    }),
  })
  policies.value = await request('/api/settings/policies')
}

onMounted(async () => {
  attachLightDismiss(dialog.value)
  try {
    await load()
  } catch (reason) {
    error.value = reason.message || '角色加载失败'
  }
})
</script>

<template>
  <div class="page-head">
    <div>
      <p class="eyebrow">角色</p>
      <h1 id="page-title">角色列表</h1>
    </div>
    <button class="button button--primary" type="button" @click="openDialog(null)">新增角色</button>
  </div>
  <p class="lede">先看现有角色。编辑时再改名称和能看见的栏目。</p>
  <p v-if="error" class="note" role="alert">{{ error }}</p>
  <p v-if="note" class="note" role="status">{{ note }}</p>
  <div class="table-wrap table-wrap--fit" tabindex="0" role="region" aria-labelledby="role-caption">
    <table class="role-table">
      <caption id="role-caption">当前角色</caption>
      <thead>
        <tr>
          <th scope="col">角色</th>
          <th scope="col">可见栏目</th>
          <th scope="col">操作</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="role in roles" :key="role.id">
          <th scope="row">{{ role.name }}</th>
          <td>{{ names(role.permissions) }}</td>
          <td>
            <div class="row-actions">
              <button class="button" type="button" @click="openDialog(role)">编辑</button>
              <button class="button" type="button" @click="remove(role)">删除</button>
            </div>
          </td>
        </tr>
      </tbody>
    </table>
  </div>
  <dialog ref="dialog" closedby="any" aria-labelledby="role-dialog-title">
    <h1 id="role-dialog-title">{{ editingId ? '编辑角色' : '新增角色' }}</h1>
    <form @submit.prevent="save">
      <div class="field">
        <label for="dialog-role-name">名称</label>
        <input id="dialog-role-name" ref="nameInput" v-model="name" name="role-name" type="text" maxlength="12" autocomplete="off" enterkeyhint="next">
      </div>
      <fieldset>
        <legend>栏目权限</legend>
        <div id="dialog-perms" class="choices">
          <span v-for="item in permissionChoices" :key="item.perm" class="choice">
            <input :id="`dialog-perm-${item.perm}`" v-model="checked" type="checkbox" :value="item.perm">
            <label :for="`dialog-perm-${item.perm}`">{{ item.label }}</label>
          </span>
        </div>
      </fieldset>
      <p v-if="dialogNote" class="note" role="status">{{ dialogNote }}</p>
      <div class="actions">
        <button class="button" type="button" @click="dialog?.close()">取消</button>
        <button class="button button--primary" type="submit">保存</button>
      </div>
    </form>
  </dialog>
  <p v-if="session.user" class="visually-hidden">当前角色 {{ session.user.roleName }}</p>
  <section>
    <h2>审批级数</h2>
    <p class="lede">未配置时维持一级。部门留空表示全部部门。金额达到下限才适用，取匹配规则里最高级数，最多两级。</p>
    <ul>
      <li v-for="rule in rules" :key="rule.id">
        {{ rule.department || '全部部门' }}，金额不低于 {{ rule.minAmount }}，{{ rule.levels }} 级
        <button class="button" type="button" @click="removeRule(rule)">删除</button>
      </li>
    </ul>
    <form class="filters" @submit.prevent="addRule">
      <div class="field">
        <label for="rule-dept">部门</label>
        <select id="rule-dept" v-model="ruleForm.department">
          <option value="">全部部门</option>
          <option v-for="item in DEPARTMENTS" :key="item" :value="item">{{ item }}</option>
        </select>
      </div>
      <div class="field">
        <label for="rule-amount">金额下限</label>
        <input id="rule-amount" v-model="ruleForm.minAmount" inputmode="decimal" required>
      </div>
      <div class="field">
        <label for="rule-levels">级数</label>
        <select id="rule-levels" v-model="ruleForm.levels">
          <option value="1">1 级</option>
          <option value="2">2 级</option>
        </select>
      </div>
      <button class="button button--primary" type="submit">添加规则</button>
    </form>
  </section>
  <section>
    <h2>费用政策</h2>
    <p class="lede">未配置的类型仍按现有规则。限额留空表示不限制。超标时提交人必须填写超标说明。</p>
    <ul>
      <li v-for="policy in policies" :key="policy.id">
        {{ policy.expenseType }}，单笔 {{ policy.singleLimit ?? '不限' }}，月度 {{ policy.monthlyLimit ?? '不限' }}
      </li>
    </ul>
    <form class="filters" @submit.prevent="savePolicy">
      <div class="field">
        <label for="policy-type">类型</label>
        <select id="policy-type" v-model="policyForm.expenseType">
          <option v-for="item in EXPENSE_TYPES" :key="item" :value="item">{{ item }}</option>
        </select>
      </div>
      <div class="field">
        <label for="policy-single">单笔限额</label>
        <input id="policy-single" v-model="policyForm.singleLimit" inputmode="decimal">
      </div>
      <div class="field">
        <label for="policy-month">月度限额</label>
        <input id="policy-month" v-model="policyForm.monthlyLimit" inputmode="decimal">
      </div>
      <button class="button button--primary" type="submit">保存政策</button>
    </form>
  </section>
</template>
