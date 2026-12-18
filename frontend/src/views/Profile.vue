<template>
  <div>
    <h2 class="page-title">个人中心</h2>

    <div class="profile-grid">
      <!-- 左：个人名片 -->
      <div class="card profile-card" v-if="user.id">
        <div class="avatar-wrap">
          <el-avatar :size="72" :src="imgUrl(user.avatar)">{{ displayLetter }}</el-avatar>
          <div class="name">{{ user.nickname || user.username }}</div>
          <el-tag size="small" effect="plain" type="primary">{{ userStore.roleText }}</el-tag>
        </div>

        <div class="info-rows">
          <div class="info-row"><span>用户名</span><b>{{ user.username }}</b></div>
          <div class="info-row"><span>学号</span><b>{{ user.studentNo || '未填写' }}</b></div>
          <div class="info-row"><span>院系</span><b>{{ user.department || '未填写' }}</b></div>
          <div class="info-row"><span>邮箱</span><b>{{ user.email || '未填写' }}</b></div>
          <div class="info-row"><span>手机</span><b>{{ user.phone || '未填写' }}</b></div>
          <div class="info-row"><span>注册时间</span><b>{{ formatTime(user.createTime) }}</b></div>
        </div>

        <div class="skills-box">
          <div class="skills-label">技能标签</div>
          <div class="skills-list">
            <el-tag v-for="s in skillList" :key="s" size="small" effect="light">{{ s }}</el-tag>
            <span v-if="!skillList.length" class="muted-light fs-12">还没有填写技能标签，可用于竞赛组队匹配</span>
          </div>
        </div>

        <div class="profile-actions">
          <el-button type="primary" :icon="EditPen" @click="openEdit">编辑资料</el-button>
          <el-button :icon="Key" @click="showPwd = true">修改密码</el-button>
        </div>
      </div>

      <!-- 右：我的内容聚合 -->
      <div class="card tabs-card">
        <el-tabs v-model="tab" @tab-change="onTabChange">
          <el-tab-pane label="我的社团" name="clubs">
            <div v-if="clubs.length" class="list">
              <div class="row-item" v-for="c in clubs" :key="c.id" @click="router.push(`/club/${c.id}`)">
                <span class="row-title ellipsis">{{ c.name }}</span>
                <el-tag size="small" effect="plain" type="info">{{ c.category || '其他' }}</el-tag>
                <span class="muted fs-12 num">{{ c.memberCount }} 人</span>
              </div>
            </div>
            <el-empty v-else description="还没有加入社团" :image-size="60" />
          </el-tab-pane>

          <el-tab-pane label="我的活动" name="activities">
            <div v-if="myRegs.length" class="list">
              <div class="row-item" v-for="r in myRegs" :key="r.id" @click="router.push(`/activity/${r.activityId}`)">
                <span class="row-title ellipsis">{{ r.title }}</span>
                <el-tag size="small" :type="regStatus(r.status).type" effect="light">{{ regStatus(r.status).text }}</el-tag>
                <span class="muted-light fs-12">{{ formatTime(r.registerTime) }}</span>
              </div>
            </div>
            <el-empty v-else description="还没有报名活动" :image-size="60" />
          </el-tab-pane>

          <el-tab-pane v-if="userStore.isAdmin || userStore.isLeader" label="我发布的活动" name="organized">
            <div v-if="organized.length" class="list">
              <div class="row-item" v-for="a in organized" :key="a.id" @click="router.push(`/activity/${a.id}`)">
                <span class="row-title ellipsis">{{ a.title }}</span>
                <el-tag size="small" :type="statusOf(ACTIVITY_STATUS, a.status).type" effect="light">{{ statusOf(ACTIVITY_STATUS, a.status).text }}</el-tag>
                <span class="muted-light fs-12">{{ formatTime(a.startTime) }}</span>
              </div>
            </div>
            <el-empty v-else description="还没有发布过活动（草稿、报名中、进行中都在这里）" :image-size="60" />
          </el-tab-pane>

          <el-tab-pane label="我的竞赛队伍" name="teams">
            <div v-if="teams.length" class="list">
              <div class="row-item" v-for="(t, i) in teams" :key="i" @click="t.competitionId && router.push(`/competition/${t.competitionId}`)">
                <span class="row-title ellipsis">{{ t.teamName }}<span v-if="t.competitionName" class="muted-light fs-12"> · {{ t.competitionName }}</span></span>
                <el-tag size="small" :type="teamTag(t).type" effect="plain">{{ teamTag(t).text }}</el-tag>
                <span class="muted-light fs-12">{{ formatTime(t.joinTime) }}</span>
              </div>
            </div>
            <el-empty v-else description="还没有加入竞赛队伍" :image-size="60" />
          </el-tab-pane>

          <el-tab-pane label="我的闲置" name="items">
            <div v-if="items.length" class="list">
              <div class="row-item" v-for="it in items" :key="it.id" @click="router.push({ path: '/secondhand', query: { open: it.id } })">
                <span class="row-title ellipsis">{{ it.title }}</span>
                <span class="price num fs-13">¥ {{ it.price }}</span>
                <el-tag size="small" :type="statusOf(SECONDHAND_STATUS, it.status).type" effect="light">{{ statusOf(SECONDHAND_STATUS, it.status).text }}</el-tag>
              </div>
            </div>
            <el-empty v-else description="还没有发布闲置" :image-size="60" />
          </el-tab-pane>

          <el-tab-pane label="我的失物" name="lost">
            <div v-if="lostList.length" class="list">
              <div class="row-item" v-for="l in lostList" :key="l.id" @click="router.push({ path: '/lostfound', query: { open: l.id } })">
                <span class="row-title ellipsis">{{ l.title }}</span>
                <el-tag size="small" :type="l.type === 'LOST' ? 'danger' : 'success'" effect="light">{{ l.type === 'LOST' ? '遗失' : '拾获' }}</el-tag>
                <el-tag size="small" :type="statusOf(LOSTFOUND_STATUS, l.status).type" effect="plain">{{ statusOf(LOSTFOUND_STATUS, l.status).text }}</el-tag>
              </div>
            </div>
            <el-empty v-else description="还没有发布失物信息" :image-size="60" />
          </el-tab-pane>

          <el-tab-pane label="我的收藏" name="favorites">
            <div v-if="favs.length" class="list">
              <div class="row-item" v-for="f in favs" :key="f.id" @click="goFavorite(f)">
                <span class="row-title ellipsis">{{ f.title || '（内容已删除）' }}</span>
                <el-tag size="small" effect="plain" type="info">{{ favTypeText(f.targetType) }}</el-tag>
                <span class="muted-light fs-12">{{ formatTime(f.createTime) }}</span>
              </div>
            </div>
            <el-empty v-else description="还没有收藏内容" :image-size="60" />
          </el-tab-pane>
        </el-tabs>
      </div>
    </div>

    <!-- 编辑资料 -->
    <el-dialog v-model="showEdit" title="编辑资料" width="520px">
      <el-form :model="editForm" label-width="80px">
        <el-form-item label="头像">
          <ImageUpload v-model="editForm.avatar" :limit="1" />
        </el-form-item>
        <el-form-item label="昵称"><el-input v-model="editForm.nickname" /></el-form-item>
        <el-form-item label="学号"><el-input v-model="editForm.studentNo" placeholder="如 S26051421" /></el-form-item>
        <el-form-item label="院系"><el-input v-model="editForm.department" placeholder="如 计算机科学技术学院" /></el-form-item>
        <el-form-item label="邮箱"><el-input v-model="editForm.email" /></el-form-item>
        <el-form-item label="手机"><el-input v-model="editForm.phone" /></el-form-item>
        <el-form-item label="技能标签"><el-input v-model="editForm.skills" placeholder="逗号分隔，如：Java, Vue, 算法" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showEdit = false">取消</el-button>
        <el-button type="primary" @click="saveProfile">保存</el-button>
      </template>
    </el-dialog>

    <!-- 修改密码 -->
    <el-dialog v-model="showPwd" title="修改密码" width="440px">
      <el-form :model="pwdForm" label-width="90px">
        <el-form-item label="原密码"><el-input v-model="pwdForm.oldPassword" type="password" show-password /></el-form-item>
        <el-form-item label="新密码"><el-input v-model="pwdForm.newPassword" type="password" show-password placeholder="6~32 位" /></el-form-item>
        <el-form-item label="确认新密码"><el-input v-model="pwdForm.confirm" type="password" show-password /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showPwd = false">取消</el-button>
        <el-button type="primary" @click="savePassword">确认修改</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { EditPen, Key } from '@element-plus/icons-vue'
import { getMe, updateProfile, changePassword } from '../api/user'
import { myClubs } from '../api/club'
import { myRegistrations, getActivity, myActivities } from '../api/activity'
import { myTeams } from '../api/competition'
import { myItems, myLostFounds } from '../api/modules'
import { myFavorites } from '../api/favorite'
import { useUserStore } from '../stores/user'
import { ACTIVITY_STATUS, SECONDHAND_STATUS, LOSTFOUND_STATUS, statusOf, formatTime, imgUrl } from '../utils/format'
import ImageUpload from '../components/ImageUpload.vue'

const router = useRouter()
const userStore = useUserStore()

const user = ref({})
const tab = ref('clubs')

const clubs = ref([])
const myRegs = ref([])
const teams = ref([])
const organized = ref([])
const items = ref([])
const lostList = ref([])
const favs = ref([])

const showEdit = ref(false)
const editForm = reactive({ avatar: '', nickname: '', studentNo: '', department: '', email: '', phone: '', skills: '' })
const showPwd = ref(false)
const pwdForm = reactive({ oldPassword: '', newPassword: '', confirm: '' })

watch(() => userStore.role, (r) => {
  if (tab.value === 'organized' && r !== 'ADMIN' && r !== 'CLUB_LEADER') tab.value = 'clubs'
})

const displayLetter = computed(() => (user.value.nickname || user.value.username || 'U').charAt(0).toUpperCase())
const skillList = computed(() => (user.value.skills || '').split(',').map(s => s.trim()).filter(Boolean))

const regStatus = (s) => ({
  REGISTERED: { text: '已报名', type: 'primary' },
  CHECKED_IN: { text: '已签到', type: 'success' },
  CANCELLED: { text: '已取消', type: 'info' }
}[s] || { text: s, type: 'info' })

const teamTag = (t) => {
  const s = t.status || 'APPROVED'
  const role = t.role === 'LEADER' ? '队长' : '队员'
  if (s === 'PENDING') return { text: `${role}·审批中`, type: 'warning' }
  if (s === 'REJECTED') return { text: `${role}·已拒绝`, type: 'danger' }
  return { text: role, type: t.role === 'LEADER' ? 'warning' : 'info' }
}

const favTypeText = (t) => ({ ACTIVITY: '活动', SECONDHAND: '二手', LOST_FOUND: '失物招领' }[t] || t)
const goFavorite = (f) => {
  if (f.targetType === 'ACTIVITY') router.push(`/activity/${f.targetId}`)
  else if (f.targetType === 'SECONDHAND') router.push({ path: '/secondhand', query: { open: f.targetId } })
  else router.push({ path: '/lostfound', query: { open: f.targetId } })
}

const loadProfile = async () => {
  const res = await getMe()
  user.value = res.data || {}
  userStore.setUser(res.data || {})
}

const loadTab = async (name) => {
  try {
    if (name === 'clubs') {
      const res = await myClubs()
      clubs.value = res.data || []
    } else if (name === 'activities') {
      const res = await myRegistrations()
      const regs = (res.data || []).slice(0, 12)
      const withTitle = await Promise.all(regs.map(async r => {
        try {
          const a = await getActivity(r.activityId)
          return { ...r, title: a.data?.title || `活动 #${r.activityId}` }
        } catch (e) {
          return { ...r, title: `活动 #${r.activityId}` }
        }
      }))
      myRegs.value = withTitle
    } else if (name === 'organized') {
      const res = await myActivities()
      organized.value = res.data || []
    } else if (name === 'teams') {
      const res = await myTeams()
      teams.value = res.data || []
    } else if (name === 'items') {
      const res = await myItems({ page: 1, size: 50 })
      items.value = res.data.records || []
    } else if (name === 'lost') {
      const res = await myLostFounds({ page: 1, size: 50 })
      lostList.value = res.data.records || []
    } else if (name === 'favorites') {
      const res = await myFavorites()
      favs.value = res.data || []
    }
  } catch (e) { /* 单个 tab 失败不影响其他 */ }
}

const onTabChange = (name) => loadTab(name)

const openEdit = () => {
  Object.assign(editForm, {
    avatar: user.value.avatar || '', nickname: user.value.nickname || '', studentNo: user.value.studentNo || '',
    department: user.value.department || '', email: user.value.email || '', phone: user.value.phone || '', skills: user.value.skills || ''
  })
  showEdit.value = true
}
const saveProfile = async () => {
  const res = await updateProfile({ ...editForm })
  user.value = res.data
  userStore.setUser(res.data)
  ElMessage.success('已保存')
  showEdit.value = false
}

const savePassword = async () => {
  if (!pwdForm.oldPassword || !pwdForm.newPassword) { ElMessage.warning('请填写原密码和新密码'); return }
  if (pwdForm.newPassword.length < 6) { ElMessage.warning('新密码至少 6 位'); return }
  if (pwdForm.newPassword !== pwdForm.confirm) { ElMessage.warning('两次输入的新密码不一致'); return }
  if (pwdForm.newPassword === pwdForm.oldPassword) { ElMessage.warning('新密码不能与原密码相同'); return }
  await changePassword({ oldPassword: pwdForm.oldPassword, newPassword: pwdForm.newPassword })
  ElMessage.success('密码修改成功，请使用新密码重新登录')
  pwdForm.oldPassword = ''
  pwdForm.newPassword = ''
  pwdForm.confirm = ''
  showPwd.value = false
  // 后端已让旧 Token 失效，前端同步退出并回到登录页
  userStore.logout()
  router.push('/login')
}

onMounted(async () => {
  await loadProfile()
  loadTab(tab.value)
})
</script>

<style scoped>
.profile-grid { display: grid; grid-template-columns: 320px minmax(0, 1fr); gap: 16px; align-items: start; }

.profile-card { display: flex; flex-direction: column; gap: 16px; }
.avatar-wrap { display: flex; flex-direction: column; align-items: center; gap: 8px; padding-top: 6px; }
.name { font-size: 18px; font-weight: 700; }
.info-rows { display: flex; flex-direction: column; }
.info-row { display: flex; justify-content: space-between; gap: 10px; padding: 9px 0; border-bottom: 1px dashed var(--border); font-size: 13px; }
.info-row:last-child { border-bottom: none; }
.info-row span { color: var(--text-sub); flex-shrink: 0; }
.info-row b { font-weight: 500; text-align: right; word-break: break-all; }
.skills-label { font-size: 12px; color: var(--text-muted); margin-bottom: 8px; }
.skills-list { display: flex; flex-wrap: wrap; gap: 6px; }
.profile-actions { display: flex; gap: 8px; }
.profile-actions .el-button { flex: 1; }

.tabs-card { min-height: 420px; }
.list { display: flex; flex-direction: column; }
.row-item { display: flex; align-items: center; gap: 10px; padding: 12px 4px; border-bottom: 1px solid var(--border); cursor: pointer; }
.row-item:last-child { border-bottom: none; }
.row-item:hover .row-title { color: var(--brand); }
.row-title { flex: 1; min-width: 0; font-size: 14px; font-weight: 500; }
.price { color: var(--danger); font-weight: 700; }

@media (max-width: 1000px) { .profile-grid { grid-template-columns: 1fr; } }
</style>