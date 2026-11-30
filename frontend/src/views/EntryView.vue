<script setup>
import { computed, inject, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { onBeforeRouteLeave, onBeforeRouteUpdate, useRoute, useRouter } from 'vue-router'
import { downloadFile, request } from '../api/http'
import AttachmentPreviewDialog from '../components/AttachmentPreviewDialog.vue'
import { EXPENSE_TYPES, PAYMENTS } from '../constants'
import { todayInShanghai } from '../format'
import { hasPerm, session } from '../session'

const route = useRoute()
const router = useRouter()
const beforeSignOut = inject('before-sign-out', null)
const form = ref(null)
const attachmentPreview = ref(null)
const bill = ref(null)
const pending = ref([])
const pendingInvoices = ref([])
const error = ref('')
const note = ref('')
const submitting = ref(false)
const savedFields = ref('')
const loading = ref(false)
let internalNavigation = false
let loadSeq = 0
const fields = reactive({
  title: '',
  expenseType: '差旅',
  occurredOn: '',
  amount: '',
  paymentMethod: '个人垫付',
  reason: '',
  overageNote: '',
})

const today = ref(todayInShanghai())
const dirty = computed(() => JSON.stringify(fields) !== savedFields.value || pending.value.length > 0)
const owned = computed(() => !bill.value || bill.value.userId === session.user?.id)
const editable = computed(() => !bill.value || ['DRAFT', 'REJECTED'].includes(bill.value.status))
const canEdit = computed(() => !loading.value && !errorLoading.value && owned.value && editable.value && hasPerm('entry'))
const errorLoading = ref(false)

function leaveGuard() {
  if (internalNavigation || !session.user) return true
  if (submitting.value) return false
  return !dirty.value || window.confirm('还有未保存的内容，确定离开？')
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
  if (beforeSignOut) beforeSignOut.value = null
  window.removeEventListener('beforeunload', beforeUnload)
})

function fill(next) {
  fields.title = next?.title || ''
  fields.expenseType = next?.expenseType || '差旅'
  fields.occurredOn = next?.occurredOn || ''
  fields.amount = next?.amount == null ? '' : Number(next.amount).toFixed(2)
  fields.paymentMethod = next?.paymentMethod || '个人垫付'
  fields.reason = next?.reason || ''
  fields.overageNote = next?.overageNote || ''
  savedFields.value = JSON.stringify(fields)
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
    paymentMethod: fields.paymentMethod,
    reason: fields.reason.trim(),
    overageNote: fields.overageNote.trim(),
    submit,
  }
}

function addFiles(list) {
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

async function save(submit) {
  if (!canEdit.value || submitting.value) return
  today.value = todayInShanghai()
  form.value.querySelector('#occurred').max = today.value
  if (!form.value.reportValidity()) return
  error.value = ''
  note.value = ''
  submitting.value = true
  try {
    const id = bill.value?.id
    const hasFiles = pending.value.length > 0
    bill.value = await request(id ? `/api/bills/${id}` : '/api/bills', {
      method: id ? 'PUT' : 'POST',
      body: JSON.stringify(payload(submit && !hasFiles)),
    })
    fill(bill.value)
    const savedId = bill.value.id
    internalNavigation = true
    if (!id) await router.replace(`/entry/${savedId}`)
    internalNavigation = false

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
      bill.value.attachments.push(attachment)
      pending.value.shift()
      pendingInvoices.value.shift()
    }
    if (submit && hasFiles) {
      bill.value = await request(`/api/bills/${savedId}/submit`, { method: 'POST' })
    }
    if (submit) {
      internalNavigation = true
      await router.push('/bills')
    } else {
      note.value = bill.value.status === 'REJECTED' ? '修改已保存，可以再次提交审核。' : '草稿已保存。'
    }
  } catch (reason) {
    error.value = reason.message || '保存失败'
  } finally {
    internalNavigation = false
    submitting.value = false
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
    error.value = reason.message || '发票号码保存失败'
  }
}

async function withdraw() {
  try {
    await request(`/api/bills/${bill.value.id}/withdraw`, { method: 'POST' })
    note.value = '已撤回，可以继续修改。'
    await load(bill.value.id)
  } catch (reason) {
    error.value = reason.message || '撤回失败'
  }
}

async function removeFile(file) {
  if (!window.confirm(`确定删除附件「${file.originalName}」？`)) return
  try {
    await request(`/api/bills/${bill.value.id}/attachments/${file.id}`, { method: 'DELETE' })
    bill.value.attachments = bill.value.attachments.filter((item) => item.id !== file.id)
  } catch (reason) {
    error.value = reason.message || '删除附件失败'
  }
}

async function download(file) {
  try {
    await downloadFile(`/api/bills/${bill.value.id}/attachments/${file.id}`, file.originalName)
  } catch (reason) {
    error.value = reason.message || '下载失败'
  }
}

watch(() => route.params.id, (id) => {
  if (!internalNavigation) load(id)
}, { immediate: true })
</script>

<template>
  <p class="eyebrow">{{ bill ? bill.billNo : '新账单' }}</p>
  <h1 id="page-title">{{ bill ? '账单详情' : '录入账单' }}</h1>
  <p class="lede">报销人和部门使用当前账号，不能改成别人。凭证会随账单保存，不做发票识别。</p>
  <p v-if="bill?.status === 'REJECTED' && bill.rejectReason" class="note" role="status">驳回说明：{{ bill.rejectReason }}</p>
  <p v-if="error" class="note" role="alert">{{ error }}</p>
  <p v-if="note" class="note" role="status">{{ note }}</p>
  <div class="entry">
    <form ref="form" method="post" action="/entry" aria-labelledby="page-title" @submit.prevent="save($event.submitter?.value === 'submit')">
      <p class="req">带 * 的为必填。</p>
      <fieldset :disabled="!canEdit || submitting">
        <legend>基础信息</legend>
        <div class="field">
          <label for="title">标题 <span aria-hidden="true">*</span></label>
          <input id="title" v-model="fields.title" name="title" type="text" required maxlength="40" enterkeyhint="next" data-error="title-error">
          <p id="title-error" class="error-msg"><span role="img" aria-label="错误">!</span> 请填写标题。</p>
        </div>
        <div class="field">
          <label for="person">报销人</label>
          <input id="person" name="person" type="text" :value="bill?.applicantName || session.user?.name" readonly>
        </div>
        <div class="field">
          <label for="department">部门</label>
          <input id="department" name="department" type="text" :value="bill?.department || session.user?.department" readonly>
        </div>
        <fieldset>
          <legend>费用类型 <span aria-hidden="true">*</span></legend>
          <div class="choices">
            <span v-for="type in EXPENSE_TYPES" :key="type" class="choice">
              <input :id="`type-${type}`" v-model="fields.expenseType" name="type" type="radio" :value="type" required>
              <label :for="`type-${type}`">{{ type }}</label>
            </span>
          </div>
        </fieldset>
      </fieldset>
      <fieldset :disabled="!canEdit || submitting">
        <legend>金额与事由</legend>
        <div class="pair">
          <div class="field">
            <label for="occurred">发生日期 <span aria-hidden="true">*</span></label>
            <input id="occurred" v-model="fields.occurredOn" name="occurred" type="date" required :max="today" enterkeyhint="next" data-error="date-error">
            <p id="date-error" class="error-msg"><span role="img" aria-label="错误">!</span> 请选择发生日期，且日期不能晚于今天。</p>
          </div>
          <div class="field">
            <label for="amount">金额（元） <span aria-hidden="true">*</span></label>
            <input
              id="amount"
              v-model="fields.amount"
              name="amount"
              type="text"
              inputmode="decimal"
              autocomplete="transaction-amount"
              required
              pattern="(?!0+(?:\.0{1,2})?$)\d{1,10}(?:\.\d{1,2})?"
              aria-describedby="amount-hint"
              spellcheck="false"
              enterkeyhint="next"
              data-error="amount-error"
            >
            <p id="amount-error" class="error-msg"><span role="img" aria-label="错误">!</span> 金额至少为 0.01 元，整数最多 10 位，小数最多两位。</p>
            <span id="amount-hint" class="hint">按实际支付金额填写，保留两位小数。</span>
          </div>
        </div>
        <fieldset>
          <legend>支付方式 <span aria-hidden="true">*</span></legend>
          <div class="choices">
            <span v-for="item in PAYMENTS" :key="item" class="choice">
              <input :id="`pay-${item}`" v-model="fields.paymentMethod" name="payment" type="radio" :value="item" required>
              <label :for="`pay-${item}`">{{ item }}</label>
            </span>
          </div>
        </fieldset>
        <div class="field">
          <label for="reason">事由 <span aria-hidden="true">*</span></label>
          <textarea id="reason" v-model="fields.reason" name="reason" required maxlength="200" enterkeyhint="done" data-error="reason-error"></textarea>
          <p id="reason-error" class="error-msg"><span role="img" aria-label="错误">!</span> 请填写事由。</p>
        </div>
        <div class="field">
          <label for="overage">超标说明</label>
          <textarea id="overage" v-model="fields.overageNote" name="overage" maxlength="200" rows="3"></textarea>
          <span class="hint">金额超过该类型限额时必填。未超标可以留空。</span>
        </div>
      </fieldset>
      <div v-if="canEdit" class="actions">
        <button class="button" type="submit" :disabled="submitting">保存草稿</button>
        <button class="button button--primary" type="submit" value="submit" :disabled="submitting">提交审核</button>
      </div>
      <div v-else-if="bill?.status === 'PENDING' && owned && hasPerm('entry')" class="actions">
        <button class="button" type="button" @click="withdraw">撤回</button>
      </div>
    </form>
    <aside class="tray" aria-labelledby="voucher-title">
      <h2 id="voucher-title">凭证与发票</h2>
      <p class="lede">文件只作附件保存，不会自动识别发票内容。</p>
      <div v-if="canEdit && !submitting" class="drop" @dragover.prevent @drop.prevent="addFiles($event.dataTransfer.files)">
        <p>将发票或收据放在这里</p>
        <p class="lede">支持 PDF、JPG、PNG 和 WEBP，单个文件不超过 10MB。</p>
        <label class="button" for="voucher">选择文件</label>
        <input id="voucher" class="visually-hidden" type="file" multiple accept=".pdf,.jpg,.jpeg,.png,.webp,application/pdf,image/jpeg,image/png,image/webp" @change="onPick">
      </div>
      <ul class="slips">
        <li v-for="file in bill?.attachments || []" :key="file.id">
          <p class="slips__kind"><span aria-hidden="true">附</span>{{ file.originalName }}</p>
          <label class="field" :for="`invoice-${file.id}`">发票号码
            <input :id="`invoice-${file.id}`" v-model="file.invoiceNo" type="text" maxlength="40" :readonly="!canEdit" @change="saveInvoice(file)">
          </label>
          <div class="row-actions">
            <button class="button" type="button" :aria-label="`预览 ${file.originalName}`"
              @click="attachmentPreview?.openSaved(bill.id, file)">预览</button>
            <button class="button" type="button" @click="download(file)">下载</button>
            <button v-if="canEdit" class="button" type="button" :disabled="submitting" @click="removeFile(file)">删除</button>
          </div>
        </li>
        <li v-for="(file, index) in pending" :key="`${file.name}-${index}`">
          <p class="slips__kind"><span aria-hidden="true">新</span>{{ file.name }}</p>
          <p class="lede">保存账单时上传。{{ Math.ceil(file.size / 1024) }} KB。</p>
          <label class="field" :for="`pending-invoice-${index}`">发票号码
            <input :id="`pending-invoice-${index}`" v-model="pendingInvoices[index]" type="text" maxlength="40">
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
  <AttachmentPreviewDialog ref="attachmentPreview" />
</template>
