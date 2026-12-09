<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { downloadFile, request } from '../api/http'
import AttachmentPreviewDialog from './AttachmentPreviewDialog.vue'
import { STATUS_CLASS, STATUS_MARK } from '../constants'
import { attachLightDismiss } from '../dialog'
import { hasPerm, session } from '../session'
import { formatDateTime, formatDay, formatMoneyExact, formatMoneyOrDash } from '../format'

const dialog = ref(null)
const detail = ref(null)
const detailError = ref('')
const attachmentPreview = ref(null)
const downloadError = ref('')
let detailRequest
defineProps({
  editInPlace: { type: Boolean, default: false },
})
const emit = defineEmits(['edit'])
const editLabel = computed(() => {
  const bill = detail.value
  if (!bill || bill.userId !== session.user?.id || !hasPerm('entry')) return ''
  if (bill.status === 'DRAFT') return '编辑'
  return bill.status === 'REJECTED' ? '修改并再次提交' : ''
})

function reset() {
  detailRequest?.abort()
}

async function open(bill) {
  reset()
  const controller = new AbortController()
  detailRequest = controller
  detail.value = null
  detailError.value = ''
  downloadError.value = ''
  dialog.value?.showModal()
  try {
    detail.value = await request(`/api/bills/${bill.id}`, { signal: controller.signal })
  } catch (reason) {
    if (!controller.signal.aborted) detailError.value = reason.message || '详情加载失败'
  }
}

async function download(file) {
  if (!detail.value) return
  downloadError.value = ''
  try {
    await downloadFile(`/api/bills/${detail.value.id}/attachments/${file.id}`, file.originalName)
  } catch {
    downloadError.value = '附件下载失败，请重试。'
  }
}

function close() {
  dialog.value?.close()
}

defineExpose({ open, close })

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
      <div><dt>实际费用</dt><dd class="num">{{ formatMoneyExact(detail.amount) }}</dd></div>
      <div><dt>替票费用</dt><dd class="num">{{ formatMoneyOrDash(detail.substituteAmount) }}</dd></div>
      <div><dt>发票号码</dt><dd>{{ detail.invoiceNo || '-' }}</dd></div>
      <div><dt>支付方式</dt><dd>{{ detail.paymentMethod }}</dd></div>
      <div><dt>事由</dt><dd>{{ detail.reason }}</dd></div>
      <div>
        <dt>状态</dt>
        <dd><span class="status" :class="STATUS_CLASS[detail.status]"><span aria-hidden="true">{{ STATUS_MARK[detail.status] }}</span>{{ detail.statusLabel }}</span></dd>
      </div>
      <div v-if="detail.overageNote"><dt>超标说明</dt><dd>{{ detail.overageNote }}</dd></div>
      <div v-if="detail.status === 'REJECTED'"><dt>驳回说明</dt><dd>{{ detail.rejectReason || '原单未填写驳回说明' }}</dd></div>
      <div><dt>提交时间</dt><dd>{{ detail.submittedAt ? formatDateTime(detail.submittedAt) : '未提交' }}</dd></div>
      <div v-if="detail.reviewedAt"><dt>审核</dt><dd>{{ detail.reviewerName || '未知' }}，{{ formatDateTime(detail.reviewedAt) }}</dd></div>
      <div v-if="detail.paidAt"><dt>支付</dt><dd>{{ detail.payerName || '未知' }}，{{ formatDateTime(detail.paidAt) }}</dd></div>
      <div>
        <dt>凭证</dt>
        <dd>
          <ul v-if="detail.attachments?.length" class="attachment-list">
            <li v-for="file in detail.attachments" :key="file.id">
              <span>{{ file.originalName }}<template v-if="file.invoiceNo"> · 发票 {{ file.invoiceNo }}</template></span>
              <span class="row-actions">
                <button class="button" type="button" :aria-label="`预览 ${file.originalName}`" @click="attachmentPreview?.openSaved(detail.id, file)">预览</button>
                <button class="button" type="button" :aria-label="`下载 ${file.originalName}`" @click="download(file)">下载</button>
              </span>
            </li>
          </ul>
          <span v-else>无</span>
        </dd>
      </div>
    </dl>
    <p v-if="downloadError" class="note" role="alert">{{ downloadError }}</p>
    <div class="actions">
      <button v-if="editLabel && editInPlace" class="button button--primary" type="button" @click="emit('edit', detail)">{{ editLabel }}</button>
      <router-link v-else-if="editLabel" class="button button--primary" :to="`/entry/${detail.id}`" @click="dialog?.close()">{{ editLabel }}</router-link>
      <button class="button" type="button" data-close-detail autofocus @click="dialog?.close()">关闭</button>
    </div>
  </dialog>
  <AttachmentPreviewDialog ref="attachmentPreview" />
</template>
