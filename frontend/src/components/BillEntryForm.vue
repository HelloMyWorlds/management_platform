<script setup>
import { computed, inject, onBeforeUnmount, onMounted, reactive, ref, useId, watch } from 'vue'
import { onBeforeRouteLeave, onBeforeRouteUpdate, useRouter } from 'vue-router'
import { downloadFile, request } from '../api/http'
import AttachmentPreviewDialog from './AttachmentPreviewDialog.vue'
import { EXPENSE_TYPES, PAYMENTS } from '../constants'
import { formatFileSize, todayInShanghai } from '../format'
import { hasPerm, session } from '../session'
import { notify } from '../toast'

const props = defineProps({
  billId: { type: [Number, String], default: null },
  layout: { type: String, default: 'page' },
  headingId: { type: String, default: 'page-title' },
})
const emit = defineEmits(['submitted', 'changed', 'cancel'])

const router = useRouter()
const beforeSignOut = inject('before-sign-out', null)
const uid = useId()
const form = ref(null)
const attachmentPreview = ref(null)
const bill = ref(null)
const pending = ref([])
const pendingInvoices = ref([])
const error = ref('')
const note = ref('')
const submitting = ref(false)
const pendingAction = ref('')
const savedFields = ref('')
const loading = ref(false)
const errorLoading = ref(false)
const dragging = ref(false)
let internalNavigation = false
let loadSeq = 0
const fields = reactive({
  title: '',
  expenseType: '差旅',
  occurredOn: '',
  amount: '',
  substituteAmount: '',
  invoiceNo: '',
  paymentMethod: '个人垫付',
  reason: '',
  overageNote: '',
})

const today = ref(todayInShanghai())
const dirty = computed(() => JSON.stringify(fields) !== savedFields.value || pending.value.length > 0)
const owned = computed(() => !bill.value || bill.value.userId === session.user?.id)
const editable = computed(() => !bill.value || ['DRAFT', 'REJECTED'].includes(bill.value.status))
const canEdit = computed(() => !loading.value && !errorLoading.value && owned.value && editable.value && hasPerm('entry'))

function fid(name) {
  return `${uid}-${name}`
}

function allowClose() {
  if (internalNavigation || !session.user) return true
  if (submitting.value) {
    note.value = '正在保存，请稍候。'
    return false
  }
  return !dirty.value || window.confirm('还有未保存的内容，确定离开？')
}

function leaveGuard() {
  return allowClose()
}

onBeforeRouteLeave(leaveGuard)
onBeforeRouteUpdate((to, from) => to.params.id === from.params.id || leaveGuard())

function beforeUnload(event) {
  if (submitting.value || dirty.value) {
    event.preventDefault()
    event.returnValue = ''
  }
}

onMounted(() => {
  if (beforeSignOut) beforeSignOut.value = leaveGuard
  window.addEventListener('beforeunload', beforeUnload)
})
onBeforeUnmount(() => {
  if (beforeSignOut?.value === leaveGuard) beforeSignOut.value = null
  window.removeEventListener('beforeunload', beforeUnload)
})

function fill(next) {
  fields.title = next?.title || ''
  fields.expenseType = next?.expenseType || '差旅'
  fields.occurredOn = next?.occurredOn || ''
  fields.amount = next?.amount == null ? '' : Number(next.amount).toFixed(2)
  fields.substituteAmount = next?.substituteAmount == null ? '' : Number(next.substituteAmount).toFixed(2)
  fields.invoiceNo = next?.invoiceNo || ''
  fields.paymentMethod = next?.paymentMethod || '个人垫付'
  fields.reason = next?.reason || ''
  fields.overageNote = next?.overageNote || ''
  savedFields.value = JSON.stringify(fields)
}

function currentId() {
  if (props.billId == null || props.billId === '') return null
  const id = Number(props.billId)
  return Number.isFinite(id) ? id : null
}

async function load(id) {
  const seq = ++loadSeq
  attachmentPreview.value?.close()
  error.value = ''
  errorLoading.value = false
  pending.value = []
  pendingInvoices.value = []
  bill.value = null
  fill(null)
  loading.value = Boolean(id)
  if (!id) return
  try {
    const data = await request(`/api/bills/${id}`)
    if (seq !== loadSeq) return
    bill.value = data
    fill(data)
  } catch (reason) {
    if (seq !== loadSeq) return
    errorLoading.value = true
    error.value = reason.message || '账单加载失败'
  } finally {
    if (seq === loadSeq) loading.value = false
  }
}

function payload(submit) {
  return {
    title: fields.title.trim(),
    expenseType: fields.expenseType,
    occurredOn: fields.occurredOn,
    amount: fields.amount.trim(),
    substituteAmount: fields.substituteAmount.trim() || null,
    invoiceNo: fields.invoiceNo.trim(),
    paymentMethod: fields.paymentMethod,
    reason: fields.reason.trim(),
    overageNote: fields.overageNote.trim(),
    submit,
  }
}

function addFiles(list) {
  dragging.value = false
  if (submitting.value) return
  const next = [...pending.value]
  for (const file of list) {
    const extension = file.name.split('.').pop()?.toLowerCase()
    if (!['pdf', 'jpg', 'jpeg', 'png', 'webp'].includes(extension)) {
      error.value = '只支持 PDF、JPG、PNG 和 WEBP'
      continue
    }
    if (file.size > 10 * 1024 * 1024) {
      error.value = '文件不能超过 10MB'
      continue
    }
    next.push(file)
    pendingInvoices.value.push('')
  }
  pending.value = next
}

function onPick(event) {
  addFiles(event.target.files || [])
  event.target.value = ''
}

function onDragLeave(event) {
  if (!event.currentTarget.contains(event.relatedTarget)) dragging.value = false
}

function blockNativeValidity() {}

function pageFeedback(message, tone = 'ok') {
  if (tone === 'err') error.value = message
  else note.value = message
  // 弹层还开着时，失败留在表单里；成功先排队，等弹层关掉再弹出，避免提示被挡住。
  if (tone === 'err' && props.layout === 'dialog') return
  notify(message, tone)
}

async function save(submit) {
  if (!canEdit.value || submitting.value) return
  today.value = todayInShanghai()
  const occurred = form.value?.querySelector('[name="occurred"]')
  if (occurred) occurred.max = today.value
  if (!form.value.reportValidity()) return
  if (submit && !fields.invoiceNo.trim()) {
    error.value = '提交前请填写发票号码'
    form.value.querySelector('[name="invoiceNo"]')?.focus()
    return
  }
  if (submit && !(bill.value?.attachments?.length || pending.value.length)) {
    error.value = '提交前请先上传发票或收据'
    return
  }
  error.value = ''
  note.value = ''
  submitting.value = true
  pendingAction.value = submit ? 'submit' : 'draft'
  try {
    const id = bill.value?.id
    const hasFiles = pending.value.length > 0
    bill.value = await request(id ? `/api/bills/${id}` : '/api/bills', {
      method: id ? 'PUT' : 'POST',
      body: JSON.stringify(payload(submit && !hasFiles)),
    })
    fill(bill.value)
    const savedId = bill.value.id
    if (!id && props.layout === 'page') {
      internalNavigation = true
      await router.replace(`/entry/${savedId}`)
      internalNavigation = false
    }

    while (pending.value.length) {
      const body = new FormData()
      body.append('file', pending.value[0])
      const attachment = await request(`/api/bills/${savedId}/attachments`, { method: 'POST', body })
      const invoiceNo = pendingInvoices.value[0]?.trim()
      if (invoiceNo) {
        await request(`/api/bills/${savedId}/attachments/${attachment.id}/invoice`, {
          method: 'PUT',
          body: JSON.stringify({ invoiceNo }),
        })
        attachment.invoiceNo = invoiceNo
      }
      if (!bill.value.attachments) bill.value.attachments = []
      bill.value.attachments.push(attachment)
      pending.value.shift()
      pendingInvoices.value.shift()
    }
    if (submit && hasFiles) {
      bill.value = await request(`/api/bills/${savedId}/submit`, { method: 'POST' })
    }
    if (submit) {
      const message = '已提交，等待审核'
      if (props.layout === 'dialog') emit('submitted', message)
      else {
        internalNavigation = true
        await router.push('/bills')
        notify(message)
      }
    } else {
      pageFeedback(bill.value.status === 'REJECTED' ? '修改已保存，可以再次提交审核。' : '草稿已保存。')
      emit('changed')
    }
  } catch (reason) {
    pageFeedback(reason.message || '保存失败', 'err')
  } finally {
    internalNavigation = false
    submitting.value = false
    pendingAction.value = ''
  }
}

async function saveInvoice(file) {
  if (!bill.value?.id || !canEdit.value) return
  try {
    await request(`/api/bills/${bill.value.id}/attachments/${file.id}/invoice`, {
      method: 'PUT',
      body: JSON.stringify({ invoiceNo: file.invoiceNo || '' }),
    })
  } catch (reason) {
    pageFeedback(reason.message || '发票号码保存失败', 'err')
  }
}

async function withdraw() {
  if (submitting.value) return
  submitting.value = true
  pendingAction.value = 'withdraw'
  error.value = ''
  note.value = ''
  try {
    await request(`/api/bills/${bill.value.id}/withdraw`, { method: 'POST' })
    pageFeedback('已撤回，可以继续修改。')
    await load(bill.value.id)
    emit('changed')
  } catch (reason) {
    pageFeedback(reason.message || '撤回失败', 'err')
  } finally {
    submitting.value = false
    pendingAction.value = ''
  }
}

async function removeFile(file) {
  if (submitting.value) return
  if (!window.confirm(`确定删除附件「${file.originalName}」？`)) return
  try {
    await request(`/api/bills/${bill.value.id}/attachments/${file.id}`, { method: 'DELETE' })
    bill.value.attachments = bill.value.attachments.filter((item) => item.id !== file.id)
  } catch (reason) {
    pageFeedback(reason.message || '删除附件失败', 'err')
  }
}

async function download(file) {
  try {
    await downloadFile(`/api/bills/${bill.value.id}/attachments/${file.id}`, file.originalName)
  } catch (reason) {
    pageFeedback(reason.message || '下载失败', 'err')
  }
}

watch(() => props.billId, () => {
  if (!internalNavigation) load(currentId())
}, { immediate: true })

defineExpose({ allowClose })
</script>

<template>
  <p class="eyebrow">{{ bill ? bill.billNo : '新账单' }}</p>
  <h1 :id="headingId">{{ bill ? '账单详情' : '录入账单' }}</h1>
  <p class="lede">报销人和部门使用当前账号，不能改成别人。凭证会随账单保存，不做发票识别。</p>
  <p v-if="bill?.status === 'REJECTED' && bill.rejectReason" class="note" role="status">驳回说明：{{ bill.rejectReason }}</p>
  <p v-if="error" class="note" role="alert">{{ error }}</p>
  <p v-if="note" class="note" role="status">{{ note }}</p>
  <div class="entry">
    <form
      ref="form"
      method="post"
      action="/entry"
      :aria-labelledby="headingId"
      :aria-busy="submitting"
      @invalid.capture.prevent="blockNativeValidity"
      @submit.prevent="save($event.submitter?.value === 'submit')"
    >
      <p class="req">带 * 的为必填。</p>
      <fieldset :disabled="!canEdit || submitting">
        <legend>基础信息</legend>
        <div class="field">
          <label :for="fid('title')">标题 <span aria-hidden="true">*</span></label>
          <input
            :id="fid('title')"
            v-model="fields.title"
            name="title"
            type="text"
            required
            maxlength="40"
            enterkeyhint="next"
            placeholder="用一句话写清这笔费用"
            :data-error="fid('title-error')"
            :autofocus="layout === 'dialog'"
          >
          <p :id="fid('title-error')" class="error-msg"><span role="img" aria-label="错误">!</span> 请填写标题。</p>
        </div>
        <div class="field">
          <label :for="fid('person')">报销人</label>
          <input :id="fid('person')" name="person" type="text" :value="bill?.applicantName || session.user?.name" readonly>
        </div>
        <div class="field">
          <label :for="fid('department')">部门</label>
          <input :id="fid('department')" name="department" type="text" :value="bill?.department || session.user?.department" readonly>
        </div>
        <fieldset>
          <legend>费用类型 <span aria-hidden="true">*</span></legend>
          <div class="choices">
            <span v-for="type in EXPENSE_TYPES" :key="type" class="choice">
              <input :id="fid(`type-${type}`)" v-model="fields.expenseType" name="expenseType" type="radio" :value="type" required>
              <label :for="fid(`type-${type}`)">{{ type }}</label>
            </span>
          </div>
          <span class="hint">请选择费用类型。</span>
        </fieldset>
      </fieldset>
      <fieldset :disabled="!canEdit || submitting">
        <legend>金额与事由</legend>
        <div class="pair">
          <div class="field">
            <label :for="fid('occurred')">发生日期 <span aria-hidden="true">*</span></label>
            <input
              :id="fid('occurred')"
              v-model="fields.occurredOn"
              name="occurred"
              type="date"
              required
              :max="today"
              enterkeyhint="next"
              :data-error="fid('date-error')"
            >
            <p :id="fid('date-error')" class="error-msg"><span role="img" aria-label="错误">!</span> 请选择发生日期，且日期不能晚于今天。</p>
          </div>
          <div class="field">
            <label :for="fid('amount')">实际费用（元） <span aria-hidden="true">*</span></label>
            <input
              :id="fid('amount')"
              v-model="fields.amount"
              name="amount"
              type="text"
              inputmode="decimal"
              autocomplete="transaction-amount"
              required
              pattern="(?!0+(?:\.0{1,2})?$)\d{1,10}(?:\.\d{1,2})?"
              :aria-describedby="fid('amount-hint')"
              spellcheck="false"
              enterkeyhint="next"
              placeholder="按实际支付填写，保留两位小数"
              :data-error="fid('amount-error')"
            >
            <p :id="fid('amount-error')" class="error-msg"><span role="img" aria-label="错误">!</span> 实际费用至少为 0.01 元，整数最多 10 位，小数最多两位。</p>
            <span :id="fid('amount-hint')" class="hint">按实际支付金额填写，保留两位小数。</span>
          </div>
        </div>
        <div class="pair">
          <div class="field">
            <label :for="fid('substitute')">替票费用（元）</label>
            <input
              :id="fid('substitute')"
              v-model="fields.substituteAmount"
              name="substitute"
              type="text"
              inputmode="decimal"
              autocomplete="off"
              pattern="(?!0+(?:\.0{1,2})?$)\d{1,10}(?:\.\d{1,2})?"
              spellcheck="false"
              enterkeyhint="next"
              placeholder="仅替票时填写"
              :data-error="fid('substitute-error')"
            >
            <p :id="fid('substitute-error')" class="error-msg"><span role="img" aria-label="错误">!</span> 替票费用至少为 0.01 元，最多保留两位小数。</p>
          </div>
          <div class="field">
            <label :for="fid('invoice')">发票号码 <span aria-hidden="true">*</span></label>
            <input
              :id="fid('invoice')"
              v-model="fields.invoiceNo"
              name="invoiceNo"
              type="text"
              maxlength="40"
              autocomplete="off"
              spellcheck="false"
              enterkeyhint="next"
              placeholder="发票右上角号码"
              :aria-describedby="fid('invoice-hint')"
            >
            <span :id="fid('invoice-hint')" class="hint">提交审核时必填。保存草稿可以先留空。</span>
          </div>
        </div>
        <fieldset>
          <legend>支付方式 <span aria-hidden="true">*</span></legend>
          <div class="choices">
            <span v-for="item in PAYMENTS" :key="item" class="choice">
              <input :id="fid(`pay-${item}`)" v-model="fields.paymentMethod" name="payment" type="radio" :value="item" required>
              <label :for="fid(`pay-${item}`)">{{ item }}</label>
            </span>
          </div>
        </fieldset>
        <div class="field">
          <label :for="fid('reason')">事由 <span aria-hidden="true">*</span></label>
          <textarea
            :id="fid('reason')"
            v-model="fields.reason"
            name="reason"
            required
            maxlength="200"
            enterkeyhint="done"
            placeholder="写清时间、对象和用途"
            :data-error="fid('reason-error')"
          ></textarea>
          <p :id="fid('reason-error')" class="error-msg"><span role="img" aria-label="错误">!</span> 请填写事由。</p>
        </div>
        <div class="field">
          <label :for="fid('overage')">超标说明</label>
          <textarea
            :id="fid('overage')"
            v-model="fields.overageNote"
            name="overage"
            maxlength="200"
            rows="3"
            placeholder="超标时必填说明"
          ></textarea>
          <span class="hint">金额超过该类型限额时必填。未超标可以留空。</span>
        </div>
      </fieldset>
      <div v-if="canEdit" class="actions">
        <button v-if="layout === 'dialog'" class="button" type="button" :disabled="submitting" @click="emit('cancel')">取消</button>
        <router-link v-else class="button" to="/bills">返回列表</router-link>
        <button class="button" type="submit" :disabled="submitting">{{ pendingAction === 'draft' ? '处理中…' : '保存草稿' }}</button>
        <button class="button button--primary" type="submit" value="submit" :disabled="submitting">{{ pendingAction === 'submit' ? '处理中…' : '提交审核' }}</button>
      </div>
      <div v-else-if="bill?.status === 'PENDING' && owned && hasPerm('entry')" class="actions">
        <button v-if="layout === 'dialog'" class="button" type="button" :disabled="submitting" @click="emit('cancel')">关闭</button>
        <button class="button" type="button" :disabled="submitting" @click="withdraw">{{ pendingAction === 'withdraw' ? '处理中…' : '撤回' }}</button>
      </div>
      <div v-else-if="layout === 'dialog'" class="actions">
        <button class="button" type="button" @click="emit('cancel')">关闭</button>
      </div>
    </form>
    <aside class="tray" aria-labelledby="voucher-title">
      <h2 id="voucher-title">凭证与发票</h2>
      <p class="lede">文件只作附件保存，不会自动识别发票内容。</p>
      <p v-if="canEdit" class="hint">可继续添加；删除请点附件上的删除。新选的文件不会替换已有附件。</p>
      <div
        v-if="canEdit && !submitting"
        class="drop"
        :class="{ 'drop--over': dragging }"
        @dragover.prevent="dragging = true"
        @dragleave="onDragLeave"
        @drop.prevent="addFiles($event.dataTransfer.files)"
      >
        <p>将发票或收据拖到这里</p>
        <p class="lede">支持 PDF、JPG、PNG 和 WEBP，可多选，单个文件不超过 10MB。</p>
        <ul v-if="pending.length" class="drop__files">
          <li v-for="(file, index) in pending" :key="`${file.name}-${file.size}-${index}`">
            {{ file.name }} · {{ formatFileSize(file.size) }}
          </li>
        </ul>
        <label class="button" :for="fid('voucher')">选择文件</label>
        <input
          :id="fid('voucher')"
          class="visually-hidden"
          type="file"
          multiple
          accept=".pdf,.jpg,.jpeg,.png,.webp,application/pdf,image/jpeg,image/png,image/webp"
          @change="onPick"
        >
      </div>
      <ul class="slips">
        <li v-for="file in bill?.attachments || []" :key="file.id">
          <p class="slips__kind"><span aria-hidden="true">附</span>{{ file.originalName }}</p>
          <p class="lede">{{ formatFileSize(file.sizeBytes) }}</p>
          <label class="field" :for="fid(`invoice-${file.id}`)">发票号码
            <input
              :id="fid(`invoice-${file.id}`)"
              v-model="file.invoiceNo"
              type="text"
              maxlength="40"
              placeholder="发票右上角号码"
              autocomplete="off"
              :readonly="!canEdit"
              @change="saveInvoice(file)"
            >
          </label>
          <div class="row-actions">
            <button class="button" type="button" :aria-label="`预览 ${file.originalName}`"
              @click="attachmentPreview?.openSaved(bill.id, file)">预览</button>
            <button class="button" type="button" @click="download(file)">下载</button>
            <button v-if="canEdit" class="button button--danger" type="button" :disabled="submitting" @click="removeFile(file)">删除</button>
          </div>
        </li>
        <li v-for="(file, index) in pending" :key="`${file.name}-${index}`">
          <p class="slips__kind"><span aria-hidden="true">新</span>{{ file.name }}</p>
          <p class="lede">尚未上传，保存账单时才会提交。{{ formatFileSize(file.size) }}</p>
          <label class="field" :for="fid(`pending-invoice-${index}`)">发票号码
            <input
              :id="fid(`pending-invoice-${index}`)"
              v-model="pendingInvoices[index]"
              type="text"
              maxlength="40"
              placeholder="发票右上角号码"
              autocomplete="off"
            >
          </label>
          <div class="row-actions">
            <button class="button" type="button" :aria-label="`预览 ${file.name}`"
              @click="attachmentPreview?.openLocal(file)">预览</button>
            <button class="button" type="button" :disabled="submitting" @click="pending.splice(index, 1); pendingInvoices.splice(index, 1)">移除</button>
          </div>
        </li>
      </ul>
    </aside>
  </div>
  <Teleport to="body">
    <AttachmentPreviewDialog ref="attachmentPreview" />
  </Teleport>
</template>
