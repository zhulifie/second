const TODO_LABELS = { PENDING: '待处理', DONE: '已处理', CANCELLED: '已取消' }
const FLOW_LABELS = { APPROVING: '审批中', RETURNED: '已退回', WITHDRAWN: '已撤回', REJECTED: '已拒绝', APPROVED: '已通过' }

export function todoLabel(code) { return TODO_LABELS[code] || code || '-' }
export function flowLabel(code) { return FLOW_LABELS[code] || code || '-' }

export function todoTagType(code) {
  if (code === 'PENDING') return 'warning'
  if (code === 'DONE') return 'success'
  if (code === 'CANCELLED') return 'info'
  return ''
}

export function flowTagType(code) {
  if (code === 'APPROVING') return 'primary'
  if (code === 'APPROVED') return 'success'
  if (code === 'REJECTED') return 'danger'
  if (code === 'RETURNED') return 'warning'
  if (code === 'WITHDRAWN') return 'info'
  return ''
}

export function formatTime(t) {
  if (!t) return '-'
  return String(t).replace('T', ' ').slice(0, 19)
}
