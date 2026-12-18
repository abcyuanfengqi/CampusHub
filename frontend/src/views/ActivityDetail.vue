<template>
  <div v-if="activity.id">
    <el-button text :icon="ArrowLeft" @click="$router.back()" style="margin-bottom: 8px">返回</el-button>

    <div class="card detail-head">
      <CoverBox :src="activity.coverImage" icon="Calendar" :height="190" class="detail-cover" />
      <div class="detail-main">
        <div class="detail-title-row">
          <h1 class="detail-title">{{ activity.title }}</h1>
          <el-tag :type="statusOf(ACTIVITY_STATUS, activity.status).type" effect="light">{{ statusOf(ACTIVITY_STATUS, activity.status).text }}</el-tag>
        </div>
        <div class="detail-meta">
          <div class="meta-item"><el-icon><Clock /></el-icon>{{ formatTime(activity.startTime) }} ～ {{ formatTime(activity.endTime) }}</div>
          <div class="meta-item"><el-icon><Location /></el-icon>{{ activity.location || '地点待定' }}</div>
          <div class="meta-item"><el-icon><User /></el-icon>{{ activity.currentParticipants ?? 0 }} / {{ activity.maxParticipants ?? '∞' }} 人已报名</div>
        </div>
        <el-progress :percentage="pct" :stroke-width="8" color="#2563eb" style="margin: 12px 0 16px" />
        <p class="detail-desc">{{ activity.description || '暂无活动详情' }}</p>

        <div class="detail-actions">
          <!-- 组织者 / 管理员 -->
          <template v-if="isOrganizer">
            <el-button v-if="!['FINISHED', 'CANCELLED'].includes(activity.status)" :icon="EditPen" @click="openEdit">编辑活动</el-button>
            <el-button v-if="activity.status === 'DRAFT'" type="primary" @click="doAction(publishActivity, '已发布')">发布活动</el-button>
            <el-button v-if="activity.status === 'PUBLISHED'" type="primary" @click="doAction(openActivity, '已开放报名')">开放报名</el-button>
            <el-button v-if="['REGISTERING', 'IN_PROGRESS'].includes(activity.status)" type="success" plain @click="genCode">生成签到码</el-button>
            <el-button v-if="['REGISTERING', 'IN_PROGRESS'].includes(activity.status)" type="warning" plain @click="doAction(finishActivity, '已结束')">结束活动</el-button>
            <el-button v-if="['DRAFT', 'PUBLISHED', 'REGISTERING'].includes(activity.status)" type="danger" plain @click="doAction(cancelActivity, '已取消')">取消活动</el-button>
          </template>

          <!-- 学生操作 -->
          <template v-if="!isOrganizer">
            <el-button v-if="activity.status === 'REGISTERING' && !isRegistered" type="primary" @click="register">立即报名</el-button>
            <el-button v-if="isRegistered && activity.status === 'REGISTERING'" type="danger" plain @click="cancelReg">取消报名</el-button>
            <el-button v-if="canCheckin" type="success" @click="openCheckin">签到</el-button>
            <el-tag v-if="myReg?.status === 'CHECKED_IN'" type="success" effect="light">已签到</el-tag>
          </template>

          <el-button :type="favorited ? 'warning' : 'default'" plain @click="toggleFav">
            <el-icon style="margin-right: 4px"><component :is="favorited ? 'StarFilled' : 'Star'" /></el-icon>{{ favorited ? '已收藏' : '收藏' }}
          </el-button>
        </div>
      </div>
    </div>

    <!-- 组织者签到码面板 -->
    <div v-if="checkinCode.code" class="card code-panel">
      <div>
        <div class="code-label">本次签到码（{{ Math.round(checkinCode.expiresIn / 60) }} 分钟内有效）</div>
        <div class="code-value num">{{ checkinCode.code }}</div>
      </div>
      <div class="muted fs-13">请将 6 位签到码告知现场同学，学生端「签到」时输入即可核销；每人只能签到一次。</div>
    </div>

    <!-- 组织者：报名/签到名单 -->
    <div v-if="isOrganizer" class="card" style="margin-top: 16px">
      <div class="card-head"><h3 class="section-title">报名与签到名单（{{ registrations.length }}）</h3></div>
      <el-table :data="registrations" size="default" :header-cell-style="{ background: '#f8fafc' }">
        <el-table-column label="同学" min-width="150">
          <template #default="{ row }">
            <div class="member-cell">
              <el-avatar :size="26" :src="imgUrl(row.avatar)">{{ (row.nickname || row.username || '?').charAt(0) }}</el-avatar>
              <span>{{ row.nickname || row.username }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="regStatus(row.status).type">{{ regStatus(row.status).text }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="报名时间" width="160"><template #default="{ row }">{{ formatTime(row.registerTime) }}</template></el-table-column>
        <el-table-column label="签到时间" width="160"><template #default="{ row }">{{ formatTime(row.checkInTime) }}</template></el-table-column>
        <el-table-column label="操作" width="110">
          <template #default="{ row }">
            <el-button v-if="row.status === 'REGISTERED'" size="small" type="success" link @click="manualCheck(row)">手动签到</el-button>
            <span v-else class="muted fs-12">已核销</span>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!registrations.length" description="还没有同学报名" :image-size="60" />
    </div>

    <!-- 评论区 -->
    <div class="card" style="margin-top: 16px">
      <div class="card-head"><h3 class="section-title">活动评论（{{ comments.length }}）</h3></div>
      <div class="comment-form">
        <el-input v-model="commentText" type="textarea" :rows="2" placeholder="说说你对活动的期待或评价…" maxlength="500" show-word-limit />
        <el-button type="primary" @click="submitComment">发表评论</el-button>
      </div>
      <div v-if="comments.length" class="comment-list">
        <div class="comment-item" v-for="c in comments" :key="c.id">
          <el-avatar :size="30" :src="imgUrl(c.avatar)">{{ (c.nickname || c.username || '?').charAt(0) }}</el-avatar>
          <div class="comment-body">
            <div class="comment-top">
              <span class="comment-name">{{ c.nickname || c.username }}</span>
              <span class="muted-light fs-12">{{ formatTime(c.createTime) }}</span>
              <el-button v-if="c.userId === userStore.user.id || userStore.isAdmin" link type="danger" size="small" style="margin-left: auto" @click="removeComment(c.id)">删除</el-button>
            </div>
            <div class="comment-text">{{ c.content }}</div>
          </div>
        </div>
      </div>
      <el-empty v-else description="还没有评论，来抢沙发" :image-size="60" />
    </div>

    <!-- 编辑活动（组织者） -->
    <el-dialog v-model="showEdit" title="编辑活动" width="560px">
      <el-form :model="editForm" label-width="90px">
        <el-form-item label="标题" required><el-input v-model="editForm.title" placeholder="活动标题" /></el-form-item>
        <el-form-item label="封面图"><ImageUpload v-model="editForm.coverImage" :limit="1" /></el-form-item>
        <el-form-item label="地点"><el-input v-model="editForm.location" placeholder="活动地点" /></el-form-item>
        <el-form-item label="开始时间"><el-date-picker v-model="editForm.startTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" style="width: 100%" /></el-form-item>
        <el-form-item label="结束时间"><el-date-picker v-model="editForm.endTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" style="width: 100%" /></el-form-item>
        <el-form-item label="人数上限"><el-input-number v-model="editForm.maxParticipants" :min="1" /></el-form-item>
        <el-form-item label="详情"><el-input v-model="editForm.description" type="textarea" :rows="3" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showEdit = false">取消</el-button>
        <el-button type="primary" @click="saveEdit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 签到对话框 -->
    <el-dialog v-model="showCheckin" title="活动签到" width="420px">
      <p class="muted" style="margin: 0 0 14px">请输入组织者现场公布的 6 位签到码完成核销。</p>
      <el-input v-model="codeInput" maxlength="6" placeholder="6 位签到码" size="large" style="text-align: center" @keyup.enter="submitCheckin" />
      <template #footer>
        <el-button @click="showCheckin = false">取消</el-button>
        <el-button type="primary" @click="submitCheckin">确认签到</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft, Clock, Location, User, EditPen } from '@element-plus/icons-vue'
import {
  getActivity, updateActivity, publishActivity, openActivity, finishActivity, cancelActivity,
  registerActivity, cancelRegister, checkinActivity, generateCheckinCode, manualCheckin,
  getActivityRegistrations, myRegistrations
} from '../api/activity'
import { toggleFavorite, checkFavorite } from '../api/favorite'
import { getComments, addComment, deleteComment } from '../api/comment'
import { useUserStore } from '../stores/user'
import { ACTIVITY_STATUS, statusOf, formatTime, imgUrl } from '../utils/format'
import CoverBox from '../components/CoverBox.vue'
import ImageUpload from '../components/ImageUpload.vue'

const route = useRoute()
const userStore = useUserStore()

const activity = ref({})
const myReg = ref(null)
const registrations = ref([])
const favorited = ref(false)
const comments = ref([])
const commentText = ref('')
const checkinCode = ref({})
const showCheckin = ref(false)
const codeInput = ref('')
const showEdit = ref(false)
const editForm = reactive({ title: '', location: '', startTime: '', endTime: '', maxParticipants: 30, description: '', coverImage: '' })

const pct = computed(() => activity.value.maxParticipants
  ? Math.min(100, Math.round((activity.value.currentParticipants || 0) / activity.value.maxParticipants * 100))
  : 0)

const isOrganizer = computed(() => activity.value.organizerId === userStore.user.id || userStore.isAdmin)
const isRegistered = computed(() => myReg.value && myReg.value.status === 'REGISTERED')
const canCheckin = computed(() =>
  ['IN_PROGRESS', 'REGISTERING'].includes(activity.value.status) &&
  myReg.value && myReg.value.status === 'REGISTERED')

const regStatus = (s) => ({
  REGISTERED: { text: '已报名', type: 'primary' },
  CHECKED_IN: { text: '已签到', type: 'success' },
  CANCELLED: { text: '已取消', type: 'info' }
}[s] || { text: s, type: 'info' })

const load = async () => {
  const id = route.params.id
  const res = await getActivity(id)
  activity.value = res.data
  if (isOrganizer.value) {
    const r = await getActivityRegistrations(id)
    registrations.value = r.data || []
  }
  try {
    const regs = await myRegistrations()
    myReg.value = (regs.data || []).find(r => String(r.activityId) === String(id))
  } catch (e) { /* ignore */ }
  try {
    const fav = await checkFavorite('ACTIVITY', id)
    favorited.value = fav.data.favorited
  } catch (e) { /* ignore */ }
  loadComments()
}

const loadComments = async () => {
  const res = await getComments('ACTIVITY', route.params.id)
  comments.value = res.data || []
}

const doAction = async (fn, msg) => {
  await fn(activity.value.id)
  ElMessage.success(msg)
  load()
}

const register = async () => {
  await registerActivity(activity.value.id)
  ElMessage.success('报名成功，可在消息中心查看通知')
  load()
}

const cancelReg = async () => {
  await ElMessageBox.confirm('确定取消报名吗？名额将归还。', '提示', { type: 'warning' })
  await cancelRegister(activity.value.id)
  ElMessage.success('已取消报名')
  load()
}

const genCode = async () => {
  const res = await generateCheckinCode(activity.value.id)
  checkinCode.value = res.data
  ElMessage.success('签到码已生成')
}

const openEdit = () => {
  Object.assign(editForm, {
    title: activity.value.title || '', location: activity.value.location || '',
    startTime: activity.value.startTime || '', endTime: activity.value.endTime || '',
    maxParticipants: activity.value.maxParticipants || 30,
    description: activity.value.description || '', coverImage: activity.value.coverImage || ''
  })
  showEdit.value = true
}
const saveEdit = async () => {
  if (!editForm.title.trim()) { ElMessage.warning('请填写活动标题'); return }
  await updateActivity({ id: activity.value.id, ...editForm })
  ElMessage.success('活动已更新')
  showEdit.value = false
  load()
}

const openCheckin = () => {
  codeInput.value = ''
  showCheckin.value = true
}
const manualCheck = async (row) => {
  await ElMessageBox.confirm(`确认为 ${row.nickname || row.username} 手动签到吗？`, '手动签到', { type: 'info' })
  await manualCheckin(activity.value.id, row.userId)
  ElMessage.success('已手动签到')
  load()
}

const submitCheckin = async () => {
  if (!codeInput.value.trim()) { ElMessage.warning('请输入签到码'); return }
  await checkinActivity(activity.value.id, codeInput.value.trim())
  ElMessage.success('签到成功')
  showCheckin.value = false
  load()
}

const toggleFav = async () => {
  const res = await toggleFavorite('ACTIVITY', activity.value.id)
  favorited.value = res.data.favorited
  ElMessage.success(favorited.value ? '已收藏' : '已取消收藏')
}

const submitComment = async () => {
  if (!commentText.value.trim()) { ElMessage.warning('请输入评论内容'); return }
  await addComment({ targetType: 'ACTIVITY', targetId: Number(route.params.id), content: commentText.value })
  commentText.value = ''
  ElMessage.success('评论成功')
  loadComments()
}
const removeComment = async (cid) => {
  await deleteComment(cid)
  ElMessage.success('已删除')
  loadComments()
}

onMounted(load)
</script>

<style scoped>
.detail-head { display: grid; grid-template-columns: 340px minmax(0, 1fr); gap: 20px; }
.detail-cover { width: 100%; }
.detail-title-row { display: flex; align-items: center; gap: 10px; }
.detail-title { font-size: 22px; font-weight: 700; margin: 0; }
.detail-meta { display: flex; flex-wrap: wrap; gap: 18px; color: var(--text-sub); font-size: 13px; margin-top: 12px; }
.meta-item { display: inline-flex; align-items: center; gap: 5px; }
.detail-desc { color: var(--text-main); line-height: 1.8; font-size: 14px; background: var(--bg-page); border-radius: 8px; padding: 14px 16px; margin: 0 0 16px; }
.detail-actions { display: flex; gap: 8px; flex-wrap: wrap; }

.code-panel { margin-top: 16px; display: flex; align-items: center; justify-content: space-between; gap: 20px; border-color: var(--brand-border); background: var(--brand-soft); }
.code-label { font-size: 13px; color: var(--text-sub); }
.code-value { font-size: 34px; font-weight: 700; letter-spacing: 8px; color: var(--brand); margin-top: 4px; }

.member-cell { display: flex; align-items: center; gap: 8px; }
.comment-form { display: flex; gap: 10px; align-items: flex-end; margin-bottom: 16px; }
.comment-list { display: flex; flex-direction: column; }
.comment-item { display: flex; gap: 10px; padding: 12px 0; border-bottom: 1px solid var(--border); }
.comment-item:last-child { border-bottom: none; }
.comment-body { flex: 1; min-width: 0; }
.comment-top { display: flex; align-items: center; gap: 8px; }
.comment-name { font-size: 13px; font-weight: 600; }
.comment-text { font-size: 13px; color: var(--text-main); margin-top: 6px; line-height: 1.6; }
@media (max-width: 900px) { .detail-head { grid-template-columns: 1fr; } }
</style>