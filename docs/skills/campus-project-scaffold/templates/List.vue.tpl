<template>
  <div>
    <h2 class="page-title">{{Entity}}管理</h2>
    <div class="toolbar">
      <el-button type="primary" @click="load">刷新</el-button>
    </div>
    <el-table :data="list" stripe>
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="status" label="状态" />
    </el-table>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { list{{Entity}} } from '../api/{{module}}'

const list = ref([])

const load = async () => {
  const res = await list{{Entity}}()
  list.value = res.data || []
}

onMounted(load)
</script>
