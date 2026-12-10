<template>
  <div>
    <el-form inline>
      <el-form-item label="姓名"><el-input v-model="name" clearable /></el-form-item>
      <el-form-item label="部门"><el-input v-model="department" clearable /></el-form-item>
      <el-button type="primary" :loading="submitting" @click="submit">提交导出</el-button>
      <el-button @click="refresh" :disabled="!taskId">刷新进度</el-button>
      <el-button type="success" @click="download" :disabled="status !== 'SUCCESS'">下载</el-button>
    </el-form>
    <el-descriptions :column="1" border style="max-width:520px">
      <el-descriptions-item label="任务号">{{ taskId || '-' }}</el-descriptions-item>
      <el-descriptions-item label="状态">{{ status || '-' }}</el-descriptions-item>
      <el-descriptions-item label="进度">{{ progress }}%</el-descriptions-item>
      <el-descriptions-item label="错误">{{ errorMessage || '-' }}</el-descriptions-item>
    </el-descriptions>
  </div>
</template>
<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { adminHttp } from '../api/http'
const name = ref('')
const department = ref('')
const taskId = ref('')
const status = ref('')
const progress = ref(0)
const errorMessage = ref('')
const submitting = ref(false)
async function submit() {
  submitting.value = true
  try {
    const { data } = await adminHttp.post('/api/employees/exports', { name: name.value, department: department.value }, { skipCrypto: true })
    if (data.code !== 0) return ElMessage.error(data.message)
    taskId.value = data.data.taskId
    status.value = data.data.status
    progress.value = data.data.progressPercent || 0
    errorMessage.value = data.data.errorMessage || ''
    ElMessage.success('已提交')
    poll()
  } finally {
    submitting.value = false
  }
}
async function refresh() {
  if (!taskId.value) return
  const { data } = await adminHttp.get(`/api/exports/${taskId.value}`, { skipCrypto: true })
  if (data.code !== 0) return ElMessage.error(data.message)
  status.value = data.data.status
  progress.value = data.data.progressPercent || 0
  errorMessage.value = data.data.errorMessage || ''
}
function poll() {
  const timer = setInterval(async () => {
    await refresh()
    if (status.value === 'SUCCESS' || status.value === 'FAILED') clearInterval(timer)
  }, 800)
}
async function download() {
  const res = await adminHttp.get(`/api/exports/${taskId.value}/download`, { responseType: 'blob', skipCrypto: true })
  const url = URL.createObjectURL(res.data)
  const a = document.createElement('a')
  a.href = url
  a.download = 'employees.xlsx'
  a.click()
  URL.revokeObjectURL(url)
}
</script>
