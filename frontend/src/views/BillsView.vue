<script setup>
import { onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { request } from '../api/http'
import { exportBillRows } from '../api/billExport'
import BillDetailDialog from '../components/BillDetailDialog.vue'
import { DEPARTMENTS, EXPENSE_TYPES, STATUS_CLASS, STATUS_MARK, STATUSES } from '../constants'
import { formatDay, formatMoney, recentMonths } from '../format'
import { hasPerm, session } from '../session'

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
const page = ref({ totalCount: 0, totalAmount: 0, items: [] })
const appliedMonth = ref('')
let searchId = 0
const error = ref('')
const note = ref('')
const detailDialog = ref(null)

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
  try {
    const result = await request(`/api/bills?${params.toString()}`)
    if (id !== searchId) return
    page.value = result
    appliedMonth.value = params.get('month') || ''
  } catch (reason) {
    if (id === searchId) error.value = reason.message || '账单加载失败'
  }
}

async function remove(bill) {
  if (!window.confirm(`确定删除 ${bill.billNo}？删除后不能恢复。`)) return
  note.value = ''
  try {
    await request(`/api/bills/${bill.id}`, { method: 'DELETE' })
    note.value = `已删除 ${bill.billNo}。`
    await load()
  } catch (reason) {
    note.value = reason.message || '删除失败'
  }
}

function openDetail(bill) {
  detailDialog.value?.open(bill)
}

async function withdraw(bill) {
  note.value = ''
  try {
    await request(`/api/bills/${bill.id}/withdraw`, { method: 'POST' })
    note.value = `已撤回 ${bill.billNo}。`
    await load()
  } catch (reason) {
    note.value = reason.message || '撤回失败'
  }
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
  if (!window.confirm(`确定作废 ${bill.billNo}？作废后不再计入已提交合计。`)) return
  try {
    await request(`/api/bills/${bill.id}/void`, { method: 'POST' })
    note.value = `已作废 ${bill.billNo}。`
    await load()
  } catch (reason) {
    note.value = reason.message || '作废失败'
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
    <router-link v-if="hasPerm('entry')" class="button button--primary" to="/entry">录入账单</router-link>
  </div>
  <search>
    <form class="filters filters--compact" action="/bills" method="get" aria-labelledby="filter-legend" @submit.prevent="load">
      <fieldset>
        <legend id="filter-legend">筛选</legend>
        <div class="field">
          <label for="month">月份</label>
          <select id="month" v-model="filters.month" name="month">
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
          <select id="status" v-model="filters.status" name="status">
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
        <button class="button" type="button" :disabled="!page.items.length" @click="exportBillRows(page.items, '我的账单', appliedMonth)">导出 CSV</button>
      </fieldset>
    </form>
  </search>
  <p v-if="appliedMonth && appliedMonth === months[0]?.value" class="hint">当前仅显示本月，历史请把月份选为全部。</p>
  <p class="lede">这里只列出当前身份自己的账单。待审核的别人的单据在「审核」里。</p>
  <p v-if="error" class="note" role="alert">{{ error }}</p>
  <p v-if="note" class="note" role="status">{{ note }}</p>
  <p class="tally">当前列表 <strong class="num">{{ page.totalCount }}</strong> 笔，合计 <strong class="num">{{ formatMoney(page.totalAmount) }}</strong></p>
  <div class="table-wrap" tabindex="0" role="region" aria-labelledby="bill-caption">
    <table>
      <caption id="bill-caption">{{ session.user?.name }}的账单</caption>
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
          <th scope="col">操作</th>
        </tr>
      </thead>
      <tbody>
        <tr v-if="!page.items.length">
          <td colspan="9">这个条件下还没有账单。</td>
        </tr>
        <tr v-for="bill in page.items" :key="bill.id">
          <th scope="row">{{ bill.billNo }}</th>
          <td>{{ bill.title }}</td>
          <td>{{ bill.applicantName }}</td>
          <td>{{ bill.department }}</td>
          <td>{{ bill.expenseType }}</td>
          <td class="money num">{{ formatMoney(bill.amount) }}</td>
          <td><span class="status" :class="STATUS_CLASS[bill.status]"><span aria-hidden="true">{{ STATUS_MARK[bill.status] }}</span>{{ bill.statusLabel }}</span></td>
          <td><time :datetime="bill.occurredOn">{{ formatDay(bill.occurredOn) }}</time></td>
          <td>
            <div class="row-actions">
              <button class="button" type="button" @click="openDetail(bill)">详情</button>
              <router-link v-if="bill.status === 'DRAFT' && hasPerm('entry')" class="button" :to="`/entry/${bill.id}`">编辑</router-link>
              <router-link v-if="bill.status === 'REJECTED' && hasPerm('entry')" class="button" :to="`/entry/${bill.id}`">修改并再次提交</router-link>
              <button v-if="bill.status === 'DRAFT' && hasPerm('entry')" class="button" type="button" @click="remove(bill)">删除</button>
              <button v-if="bill.status === 'REJECTED'" class="button" type="button" @click="voidBill(bill)">作废</button>
              <button v-if="bill.status === 'PENDING' && hasPerm('entry')" class="button" type="button" @click="withdraw(bill)">撤回</button>
            </div>
          </td>
        </tr>
      </tbody>
    </table>
  </div>
  <BillDetailDialog ref="detailDialog" />
</template>
