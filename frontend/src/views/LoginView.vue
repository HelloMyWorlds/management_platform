<script setup>
import { computed, defineAsyncComponent, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { homePath, login } from '../session'

const route = useRoute()
const router = useRouter()
const registered = computed(() => route.query.registered === '1')
const account = ref('')
const password = ref('')
const showPassword = ref(false)
const error = ref('')
const submitting = ref(false)
const DemoEntry = import.meta.env.DEV && import.meta.env.VITE_LOCAL_DEMO === 'true'
  ? defineAsyncComponent(() => import('../components/LocalDemoEntry.vue'))
  : null

async function signIn(accountName, credential) {
  if (submitting.value) return
  error.value = ''
  submitting.value = true
  try {
    await login(accountName, credential)
    await router.push(homePath())
  } catch (reason) {
    error.value = reason.message || '登录失败'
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
        <h1>进入报销册</h1>
        <p class="lede">登录后可查看自己的报销统计。有审核权限的人可处理待审核单据，并查看全员统计。</p>
      </div>
    </section>
    <section class="gate__form">
      <h2 id="login-title">登录</h2>
      <form method="post" action="/login" aria-labelledby="login-title" @submit.prevent="signIn(account.trim(), password)">
        <div class="field">
          <label for="account">账号</label>
          <input
            id="account"
            v-model="account"
            name="account"
            type="text"
            autocomplete="username"
            autocorrect="off"
            autocapitalize="none"
            spellcheck="false"
            enterkeyhint="next"
            required
            maxlength="32"
            data-error="account-error"
          >
          <p id="account-error" class="error-msg"><span role="img" aria-label="错误">!</span> 请填写账号。</p>
        </div>
        <div class="field">
          <label for="password">密码</label>
          <span id="password-warning" class="visually-hidden">显示后，密码会出现在屏幕上。</span>
          <div class="password-field">
            <input
              id="password"
              v-model="password"
              name="password"
              :type="showPassword ? 'text' : 'password'"
              autocomplete="current-password"
              enterkeyhint="done"
              required
              data-error="password-error"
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
          <p id="password-error" class="error-msg"><span role="img" aria-label="错误">!</span> 请填写密码。</p>
        </div>
        <div class="actions">
          <button class="button button--primary" type="submit" :disabled="submitting">登录</button>
          <p v-if="registered && !error" class="note" role="status">注册成功，请登录。</p>
          <p v-if="error" class="note" role="alert">{{ error }}</p>
        </div>
      </form>
      <p class="gate__links">还没有账号？<router-link to="/register">注册</router-link></p>
      <component :is="DemoEntry" v-if="DemoEntry" :disabled="submitting" @choose="signIn" />
    </section>
  </main>
</template>
