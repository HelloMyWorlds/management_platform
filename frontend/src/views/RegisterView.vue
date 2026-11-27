<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { request } from '../api/http'
import { DEPARTMENTS } from '../constants'

const router = useRouter()
const name = ref('')
const department = ref('')
const account = ref('')
const password = ref('')
const confirm = ref('')
const showPassword = ref(false)
const error = ref('')
const submitting = ref(false)
const confirmInput = ref(null)

function checkConfirm(expected = password.value) {
  const field = confirmInput.value
  if (!field) return true
  if (field.value && field.value !== expected) {
    field.setCustomValidity('两次密码不一致。')
    return false
  }
  field.setCustomValidity('')
  return true
}

async function onSubmit(event) {
  error.value = ''
  checkConfirm()
  if (!event.target.reportValidity()) return
  submitting.value = true
  try {
    await request('/api/auth/register', {
      method: 'POST',
      body: JSON.stringify({
        name: name.value.trim(),
        department: department.value,
        account: account.value.trim(),
        password: password.value,
      }),
    })
    router.push({ path: '/login', query: { registered: '1' } })
  } catch (reason) {
    error.value = reason.message || '注册失败'
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <main class="gate">
    <section class="gate__intro">
      <router-link class="brand" to="/login">
        <span class="brand__seal" aria-hidden="true">账</span>
        <span>
          <span class="brand__name">账单报销</span>
          <span class="brand__sub">报销册</span>
        </span>
      </router-link>
      <div>
        <p class="eyebrow">新成员</p>
        <h1>登记姓名和部门</h1>
        <p class="lede">新注册默认为普通用户。要改成其他角色，得由管理员在用户页调整。</p>
      </div>
    </section>
    <section class="gate__form">
      <h2 id="register-title">注册</h2>
      <form method="post" action="/register" aria-labelledby="register-title" @submit.prevent="onSubmit">
        <p class="req">带 * 的为必填。注册后先是普通用户。</p>
        <div class="field">
          <label for="name">姓名 <span aria-hidden="true">*</span></label>
          <input id="name" v-model="name" name="name" type="text" autocomplete="name" required maxlength="20" enterkeyhint="next" data-error="name-error">
          <p id="name-error" class="error-msg"><span role="img" aria-label="错误">!</span> 请填写姓名。</p>
        </div>
        <fieldset>
          <legend>部门 <span aria-hidden="true">*</span></legend>
          <div class="choices">
            <span v-for="item in DEPARTMENTS" :key="item" class="choice">
              <input :id="`reg-${item}`" v-model="department" name="department" type="radio" :value="item" required data-error="department-error">
              <label :for="`reg-${item}`">{{ item }}</label>
            </span>
          </div>
          <p id="department-error" class="error-msg">请选择部门。</p>
        </fieldset>
        <div class="field">
          <label for="account">账号 <span aria-hidden="true">*</span></label>
          <input
            id="account"
            v-model="account"
            name="account"
            type="text"
            autocomplete="username"
            autocorrect="off"
            autocapitalize="none"
            spellcheck="false"
            required
            maxlength="32"
            enterkeyhint="next"
            data-error="account-error"
          >
          <p id="account-error" class="error-msg"><span role="img" aria-label="错误">!</span> 请填写账号。</p>
        </div>
        <div class="field">
          <label for="password">密码 <span aria-hidden="true">*</span></label>
          <span id="password-warning" class="visually-hidden">显示后，密码会出现在屏幕上。</span>
          <span id="password-hint" class="hint">至少 8 位。</span>
          <div class="password-field">
            <input
              id="password"
              v-model="password"
              name="password"
              :type="showPassword ? 'text' : 'password'"
              autocomplete="new-password"
              required
              minlength="8"
              maxlength="64"
              aria-describedby="password-hint"
              enterkeyhint="next"
              data-error="password-error"
              @input="checkConfirm($event.target.value)"
            >
            <button
              class="password-field__toggle"
              type="button"
              :aria-pressed="showPassword"
              aria-label="显示密码"
              aria-controls="password"
              aria-describedby="password-warning"
              @click="showPassword = !showPassword"
            >
              {{ showPassword ? '隐藏' : '显示' }}
            </button>
          </div>
          <p id="password-error" class="error-msg"><span role="img" aria-label="错误">!</span> 密码至少 8 位。</p>
        </div>
        <div class="field">
          <label for="confirm">确认密码 <span aria-hidden="true">*</span></label>
          <input
            id="confirm"
            ref="confirmInput"
            v-model="confirm"
            name="confirm"
            type="password"
            autocomplete="new-password"
            required
            enterkeyhint="done"
            data-error="confirm-error"
            @input="checkConfirm()"
          >
          <p id="confirm-error" class="error-msg"><span role="img" aria-label="错误">!</span> 请再次输入相同的密码。</p>
        </div>
        <div class="actions">
          <button class="button button--primary" type="submit" :disabled="submitting">注册</button>
          <p v-if="error" class="note" role="alert">{{ error }}</p>
        </div>
      </form>
      <p class="gate__links">已有账号？<router-link to="/login">去登录</router-link></p>
    </section>
  </main>
</template>
