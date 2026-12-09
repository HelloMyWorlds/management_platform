<script setup>
import { computed, onMounted, onUnmounted, provide, ref, shallowRef } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { DENY, NAV } from '../constants'
import { request } from '../api/http'
import { canAccessPage, hasPerm, logout, session } from '../session'
import ToastRegion from './ToastRegion.vue'

const route = useRoute()
const router = useRouter()
const accountMenu = ref(null)
const beforeSignOut = shallowRef(null)
provide('before-sign-out', beforeSignOut)
const wideQuery = window.matchMedia('(min-width: 60rem)')
const narrow = ref(!wideQuery.matches)

const denied = computed(() => {
  if (route.name === 'entry') {
    if (hasPerm('entry')) return false
    if (route.params.id && hasPerm('bills')) return false
    return true
  }
  return !canAccessPage(route.meta)
})

const denyText = computed(() => {
  if (route.name === 'entry') return DENY.entry
  if (route.name === 'company-stats') return '查看全员统计需要同时开通「统计」和「审核」权限。'
  return DENY[route.meta.perm] || '当前角色不能查看这一页。'
})

const who = computed(() => {
  if (!session.user) return ''
  const name = session.user.name || ''
  const roleName = session.user.roleName || ''
  if (!roleName || name === roleName) return `${name} 的账单`
  return `${name} · ${roleName}`
})

function current(item) {
  if (item.perm === 'entry') return route.name === 'entry'
  return route.path === item.to
}

function syncNav() {
  const wide = wideQuery.matches
  document.documentElement.classList.toggle('is-wide', wide)
  document.documentElement.classList.toggle('is-narrow', !wide)
  narrow.value = !wide
}

function placeAccountMenu() {
  const panel = accountMenu.value
  const trigger = document.querySelector('[aria-controls="logout-menu"]')
  if (!panel || !trigger) return
  const rect = trigger.getBoundingClientRect()
  const menuRect = panel.getBoundingClientRect()
  let top = rect.bottom + 6
  let left = rect.right - menuRect.width
  if (left < 8) left = 8
  if (left + menuRect.width > window.innerWidth - 8) left = window.innerWidth - menuRect.width - 8
  if (top + menuRect.height > window.innerHeight - 8) top = Math.max(8, rect.top - menuRect.height - 6)
  panel.style.insetBlockStart = `${top}px`
  panel.style.insetInlineStart = `${left}px`
  panel.style.insetInlineEnd = 'auto'
}

function onMenuToggle(event) {
  const open = event.newState === 'open'
  const trigger = document.querySelector('[aria-controls="logout-menu"]')
  if (trigger) trigger.setAttribute('aria-expanded', open ? 'true' : 'false')
  if (!open) return
  placeAccountMenu()
  requestAnimationFrame(placeAccountMenu)
}

async function signOut() {
  if (beforeSignOut.value && !beforeSignOut.value()) return
  await logout()
  await router.replace('/login')
}

const notices = ref([])
const openNotices = computed(() => notices.value.filter((item) => !item.doneAt))
const unread = computed(() => openNotices.value.filter((item) => !item.readAt).length)

async function loadNotices() {
  if (!session.user) return
  try {
    notices.value = await request('/api/notices')
  } catch {
    notices.value = []
  }
}

async function openNotice(item) {
  try {
    await request(`/api/notices/${item.id}/read`, { method: 'POST' })
  } catch {
    // 跳转仍然继续。
  }
  const target = hasPerm('review') || hasPerm('pay') ? '/review' : '/bills'
  router.push({ path: target, query: { open: item.billId } })
}

onMounted(() => {
  syncNav()
  loadNotices()
  wideQuery.addEventListener('change', syncNav)
  accountMenu.value?.addEventListener('toggle', onMenuToggle)
})

onUnmounted(() => {
  wideQuery.removeEventListener('change', syncNav)
  accountMenu.value?.removeEventListener('toggle', onMenuToggle)
})
</script>

<template>
  <a class="skip" href="#content">跳到内容</a>
  <div class="shell">
    <aside id="site-menu" class="rail" :popover="narrow ? 'auto' : undefined">
      <router-link class="brand" to="/">
        <span class="brand__seal" aria-hidden="true">账</span>
        <span>
          <span class="brand__name">账单报销</span>
          <span class="brand__sub">报销册</span>
        </span>
      </router-link>
      <nav aria-label="主导航">
        <ul>
          <li v-for="item in NAV" :key="item.to" :hidden="!canAccessPage(item)">
            <router-link :to="item.to" :aria-current="current(item) ? 'page' : undefined">{{ item.label }}</router-link>
          </li>
        </ul>
      </nav>
    </aside>
    <div class="workspace">
      <header class="topbar">
        <button class="menu-button" type="button" popovertarget="site-menu" popovertargetaction="toggle" aria-controls="site-menu">菜单</button>
        <p class="topbar__title">账单报销</p>
        <div class="who">
          <details class="account">
            <summary>待办<span v-if="unread"> {{ unread }}</span></summary>
            <ul>
              <li v-if="!openNotices.length">暂无通知</li>
              <li v-for="item in openNotices" :key="item.id">
                <button type="button" @click="openNotice(item)">{{ item.title }}</button>
              </li>
            </ul>
          </details>
          <div class="account">
            <button
              class="account__trigger"
              type="button"
              popovertarget="logout-menu"
              popovertargetaction="toggle"
              aria-controls="logout-menu"
              aria-expanded="false"
            >
              <span class="account__avatar" aria-hidden="true">{{ session.user?.name?.charAt(0) }}</span>
              <span>{{ who }}</span>
            </button>
            <div id="logout-menu" ref="accountMenu" class="account__menu" popover="auto">
              <button class="button" type="button" @click="signOut">退出登录</button>
            </div>
          </div>
        </div>
      </header>
      <main id="content">
        <p v-if="denied" role="status">{{ denyText }}</p>
        <router-view v-else />
      </main>
      <ToastRegion />
    </div>
  </div>
</template>
