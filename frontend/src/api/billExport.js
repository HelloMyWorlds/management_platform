import { saveFile } from './http'

function cell(value) {
  if (typeof value === 'number') return String(value)
  const text = String(value ?? '')
  // 用户填写的文本在表格软件中按文字打开。
  const safe = /^[\t\r\n]|^[\s]*[=+@-]/.test(text) ? "'" + text : text
  return '"' + safe.replaceAll('"', '""') + '"'
}

export function exportBillRows(rows, title, month) {
  const records = rows.map((bill) => [
    bill.billNo, bill.title, bill.applicantName, bill.department, bill.expenseType,
    bill.amount, bill.statusLabel, bill.occurredOn,
  ].map(cell).join(','))
  const csv = '\uFEFF单号,标题,报销人,部门,类型,金额,状态,发生日期\r\n' + records.join('\r\n')
  saveFile(new Blob([csv], { type: 'text/csv;charset=utf-8' }), `${title}-${month || '全部'}.csv`)
}
