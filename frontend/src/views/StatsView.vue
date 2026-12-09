<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { downloadFile, request } from '../api/http'
import TrendChart from '../components/TrendChart.vue'
import { currentMonthValue, formatMoney } from '../format'

const props = defineProps({ scope: { type: String, required: true } })
const route = useRoute()
const router = useRouter()
const stats = ref(null)
const error = ref('')
const currentMonth = currentMonthValue()
const month = ref(currentMonth)
const from = ref('')
const to = ref('')
const appliedMonth = ref('')
let loadId = 0
const active = ref('type')
const tabs = [
  { id: 'type', label: '类型' },
  { id: 'department', label: '部门' },
  { id: 'status', label: '状态' },
  { id: 'person', label: '报销人' },
]
const statusCode = { 待审核: 'PENDING', 已通过: 'APPROVED', 已驳回: 'REJECTED', 已支付: 'PAID', 已作废: 'VOIDED' }

const company = computed(() => props.scope === 'company')
const pageTitle = computed(() => company.value ? '全员统计' : '我的统计')
const visibleTabs = computed(() => company.value ? tabs : tabs.filter((tab) => tab.id === 'type' || tab.id === 'status'))
const panel = computed(() => stats.value?.dimensions?.[active.value] || [])
const caption = computed(() => {
  if (!stats.value?.trend?.length) return ''
  const last = stats.value.trend[stats.value.trend.length - 1]
  const prefix = '按费用发生月份汇总已提交金额。'
  return `${prefix}${last.label} ${formatMoney(last.amount)}。`
})

function selectTab(id) {
  active.value = id
}

function onTabKey(event) {
  const index = visibleTabs.value.findIndex((tab) => tab.id === active.value)
  let next = index
  if (event.key === 'ArrowRight') next = (index + 1) % visibleTabs.value.length
  else if (event.key === 'ArrowLeft') next = (index - 1 + visibleTabs.value.length) % visibleTabs.value.length
  else if (event.key === 'Home') next = 0
  else if (event.key === 'End') next = visibleTabs.value.length - 1
  else return
  event.preventDefault()
  active.value = visibleTabs.value[next].id
}

function compareText(item) {
  if (!item?.available) return item?.empty || '上月无已提交记录'
  const amount = item.amountChange == null ? '金额上月为 0' : `金额环比 ${item.amountChange}%`
  const count = item.countChange == null ? '笔数上月为 0' : `笔数环比 ${item.countChange}%`
  return `${amount}，${count}`
}

function drill(extra = {}) {
  const query = {}
  if (from.value && to.value) {
    query.from = from.value
    query.to = to.value
  } else if (appliedMonth.value) {
    query.month = appliedMonth.value
  }
  Object.assign(query, extra)
  router.push({ path: company.value ? '/review' : '/bills', query })
}

function drillItem(item) {
  if (active.value === 'type') drill({ type: item.name })
  else if (active.value === 'department') drill({ department: item.name })
  else if (active.value === 'status') drill({ status: statusCode[item.name] || '' })
  else drill()
}

async function load() {
  const id = ++loadId
  const selected = month.value
  const scope = props.scope
  error.value = ''
  const params = new URLSearchParams({ month: selected, scope })
  if (from.value && to.value) {
    params.set('from', from.value)
    params.set('to', to.value)
  }
  try {
    const data = await request(`/api/stats?${params}`)
    if (id !== loadId || scope !== props.scope) return
    if (data?.scope !== scope) throw new Error('统计范围不匹配，请刷新后重试。')
    stats.value = data
    appliedMonth.value = selected
  } catch (reason) {
    if (id === loadId && scope === props.scope) error.value = reason.message || '统计加载失败'
  }
}

async function exportCsv() {
  const scope = props.scope
    const params = new URLSearchParams({ month: appliedMonth.value, scope })
    if (from.value && to.value) {
      params.set('from', from.value)
      params.set('to', to.value)
    }
  try {
    await downloadFile(`/api/stats/export?${params}`, `${pageTitle.value}-${appliedMonth.value}.csv`)
  } catch {
    if (scope === props.scope) error.value = '导出失败，请重试。'
  }
}

watch(() => props.scope, () => {
  stats.value = null
  appliedMonth.value = ''
  month.value = currentMonth
  active.value = 'type'
  load()
}, { immediate: true })
</script>

<template>
  <h1 id="page-title">{{ pageTitle }}</h1>
  <search>
    <form class="filters filters--compact" :action="route.path" method="get" aria-labelledby="stats-filter" @submit.prevent="load">
      <fieldset>
        <legend id="stats-filter">月份</legend>
        <div class="field">
          <label for="stats-month">月份</label>
          <input id="stats-month" v-model="month" name="month" type="month" :max="currentMonth"
            placeholder="YYYY-MM" pattern="[0-9]{4}-(0[1-9]|1[0-2])" data-error="stats-month-error">
          <p id="stats-month-error" class="error-msg">请选择月份，格式为 YYYY-MM。</p>
        </div>
        <div class="field">
          <label for="stats-from">发生日起</label>
          <input id="stats-from" v-model="from" name="from" type="date">
        </div>
        <div class="field">
          <label for="stats-to">发生日止</label>
          <input id="stats-to" v-model="to" name="to" type="date">
        </div>
        <button class="button button--primary" type="submit">查询</button>
        <button class="button" type="button" :disabled="!appliedMonth || appliedMonth !== month" @click="exportCsv">导出 CSV</button>
      </fieldset>
    </form>
  </search>
  <p v-if="error" class="note" role="alert">{{ error }}</p>
  <template v-if="stats">
    <section class="hero" aria-labelledby="stats-summary-title">
      <div>
        <p class="eyebrow">已支付入账</p>
        <h2 id="stats-summary-title">{{ appliedMonth.slice(0, 4) }} 年 {{ stats.title }}</h2>
        <button class="display num" type="button" @click="drill({ status: 'PAID' })"><span class="display__unit">¥</span>{{ formatMoney(stats.paid.amount).slice(1) }}</button>
        <p class="lede">{{ stats.lede }}</p>
        <p class="hint">{{ compareText(stats.paidCompare) }}<span v-if="stats.paid.count">，件均 {{ formatMoney(stats.paid.average) }}</span></p>
      </div>
      <dl class="side-metrics">
        <div>
          <dt><button type="button" @click="drill()">在途</button></dt>
          <dd>{{ stats.inTransit.count }} 笔</dd>
          <dd class="num">{{ formatMoney(stats.inTransit.amount) }}</dd>
          <dd>{{ compareText(stats.transitCompare) }}</dd>
        </div>
        <div>
          <dt><button type="button" @click="drill()">已提交合计</button></dt>
          <dd>{{ stats.submitted.count }} 笔</dd>
          <dd class="num">{{ formatMoney(stats.submitted.amount) }}</dd>
          <dd>{{ compareText(stats.submittedCompare) }}</dd>
        </div>
        <div>
          <dt>替票费用</dt>
          <dd>{{ stats.substitute?.count || 0 }} 笔</dd>
          <dd class="num">{{ stats.substitute?.count ? formatMoney(stats.substitute.amount) : '-' }}</dd>
          <dd>不并入实际费用</dd>
        </div>
        <div>
          <dt><button type="button" @click="drill({ status: 'REJECTED' })">已驳回</button></dt>
          <dd>{{ stats.rejected.count }} 笔</dd>
          <dd class="num">{{ formatMoney(stats.rejected.amount) }}</dd>
          <dd>{{ compareText(stats.rejectedCompare) }}</dd>
        </div>
      </dl>
    </section>
    <figure class="trend">
      <h2>近六月报销趋势</h2>
      <TrendChart
        :points="stats.trend"
        :mode="company ? 'line' : 'bar'"
        :title="company ? '近六月全员已提交报销金额' : '近六月本人已提交报销金额'"
        :caption="caption"
      />
    </figure>
    <section v-if="stats.dimensions" aria-labelledby="dimension-title">
      <div class="dimension-head">
        <h2 id="dimension-title">分类对照</h2>
      </div>
      <div class="tabs" role="tablist" aria-label="统计维度" @keydown="onTabKey">
        <button
          v-for="tab in visibleTabs"
          :key="tab.id"
          type="button"
          role="tab"
          :aria-selected="active === tab.id"
          :tabindex="active === tab.id ? 0 : -1"
          @click="selectTab(tab.id)"
        >
          {{ tab.label }}
        </button>
      </div>
      <div class="dimension-panels">
        <div role="tabpanel" tabindex="0">
          <p class="panel-copy">按{{ tabs.find((tab) => tab.id === active)?.label }}汇总本月 {{ stats.totalCount }} 笔，合计 {{ formatMoney(stats.totalAmount) }}。</p>
          <p v-if="!panel.length" class="lede">这一维本月还没有金额。</p>
          <ul v-else class="bars">
            <li v-for="item in panel" :key="item.name">
              <button type="button" @click="drillItem(item)">{{ item.name }}</button>
              <span class="bars__track"><span class="bars__fill" :style="{ '--share': `${item.share}%` }"></span></span>
              <span class="bars__value num">{{ item.count }} 笔 {{ formatMoney(item.amount) }}</span>
            </li>
          </ul>
        </div>
      </div>
    </section>
    <section v-if="company && stats.aging?.length">
      <h2>待审核账龄</h2>
      <p class="lede">从提交时间算起。超过 7 天的单据同时计入超过 3 天。</p>
      <ul>
        <li v-for="bucket in stats.aging" :key="bucket.label">{{ bucket.label }}：{{ bucket.count }} 笔，{{ formatMoney(bucket.amount) }}</li>
      </ul>
    </section>
    <section v-if="company && stats.payments?.length">
      <h2>支付方式</h2>
      <ul>
        <li v-for="item in stats.payments" :key="item.name">{{ item.name }}：{{ item.count }} 笔，{{ formatMoney(item.amount) }}</li>
      </ul>
    </section>
  </template>
</template>
