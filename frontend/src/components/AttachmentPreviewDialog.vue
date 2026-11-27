<script setup>
import { onBeforeUnmount, onMounted, ref, shallowRef, useId } from 'vue'
import { downloadFile, fetchFile, saveFile } from '../api/http'
import { attachLightDismiss } from '../dialog'

const titleId = useId()
const dialog = ref(null)
const selected = shallowRef(null)
const resource = shallowRef(null)
const loading = ref(false)
const previewError = ref('')
const downloadError = ref('')
let pendingRequest

const imageTypes = ['image/jpeg', 'image/png', 'image/webp']
const localTypes = {
  pdf: 'application/pdf',
  jpg: 'image/jpeg',
  jpeg: 'image/jpeg',
  png: 'image/png',
  webp: 'image/webp',
}
const canEmbedPdf = globalThis.navigator?.pdfViewerEnabled !== false

function reset() {
  pendingRequest?.abort()
  pendingRequest = undefined
  if (resource.value) URL.revokeObjectURL(resource.value.url)
  resource.value = null
  selected.value = null
  loading.value = false
  previewError.value = ''
  downloadError.value = ''
}

function close() {
  dialog.value?.close()
  reset()
}

function onClose() {
  if (!dialog.value?.open) reset()
}

function showResource(blob) {
  const type = blob.type.split(';', 1)[0].trim()
  const isPdf = type === 'application/pdf'
  if (!imageTypes.includes(type) && !isPdf) {
    previewError.value = '暂不支持预览此文件。'
    return
  }
  resource.value = { blob, isPdf, url: URL.createObjectURL(blob) }
}

async function open(attachment) {
  reset()
  selected.value = attachment
  if (!dialog.value.open) dialog.value.showModal()
  dialog.value.scrollTop = 0

  if (attachment.file) {
    const file = attachment.file
    const suffix = file.name.split('.').pop()?.toLowerCase()
    const type = localTypes[suffix]
    // 部分浏览器不为本地文件提供 MIME 类型，使用已通过录入页筛选的扩展名补全。
    const useExtension = type && (!file.type || file.type === 'application/octet-stream' || file.type === 'image/jpg')
    showResource(useExtension ? file.slice(0, file.size, type) : file)
    return
  }

  const controller = new AbortController()
  pendingRequest = controller
  loading.value = true
  try {
    const blob = await fetchFile(attachment.path, controller.signal)
    if (!controller.signal.aborted) showResource(blob)
  } catch (error) {
    if (controller.signal.aborted) return
    previewError.value = error.status === 403
      ? '你没有权限查看此附件。'
      : '附件预览失败，请重试或下载文件。'
  } finally {
    if (!controller.signal.aborted) {
      loading.value = false
      pendingRequest = undefined
    }
  }
}

function openSaved(billId, file) {
  return open({
    name: file.originalName,
    path: `/api/bills/${billId}/attachments/${file.id}`,
  })
}

function openLocal(file) {
  return open({ name: file.name, file })
}

async function download() {
  const attachment = selected.value
  if (!attachment?.path) return
  downloadError.value = ''
  try {
    if (resource.value) {
      saveFile(resource.value.blob, attachment.name)
    } else {
      await downloadFile(attachment.path, attachment.name)
    }
  } catch {
    if (selected.value === attachment) downloadError.value = '附件下载失败，请重试。'
  }
}

defineExpose({ openSaved, openLocal, close })

onMounted(() => attachLightDismiss(dialog.value))
onBeforeUnmount(reset)
</script>

<template>
  <dialog ref="dialog" class="attachment-preview" closedby="any" :aria-labelledby="titleId" @close="onClose">
    <h1 :id="titleId">附件预览</h1>
    <p v-if="selected" class="attachment-preview__name">{{ selected.name }}</p>
    <div class="actions">
      <button class="button" type="button" autofocus @click="close">关闭</button>
      <button v-if="selected?.path" class="button" type="button" :disabled="loading" @click="download">下载</button>
    </div>
    <p v-if="downloadError" class="note" role="alert">{{ downloadError }}</p>
    <p v-if="loading" class="note" role="status">正在加载附件。</p>
    <p v-else-if="previewError" class="note" role="alert">{{ previewError }}</p>
    <template v-else-if="resource">
      <template v-if="resource.isPdf">
        <object v-if="canEmbedPdf" :data="resource.url" type="application/pdf" :aria-label="selected.name">
          <p class="note">当前浏览器无法内嵌 PDF。</p>
        </object>
        <p v-else class="note">当前浏览器无法内嵌 PDF。</p>
        <a :href="resource.url" target="_blank" rel="noopener">在新标签页打开 PDF</a>
      </template>
      <img v-else :key="resource.url" :src="resource.url" :alt="selected.name" @error="previewError = '图片无法显示，请检查文件是否完整。'">
    </template>
  </dialog>
</template>
