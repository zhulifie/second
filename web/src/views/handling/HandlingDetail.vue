<template>
  <div class="handling-detail" v-loading="loading">
    <div class="hd-head">
      <el-button @click="backToList">返回经办列表</el-button>
      <h3 class="hd-page-title">经办详情</h3>
    </div>

    <el-alert v-if="loadError" type="error" :title="loadError" show-icon :closable="false" style="margin-bottom:12px" />

    <!-- 上面：经办信息 -->
    <el-card v-if="flow" shadow="never" class="hd-card">
      <template #header>
        <div class="hd-card-head">
          <span class="hd-card-title">经办信息</span>
          <el-tag :type="flowTagType(flow.status)">{{ flow.statusLabel || flowLabel(flow.status) }}</el-tag>
        </div>
      </template>
      <el-descriptions :column="3" border>
        <el-descriptions-item label="标题" :span="2">{{ flow.title }}</el-descriptions-item>
        <el-descriptions-item label="流程编号">#{{ flow.id }}</el-descriptions-item>
        <el-descriptions-item label="流程状态">
          <el-tag size="small" effect="plain" :type="flowTagType(flow.status)">{{ flow.statusLabel || flowLabel(flow.status) }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="业务类型">{{ flow.bizType }}</el-descriptions-item>
        <el-descriptions-item label="业务单据">{{ flow.bizId }}</el-descriptions-item>
        <el-descriptions-item label="发起人">{{ userText(flow.applicantId) }}</el-descriptions-item>
        <el-descriptions-item label="当前处理人">{{ userText(flow.currentHandlerId) }}</el-descriptions-item>
        <el-descriptions-item label="发起时间">{{ formatTime(flow.createdTime) }}</el-descriptions-item>
        <el-descriptions-item label="更新时间">{{ formatTime(flow.updatedTime) }}</el-descriptions-item>
      </el-descriptions>

      <div class="hd-actions">
        <template v-if="canOperate">
          <span class="hd-actions-label">经办操作：</span>
          <el-button type="primary" :loading="acting === 'approve'" :disabled="!!acting" @click="openAction('approve')">审批</el-button>
          <el-button type="warning" :loading="acting === 'return'" :disabled="!!acting" @click="openAction('return')">退回</el-button>
          <el-button type="danger" :loading="acting === 'reject'" :disabled="!!acting" @click="openAction('reject')">拒绝</el-button>
          <el-button type="success" :loading="acting === 'next'" :disabled="!!acting" @click="openAction('next')">提交下一手</el-button>
        </template>
        <span v-else class="hd-hint">{{ disabledReason }}</span>
      </div>
    </el-card>

    <!-- 页面最下面：审批流信息（操作流水） -->
    <el-card v-if="flow" shadow="never" class="hd-card hd-flow">
      <template #header>
        <div class="hd-card-head">
          <span class="hd-card-title">审批流信息</span>
          <span class="hd-card-sub">共 {{ records.length }} 条操作记录，按时间先后排列</span>
        </div>
      </template>
      <el-empty v-if="records.length === 0" description="暂无操作记录" :image-size="60" />
      <template v-else>
        <div class="hd-steps">
          <span class="hd-step">发起人：{{ userText(flow.applicantId) }}</span>
          <template v-for="r in records" :key="'step-' + r.id">
            <span class="hd-step-arrow">→</span>
            <span class="hd-step" :class="'hd-step-' + recordType(r.action)">
              {{ stepText(r) }}
            </span>
          </template>
          <template v-if="isApproving">
            <span class="hd-step-arrow">→</span>
            <span class="hd-step hd-step-current">待{{ userText(flow.currentHandlerId) }}处理</span>
          </template>
        </div>

        <el-table :data="records" border size="default">
          <el-table-column type="index" label="序号" width="70" />
          <el-table-column label="时间" width="180">
            <template #default="{ row }">{{ formatTime(row.createdTime) }}</template>
          </el-table-column>
          <el-table-column label="动作" width="130">
            <template #default="{ row }">
              <el-tag size="small" :type="recordType(row.action)">{{ row.actionLabel || row.action }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作人" width="150">
            <template #default="{ row }">{{ userText(row.operatorId) }}</template>
          </el-table-column>
          <el-table-column label="流转到" width="150">
            <template #default="{ row }">{{ row.toUserId != null && row.action !== 'APPROVE' ? userText(row.toUserId) : '-' }}</template>
          </el-table-column>
          <el-table-column label="意见" min-width="200" show-overflow-tooltip>
            <template #default="{ row }">{{ row.opinion || '-' }}</template>
          </el-table-column>
        </el-table>

      </template>
    </el-card>

    <el-dialog
      v-model="dialogVisible"
      :title="dialogTitle"
      width="480px"
      :close-on-click-modal="false"
      append-to-body
    >
      <el-form label-width="140px" @submit.prevent>
        <el-form-item v-if="actionType === 'next'" label="下一个人的用户 ID" required>
          <el-input v-model="nextHandlerId" type="number" placeholder="例如 3" />
        </el-form-item>
        <el-form-item label="意见（选填）">
          <el-input v-model="opinion" type="textarea" :rows="3" maxlength="1000" show-word-limit placeholder="填写处理意见" />
        </el-form-item>
        <div v-if="actionType === 'return'" class="hd-dialog-tip">退回后交给发起人，发起人修改后可重新提交。</div>
        <div v-if="actionType === 'approve'" class="hd-dialog-tip">审批即同意并结束流程。</div>
        <div v-if="actionType === 'reject'" class="hd-dialog-tip">拒绝后流程结束。</div>
      </el-form>
      <template #footer>
        <el-button :disabled="!!acting" @click="dialogVisible = false">取消</el-button>
        <el-button :type="dialogButtonType" :loading="!!acting" @click="confirmAction">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>
<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { fetchFlow, fetchRecords, approveFlow, returnFlow, rejectFlow, submitNextFlow } from '../../api/approval'
import { currentUserId, can, errorMessage } from '../../utils/auth'
import { flowLabel, flowTagType, formatTime } from '../mobile/labels'

const route = useRoute()
const router = useRouter()
const flowId = computed(() => route.params.flowId)
const me = ref(currentUserId())

const flow = ref(null)
const records = ref([])
const loading = ref(false)
const loadError = ref('')

const dialogVisible = ref(false)
const actionType = ref('')
const opinion = ref('')
const nextHandlerId = ref('')
const acting = ref('')

const isCurrentHandler = computed(() =>
  flow.value != null && me.value != null && Number(flow.value.currentHandlerId) === Number(me.value)
)
const isApproving = computed(() => flow.value?.status === 'APPROVING')
const canOperate = computed(() => isCurrentHandler.value && isApproving.value && can('approval:operate'))

const disabledReason = computed(() => {
  if (!flow.value) return ''
  if (!isApproving.value) return `流程当前为「${flow.value.statusLabel || flowLabel(flow.value.status)}」，不能再操作。`
  if (!isCurrentHandler.value) return `当前处理人是${userText(flow.value.currentHandlerId)}，你不是当前处理人，只能查看。`
  if (!can('approval:operate')) return '你没有审批处理权限（approval:operate），请联系管理员在角色里勾选。'
  return ''
})

const ACTION_TITLES = { approve: '审批通过', return: '退回给发起人', reject: '拒绝', next: '提交下一手' }
const dialogTitle = computed(() => ACTION_TITLES[actionType.value] || '')
const dialogButtonType = computed(() => ({ approve: 'primary', return: 'warning', reject: 'danger', next: 'success' }[actionType.value] || 'primary'))

function userText(id) {
  if (id == null) return '-'
  return Number(id) === me.value ? `用户 ${id}（我）` : `用户 ${id}`
}

function recordType(action) {
  if (action === 'APPROVE') return 'success'
  if (action === 'REJECT') return 'danger'
  if (action === 'RETURN') return 'warning'
  if (action === 'WITHDRAW') return 'info'
  return 'primary'
}

const STEP_VERBS = { SUBMIT: '提交给', SUBMIT_NEXT: '提交下一手给', RETURN: '退回给', APPROVE: '审批通过', REJECT: '拒绝', WITHDRAW: '撤回' }
/** 流转条上每一步的文字：动作 + 交给谁 */
function stepText(r) {
  const verb = STEP_VERBS[r.action] || r.actionLabel || r.action
  if (r.toUserId != null && r.action !== 'APPROVE') return `${verb} ${userText(r.toUserId)}`
  return r.actionLabel || verb
}

function backToList() {
  router.push('/handling')
}

async function load() {
  loading.value = true
  loadError.value = ''
  me.value = currentUserId()
  try {
    const [f, r] = await Promise.all([fetchFlow(flowId.value), fetchRecords(flowId.value)])
    if (f.data.code !== 0) {
      flow.value = null
      loadError.value = f.data.message || '加载流程失败'
      return
    }
    flow.value = f.data.data
    if (r.data.code === 0) {
      records.value = r.data.data || []
    } else {
      records.value = []
      ElMessage.error(r.data.message || '加载审批流信息失败')
    }
  } catch (e) {
    loadError.value = errorMessage(e, '加载流程失败')
  } finally {
    loading.value = false
  }
}

function openAction(type) {
  actionType.value = type
  opinion.value = ''
  nextHandlerId.value = ''
  dialogVisible.value = true
}

async function confirmAction() {
  const type = actionType.value
  const op = opinion.value.trim() || undefined
  let next = null
  if (type === 'next') {
    const raw = String(nextHandlerId.value).trim()
    if (!/^\d+$/.test(raw) || Number(raw) <= 0) {
      ElMessage.warning('请填写下一个人的用户 ID（正整数）')
      return
    }
    next = Number(raw)
    if (me.value != null && next === Number(me.value)) {
      ElMessage.warning('下一手处理人不能是自己')
      return
    }
  }
  acting.value = type
  try {
    let res
    if (type === 'approve') res = await approveFlow(flowId.value, op)
    else if (type === 'return') res = await returnFlow(flowId.value, op)
    else if (type === 'reject') res = await rejectFlow(flowId.value, op)
    else res = await submitNextFlow(flowId.value, next, op)
    const data = res.data
    if (data.code !== 0) {
      ElMessage.error(data.message || '操作失败')
      if (data.code === 40900) {
        dialogVisible.value = false
        await load()
      }
      return
    }
    dialogVisible.value = false
    ElMessage.success(`${ACTION_TITLES[type]}成功`)
    await load()
  } catch (e) {
    ElMessage.error(errorMessage(e, '操作失败'))
  } finally {
    acting.value = ''
  }
}

watch(flowId, load)
onMounted(load)
</script>
<style scoped>
.hd-head { display: flex; align-items: center; gap: 16px; margin-bottom: 16px; }
.hd-page-title { margin: 0; font-size: 18px; }
.hd-card { margin-bottom: 16px; }
.hd-card-head { display: flex; align-items: center; gap: 12px; }
.hd-card-title { font-weight: 600; font-size: 15px; }
.hd-card-sub { color: #86909c; font-size: 13px; }
.hd-actions { display: flex; align-items: center; gap: 8px; margin-top: 16px; flex-wrap: wrap; }
.hd-actions .el-button + .el-button { margin-left: 0; }
.hd-actions-label { color: #4e5969; font-size: 14px; }
.hd-hint { color: #86909c; font-size: 13px; }
.hd-steps { display: flex; align-items: center; flex-wrap: wrap; gap: 6px; margin-bottom: 14px; }
.hd-step { padding: 4px 10px; border-radius: 4px; background: #ecf5ff; color: #409eff; font-size: 13px; }
.hd-step-success { background: #f0f9eb; color: #67c23a; }
.hd-step-danger { background: #fef0f0; color: #f56c6c; }
.hd-step-warning { background: #fdf6ec; color: #e6a23c; }
.hd-step-info { background: #f4f4f5; color: #909399; }
.hd-step-current { background: #fff; color: #e6a23c; border: 1px dashed #e6a23c; }
.hd-step-arrow { color: #c0c4cc; }
.hd-dialog-tip { font-size: 12px; color: #86909c; padding-left: 140px; }
</style>
