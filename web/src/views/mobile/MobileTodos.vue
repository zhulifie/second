<template>
  <div class="todo-page">
    <div class="todo-filter">
      <el-radio-group v-model="status" size="default" @change="onFilterChange">
        <el-radio-button value="">全部</el-radio-button>
        <el-radio-button value="PENDING">待处理</el-radio-button>
        <el-radio-button value="DONE">已处理</el-radio-button>
        <el-radio-button value="CANCELLED">已取消</el-radio-button>
      </el-radio-group>
    </div>

    <div v-loading="loading" class="todo-list">
      <el-empty v-if="!loading && rows.length === 0" description="暂无待办" />
      <div
        v-for="row in rows"
        :key="row.id"
        class="todo-card"
        @click="openFlow(row)"
      >
        <div class="todo-card-head">
          <span class="todo-title">{{ row.title }}</span>
          <el-tag size="small" :type="todoTagType(row.status)">{{ row.statusLabel || todoLabel(row.status) }}</el-tag>
        </div>
        <div class="todo-meta">
          <span>业务单据：{{ row.bizType }} / {{ row.bizId }}</span>
        </div>
        <div class="todo-meta">
          <span>发起人：{{ userText(row.applicantId) }}</span>
          <span>当前处理人：{{ userText(row.currentHandlerId) }}</span>
        </div>
        <div class="todo-meta">
          <span>流程状态：<el-tag size="small" effect="plain" :type="flowTagType(row.flowStatus)">{{ flowLabel(row.flowStatus) }}</el-tag></span>
          <span>流程 #{{ row.flowId }}</span>
        </div>
        <div class="todo-time">
          <span>收到：{{ formatTime(row.createdTime) }}</span>
          <span v-if="row.finishedTime">完成：{{ formatTime(row.finishedTime) }}</span>
        </div>
      </div>
    </div>

    <div v-if="total > pageSize" class="todo-pager">
      <el-pagination
        small
        background
        layout="prev, pager, next"
        :total="total"
        :page-size="pageSize"
        :pager-count="5"
        v-model:current-page="pageNo"
        @current-change="load"
      />
    </div>
    <div v-else-if="total > 0" class="todo-total">共 {{ total }} 条</div>
  </div>
</template>
<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { fetchMyTodos } from '../../api/approval'
import { currentUserId, errorMessage } from '../../utils/auth'
import { todoLabel, flowLabel, todoTagType, flowTagType, formatTime } from './labels'

const router = useRouter()
const me = currentUserId()
const status = ref('PENDING')
const rows = ref([])
const total = ref(0)
const pageNo = ref(1)
const pageSize = ref(10)
const loading = ref(false)

function userText(id) {
  if (id == null) return '-'
  return Number(id) === me ? `用户 ${id}（我）` : `用户 ${id}`
}

async function load() {
  loading.value = true
  try {
    const { data } = await fetchMyTodos({ status: status.value, pageNo: pageNo.value, pageSize: pageSize.value })
    if (data.code !== 0) {
      rows.value = []
      total.value = 0
      ElMessage.error(data.message || '加载待办失败')
      return
    }
    rows.value = data.data?.records || []
    total.value = data.data?.total || 0
  } catch (e) {
    ElMessage.error(errorMessage(e, '加载待办失败'))
  } finally {
    loading.value = false
  }
}

function onFilterChange() {
  pageNo.value = 1
  load()
}

function openFlow(row) {
  router.push(`/m/approvals/${row.flowId}`)
}

onMounted(load)
</script>
<style scoped>
.todo-filter { margin-bottom: 12px; display: flex; justify-content: center; }
.todo-filter :deep(.el-radio-button__inner) { padding: 8px 12px; }
.todo-list { min-height: 120px; }
.todo-card {
  background: #fff;
  border-radius: 10px;
  padding: 12px;
  margin-bottom: 10px;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.06);
  cursor: pointer;
}
.todo-card:active { background: #f0f5ff; }
.todo-card-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 8px; }
.todo-title { font-size: 15px; font-weight: 600; color: #1f2329; word-break: break-all; }
.todo-meta { display: flex; justify-content: space-between; flex-wrap: wrap; gap: 4px 12px; margin-top: 6px; font-size: 13px; color: #4e5969; }
.todo-time { display: flex; justify-content: space-between; flex-wrap: wrap; margin-top: 6px; font-size: 12px; color: #86909c; }
.todo-pager { display: flex; justify-content: center; margin-top: 8px; }
.todo-total { text-align: center; color: #86909c; font-size: 12px; margin-top: 8px; }
</style>
