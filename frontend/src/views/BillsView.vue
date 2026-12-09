<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { downloadFile, request } from '../api/http'
import { exportBillRows } from '../api/billExport'
import BillDetailDialog from '../components/BillDetailDialog.vue'
import BillEntryDialog from '../components/BillEntryDialog.vue'
import AttachmentPreviewDialog from '../components/AttachmentPreviewDialog.vue'
import FilterSummary from '../components/FilterSummary.vue'
import { DEPARTMENTS, EXPENSE_TYPES, STATUS_CLASS, STATUS_MARK, STATUSES } from '../constants'
import { formatDay, formatMoneyExact, formatMoneyOrDash, recentMonths } from '../format'
import { filterEcho, invoiceLabel } from '../listFilters'
import { hasPerm, session } from '../session'
import { copyText, notify } from '../toast'

const route = useRoute()
const router = useRouter()
const months = ref([])
const filters = reactive({
  month: '',
  from: '',
  to: '',
  type: '',
  status: '',
  department: '',
  keyword: '',
})
const applied = reactive({
  month: '',
  from: '',
  to: '',
  type: '',
  status: '',
  department: '',
  keyword: '',
})
const page = ref({ totalCount: 0, totalAmount: 0, items: [] })
let searchId = 0
const error = ref('')
const note = ref('')
const detailDialog = ref(null)
const entryDialog = ref(null)
const attachmentPreview = ref(null)
const busyKey = ref('')

const echo = computed(() => filterEcho({
  months: months.value,
  month: applied.month,
  from: applied.from,
  to: applied.to,
  statusLabel: STATUSES.find((item) => item.value === applied.status)?.label || '全部状态',
  type: applied.type,
  department: applied.department,
  keyword: applied.keyword,
}))

async function load() {
  const id = ++searchId
  error.value = ''
  const requested = {
    month: filters.month,
    from: filters.from,
    to: filters.to,
    type: filters.type,
    status: filters.status,
    department: filters.department,
    keyword: filters.keyword.trim(),
  }
  const params = new URLSearchParams()
  if (requested.month && !requested.from) params.set('month', requested.month)
  if (requested.from) params.set('from', requested.from)
  if (requested.to) params.set('to', requested.to)
  if (requested.type) params.set('type', requested.type)
  if (requested.status) params.set('status', requested.status)
  if (requested.department) params.set('department', requested.department)
  if (requested.keyword) params.set('keyword', requested.keyword)
  try {
    const result = await request(`/api/bills?${params.toString()}`)
    if (id !== searchId) return
    page.value = result
    Object.assign(applied, requested)
  } catch (reason) {
    if (id === searchId) error.value = reason.message || '账单加载失败'
  }
}

async function run(key, work) {
  if (busyKey.value) return
  busyKey.value = key
  note.value = ''
  try {
    await work()
  } finally {
    busyKey.value = ''
  }
}

function report(message, tone = 'ok') {
  note.value = message
  notify(message, tone)
}

async function remove(bill) {
  if (busyKey.value) return
  if (!window.confirm(`确定删除 ${bill.billNo}？删除后不能恢复。`)) return
  await run(`delete-${bill.id}`, async () => {
    try {
      await request(`/api/bills/${bill.id}`, { method: 'DELETE' })
      report(`已删除 ${bill.billNo}`)
      await load()
    } catch (reason) {
      report(reason.message || '删除失败', 'err')
    }
  })
}

function openDetail(bill) {
  detailDialog.value?.open(bill)
}

function openEntry(id = null) {
  entryDialog.value?.open(id)
}

function editFromDetail(bill) {
  detailDialog.value?.close()
  openEntry(bill.id)
}

async function withdraw(bill) {
  if (busyKey.value) return
  await run(`withdraw-${bill.id}`, async () => {
    try {
      await request(`/api/bills/${bill.id}/withdraw`, { method: 'POST' })
      report(`已撤回 ${bill.billNo}`)
      await load()
    } catch (reason) {
      report(reason.message || '撤回失败', 'err')
    }
  })
}

function applyRouteQuery() {
  const query = route.query
  for (const key of ['month', 'from', 'to', 'type', 'status', 'department']) {
    if (typeof query[key] === 'string') filters[key] = query[key]
  }
}

function resetFilters() {
  filters.month = months.value[0]?.value || ''
  filters.from = ''
  filters.to = ''
  filters.type = ''
  filters.status = ''
  filters.department = ''
  filters.keyword = ''
  router.replace({ query: {} })
  load()
}

async function voidBill(bill) {
  if (busyKey.value) return
  if (!window.confirm(`确定作废 ${bill.billNo}？作废后不再计入已提交合计。`)) return
  await run(`void-${bill.id}`, async () => {
    try {
      await request(`/api/bills/${bill.id}/void`, { method: 'POST' })
      report(`已作废 ${bill.billNo}`)
      await load()
    } catch (reason) {
      report(reason.message || '作废失败', 'err')
    }
  })
}

async function download(bill, file) {
  error.value = ''
  try {
    await downloadFile(`/api/bills/${bill.id}/attachments/${file.id}`, file.originalName)
  } catch {
    report('附件下载失败，请重试。', 'err')
  }
}

onMounted(async () => {
  months.value = await recentMonths()
  applyRouteQuery()
  if (!filters.month && !filters.from) filters.month = months.value[0]?.value || ''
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
      <p class="eyebrow">本人提交</p>
      <h1 id="page-title">我的账单</h1>
    </div>
    <button v-if="hasPerm('entry')" class="button button--primary" type="button" @click="openEntry()">录入账单</button>
  </div>
  <search>
    <form class="filters filters--compact" action="/bills" method="get" aria-labelledby="filter-legend" @submit.prevent="load">
      <fieldset>
        <legend id="filter-legend">筛选</legend>
        <div class="field">
          <label for="month">月份</label>
          <select id="month" v-model="filters.month" name="month" @change="load">
            <option value="">全部</option>
            <option v-for="month in months" :key="month.value" :value="month.value">{{ month.label }}</option>
          </select>
        </div>
        <div class="field">
          <label for="type">类型</label>
          <select id="type" v-model="filters.type" name="type">
            <option value="">全部</option>
            <option v-for="type in EXPENSE_TYPES" :key="type" :value="type">{{ type }}</option>
          </select>
        </div>
        <div class="field">
          <label for="status">状态</label>
          <select id="status" v-model="filters.status" name="status" @change="load">
            <option value="">全部</option>
            <option v-for="status in STATUSES" :key="status.value" :value="status.value">{{ status.label }}</option>
          </select>
        </div>
        <div class="field">
          <label for="department">部门</label>
          <select id="department" v-model="filters.department" name="department">
            <option value="">全部</option>
            <option v-for="item in DEPARTMENTS" :key="item" :value="item">{{ item }}</option>
          </select>
        </div>
        <div class="field">
          <label for="from">发生日起</label>
          <input id="from" v-model="filters.from" name="from" type="date">
        </div>
        <div class="field">
          <label for="to">发生日止</label>
          <input id="to" v-model="filters.to" name="to" type="date">
        </div>
        <div class="field field--search">
          <label for="keyword">关键字</label>
          <input
            id="keyword"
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
        <button class="button" type="button" :disabled="!page.items.length" @click="exportBillRows(page.items, '我的账单', applied.month)">导出 CSV</button>
      </fieldset>
    </form>
  </search>
  <p v-if="applied.month && applied.month === months[0]?.value && !applied.from" class="hint">当前仅显示本月，历史请把月份选为全部。</p>
  <p class="lede">这里只列出当前身份自己的账单。待审核的别人的单据在「审核」里。</p>
  <p v-if="error" class="note" role="alert">{{ error }}</p>
  <p v-if="note" class="note" role="status">{{ note }}</p>
  <FilterSummary :echo="echo" :items="page.items" scope="mine" />
  <div class="table-wrap" tabindex="0" role="region" aria-labelledby="bill-caption">
    <table class="has-actions">
      <caption id="bill-caption">{{ session.user?.name }}的账单</caption>
      <thead>
        <tr>
          <th scope="col">单号</th>
          <th scope="col">事由</th>
          <th scope="col">报销人</th>
          <th scope="col">部门</th>
          <th scope="col">类型</th>
          <th scope="col">实际费用</th>
          <th scope="col">替票费用</th>
          <th scope="col">发票号</th>
          <th scope="col">状态</th>
          <th scope="col">日期</th>
          <th scope="col">凭证</th>
          <th scope="col">操作</th>
        </tr>
      </thead>
      <tbody>
        <tr v-if="!page.items.length">
          <td colspan="12">这个条件下还没有账单。可以换个月份，或点「录入账单」记一笔。</td>
        </tr>
        <tr v-for="bill in page.items" :key="bill.id">
          <th scope="row">
            <span class="bill-no">
              <span class="num">{{ bill.billNo }}</span>
              <button class="button button--quiet" type="button" :aria-label="`复制单号 ${bill.billNo}`" @click="copyText(bill.billNo, `已复制 ${bill.billNo}`)">复制</button>
            </span>
          </th>
          <td>{{ bill.title }}</td>
          <td>{{ bill.applicantName }}</td>
          <td>{{ bill.department }}</td>
          <td>{{ bill.expenseType }}</td>
          <td class="money num">{{ formatMoneyExact(bill.amount) }}</td>
          <td class="money num">{{ formatMoneyOrDash(bill.substituteAmount) }}</td>
          <td>{{ invoiceLabel(bill) }}</td>
          <td><span class="status" :class="STATUS_CLASS[bill.status]"><span aria-hidden="true">{{ STATUS_MARK[bill.status] }}</span>{{ bill.statusLabel }}</span></td>
          <td><time :datetime="bill.occurredOn">{{ formatDay(bill.occurredOn) }}</time></td>
          <td>
            <ul v-if="bill.attachments?.length" class="file-chips">
              <li v-for="file in bill.attachments" :key="file.id">
                <span>{{ file.originalName }}</span>
                <button class="button" type="button" :aria-label="`预览 ${file.originalName}`" @click="attachmentPreview?.openSaved(bill.id, file)">预览</button>
                <button class="button" type="button" :aria-label="`下载 ${file.originalName}`" @click="download(bill, file)">下载</button>
              </li>
            </ul>
            <span v-else>无</span>
          </td>
          <td>
            <div class="row-actions">
              <button class="button" type="button" @click="openDetail(bill)">详情</button>
              <button v-if="bill.status === 'DRAFT' && hasPerm('entry')" class="button" type="button" @click="openEntry(bill.id)">编辑</button>
              <button v-if="bill.status === 'REJECTED' && hasPerm('entry')" class="button" type="button" @click="openEntry(bill.id)">修改并再次提交</button>
              <button v-if="bill.status === 'DRAFT' && hasPerm('entry')" class="button button--danger" type="button" :disabled="busyKey !== ''" @click="remove(bill)">{{ busyKey === `delete-${bill.id}` ? '处理中…' : '删除' }}</button>
              <button v-if="bill.status === 'REJECTED'" class="button button--danger" type="button" :disabled="busyKey !== ''" @click="voidBill(bill)">{{ busyKey === `void-${bill.id}` ? '处理中…' : '作废' }}</button>
              <button v-if="bill.status === 'PENDING' && hasPerm('entry')" class="button" type="button" :disabled="busyKey !== ''" @click="withdraw(bill)">{{ busyKey === `withdraw-${bill.id}` ? '处理中…' : '撤回' }}</button>
            </div>
          </td>
        </tr>
      </tbody>
    </table>
  </div>
  <BillDetailDialog ref="detailDialog" edit-in-place @edit="editFromDetail" />
  <BillEntryDialog ref="entryDialog" @changed="load" />
  <AttachmentPreviewDialog ref="attachmentPreview" />
</template>
