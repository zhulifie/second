import { adminHttp } from './http'

// 审批接口都在后台业务服务 admin-service（8082），开发环境经 Vite 代理 /admin-api 转发
const SKIP = { skipCrypto: true }

/** 当前用户待办。status 为空查全部，可选 PENDING / DONE / CANCELLED */
export function fetchMyTodos({ status, pageNo = 1, pageSize = 10 } = {}) {
  const params = { pageNo, pageSize }
  if (status) params.status = status
  return adminHttp.get('/api/approvals/todos/mine', { params, ...SKIP })
}

export function fetchFlow(flowId) {
  return adminHttp.get(`/api/approvals/${flowId}`, SKIP)
}

export function fetchRecords(flowId) {
  return adminHttp.get(`/api/approvals/${flowId}/records`, SKIP)
}

/** 审批通过并结束 */
export function approveFlow(flowId, opinion) {
  return adminHttp.post(`/api/approvals/${flowId}/approve`, { opinion }, SKIP)
}

/** 退回给发起人 */
export function returnFlow(flowId, opinion) {
  return adminHttp.post(`/api/approvals/${flowId}/return`, { opinion }, SKIP)
}

/** 拒绝并结束 */
export function rejectFlow(flowId, opinion) {
  return adminHttp.post(`/api/approvals/${flowId}/reject`, { opinion }, SKIP)
}

/** 提交下一手 */
export function submitNextFlow(flowId, nextHandlerId, opinion) {
  return adminHttp.post(`/api/approvals/${flowId}/submit-next`, { nextHandlerId, opinion }, SKIP)
}
