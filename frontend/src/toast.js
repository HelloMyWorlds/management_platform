import { reactive } from 'vue'

export const toastState = reactive({ items: [] })

const queue = []
let sequence = 0
let lastFocus = null
let hooked = false

function modalOpen() {
  return Boolean(document.querySelector('dialog[open]'))
}

function announce(message) {
  if (typeof document.ariaNotify === 'function') document.ariaNotify(message)
  const live = document.getElementById('toast-live')
  if (!live) return
  live.textContent = ''
  window.setTimeout(() => {
    live.textContent = message
  }, 30)
}

function region() {
  return document.getElementById('toast-region')
}

function showRegion() {
  const node = region()
  if (!node || typeof node.showPopover !== 'function') return
  if (!node.matches(':popover-open')) node.showPopover()
}

function hideRegion() {
  const node = region()
  if (!node || typeof node.hidePopover !== 'function') return
  if (node.matches(':popover-open')) node.hidePopover()
}

function arm(item) {
  const wait = () => {
    const node = document.getElementById(`toast-${item.id}`)
    if (node?.contains(document.activeElement)) {
      item.timer = window.setTimeout(wait, 800)
      return
    }
    dismissToast(item.id)
  }
  item.timer = window.setTimeout(wait, 2800)
}

function push(message, tone) {
  if (document.activeElement instanceof HTMLElement && !document.activeElement.closest('.toasts')) {
    lastFocus = document.activeElement
  }
  const item = { id: ++sequence, message, tone }
  toastState.items.push(item)
  announce(message)
  arm(item)
  window.setTimeout(showRegion, 0)
}

function flush() {
  if (modalOpen() || !queue.length) return
  const pending = queue.splice(0, queue.length)
  pending.forEach((item) => push(item.message, item.tone))
}

function ensureHook() {
  if (hooked) return
  hooked = true
  document.addEventListener('close', (event) => {
    if (event.target instanceof HTMLDialogElement) window.setTimeout(flush, 0)
  }, true)
}

export function notify(message, tone = 'ok') {
  if (!message) return
  ensureHook()
  if (modalOpen()) {
    queue.push({ message, tone })
    return
  }
  push(message, tone)
}

export function dismissToast(id) {
  const index = toastState.items.findIndex((item) => item.id === id)
  if (index < 0) return
  window.clearTimeout(toastState.items[index].timer)
  const node = document.getElementById(`toast-${id}`)
  const focused = Boolean(node?.contains(document.activeElement))
  toastState.items.splice(index, 1)
  if (!toastState.items.length) hideRegion()
  if (!focused) return
  window.setTimeout(() => {
    const next = toastState.items[0]
    const button = next && document.querySelector(`#toast-${next.id} button`)
    if (button instanceof HTMLElement) button.focus()
    else lastFocus?.focus?.()
  }, 0)
}

export async function copyText(text, success = `已复制 ${text}`) {
  try {
    if (!navigator.clipboard?.writeText) throw new Error('clipboard')
    await navigator.clipboard.writeText(text)
    notify(success)
  } catch {
    notify('复制失败，内容仍在页面上，可以手动选择', 'err')
  }
}
