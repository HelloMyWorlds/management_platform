<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { downloadFile, fetchFile, request } from '../api/http'
import { STATUS_CLASS, STATUS_MARK } from '../constants'
import { attachLightDismiss } from '../dialog'
import { hasPerm, session } from '../session'
import { formatDateTime, formatDay, formatMoney } from '../format'

const dialog = ref(null)
const detail = ref(null)
const detailError = ref('')
const previewError = ref('')
const previewFile = ref(null)
const previewLoading = ref(false)
let detailRequest
let previewRequest
const editLabel = computed(() => {
  const bill = detail.value
  if (!bill || bill.userId !== session.user?.id || !hasPerm('entry')) return ''
  if (bill.status === 'DRAFT') return '编辑'
  return bill.status === 'REJECTED' ? '修改并再次提交' : ''
})

function clearPreview() {
  previewRequest?.abort()
  previewLoading.value = false
  previewError.value = ''
  if (previewFile.value) URL.revokeObjectURL(previewFile.value.url)
  previewFile.value = null
}

function reset() {
  detailRequest?.abort()
  clearPreview()
}

async function open(bill) {
  reset()
  const controller = new AbortController()
  detailRequest = controller
  detail.value = null
  detailError.value = ''
  dialog.value?.showModal()
  try {
    detail.value = await request(`/api/bills/${bill.id}`, { signal: controller.signal })
  } catch (reason) {
    if (!controller.signal.aborted) detailError.value = reason.message || '详情加载失败'
  }
}

async function preview(file) {
  if (!detail.value) return
  clearPreview()
  const controller = new AbortController()
  previewRequest = controller
  previewLoading.value = true
  try {
    const blob = await fetchFile(`/api/bills/${detail.value.id}/attachments/${file.id}`, controller.signal)
    if (!['application/pdf', 'image/png', 'image/jpeg', 'image/webp'].includes(blob.type)) {
      throw new Error('暂不支持预览此文件')
    }
    if (!controller.signal.aborted) {
      previewFile.value = { ...file, url: URL.createObjectURL(blob), isPdf: blob.type === 'application/pdf' }
    }
  } catch {
    if (!controller.signal.aborted) previewError.value = '预览失败，可以尝试下载附件。'
  } finally {
    if (!controller.signal.aborted) previewLoading.value = false
  }
}

function canPreview(name) {
  return /\.(pdf|png|jpe?g|webp)$/i.test(name || '')
}

async function download(file) {
  if (!detail.value) return
  previewError.value = ''
  try {
    await downloadFile(`/api/bills/${detail.value.id}/attachments/${file.id}`, file.originalName)
  } catch {
    previewError.value = '附件下载失败，请重试。'
  }
}

defineExpose({ open })

onMounted(() => attachLightDismiss(dialog.value))
onBeforeUnmount(reset)
</script>

<template>
  <dialog ref="dialog" closedby="any" aria-labelledby="bill-detail-title" @close="reset">
    <h1 id="bill-detail-title">账单详情</h1>
    <p v-if="detailError" class="note" role="alert">{{ detailError }}</p>
    <p v-else-if="!detail" class="lede">正在读取这张账单。</p>
    <dl v-else class="detail-list">
      <div><dt>单号</dt><dd class="num">{{ detail.billNo }}</dd></div>
      <div><dt>标题</dt><dd>{{ detail.title }}</dd></div>
      <div><dt>报销人</dt><dd>{{ detail.applicantName }}</dd></div>
      <div><dt>部门</dt><dd>{{ detail.department }}</dd></div>
      <div><dt>类型</dt><dd>{{ detail.expenseType }}</dd></div>
      <div><dt>发生日期</dt><dd><time :datetime="detail.occurredOn">{{ formatDay(detail.occurredOn) }}</time></dd></div>
      <div><dt>金额</dt><dd class="num">{{ formatMoney(detail.amount) }}</dd></div>
      <div><dt>支付方式</dt><dd>{{ detail.paymentMethod }}</dd></div>
      <div><dt>事由</dt><dd>{{ detail.reason }}</dd></div>
      <div>
        <dt>状态</dt>
        <dd><span class="status" :class="STATUS_CLASS[detail.status]"><span aria-hidden="true">{{ STATUS_MARK[detail.status] }}</span>{{ detail.statusLabel }}</span></dd>
      </div>
      <div v-if="detail.status === 'REJECTED'"><dt>驳回说明</dt><dd>{{ detail.rejectReason || '原单未填写驳回说明' }}</dd></div>
      <div><dt>提交时间</dt><dd>{{ detail.submittedAt ? formatDateTime(detail.submittedAt) : '未提交' }}</dd></div>
      <div v-if="detail.reviewedAt"><dt>审核</dt><dd>{{ detail.reviewerName || '未知' }}，{{ formatDateTime(detail.reviewedAt) }}</dd></div>
      <div v-if="detail.paidAt"><dt>支付</dt><dd>{{ detail.payerName || '未知' }}，{{ formatDateTime(detail.paidAt) }}</dd></div>
      <div>
        <dt>凭证</dt>
        <dd>
          <ul v-if="detail.attachments?.length" class="attachment-list">
            <li v-for="file in detail.attachments" :key="file.id">
              <span>{{ file.originalName }}</span>
              <span class="row-actions">
                <button v-if="canPreview(file.originalName)" class="button" type="button" :aria-label="`预览 ${file.originalName}`" @click="preview(file)">预览</button>
                <button class="button" type="button" :aria-label="`下载 ${file.originalName}`" @click="download(file)">下载</button>
              </span>
            </li>
          </ul>
          <span v-else>无</span>
        </dd>
      </div>
    </dl>
    <p v-if="previewError" class="note" role="alert">{{ previewError }}</p>
    <p v-if="previewLoading" role="status">正在加载预览。</p>
    <section v-if="previewFile" class="attachment-preview" aria-labelledby="preview-title">
      <h2 id="preview-title">{{ previewFile.originalName }}</h2>
      <object v-if="previewFile.isPdf" :data="previewFile.url" type="application/pdf" :aria-label="previewFile.originalName">
        <button class="button" type="button" @click="download(previewFile)">下载 PDF</button>
      </object>
      <img v-else :src="previewFile.url" :alt="previewFile.originalName">
      <button class="button" type="button" @click="clearPreview">收起预览</button>
    </section>
    <div class="actions">
      <router-link v-if="editLabel" class="button button--primary" :to="`/entry/${detail.id}`" @click="dialog?.close()">{{ editLabel }}</router-link>
      <button class="button" type="button" data-close-detail autofocus @click="dialog?.close()">关闭</button>
    </div>
  </dialog>
</template>
