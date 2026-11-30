export const PERMISSION_NAV = [
  { perm: 'stats', label: '统计', to: '/' },
  { perm: 'bills', label: '我的账单', to: '/bills' },
  { perm: 'review', label: '审核', to: '/review' },
  { perm: 'entry', label: '录入', to: '/entry' },
  { perm: 'users', label: '用户', to: '/users' },
  { perm: 'roles', label: '权限', to: '/roles' },
]

export const EXTRA_PERMISSIONS = [
  { perm: 'pay', label: '支付' },
]

const [stats, ...otherPages] = PERMISSION_NAV

export const NAV = [
  { ...stats, label: '我的统计' },
  { ...stats, label: '全员统计', to: '/stats/company', requires: 'review' },
  { perm: 'review', label: '审核', to: '/review', anyOf: ['review', 'pay'] },
  ...otherPages.filter((item) => item.perm !== 'review'),
]

export const DENY = {
  stats: '当前角色未开放「我的统计」。管理员可在「权限」里勾选「统计」。',
  bills: '当前角色的侧栏没有「我的账单」。管理员可在「权限」里勾选这一栏。',
  review: '当前角色的侧栏没有「审核」。管理员可在「权限」里勾选这一栏。',
  entry: '当前角色的侧栏没有「录入」。管理员可在「权限」里勾选这一栏。',
  users: '当前角色的侧栏没有「用户」。换成管理员后，可以在这里给用户指定角色。',
  roles: '当前角色的侧栏没有「权限」。换成管理员后，可以管理角色。',
}

export const DEPARTMENTS = ['市场部', '人力', '行政', '研发', '财务']
export const EXPENSE_TYPES = ['差旅', '餐饮', '办公', '交通', '其他']
export const PAYMENTS = ['个人垫付', '对公支付']

export const STATUSES = [
  { value: 'DRAFT', label: '待提交' },
  { value: 'PENDING', label: '待审核' },
  { value: 'APPROVED', label: '已通过' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'PAID', label: '已支付' },
  { value: 'VOIDED', label: '已作废' },
]

export const STATUS_MARK = {
  DRAFT: '○',
  PENDING: '△',
  APPROVED: '◇',
  REJECTED: '×',
  PAID: '✓',
  VOIDED: '—',
}

export const STATUS_CLASS = {
  DRAFT: 'status--draft',
  PENDING: 'status--review',
  APPROVED: 'status--approved',
  REJECTED: 'status--rejected',
  PAID: 'status--paid',
  VOIDED: 'status--draft',
}
