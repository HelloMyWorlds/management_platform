<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { downloadFile, request } from '../api/http'
import { exportBillRows } from '../api/billExport'
import AttachmentPreviewDialog from '../components/AttachmentPreviewDialog.vue'
import BillDetailDialog from '../components/BillDetailDialog.vue'
import { DEPARTMENTS, EXPENSE_TYPES, STATUS_CLASS, STATUS_MARK } from '../constants'
import { attachLightDismiss } from '../dialog'
import { formatDay, formatMoney, recentMonths } from '../format'
import { hasPerm, session } from '../session'

const route = useRoute()
const router = useRouter()
const reviewStatuses = [
  { value: '', label: '全部' },
  { value: 'PENDING', label: '待审核' },
  { value: 'APPROVED', label: '已通过' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'PAID', label: '已支付' },
  { value: 'VOIDED', label: '已作废' },
]
const months = ref([])
const filters = reactive({
  month: '',
  from: '',
  to: '',
  type: '',
  status: 'PENDING',
  department: '',
  keyword: '',
})
const appliedStatus = ref('PENDING')
const bills = ref([])
const appliedMonth = ref('')
let searchId = 0
const error = ref('')
const note = ref('')
const dialog = ref(null)
const detailDialog = ref(null)
const attachmentPreview = ref(null)
const rejectReason = ref('')
const rejecting = ref(null)
const rejectError = ref('')

const appliedLabel = computed(() => reviewStatuses.find((item) => item.value === appliedStatus.value)?.label || '全部')
const sessionUserId = computed(() => session.user?.id)
const canReview = computed(() => hasPerm('review'))
const canPay = computed(() => hasPerm('pay'))
const canVoid = computed(() => hasPerm('roles'))

function applyRouteQuery() {
  const query = route.query
  const keys = ['month', 'from', 'to', 'type', 'status', 'department']
  const hasQuery = keys.some((key) => typeof query[key] === 'string')
  if (!hasQuery) return
  for (const key of keys) {
    if (typeof query[key] === 'string') filters[key] = query[key]
  }
  if (typeof query.status !== 'string') filters.status = ''
}

async function load() {
  const id = ++searchId
  error.value = ''
  const params = new URLSearchParams()
  if (filters.month && !filters.from) params.set('month', filters.month)
  if (filters.from) params.set('from', filters.from)
  if (filters.to) params.set('to', filters.to)
  if (filters.type) params.set('type', filters.type)
  if (filters.status) params.set('status', filters.status)
  if (filters.department) params.set('department', filters.department)
  if (filters.keyword.trim()) params.set('keyword', filters.keyword.trim())
  const requested = filters.status
  try {
    const rows = await request(`/api/bills/review?${params.toString()}`)
    if (id !== searchId) return
    bills.value = rows
    appliedMonth.value = params.get('month') || ''
    appliedStatus.value = requested
  } catch (reason) {
    if (id === searchId) error.value = reason.message || '审核列表加载失败'
  }
}

async function approve(bill) {
  if (!window.confirm(`确定通过 ${bill.billNo}？`)) return
  note.value = ''
  try {
    await request(`/api/bills/${bill.id}/approve`, { method: 'POST' })
    note.value = `已通过 ${bill.billNo}。`
    await load()
  } catch (reason) {
    note.value = reason.message || '通过失败'
  }
}

function openReject(bill) {
  rejecting.value = bill
  rejectReason.value = ''
  rejectError.value = ''
  dialog.value?.querySelector('textarea')?.setCustomValidity('')
  dialog.value?.showModal()
  dialog.value?.querySelector('textarea')?.focus()
}

async function reject(event) {
  event.preventDefault()
  if (!event.target.reportValidity() || !rejecting.value) return
  note.value = ''
  try {
    await request(`/api/bills/${rejecting.value.id}/reject`, {
      method: 'POST',
      body: JSON.stringify({ reason: rejectReason.value.trim() }),
    })
    note.value = `已驳回 ${rejecting.value.billNo}。`
    dialog.value?.close()
    await load()
  } catch (reason) {
    rejectError.value = reason.message || '驳回失败'
  }
}

async function pay(bill) {
  if (!window.confirm(`确定把 ${bill.billNo} 标为已支付？`)) return
  note.value = ''
  try {
    await request(`/api/bills/${bill.id}/pay`, { method: 'POST' })
    note.value = `已把 ${bill.billNo} 标为已支付。`
    await load()
  } catch (reason) {
    note.value = reason.message || '标记支付失败'
  }
}

function openDetail(bill) {
  detailDialog.value?.open(bill)
}

async function download(bill, file) {
  error.value = ''
  try {
    await downloadFile(`/api/bills/${bill.id}/attachments/${file.id}`, file.originalName)
  } catch {
    error.value = '附件下载失败，请重试。'
  }
}

function resetFilters() {
  filters.month = months.value[0]?.value || ''
  filters.type = ''
  filters.status = 'PENDING'
  filters.department = ''
  filters.keyword = ''
  router.replace({ query: {} })
  load()
}

async function voidBill(bill) {
  if (!window.confirm(`确定作废 ${bill.billNo}？作废后不再计入已提交合计。`)) return
  try {
    await request(`/api/bills/${bill.id}/void`, { method: 'POST' })
    note.value = `已作废 ${bill.billNo}。`
    await load()
  } catch (err) {
    error.value = err.message
  }
}

onMounted(async () => {
  attachLightDismiss(dialog.value)
  months.value = await recentMonths()
  applyRouteQuery()
  if (!filters.month) filters.month = months.value[0]?.value || ''
  await load()
  if (route.query.open) detailDialog.value?.open(Number(route.query.open))
})

watch(() => route.query.open, (id) => {
  if (id) detailDialog.value?.open(Number(id))
})
</script>

<template>
  <div class="page-head">
    <div>
      <p class="eyebrow">待处理</p>
      <h1 id="page-title">审核账单</h1>
    </div>
  </div>
  <search>
    <form class="filters filters--compact" action="/review" method="get" aria-labelledby="filter-legend" @submit.prevent="load">
      <fieldset>
        <legend id="filter-legend">筛选</legend>
        <div class="field">
          <label for="review-month">月份</label>
          <select id="review-month" v-model="filters.month" name="month">
            <option value="">全部</option>
            <option v-for="month in months" :key="month.value" :value="month.value">{{ month.label }}</option>
          </select>
        </div>
        <div class="field">
          <label for="review-type">类型</label>
          <select id="review-type" v-model="filters.type" name="type">
            <option value="">全部</option>
            <option v-for="type in EXPENSE_TYPES" :key="type" :value="type">{{ type }}</option>
          </select>
        </div>
        <div class="field">
          <label for="review-status">状态</label>
          <select id="review-status" v-model="filters.status" name="status">
            <option v-for="item in reviewStatuses" :key="item.value" :value="item.value">{{ item.label }}</option>
          </select>
        </div>
        <div class="field">
          <label for="review-department">部门</label>
          <select id="review-department" v-model="filters.department" name="department">
            <option value="">全部</option>
            <option v-for="item in DEPARTMENTS" :key="item" :value="item">{{ item }}</option>
          </select>
        </div>
        <div class="field field--search">
          <label for="review-keyword">关键字</label>
          <input
            id="review-keyword"
            v-model="filters.keyword"
            name="keyword"
            type="search"
            enterkeyhint="search"
            autocomplete="off"
            autocapitalize="none"
            spellcheck="false"
            maxlength="40"
            placeholder="单号、事由或报销人"
          >
        </div>
        <button class="button button--primary" type="submit">查询</button>
        <button class="button" type="button" @click="resetFilters">恢复默认</button>
        <button class="button" type="button" :disabled="!bills.length" @click="exportBillRows(bills, '审核账单', appliedMonth)">导出 CSV</button>
      </fieldset>
    </form>
  </search>
  <p v-if="appliedMonth && appliedMonth === months[0]?.value" class="hint">当前仅显示本月，历史请把月份选为全部。</p>
  <p class="lede">待审核可以通过或驳回。已通过可以标记已支付。已驳回和已支付只供查看。</p>
  <p v-if="error" class="note" role="alert">{{ error }}</p>
  <p v-if="note" class="note" role="status">{{ note }}</p>
  <div class="table-wrap" tabindex="0" role="region" aria-labelledby="review-caption">
    <table class="has-actions">
      <caption id="review-caption">{{ appliedLabel }}账单</caption>
      <thead>
        <tr>
          <th scope="col">单号</th>
          <th scope="col">事由</th>
          <th scope="col">报销人</th>
          <th scope="col">部门</th>
          <th scope="col">类型</th>
          <th scope="col">金额</th>
          <th scope="col">状态</th>
          <th scope="col">日期</th>
          <th scope="col">凭证</th>
          <th scope="col">操作</th>
        </tr>
      </thead>
      <tbody>
        <tr v-if="!bills.length">
          <td colspan="10">这一栏现在没有账单。</td>
        </tr>
        <tr v-for="bill in bills" :key="bill.id">
          <th scope="row">{{ bill.billNo }}</th>
          <td>{{ bill.title }}</td>
          <td>{{ bill.applicantName }}</td>
          <td>{{ bill.department }}</td>
          <td>{{ bill.expenseType }}</td>
          <td class="money num">{{ formatMoney(bill.amount) }}</td>
          <td><span class="status" :class="STATUS_CLASS[bill.status]"><span aria-hidden="true">{{ STATUS_MARK[bill.status] }}</span>{{ bill.statusLabel }}</span></td>
          <td><time :datetime="bill.occurredOn">{{ formatDay(bill.occurredOn) }}</time></td>
          <td>
            <template v-if="bill.attachments?.length">
              <span v-for="file in bill.attachments" :key="file.id" class="attachment-download">
                {{ file.originalName }}
                <button class="button" type="button" @click="attachmentPreview?.openSaved(bill.id, file)">预览</button>
                <button class="button" type="button" :aria-label="`下载 ${file.originalName}`" @click="download(bill, file)">下载</button>
              </span>
            </template>
            <span v-else>无</span>
          </td>
          <td>
            <div class="row-actions">
              <button class="button" type="button" @click="openDetail(bill)">详情</button>
              <template v-if="canReview && bill.userId !== sessionUserId && bill.status === 'PENDING'">
                <button class="button button--primary" type="button" @click="approve(bill)">通过</button>
                <button class="button" type="button" @click="openReject(bill)">驳回</button>
              </template>
              <button v-else-if="canPay && bill.userId !== sessionUserId && bill.status === 'APPROVED'" class="button button--primary" type="button" @click="pay(bill)">标记已支付</button>
              <button v-if="canVoid && bill.status === 'REJECTED'" class="button" type="button" @click="voidBill(bill)">作废</button>
            </div>
          </td>
        </tr>
      </tbody>
    </table>
  </div>
  <dialog ref="dialog" closedby="any" aria-labelledby="reject-title">
    <h1 id="reject-title">驳回账单</h1>
    <form @submit="reject">
      <div class="field">
        <label for="reject-reason">驳回说明（必填）</label>
        <textarea id="reject-reason" v-model="rejectReason" name="reason" required maxlength="200" rows="4"
          aria-describedby="reject-hint" data-error="reject-error" @input="$event.target.setCustomValidity($event.target.value.trim() ? '' : '请填写驳回说明')"></textarea>
        <p id="reject-error" class="error-msg">请填写驳回说明。</p>
        <span id="reject-hint" class="hint">提交人可根据说明修改后再次提交。</span>
      </div>
      <p v-if="rejectError" class="note" role="alert">{{ rejectError }}</p>
      <div class="actions">
        <button class="button" type="button" @click="dialog?.close()">取消</button>
        <button class="button button--primary" type="submit">驳回</button>
      </div>
    </form>
  </dialog>
  <BillDetailDialog ref="detailDialog" />
  <AttachmentPreviewDialog ref="attachmentPreview" />
</template>
