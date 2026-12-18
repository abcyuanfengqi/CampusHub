<template>
  <div v-if="club.id">
    <el-button text :icon="ArrowLeft" @click="$router.back()" style="margin-bottom: 8px">返回</el-button>

    <!-- 社团头部 -->
    <div class="card hero">
      <div class="hero-logo">
        <img v-if="club.logo" :src="imgUrl(club.logo)" alt="" />
        <span v-else>{{ (club.name || '社').charAt(0) }}</span>
      </div>
      <div class="hero-info">
        <div class="hero-name">
          {{ club.name }}
          <el-tag size="small" :type="statusOf(CLUB_STATUS, club.status).type" effect="light">{{ statusOf(CLUB_STATUS, club.status).text }}</el-tag>
        </div>
        <div class="hero-meta">
          <span><el-icon><CollectionTag /></el-icon>{{ club.category || '其他' }}</span>
          <span><el-icon><User /></el-icon>{{ club.memberCount ?? 0 }} 名成员</span>
          <span class="muted-light">创建于 {{ formatDate(club.createTime) }}</span>
        </div>
        <p class="hero-desc">{{ club.description || '这个社团还没有填写简介' }}</p>
      </div>
      <div class="hero-actions">
        <!-- 管理员审批待审核社团 -->
        <template v-if="userStore.isAdmin && club.status === 'PENDING'">
          <el-button type="primary" @click="approveClub(true)">通过审批</el-button>
          <el-button type="danger" plain @click="approveClub(false)">驳回</el-button>
        </template>
        <!-- 管理操作（社长或管理员） -->
        <template v-if="canManage">
          <el-button :icon="EditPen" @click="openEdit">编辑资料</el-button>
          <el-button type="danger" plain @click="disband">解散社团</el-button>
        </template>
        <!-- 普通用户操作 -->
        <template v-if="!canManage && club.status === 'APPROVED'">
          <el-button v-if="!myMember" type="primary" :icon="Plus" @click="showJoin = true">申请加入</el-button>
          <el-button v-else-if="myMember.status === 'PENDING'" disabled>入社申请审批中</el-button>
          <el-button v-else-if="myMember.status === 'REJECTED'" @click="showJoin = true">重新申请</el-button>
          <el-button v-else type="danger" plain @click="leave">退出社团</el-button>
        </template>
      </div>
    </div>

    <!-- 待审批成员审核台（社长/管理员） -->
    <div v-if="canManage && pendingMembers.length" class="card pending-card">
      <div class="card-head">
        <h3 class="section-title">待审批入社申请（{{ pendingMembers.length }}）</h3>
        <span class="muted fs-12">通过后才计入成员数并发送通知</span>
      </div>
      <div class="pending-list">
        <div class="pending-item" v-for="m in pendingMembers" :key="m.id">
          <el-avatar :size="32" :src="imgUrl(m.avatar)">{{ (m.nickname || m.username || '?').charAt(0) }}</el-avatar>
          <div class="pending-info">
            <div class="pending-name">{{ m.nickname || m.username }} <span class="muted-light">@{{ m.username }}</span></div>
            <div class="pending-reason">{{ m.applyReason || '未填写申请理由' }}</div>
          </div>
          <span class="muted fs-12">{{ formatTime(m.joinTime) }}</span>
          <el-button size="small" type="primary" @click="approveMember(m, true)">通过</el-button>
          <el-button size="small" type="danger" plain @click="approveMember(m, false)">拒绝</el-button>
        </div>
      </div>
    </div>

    <div class="detail-grid">
      <!-- 成员列表 -->
      <div class="card">
        <div class="card-head"><h3 class="section-title">成员（{{ club.memberCount ?? displayMembers.length }}）</h3></div>
        <el-table :data="displayMembers" size="default" :header-cell-style="{ background: '#f8fafc' }">
          <el-table-column label="成员" min-width="160">
            <template #default="{ row }">
              <div class="member-cell">
                <el-avatar :size="28" :src="imgUrl(row.avatar)">{{ (row.nickname || row.username || '?').charAt(0) }}</el-avatar>
                <div>
                  <div class="member-name">{{ row.nickname || row.username }}</div>
                  <div class="muted-light fs-12">@{{ row.username }}</div>
                </div>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="角色" width="80">
            <template #default="{ row }">
              <el-tag size="small" :type="row.role === 'LEADER' ? 'primary' : 'info'" effect="plain">{{ row.role === 'LEADER' ? '社长' : '成员' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="88">
            <template #default="{ row }">
              <el-tag size="small" :type="statusOf(MEMBER_STATUS, row.status).type">{{ statusOf(MEMBER_STATUS, row.status).text }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="加入时间" width="150">
            <template #default="{ row }">{{ formatTime(row.joinTime) }}</template>
          </el-table-column>
          <el-table-column v-if="canManage" label="操作" width="140">
            <template #default="{ row }">
              <template v-if="row.role !== 'LEADER'">
                <template v-if="row.status === 'PENDING'">
                  <el-button size="small" type="primary" link @click="approveMember(row, true)">通过</el-button>
                  <el-button size="small" type="danger" link @click="approveMember(row, false)">拒绝</el-button>
                </template>
                <template v-else>
                  <el-button size="small" type="danger" link @click="removeMember(row)">移除</el-button>
                  <el-button v-if="row.status === 'APPROVED'" size="small" type="primary" link @click="setLeader(row)">设为社长</el-button>
                </template>
              </template>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <!-- 社团动态 -->
      <div class="card">
        <div class="card-head"><h3 class="section-title">社团动态</h3></div>
        <el-timeline v-if="posts.length">
          <el-timeline-item v-for="p in posts" :key="p.id" :timestamp="formatTime(p.createTime)" color="#2563eb">
            <div class="post-title">{{ p.title }}</div>
            <p class="post-content">{{ p.content }}</p>
          </el-timeline-item>
        </el-timeline>
        <el-empty v-else description="暂无动态" :image-size="60" />

        <template v-if="canPost">
          <el-divider style="margin: 16px 0" />
          <div class="post-form">
            <el-input v-model="post.title" placeholder="动态标题" />
            <el-input v-model="post.content" placeholder="分享社团的新鲜事…" type="textarea" :rows="2" />
            <el-button type="primary" style="align-self: flex-start" @click="publish">发布动态</el-button>
          </div>
        </template>
        <div v-else class="muted fs-12" style="margin-top: 12px">仅社团成员可发布动态</div>
      </div>
    </div>

    <!-- 申请入社 -->
    <el-dialog v-model="showJoin" :title="`申请加入「${club.name}」`" width="460px">
      <el-form label-width="80px">
        <el-form-item label="申请理由">
          <el-input v-model="joinReason" type="textarea" :rows="3" placeholder="简单介绍自己，方便社长审核（选填）" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showJoin = false">取消</el-button>
        <el-button type="primary" @click="submitJoin">提交申请</el-button>
      </template>
    </el-dialog>

    <!-- 编辑社团 -->
    <el-dialog v-model="showEdit" title="编辑社团资料" width="520px">
      <el-form :model="editForm" label-width="80px">
        <el-form-item label="名称"><el-input v-model="editForm.name" /></el-form-item>
        <el-form-item label="分类">
          <el-select v-model="editForm.category" style="width: 100%">
            <el-option v-for="c in categories" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
        <el-form-item label="社团 Logo"><ImageUpload v-model="editForm.logo" :limit="1" /></el-form-item>
        <el-form-item label="简介"><el-input v-model="editForm.description" type="textarea" :rows="3" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showEdit = false">取消</el-button>
        <el-button type="primary" @click="saveEdit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft, Plus, EditPen, CollectionTag, User } from '@element-plus/icons-vue'
import { getClub, getMembers, getPosts, publishPost, joinClub, leaveClub, approveMember as approveMemberApi, removeMember as removeMemberApi, changeMemberRole, updateClub, disbandClub, approveClub as approveClubApi } from '../api/club'
import { useUserStore } from '../stores/user'
import { CLUB_STATUS, MEMBER_STATUS, statusOf, imgUrl, formatTime, formatDate } from '../utils/format'
import ImageUpload from '../components/ImageUpload.vue'

const route = useRoute()
const userStore = useUserStore()

const club = ref({})
const members = ref([])
const posts = ref([])
const post = reactive({ title: '', content: '' })
const showJoin = ref(false)
const joinReason = ref('')
const showEdit = ref(false)
const editForm = reactive({ id: null, name: '', category: '', description: '', logo: '' })
const categories = ['学术', '文艺', '体育', '公益', '科技']

const myMember = computed(() => members.value.find(m => m.userId === userStore.user.id))
const isLeader = computed(() => club.value.leaderId === userStore.user.id)
const canManage = computed(() => userStore.isAdmin || isLeader.value)
const pendingMembers = computed(() => members.value.filter(m => m.status === 'PENDING'))
// 普通同学只看到已通过成员 + 自己的申请记录；待审批/被拒绝名单仅社长与管理员可见
const displayMembers = computed(() => canManage.value
  ? members.value
  : members.value.filter(m => m.status === 'APPROVED' || m.userId === userStore.user.id))
const canPost = computed(() => canManage.value || myMember.value?.status === 'APPROVED')

const load = async () => {
  const id = route.params.id
  const [c, m, p] = await Promise.all([getClub(id), getMembers(id), getPosts(id)])
  club.value = c.data
  members.value = m.data || []
  posts.value = p.data || []
}

const submitJoin = async () => {
  await joinClub(club.value.id, joinReason.value || undefined)
  ElMessage.success('申请已提交，等待社长审批')
  showJoin.value = false
  joinReason.value = ''
  load()
}

const leave = async () => {
  await ElMessageBox.confirm('确定退出该社团吗？', '提示', { type: 'warning' })
  await leaveClub(club.value.id)
  ElMessage.success('已退出社团')
  load()
}

const approveMember = async (m, pass) => {
  await approveMemberApi(club.value.id, m.id, pass)
  ElMessage.success(pass ? '已通过' : '已拒绝')
  load()
}

const removeMember = async (m) => {
  await ElMessageBox.confirm(`确定将 ${m.nickname || m.username} 移出社团吗？`, '提示', { type: 'warning' })
  await removeMemberApi(club.value.id, m.id)
  ElMessage.success('已移除')
  load()
}

const setLeader = async (row) => {
  await ElMessageBox.confirm(`确定将社长转让给 ${row.nickname || row.username} 吗？转让后您将变为普通成员。`, '转让社长', { type: 'warning' })
  await changeMemberRole(club.value.id, row.id, 'LEADER')
  ElMessage.success('社长已转让')
  load()
}

const approveClub = async (pass) => {
  await approveClubApi(club.value.id, pass, pass ? '同意' : '不符合要求')
  ElMessage.success(pass ? '已通过审批' : '已驳回')
  load()
}

const disband = async () => {
  await ElMessageBox.confirm('解散后不可恢复，确定解散该社团吗？', '危险操作', { type: 'warning' })
  await disbandClub(club.value.id)
  ElMessage.success('社团已解散')
  load()
}

const openEdit = () => {
  Object.assign(editForm, { id: club.value.id, name: club.value.name, category: club.value.category, description: club.value.description, logo: club.value.logo || '' })
  showEdit.value = true
}
const saveEdit = async () => {
  await updateClub({ id: editForm.id, name: editForm.name, category: editForm.category, description: editForm.description, logo: editForm.logo })
  ElMessage.success('已保存')
  showEdit.value = false
  load()
}

const publish = async () => {
  if (!post.title.trim() && !post.content.trim()) { ElMessage.warning('请填写动态内容'); return }
  await publishPost(club.value.id, { title: post.title, content: post.content })
  ElMessage.success('动态已发布')
  post.title = ''
  post.content = ''
  load()
}

onMounted(load)
</script>

<style scoped>
.hero { display: flex; gap: 18px; align-items: flex-start; }
.hero-logo {
  width: 72px; height: 72px; border-radius: 14px; overflow: hidden; flex-shrink: 0;
  background: var(--brand-soft); color: var(--brand); font-size: 28px; font-weight: 700;
  display: flex; align-items: center; justify-content: center;
}
.hero-logo img { width: 100%; height: 100%; object-fit: cover; }
.hero-info { flex: 1; min-width: 0; }
.hero-name { font-size: 20px; font-weight: 700; display: flex; align-items: center; gap: 8px; }
.hero-meta { display: flex; gap: 16px; align-items: center; color: var(--text-sub); font-size: 13px; margin-top: 8px; }
.hero-meta span { display: inline-flex; align-items: center; gap: 4px; }
.hero-desc { margin: 10px 0 0; color: var(--text-sub); line-height: 1.7; font-size: 13px; }
.hero-actions { display: flex; gap: 8px; flex-wrap: wrap; justify-content: flex-end; flex-shrink: 0; }

.pending-card { margin-top: 16px; border-color: var(--warning); background: var(--warning-soft); }
.pending-list { display: flex; flex-direction: column; gap: 10px; }
.pending-item { display: flex; align-items: center; gap: 10px; background: #fff; border: 1px solid var(--border); border-radius: 8px; padding: 10px 12px; }
.pending-info { flex: 1; min-width: 0; }
.pending-name { font-size: 13px; font-weight: 600; }
.pending-reason { font-size: 12px; color: var(--text-sub); margin-top: 2px; }

.detail-grid { display: grid; grid-template-columns: minmax(0, 1.4fr) minmax(0, 1fr); gap: 16px; margin-top: 16px; align-items: start; }
.member-cell { display: flex; align-items: center; gap: 8px; }
.member-name { font-size: 13px; font-weight: 500; }
.post-title { font-weight: 600; font-size: 13px; }
.post-content { margin: 4px 0 0; font-size: 13px; color: var(--text-sub); line-height: 1.6; }
.post-form { display: flex; flex-direction: column; gap: 10px; }
@media (max-width: 1000px) { .detail-grid { grid-template-columns: 1fr; } }
</style>