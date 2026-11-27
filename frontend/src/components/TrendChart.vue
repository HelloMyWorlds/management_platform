<script setup>
import { computed, useId } from 'vue'
import { formatMoney } from '../format'

const props = defineProps({
  points: { type: Array, required: true },
  mode: { type: String, default: 'bar' },
  title: { type: String, required: true },
  caption: { type: String, required: true },
})

const titleId = useId()
const values = computed(() => props.points.map((point) => Number(point.amount) || 0))
const peak = computed(() => Math.max(...values.value, 1))
const step = computed(() => {
  if (peak.value <= 500) return 100
  if (peak.value <= 2000) return 500
  if (peak.value <= 8000) return 2000
  return 4000
})
const ceiling = computed(() => Math.max(step.value, Math.ceil(peak.value / step.value) * step.value))
const centers = computed(() => {
  const count = Math.max(props.points.length, 1)
  const left = 104
  const right = 564
  if (count === 1) return [(left + right) / 2]
  return props.points.map((_, index) => left + ((right - left) * index) / (count - 1))
})
const top = 28
const base = props.mode === 'line' ? 200 : 186
const span = base - top

function yOf(value) {
  return base - (value / ceiling.value) * span
}

function formatAxis(value) {
  if (value >= 10000) {
    const wan = value / 10000
    return `${wan % 1 === 0 ? wan.toFixed(0) : wan.toFixed(1)}万`
  }
  return String(Math.round(value))
}

const ticks = computed(() => [0, 1, 2, 3, 4].map((tick) => {
  const ratio = tick / 4
  return { y: top + (1 - ratio) * span, label: formatAxis(ceiling.value * ratio) }
}))

const bars = computed(() => values.value.map((value, index) => {
  const height = (value / ceiling.value) * span
  return {
    x: centers.value[index] - 16,
    y: base - height,
    height: value > 0 ? Math.max(height, 2) : 0,
    label: props.points[index].label,
    cx: centers.value[index],
  }
}))

const linePath = computed(() => centers.value.map((center, index) => `${index === 0 ? 'M' : 'L'}${center} ${yOf(values.value[index]).toFixed(1)}`).join(''))
const areaPath = computed(() => (centers.value.length ? `${linePath.value}V${base}H${centers.value[0]}Z` : ''))
const description = computed(() => props.points.map((point) => `${point.label} ${formatMoney(point.amount)}`).join('，'))
</script>

<template>
  <svg :viewBox="mode === 'line' ? '0 0 640 248' : '0 0 640 236'" role="img" :aria-labelledby="titleId">
    <title :id="titleId">{{ title }}</title>
    <desc>{{ description }}</desc>
    <g aria-hidden="true" fill="currentColor">
      <line
        v-for="tick in ticks"
        :key="tick.label"
        x1="72"
        :y1="tick.y"
        x2="612"
        :y2="tick.y"
        stroke="currentColor"
        stroke-opacity="0.28"
      />
      <text v-for="tick in ticks" :key="`${tick.label}-label`" x="0" :y="tick.y + 4" font-size="12">{{ tick.label }}</text>
      <template v-if="mode === 'bar'">
        <rect
          v-for="bar in bars"
          :key="bar.label"
          :x="bar.x"
          :y="bar.y"
          width="32"
          :height="bar.height"
        />
        <text v-for="bar in bars" :key="`${bar.label}-month`" :x="bar.cx" y="212" text-anchor="middle" font-size="12">{{ bar.label }}</text>
      </template>
      <template v-else>
        <path :d="areaPath" fill="currentColor" fill-opacity="0.1" stroke="none" />
        <path :d="linePath" fill="none" stroke="currentColor" stroke-width="2" />
        <circle
          v-for="(point, index) in points"
          :key="point.month"
          :cx="centers[index]"
          :cy="yOf(values[index])"
          :r="index === points.length - 1 ? 5 : 3.5"
        />
        <text
          v-for="(point, index) in points"
          :key="`${point.month}-label`"
          :x="centers[index]"
          y="228"
          text-anchor="middle"
          font-size="12"
        >{{ point.label }}</text>
      </template>
    </g>
  </svg>
  <figcaption>{{ caption }}</figcaption>
</template>
