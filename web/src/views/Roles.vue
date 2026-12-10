<template>
  <div>
    <el-table :data="roles" border>
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="roleCode" label="编码" />
      <el-table-column prop="roleName" label="名称" />
      <el-table-column prop="remark" label="备注" />
    </el-table>
    <h3 style="margin-top:24px">全部权限码</h3>
    <el-tag v-for="p in perms" :key="p.id" style="margin:4px">{{ p.permCode }} - {{ p.permName }}</el-tag>
  </div>
</template>
<script setup>
import { onMounted, ref } from 'vue'
import { userHttp } from '../api/http'
const roles = ref([])
const perms = ref([])
onMounted(async () => {
  const r = await userHttp.get('/api/roles', { params: { pageNo: 1, pageSize: 50 }, skipCrypto: true })
  roles.value = r.data.data.records
  const p = await userHttp.get('/api/roles/permissions', { skipCrypto: true })
  perms.value = p.data.data
})
</script>
