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
    bill.billNo, bill.applicantName, bill.department, bill.expenseType, bill.amount,
    bill.substituteAmount ?? '', bill.invoiceNo || '', bill.occurredOn,
    bill.statusLabel, bill.reviewerName, bill.reviewedAt, bill.payerName, bill.paidAt, bill.paymentMethod,
  ].map(cell).join(','))
  const csv = '\uFEFF单号,报销人,部门,类型,实际费用,替票费用,发票号码,发生日,状态,审核人,审核时间,支付人,支付时间,支付方式\r\n' + records.join('\r\n')
  saveFile(new Blob([csv], { type: 'text/csv;charset=utf-8' }), `${title}-${month || '全部'}.csv`)
}
