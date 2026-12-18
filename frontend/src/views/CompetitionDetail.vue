<template>
  <div v-if="comp.id">
    <el-button text :icon="ArrowLeft" @click="$router.back()" style="margin-bottom: 8px">返回</el-button>

    <div class="card comp-head">
      <div class="head-top">
        <div>
          <el-tag size="small" :type="levelType(comp.level)" effect="light">{{ LEVEL_TEXT[comp.level] || comp.level }}</el-tag>
          <el-tag size="small" :type="statusOf(COMPETITION_STATUS, comp.status).type" effect="plain" style="margin-left: 8px">{{ statusOf(COMPETITION_STATUS, comp.status).text }}</el-tag>
        </div>
        <el-button v-if="canEditProgress" size="small" :icon="EditPen" @click="openProgress">更新进度</el-button>
      </div>
      <h1 class="comp-title">{{ comp.name }}</h1>
      <div class="comp-organizer"><el-icon><School /></el-icon>{{ comp.organizer || '主办方待定' }}</div>
      <div v-if="comp.progress" class="comp-progress">
        <span class="progress-label">当前进度</span>{{ comp.progress }}
      </div>
      <p class="comp-desc">{{ comp.description || '暂无竞赛介绍' }}</p>

      <!-- 赛程时间轴 -->
      <div class="timeline-box">
        <div class="tl-item">
          <div class="tl-dot" :class="{ done: deadlinePassed }"></div>
          <div class="tl-label">报名截止</div>
          <div class="tl-date num">{{ formatDate(comp.registerDeadline) }}</div>
        </div>
        <div class="tl-line"></div>
        <div class="tl-item">
          <div class="tl-dot" :class="{ done: comp.status === 'IN_PROGRESS' || comp.status === 'FINISHED' }"></div>
          <div class="tl-label">比赛开始</div>
          <div class="tl-date num">{{ formatDate(comp.startDate) }}</div>
        </div>
        <div class="tl-line"></div>
        <div class="tl-item">
          <div class="tl-dot" :class="{ done: comp.status === 'FINISHED' }"></div>
          <div class="tl-label">比赛结束</div>
          <div class="tl-date num">{{ formatDate(comp.endDate) }}</div>
        </div>
      </div>
      <el-alert v-if="deadlinePassed" type="info" :closable="false" show-icon title="报名已截止，不能再建队或加入队伍" />
    </div>

    <div class="card teams-card">
      <div class="card-head">
        <h3 class="section-title">招募中的队伍（{{ teams.length }}）</h3>
        <el-button v-if="canOperate && !userStore.isAdmin" type="primary" :icon="Plus" @click="openCreateTeam">创建队伍</el-button>
      </div>

      <div class="team-grid" v-if="teams.length">
        <div class="team-card" v-for="t in teams" :key="t.id">
          <div class="team-top">
            <div class="team-name ellipsis">{{ t.name }}</div>
            <el-tag size="small" :type="statusOf(TEAM_STATUS, t.status).type" effect="light">{{ statusOf(TEAM_STATUS, t.status).text }}</el-tag>
          </div>
          <p class="team-desc clamp-2">{{ t.description || '队长还没有填写队伍介绍' }}</p>
          <div class="team-count num"><el-icon><UserFilled /></el-icon>{{ t.memberCount }} / {{ t.maxMembers }} 人</div>
          <div class="team-actions">
            <el-button size="small" @click="showMembers(t)">查看成员</el-button>
            <el-button v-if="teamPending(t.id)" size="small" disabled>申请审批中</el-button>
            <el-button v-else-if="teamRole(t.id) === 'LEADER' || userStore.isAdmin" size="small" type="danger" plain @click="disband(t)">解散</el-button>
            <el-button v-else-if="teamRole(t.id) === 'MEMBER'" size="small" type="danger" plain @click="leave(t)">退出队伍</el-button>
            <el-button v-else size="small" type="primary" :disabled="t.status !== 'RECRUITING' || deadlinePassed" @click="join(t)">
              {{ t.status === 'FULL' ? '已满员' : '申请加入' }}
            </el-button>
          </div>
        </div>
      </div>
      <el-empty v-else description="还没有队伍，快来创建第一支队伍吧" :image-size="70" />
    </div>

    <!-- 创建队伍 -->
    <el-dialog v-model="showCreateTeam" title="创建队伍" width="480px">
      <el-form :model="teamForm" label-width="80px">
        <el-form-item label="队伍名称" required><el-input v-model="teamForm.name" placeholder="队伍名称" /></el-form-item>
        <el-form-item label="人数上限"><el-input-number v-model="teamForm.maxMembers" :min="2" :max="10" /></el-form-item>
        <el-form-item label="招募要求"><el-input v-model="teamForm.description" type="textarea" :rows="3" placeholder="需要什么技能、方向（如：前端 / 算法 / 文档）" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showCreateTeam = false">取消</el-button>
        <el-button type="primary" @click="submitCreateTeam">创建</el-button>
      </template>
    </el-dialog>

    <!-- 队伍成员 -->
    <el-dialog v-model="showMembersDlg" :title="`队伍成员 · ${currentTeam?.name || ''}`" width="520px">
      <div class="member-list">
        <div class="member-item" v-for="m in teamMembers" :key="m.id">
          <el-avatar :size="32" :src="imgUrl(m.avatar)">{{ (m.nickname || m.username || '?').charAt(0) }}</el-avatar>
          <div class="member-info">
            <div class="member-name">{{ m.nickname || m.username }} <span class="muted-light">@{{ m.username }}</span></div>
            <div class="member-skills">{{ m.skills || '未填写技能标签' }}</div>
          </div>
          <el-tag v-if="m.status === 'PENDING'" size="small" type="warning" effect="plain">待审批</el-tag>
          <el-tag v-else-if="m.status === 'REJECTED'" size="small" type="danger" effect="plain">已拒绝</el-tag>
          <el-tag v-else size="small" :type="m.role === 'LEADER' ? 'primary' : 'info'" effect="plain">{{ m.role === 'LEADER' ? '队长' : '队员' }}</el-tag>
          <template v-if="m.status === 'PENDING' && (currentTeam?.leaderId === userStore.user.id || userStore.isAdmin)">
            <el-button size="small" type="primary" link @click="approveTeam(m, true)">通过</el-button>
            <el-button size="small" type="danger" link @click="approveTeam(m, false)">驳回</el-button>
          </template>
          <el-button v-else-if="m.status !== 'REJECTED' && m.role !== 'LEADER' && (currentTeam?.leaderId === userStore.user.id || userStore.isAdmin)" size="small" type="danger" link @click="kick(m)">移出</el-button>
        </div>
      </div>
      <el-empty v-if="!teamMembers.length" description="暂无成员" :image-size="50" />
    </el-dialog>

    <!-- 更新竞赛进度（管理员/社长） -->
    <el-dialog v-model="showProgress" title="更新竞赛进度" width="460px">
      <el-form label-width="80px">
        <el-form-item label="进度说明">
          <el-input v-model="progressText" type="textarea" :rows="3" maxlength="100" show-word-limit placeholder="如：初赛作品提交中（截止 12 月 30 日）" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showProgress = false">取消</el-button>
        <el-button type="primary" @click="submitProgress">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft, Plus, School, UserFilled, EditPen } from '@element-plus/icons-vue'
import { getCompetition, getTeams, getTeamMembers, createTeam, joinTeam, leaveTeam, disbandTeam, kickMember, approveTeamMember, updateCompetitionProgress, myTeams } from '../api/competition'
import { useUserStore } from '../stores/user'
import { COMPETITION_STATUS, TEAM_STATUS, LEVEL_TEXT, statusOf, formatDate, imgUrl } from '../utils/format'

const route = useRoute()
const userStore = useUserStore()

const comp = ref({})
const teams = ref([])
const myTeamsList = ref([])
const showCreateTeam = ref(false)
const teamForm = reactive({ name: '', description: '', maxMembers: 4 })
const showMembersDlg = ref(false)
const currentTeam = ref(null)
const teamMembers = ref([])
const showProgress = ref(false)
const progressText = ref('')

const levelType = (l) => ({ SCHOOL: 'success', PROVINCE: 'warning', NATIONAL: 'danger' }[l] || 'info')
const deadlinePassed = computed(() => comp.value.registerDeadline && new Date(`${comp.value.registerDeadline}T23:59:59`) < new Date())
const canOperate = computed(() => comp.value.status === 'RECRUITING' && !deadlinePassed.value)
const canEditProgress = computed(() => userStore.isAdmin || userStore.isLeader)

// 我的队伍记录（含 PENDING/APPROVED/REJECTED 状态，后端 myTeams 已返回 status）
const myTeamOf = (teamId) => myTeamsList.value.find(t => t.teamId === teamId && (t.status || 'APPROVED') !== 'REJECTED')
const teamRole = (teamId) => {
  const t = myTeamOf(teamId)
  return t && (t.status || 'APPROVED') === 'APPROVED' ? t.role : ''
}
const teamPending = (teamId) => {
  const t = myTeamOf(teamId)
  return !!t && (t.status || 'APPROVED') === 'PENDING'
}

const openProgress = () => { progressText.value = comp.value.progress || ''; showProgress.value = true }
const submitProgress = async () => {
  if (!progressText.value.trim()) { ElMessage.warning('请填写进度说明'); return }
  await updateCompetitionProgress(comp.value.id, progressText.value.trim())
  ElMessage.success('竞赛进度已更新')
  showProgress.value = false
  load()
}

const load = async () => {
  const id = route.params.id
  const [c, t] = await Promise.all([getCompetition(id), getTeams(id)])
  comp.value = c.data
  teams.value = t.data || []
  const mine = await myTeams()
  myTeamsList.value = (mine.data || []).filter(x => String(x.competitionId) === String(id))
}

const openCreateTeam = () => {
  Object.assign(teamForm, { name: '', description: '', maxMembers: 4 })
  showCreateTeam.value = true
}
const submitCreateTeam = async () => {
  if (!teamForm.name.trim()) { ElMessage.warning('请填写队伍名称'); return }
  await createTeam(comp.value.id, { ...teamForm })
  ElMessage.success('队伍创建成功')
  showCreateTeam.value = false
  load()
}

const join = async (t) => {
  await joinTeam(t.id)
  ElMessage.success('申请已提交，等待队长审批')
  load()
}
const leave = async (t) => {
  await ElMessageBox.confirm('确定退出该队伍吗？', '提示', { type: 'warning' })
  await leaveTeam(t.id)
  ElMessage.success('已退出队伍')
  load()
}
const disband = async (t) => {
  await ElMessageBox.confirm(`确定解散队伍「${t.name}」吗？`, '危险操作', { type: 'warning' })
  await disbandTeam(t.id)
  ElMessage.success('队伍已解散')
  load()
}

const approveTeam = async (m, pass) => {
  await approveTeamMember(currentTeam.value.id, m.id, pass)
  ElMessage.success(pass ? '已通过入队申请' : '已驳回入队申请')
  showMembers(currentTeam.value)
  load()
}
const showMembers = async (t) => {
  currentTeam.value = t
  const res = await getTeamMembers(t.id)
  teamMembers.value = res.data || []
  showMembersDlg.value = true
}
const kick = async (m) => {
  await kickMember(currentTeam.value.id, m.id)
  ElMessage.success('已移出')
  showMembers(currentTeam.value)
  load()
}

onMounted(load)
</script>

<style scoped>
.comp-head { padding: 22px 24px; }
.head-top { margin-bottom: 10px; display: flex; justify-content: space-between; align-items: center; }
.comp-progress { margin-top: 12px; padding: 10px 14px; border-radius: 8px; background: var(--brand-soft); color: var(--brand); font-size: 13px; display: flex; align-items: center; gap: 10px; }
.progress-label { font-size: 12px; padding: 2px 8px; border-radius: 10px; background: #fff; flex-shrink: 0; }
.comp-title { font-size: 24px; font-weight: 700; margin: 0 0 8px; }
.comp-organizer { display: flex; align-items: center; gap: 6px; color: var(--text-sub); font-size: 13px; }
.comp-desc { color: var(--text-main); line-height: 1.8; margin: 14px 0 18px; }

.timeline-box { display: flex; align-items: center; gap: 0; margin-bottom: 14px; }
.tl-item { display: flex; flex-direction: column; align-items: center; min-width: 110px; }
.tl-dot { width: 12px; height: 12px; border-radius: 50%; background: var(--border-strong); margin-bottom: 8px; }
.tl-dot.done { background: var(--brand); }
.tl-label { font-size: 12px; color: var(--text-sub); }
.tl-date { font-size: 14px; font-weight: 600; margin-top: 2px; }
.tl-line { flex: 1; height: 2px; background: var(--border); margin: 0 8px 26px; }

.teams-card { margin-top: 16px; }
.team-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 14px; }
.team-card { border: 1px solid var(--border); border-radius: 10px; padding: 14px 16px; }
.team-top { display: flex; justify-content: space-between; align-items: center; gap: 8px; }
.team-name { font-weight: 600; font-size: 15px; }
.team-desc { font-size: 13px; color: var(--text-sub); line-height: 1.6; min-height: 40px; margin: 8px 0 10px; }
.team-count { display: flex; align-items: center; gap: 4px; color: var(--text-sub); font-size: 12px; margin-bottom: 12px; }
.team-actions { display: flex; gap: 8px; flex-wrap: wrap; }

.member-list { display: flex; flex-direction: column; gap: 10px; }
.member-item { display: flex; align-items: center; gap: 10px; padding: 10px 12px; border: 1px solid var(--border); border-radius: 8px; }
.member-info { flex: 1; min-width: 0; }
.member-name { font-size: 13px; font-weight: 600; }
.member-skills { font-size: 12px; color: var(--text-sub); margin-top: 2px; }
@media (max-width: 1000px) { .team-grid { grid-template-columns: repeat(2, 1fr); } }
</style>