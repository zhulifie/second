<template>
  <div>
    <el-form inline>
      <el-form-item label="用户名"><el-input v-model="username" clearable /></el-form-item>
      <el-button type="primary" @click="load">查询</el-button>
    </el-form>
    <el-table :data="rows" border>
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="username" label="用户名" />
      <el-table-column prop="nickname" label="昵称" />
      <el-table-column prop="mobile" label="手机号" />
      <el-table-column prop="email" label="邮箱" />
      <el-table-column prop="roles" label="角色">
        <template #default="{ row }">{{ (row.roles || []).join(',') }}</template>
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
import { ElMessage } from 'element-plus'
import { userHttp } from '../api/http'
const rows = ref([])
const total = ref(0)
const pageNo = ref(1)
const pageSize = ref(10)
const username = ref('')
async function load() {
  const { data } = await userHttp.get('/api/users', { params: { username: username.value, pageNo: pageNo.value, pageSize: pageSize.value }, skipCrypto: true })
  if (data.code !== 0) return ElMessage.error(data.message)
  rows.value = data.data.records
  total.value = data.data.total
}
onMounted(load)
</script>
