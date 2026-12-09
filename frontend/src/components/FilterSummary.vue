<script setup>
import { computed } from 'vue'
import { formatMoneyExact } from '../format'
import { sumAmounts } from '../listFilters'

const props = defineProps({
  echo: { type: String, required: true },
  items: { type: Array, required: true },
  scope: { type: String, required: true },
})

const excluded = new Set(['DRAFT', 'VOIDED'])
const counted = computed(() => props.items.filter((item) => !excluded.has(item.status)))
const pending = computed(() => props.items.filter((item) => item.status === 'PENDING'))
const countedAmount = computed(() => sumAmounts(counted.value))
const pendingAmount = computed(() => sumAmounts(pending.value))
const substituteRows = computed(() => counted.value.filter((item) => item.substituteAmount != null && item.substituteAmount !== ''))
const substituteAmount = computed(() => sumAmounts(substituteRows.value, 'substituteAmount'))
const draftCount = computed(() => props.items.filter((item) => item.status === 'DRAFT').length)
const scopeText = computed(() => (
  props.scope === 'review'
    ? '合计在当前账号的审核权限范围内。'
    : '只含当前账号本人的账单。'
))
</script>

<template>
  <section class="summary" aria-label="当前筛选合计">
    <p class="summary__echo">当前：{{ echo }} · 共 {{ items.length }} 条</p>
    <dl class="summary__cards">
      <div>
        <dt>计入合计</dt>
        <dd class="num">{{ counted.length }} 笔</dd>
      </div>
      <div>
        <dt>实际费用</dt>
        <dd class="num">{{ formatMoneyExact(countedAmount) }}</dd>
      </div>
      <div>
        <dt>替票费用</dt>
        <dd class="num">{{ substituteRows.length ? formatMoneyExact(substituteAmount) : '-' }}</dd>
      </div>
      <div v-if="scope === 'review'">
        <dt>待审核</dt>
        <dd class="num">{{ pending.length }} 笔 · {{ formatMoneyExact(pendingAmount) }}</dd>
      </div>
    </dl>
    <p class="hint">
      {{ scopeText }}草稿和已作废不计入上方合计。实际费用与替票费用分开统计，替票不并入实际费用。
      <template v-if="draftCount">列表中另有 {{ draftCount }} 条草稿。</template>
      <template v-if="!items.length">这个条件下没有账单。</template>
    </p>
  </section>
</template>
