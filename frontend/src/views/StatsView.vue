<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { downloadFile, request } from '../api/http'
import TrendChart from '../components/TrendChart.vue'
import { currentMonthValue, formatMoney } from '../format'

const props = defineProps({ scope: { type: String, required: true } })
const route = useRoute()
const stats = ref(null)
const error = ref('')
const currentMonth = currentMonthValue()
const month = ref(currentMonth)
const appliedMonth = ref('')
let loadId = 0
const active = ref('type')
const tabs = [
  { id: 'type', label: '类型' },
  { id: 'department', label: '部门' },
  { id: 'status', label: '状态' },
  { id: 'person', label: '报销人' },
]

const company = computed(() => props.scope === 'company')
const pageTitle = computed(() => company.value ? '全员统计' : '我的统计')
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
  const index = tabs.findIndex((tab) => tab.id === active.value)
  let next = index
  if (event.key === 'ArrowRight') next = (index + 1) % tabs.length
  else if (event.key === 'ArrowLeft') next = (index - 1 + tabs.length) % tabs.length
  else if (event.key === 'Home') next = 0
  else if (event.key === 'End') next = tabs.length - 1
  else return
  event.preventDefault()
  active.value = tabs[next].id
}

async function load() {
  const id = ++loadId
  const selected = month.value
  const scope = props.scope
  error.value = ''
  try {
    const data = await request(`/api/stats?${new URLSearchParams({ month: selected, scope })}`)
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
            required placeholder="YYYY-MM" pattern="[0-9]{4}-(0[1-9]|1[0-2])" data-error="stats-month-error">
          <p id="stats-month-error" class="error-msg">请选择月份，格式为 YYYY-MM。</p>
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
        <p class="eyebrow">{{ company ? '全员已提交' : '本人已提交' }}</p>
        <h2 id="stats-summary-title">{{ appliedMonth.slice(0, 4) }} 年 {{ stats.title }}</h2>
        <p class="display num"><span class="display__unit">¥</span>{{ formatMoney(stats.totalAmount).slice(1) }}</p>
        <p class="lede">{{ stats.lede }}</p>
        <p v-if="!company" class="actions"><router-link class="button button--primary" to="/bills">查看我的账单</router-link></p>
      </div>
      <dl class="side-metrics">
        <div>
          <dt>待审核</dt>
          <dd>{{ stats.pending.count }} 笔</dd>
          <dd class="num">{{ formatMoney(stats.pending.amount) }}</dd>
        </div>
        <div>
          <dt>已支付</dt>
          <dd>{{ stats.paid.count }} 笔</dd>
          <dd class="num">{{ formatMoney(stats.paid.amount) }}</dd>
        </div>
        <div>
          <dt>已驳回</dt>
          <dd>{{ stats.rejected.count }} 笔</dd>
          <dd class="num">{{ formatMoney(stats.rejected.amount) }}</dd>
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
    <section v-if="company" aria-labelledby="dimension-title">
      <div class="dimension-head">
        <h2 id="dimension-title">分类对照</h2>
      </div>
      <div class="tabs" role="tablist" aria-label="统计维度" @keydown="onTabKey">
        <button
          v-for="tab in tabs"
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
              <span>{{ item.name }}</span>
              <span class="bars__track"><span class="bars__fill" :style="{ '--share': `${item.share}%` }"></span></span>
              <span class="bars__value num">{{ formatMoney(item.amount) }}</span>
            </li>
          </ul>
        </div>
      </div>
    </section>
  </template>
</template>
