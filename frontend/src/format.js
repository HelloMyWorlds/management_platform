export async function ensureTemporal() {
  if (typeof Temporal !== 'undefined') return
  const module = await import('temporal-polyfill')
  globalThis.Temporal = module.Temporal
}

export function formatMoney(value) {
  const number = Number(value)
  if (!Number.isFinite(number)) return '¥0'
  const hasFraction = Math.round(number * 100) % 100 !== 0
  const text = new Intl.NumberFormat('zh-CN', {
    minimumFractionDigits: hasFraction ? 2 : 0,
    maximumFractionDigits: 2,
  }).format(number)
  return `¥${text}`
}

export function formatMoneyOrDash(value) {
  if (value == null || value === '') return '-'
  return formatMoneyExact(value)
}

export function formatMoneyExact(value) {
  const number = Number(value)
  if (!Number.isFinite(number)) return '¥0.00'
  return `¥${new Intl.NumberFormat('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }).format(number)}`
}

export function formatFileSize(bytes) {
  const size = Number(bytes)
  if (!Number.isFinite(size) || size < 0) return ''
  if (size < 1024) return `${Math.round(size)} B`
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(size < 10 * 1024 ? 1 : 0)} KB`
  return `${(size / (1024 * 1024)).toFixed(1)} MB`
}

export function formatDateTime(value) {
  if (!value) return ''
  const text = String(value).replace(' ', 'T').slice(0, 19)
  if (typeof Temporal !== 'undefined') {
    const dateTime = Temporal.PlainDateTime.from(text)
    const hour = String(dateTime.hour).padStart(2, '0')
    const minute = String(dateTime.minute).padStart(2, '0')
    return `${dateTime.month}月${dateTime.day}日 ${hour}:${minute}`
  }
  const match = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})/.exec(text)
  if (!match) return ''
  return `${Number(match[2])}月${Number(match[3])}日 ${match[4]}:${match[5]}`
}

export function formatDay(value) {
  const iso = String(value || '').slice(0, 10)
  if (typeof Temporal !== 'undefined') {
    const date = Temporal.PlainDate.from(iso)
    return `${date.month}月${date.day}日`
  }
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(iso)
  if (!match) return ''
  return `${Number(match[2])}月${Number(match[3])}日`
}

export function todayInShanghai() {
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Asia/Shanghai',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).formatToParts()
  const values = Object.fromEntries(parts.map(({ type, value }) => [type, value]))
  return `${values.year}-${values.month}-${values.day}`
}

export async function recentMonths(count = 12) {
  await ensureTemporal()
  const today = Temporal.Now.plainDateISO('Asia/Shanghai')
  let month = today.toPlainYearMonth()
  const items = []
  for (let index = 0; index < count; index += 1) {
    items.push({
      value: month.toString(),
      label: `${month.year}年${month.month}月`,
    })
    month = month.subtract({ months: 1 })
  }
  return items
}

export function currentMonthValue() {
  return todayInShanghai().slice(0, 7)
}
