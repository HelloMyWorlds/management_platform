export function filterEcho({ months, month, from, to, statusLabel, type, department, keyword }) {
  const parts = []
  if (from || to) parts.push(`${from || '不限'}至${to || '不限'}`)
  else if (month) parts.push(months.find((item) => item.value === month)?.label || month)
  else parts.push('全部月份')
  parts.push(statusLabel || '全部状态')
  if (type) parts.push(type)
  if (department) parts.push(department)
  if (keyword) parts.push(`「${keyword}」`)
  return parts.join(' · ')
}

export function invoiceLabel(bill) {
  if (bill?.invoiceNo) return bill.invoiceNo
  const extra = (bill?.attachments || []).map((file) => file.invoiceNo).find(Boolean)
  return extra || '-'
}

export function sumAmounts(items, field = 'amount') {
  const cents = items.reduce((sum, item) => {
    const value = Number(item[field])
    return sum + (Number.isFinite(value) ? Math.round(value * 100) : 0)
  }, 0)
  return cents / 100
}
