<script setup>
import { nextTick, onMounted, ref } from 'vue'
import BillEntryForm from './BillEntryForm.vue'
import { notify } from '../toast'

const emit = defineEmits(['changed'])
const dialog = ref(null)
const form = ref(null)
const billId = ref(null)
const openSeq = ref(0)

function open(id = null) {
  billId.value = id ?? null
  openSeq.value += 1
  nextTick(() => dialog.value?.showModal())
}

function onCancel(event) {
  if (form.value && !form.value.allowClose()) event.preventDefault()
}

function requestDismiss() {
  const el = dialog.value
  if (!el) return
  if (typeof el.requestClose === 'function') el.requestClose()
  else if (!form.value || form.value.allowClose()) el.close()
}

function onSubmitted(message) {
  nextTick(() => {
    dialog.value?.close()
    emit('changed')
    notify(message)
  })
}

function onDialogClose() {
  openSeq.value = 0
}

onMounted(() => {
  const el = dialog.value
  if (!el || 'closedBy' in HTMLDialogElement.prototype || el.dataset.lightDismiss) return
  el.dataset.lightDismiss = 'true'
  let pressedOutside = false
  const outside = (event) => {
    const rect = el.getBoundingClientRect()
    return event.clientX < rect.left || event.clientX > rect.right || event.clientY < rect.top || event.clientY > rect.bottom
  }
  el.addEventListener('pointerdown', (event) => {
    pressedOutside = outside(event)
  })
  el.addEventListener('pointerup', (event) => {
    if (pressedOutside && outside(event)) requestDismiss()
  })
})

defineExpose({ open })
</script>

<template>
  <dialog
    ref="dialog"
    class="dialog--entry"
    closedby="any"
    aria-labelledby="entry-dialog-title"
    @cancel="onCancel"
    @close="onDialogClose"
  >
    <BillEntryForm
      v-if="openSeq"
      ref="form"
      :key="openSeq"
      :bill-id="billId"
      layout="dialog"
      heading-id="entry-dialog-title"
      @submitted="onSubmitted"
      @changed="emit('changed')"
      @cancel="requestDismiss"
    />
  </dialog>
</template>
