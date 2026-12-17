<template>
  <div>
    <h2 class="page-title">管理后台</h2>

    <el-tabs v-model="tab" @tab-change="onTabChange">
      <!-- 用户管理 -->
      <el-tab-pane label="用户管理" name="users">
        <div class="toolbar">
          <el-input v-model="userKeyword" placeholder="搜索用户名 / 昵称" clearable style="width: 240px" @keyup.enter="loadUsers" @clear="loadUsers">
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
          <el-button type="primary" @click="loadUsers">查询</el-button>
        </div>
        <div class="card table-card">
          <el-table :data="users" :header-cell-style="{ background: '#f8fafc' }">
            <el-table-column prop="id" label="ID" width="70" />
            <el-table-column label="用户" min-width="180">
              <template #default="{ row }">
                <div class="user-cell">
                  <el-avatar :size="28" :src="imgUrl(row.avatar)">{{ (row.nickname || row.username || '?').charAt(0) }}</el-avatar>
                  <div>
                    <div class="cell-strong">{{ row.nickname || row.username }}</div>
                    <div class="muted-light fs-12">@{{ row.username }}</div>
                  </div>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="角色" width="150">
              <template #default="{ row }">
                <el-select :model-value="row.role" size="small" @change="val => onRoleChange(row, val)">
                  <el-option label="管理员" value="ADMIN" />
                  <el-option label="社长" value="CLUB_LEADER" />
                  <el-option label="学生" value="STUDENT" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="110">
              <template #default="{ row }">
                <el-switch :model-value="row.status === 1" active-text="正常" inactive-text="禁用" inline-prompt @change="val => onStatusChange(row, val)" />
              </template>
            </el-table-column>
            <el-table-column label="注册时间" width="170">
              <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
            </el-table-column>
          </el-table>
          <el-pagination v-if="userTotal > userSize" layout="total, prev, pager, next" :total="userTotal" :page-size="userSize" :current-page="userPage" @current-change="onUserPage" />
        </div>
      </el-tab-pane>

      <!-- 社团审批队列 -->
      <el-tab-pane label="社团审批" name="clubs">
        <div class="card table-card">
          <div class="card-head">
            <h3 class="section-title">待审批社团（{{ pendingClubs.length }}）</h3>
            <el-button size="small" @click="loadClubs">刷新</el-button>
          </div>
          <el-table :data="pendingClubs" :header-cell-style="{ background: '#f8fafc' }">
            <el-table-column prop="name" label="社团名称" min-width="150" />
            <el-table-column prop="category" label="分类" width="90" />
            <el-table-column prop="description" label="简介" min-width="220" show-overflow-tooltip />
            <el-table-column label="创建时间" width="160"><template #default="{ row }">{{ formatTime(row.createTime) }}</template></el-table-column>
            <el-table-column label="操作" width="160">
              <template #default="{ row }">
                <el-button size="small" type="primary" @click="approve(row, true)">通过</el-button>
                <el-button size="small" type="danger" plain @click="approve(row, false)">驳回</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-empty v-if="!pendingClubs.length" description="没有待审批的社团" :image-size="70" />
        </div>
      </el-tab-pane>

      <!-- 操作日志 -->
      <el-tab-pane label="操作审计日志" name="logs">
        <div class="toolbar">
          <el-input v-model="logKeyword" placeholder="搜索模块 / 操作 / 方法" clearable style="width: 240px" @keyup.enter="loadLogs" @clear="loadLogs">
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
          <el-button type="primary" @click="loadLogs">查询</el-button>
        </div>
        <div class="card table-card">
          <el-table :data="logs" :header-cell-style="{ background: '#f8fafc' }">
            <el-table-column label="时间" width="165"><template #default="{ row }">{{ formatTime(row.createTime) }}</template></el-table-column>
            <el-table-column prop="userId" label="用户ID" width="80" />
            <el-table-column prop="module" label="模块" width="110" />
            <el-table-column prop="action" label="操作" width="150" />
            <el-table-column prop="method" label="方法" min-width="200" show-overflow-tooltip />
            <el-table-column prop="ip" label="IP" width="130" />
          </el-table>
          <el-pagination v-if="logTotal > logSize" layout="total, prev, pager, next" :total="logTotal" :page-size="logSize" :current-page="logPage" @current-change="onLogPage" />
          <el-empty v-if="!logs.length" description="暂无操作日志" :image-size="70" />
        </div>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import { getUserPage, changeUserRole, changeUserStatus, getOperationLogs } from '../api/user'
import { getClubs, approveClub } from '../api/club'
import { formatTime, imgUrl } from '../utils/format'

const tab = ref('users')

const users = ref([])
const userTotal = ref(0)
const userPage = ref(1)
const userSize = ref(10)
const userKeyword = ref('')

const pendingClubs = ref([])

const logs = ref([])
const logTotal = ref(0)
const logPage = ref(1)
const logSize = ref(10)
const logKeyword = ref('')

const loaded = { users: false, clubs: false, logs: false }

const loadUsers = async () => {
  const res = await getUserPage({ page: userPage.value, size: userSize.value, keyword: userKeyword.value || undefined })
  users.value = res.data.records || []
  userTotal.value = res.data.total || 0
  loaded.users = true
}
const onUserPage = (p) => { userPage.value = p; loadUsers() }

const onRoleChange = async (row, role) => {
  await changeUserRole(row.id, role)
  row.role = role
  ElMessage.success('角色已更新')
}
const onStatusChange = async (row, val) => {
  await changeUserStatus(row.id, val ? 1 : 0)
  row.status = val ? 1 : 0
  ElMessage.success(val ? '已启用' : '已禁用')
}

const loadClubs = async () => {
  const res = await getClubs({ status: 'PENDING', page: 1, size: 50 })
  pendingClubs.value = res.data.records || []
  loaded.clubs = true
}
const approve = async (row, pass) => {
  let reason = pass ? '同意' : ''
  if (!pass) {
    const { value } = await ElMessageBox.prompt('请输入驳回原因（选填）', '驳回社团', { confirmButtonText: '驳回', cancelButtonText: '取消', inputValue: '不符合社团成立要求' })
    reason = value || ''
  }
  await approveClub(row.id, pass, reason)
  ElMessage.success(pass ? '已通过审批' : '已驳回')
  loadClubs()
}

const loadLogs = async () => {
  const res = await getOperationLogs({ page: logPage.value, size: logSize.value, keyword: logKeyword.value || undefined })
  logs.value = res.data.records || []
  logTotal.value = res.data.total || 0
  loaded.logs = true
}
const onLogPage = (p) => { logPage.value = p; loadLogs() }

const onTabChange = (name) => {
  if (name === 'users' && !loaded.users) loadUsers()
  if (name === 'clubs' && !loaded.clubs) loadClubs()
  if (name === 'logs' && !loaded.logs) loadLogs()
}

onMounted(loadUsers)
</script>

<style scoped>
.table-card { padding: 16px 18px; }
.user-cell { display: flex; align-items: center; gap: 8px; }
.cell-strong { font-weight: 600; font-size: 13px; }
</style>