<template>
  <div class="ap-page" v-loading="loading">
    <el-alert v-if="loadError" type="error" :title="loadError" show-icon :closable="false" />

    <section v-if="flow" class="ap-card">
      <div class="ap-title-row">
        <h3 class="ap-title">{{ flow.title }}</h3>
        <el-tag :type="flowTagType(flow.status)">{{ flow.statusLabel || flowLabel(flow.status) }}</el-tag>
      </div>
      <div class="ap-kv"><span class="ap-k">流程编号</span><span class="ap-v">#{{ flow.id }}</span></div>
      <div class="ap-kv"><span class="ap-k">业务类型</span><span class="ap-v">{{ flow.bizType }}</span></div>
      <div class="ap-kv"><span class="ap-k">业务单据</span><span class="ap-v">{{ flow.bizId }}</span></div>
      <div class="ap-kv"><span class="ap-k">发起人</span><span class="ap-v">{{ userText(flow.applicantId) }}</span></div>
      <div class="ap-kv"><span class="ap-k">当前处理人</span><span class="ap-v">{{ userText(flow.currentHandlerId) }}</span></div>
      <div class="ap-kv"><span class="ap-k">发起时间</span><span class="ap-v">{{ formatTime(flow.createdTime) }}</span></div>
      <div class="ap-kv"><span class="ap-k">更新时间</span><span class="ap-v">{{ formatTime(flow.updatedTime) }}</span></div>
    </section>

    <section v-if="flow" class="ap-card">
      <h4 class="ap-section-title">操作流水</h4>
      <el-empty v-if="records.length === 0" description="暂无操作记录" :image-size="60" />
      <el-timeline v-else class="ap-timeline">
        <el-timeline-item
          v-for="r in records"
          :key="r.id"
          :timestamp="formatTime(r.createdTime)"
          placement="top"
          :type="recordType(r.action)"
        >
          <div class="ap-record-action">{{ r.actionLabel || r.action }}</div>
          <div class="ap-record-line">操作人：{{ userText(r.operatorId) }}</div>
          <div v-if="r.toUserId != null && r.action !== 'APPROVE'" class="ap-record-line">流转到：{{ userText(r.toUserId) }}</div>
          <div v-if="r.opinion" class="ap-record-opinion">意见：{{ r.opinion }}</div>
        </el-timeline-item>
      </el-timeline>
    </section>

    <section v-if="flow && !canOperate" class="ap-hint">{{ disabledReason }}</section>

    <div v-if="canOperate" class="ap-actions-spacer" />
    <div v-if="canOperate" class="ap-actions">
      <el-button type="primary" :loading="acting === 'approve'" :disabled="!!acting" @click="openAction('approve')">审批</el-button>
      <el-button type="warning" :loading="acting === 'return'" :disabled="!!acting" @click="openAction('return')">退回</el-button>
      <el-button type="danger" :loading="acting === 'reject'" :disabled="!!acting" @click="openAction('reject')">拒绝</el-button>
      <el-button type="success" :loading="acting === 'next'" :disabled="!!acting" @click="openAction('next')">提交下一手</el-button>
    </div>

    <el-dialog
      v-model="dialogVisible"
      :title="dialogTitle"
      width="92%"
      :style="{ maxWidth: '440px' }"
      :close-on-click-modal="false"
      append-to-body
    >
      <el-form label-position="top" @submit.prevent>
        <el-form-item v-if="actionType === 'next'" label="下一个人的用户 ID" required>
          <el-input v-model="nextHandlerId" type="number" inputmode="numeric" placeholder="例如 3" />
        </el-form-item>
        <el-form-item label="意见（选填）">
          <el-input v-model="opinion" type="textarea" :rows="3" maxlength="1000" show-word-limit placeholder="填写处理意见" />
        </el-form-item>
        <div v-if="actionType === 'return'" class="ap-dialog-tip">退回后交给发起人，发起人修改后可重新提交。</div>
        <div v-if="actionType === 'approve'" class="ap-dialog-tip">审批即同意并结束流程。</div>
        <div v-if="actionType === 'reject'" class="ap-dialog-tip">拒绝后流程结束。</div>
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
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { fetchFlow, fetchRecords, approveFlow, returnFlow, rejectFlow, submitNextFlow } from '../../api/approval'
import { currentUserId, can, errorMessage } from '../../utils/auth'
import { flowLabel, flowTagType, formatTime } from './labels'

const route = useRoute()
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
      ElMessage.error(r.data.message || '加载操作流水失败')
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
.ap-card {
  background: #fff;
  border-radius: 10px;
  padding: 14px 12px;
  margin-bottom: 12px;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.06);
}
.ap-title-row { display: flex; justify-content: space-between; align-items: flex-start; gap: 8px; margin-bottom: 8px; }
.ap-title { margin: 0; font-size: 17px; color: #1f2329; word-break: break-all; }
.ap-kv { display: flex; justify-content: space-between; gap: 12px; padding: 7px 0; border-top: 1px solid #f2f3f5; font-size: 14px; }
.ap-k { color: #86909c; flex-shrink: 0; }
.ap-v { color: #1f2329; text-align: right; word-break: break-all; }
.ap-section-title { margin: 0 0 12px; font-size: 15px; }
.ap-timeline { padding-left: 4px; }
.ap-record-action { font-weight: 600; font-size: 14px; }
.ap-record-line { font-size: 13px; color: #4e5969; margin-top: 2px; }
.ap-record-opinion { font-size: 13px; color: #1f2329; margin-top: 4px; background: #f7f8fa; padding: 6px 8px; border-radius: 6px; word-break: break-all; }
.ap-hint { text-align: center; color: #86909c; font-size: 13px; padding: 8px 4px 16px; }
.ap-actions-spacer { height: 76px; }
.ap-actions {
  position: fixed;
  left: 50%;
  transform: translateX(-50%);
  bottom: 0;
  width: 100%;
  max-width: 480px;
  box-sizing: border-box;
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 8px;
  padding: 10px 12px calc(10px + env(safe-area-inset-bottom));
  background: #fff;
  border-top: 1px solid #eee;
  z-index: 20;
}
.ap-actions .el-button { margin: 0; padding: 10px 4px; font-size: 14px; }
.ap-dialog-tip { font-size: 12px; color: #86909c; }
</style>
