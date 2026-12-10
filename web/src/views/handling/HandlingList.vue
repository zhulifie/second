<template>
  <div class="handling-page">
    <div class="handling-head">
      <h3 class="handling-title">经办</h3>
      <el-radio-group v-model="status" @change="onFilterChange">
        <el-radio-button value="">全部</el-radio-button>
        <el-radio-button value="PENDING">待处理</el-radio-button>
        <el-radio-button value="DONE">已处理</el-radio-button>
        <el-radio-button value="CANCELLED">已取消</el-radio-button>
      </el-radio-group>
    </div>

    <el-table
      v-loading="loading"
      :data="rows"
      border
      highlight-current-row
      class="handling-table"
      empty-text="暂无经办任务"
      @row-click="openDetail"
    >
      <el-table-column prop="title" label="标题" min-width="160" show-overflow-tooltip />
      <el-table-column label="待办状态" width="90">
        <template #default="{ row }">
          <el-tag size="small" :type="todoTagType(row.status)">{{ row.statusLabel || todoLabel(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="bizType" label="业务类型" width="90" />
      <el-table-column prop="bizId" label="业务单据" width="150" show-overflow-tooltip />
      <el-table-column label="发起人" width="110">
        <template #default="{ row }">{{ userText(row.applicantId) }}</template>
      </el-table-column>
      <el-table-column label="当前处理人" width="120">
        <template #default="{ row }">{{ userText(row.currentHandlerId) }}</template>
      </el-table-column>
      <el-table-column label="流程状态" width="100">
        <template #default="{ row }">
          <el-tag size="small" effect="plain" :type="flowTagType(row.flowStatus)">{{ flowLabel(row.flowStatus) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="收到时间" width="165">
        <template #default="{ row }">{{ formatTime(row.createdTime) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="70">
        <template #default="{ row }">
          <el-button type="primary" link @click.stop="openDetail(row)">经办</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination
      style="margin-top:12px"
      layout="total, prev, pager, next"
      :total="total"
      v-model:current-page="pageNo"
      :page-size="pageSize"
      @current-change="load"
    />
  </div>
</template>
<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { fetchMyTodos } from '../../api/approval'
import { currentUserId, errorMessage } from '../../utils/auth'
import { todoLabel, flowLabel, todoTagType, flowTagType, formatTime } from '../mobile/labels'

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
      ElMessage.error(data.message || '加载经办列表失败')
      return
    }
    rows.value = data.data?.records || []
    total.value = data.data?.total || 0
  } catch (e) {
    ElMessage.error(errorMessage(e, '加载经办列表失败'))
  } finally {
    loading.value = false
  }
}

function onFilterChange() {
  pageNo.value = 1
  load()
}

function openDetail(row) {
  router.push(`/handling/${row.flowId}`)
}

onMounted(load)
</script>
<style scoped>
.handling-head { display: flex; align-items: center; gap: 24px; margin-bottom: 12px; }
.handling-title { margin: 0; font-size: 18px; }
.handling-table :deep(.el-table__row) { cursor: pointer; }
</style>
