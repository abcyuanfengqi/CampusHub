<template>
  <div>
    <div class="head-row">
      <h2 class="page-title" style="margin: 0">社团</h2>
      <el-button type="primary" :icon="Plus" @click="openCreate">创建社团</el-button>
    </div>

    <div class="toolbar" style="margin-top: 16px">
      <el-input v-model="keyword" placeholder="搜索社团名称" clearable style="width: 220px" @keyup.enter="reload" @clear="reload">
        <template #prefix><el-icon><Search /></el-icon></template>
      </el-input>
      <div class="filter-pills">
        <span class="pill" :class="{ active: category === '' }" @click="setCategory('')">全部</span>
        <span class="pill" v-for="c in categories" :key="c" :class="{ active: category === c }" @click="setCategory(c)">{{ c }}</span>
      </div>
      <el-radio-group v-model="sort" style="margin-left: auto" size="small" @change="reload">
        <el-radio-button value="latest">最新</el-radio-button>
        <el-radio-button value="members">成员最多</el-radio-button>
        <el-radio-button value="recommend">推荐（按热度）</el-radio-button>
      </el-radio-group>
    </div>

    <div v-if="loading" class="skeleton-grid">
      <el-skeleton v-for="i in 6" :key="i" animated>
        <template #template>
          <div class="card"><el-skeleton-item variant="image" style="height: 88px" /><el-skeleton-item variant="h3" style="margin-top: 12px" /><el-skeleton-item variant="text" /></div>
        </template>
      </el-skeleton>
    </div>

    <template v-else>
      <div class="grid" v-if="sortedList.length">
        <div class="club-card hover-card" v-for="club in sortedList" :key="club.id" @click="router.push(`/club/${club.id}`)">
          <div class="club-top">
            <div class="club-logo">
              <img v-if="club.logo" :src="imgUrl(club.logo)" alt="" />
              <span v-else>{{ (club.name || '社').charAt(0) }}</span>
            </div>
            <div class="club-title-wrap">
              <div class="club-name ellipsis">{{ club.name }}</div>
              <div class="club-meta">
                <span class="muted">{{ club.category || '其他' }}</span>
                <span class="muted-light">·</span>
                <span class="muted num">{{ club.memberCount ?? 0 }} 名成员</span>
              </div>
            </div>
            <el-tag size="small" :type="statusOf(CLUB_STATUS, club.status).type" effect="light">{{ statusOf(CLUB_STATUS, club.status).text }}</el-tag>
          </div>
          <p class="club-desc clamp-2">{{ club.description || '这个社团还没有填写简介' }}</p>
          <div class="club-actions" @click.stop>
            <el-button size="small" type="primary" plain @click="router.push(`/club/${club.id}`)">查看详情</el-button>
            <el-button v-if="joinedIds.includes(club.id)" size="small" type="success" plain disabled>已加入</el-button>
            <el-button v-else-if="joinStatus(club.id) === 'PENDING'" size="small" disabled>申请审批中</el-button>
            <el-button v-else-if="club.status === 'APPROVED'" size="small" type="primary" @click="openJoin(club)">{{ joinStatus(club.id) === 'REJECTED' ? '重新申请' : '申请加入' }}</el-button>
          </div>
        </div>
      </div>
      <el-empty v-else description="暂无符合条件的社团" />

      <el-pagination
        v-if="total > size"
        layout="total, prev, pager, next"
        :total="total"
        :page-size="size"
        :current-page="page"
        @current-change="onPageChange"
      />
    </template>

    <!-- 创建社团 -->
    <el-dialog v-model="showCreate" title="创建社团" width="520px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="名称" required><el-input v-model="form.name" placeholder="社团名称" /></el-form-item>
        <el-form-item label="分类">
          <el-select v-model="form.category" style="width: 100%">
            <el-option v-for="c in categories" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
        <el-form-item label="社团 Logo"><ImageUpload v-model="form.logo" :limit="1" /></el-form-item>
        <el-form-item label="简介"><el-input v-model="form.description" type="textarea" :rows="3" placeholder="介绍社团的方向与活动" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showCreate = false">取消</el-button>
        <el-button type="primary" @click="submitCreate">提交审核</el-button>
      </template>
    </el-dialog>

    <!-- 申请入社 -->
    <el-dialog v-model="showJoin" :title="`申请加入「${joinTarget?.name || ''}」`" width="460px">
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
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import { getClubs, createClub, joinClub, myClubs, myJoins } from '../api/club'
import { CLUB_STATUS, statusOf, imgUrl } from '../utils/format'
import ImageUpload from '../components/ImageUpload.vue'

const route = useRoute()
const router = useRouter()
const list = ref([])
const joinedIds = ref([])
const joinApplies = ref({})
const total = ref(0)
const page = ref(1)
const size = ref(9)
const keyword = ref('')
const category = ref('')
const sort = ref('latest')
const loading = ref(false)
const categories = ['学术', '文艺', '体育', '公益', '科技']

const showCreate = ref(false)
const form = reactive({ name: '', category: '学术', description: '', logo: '' })

const showJoin = ref(false)
const joinTarget = ref(null)
const joinReason = ref('')

// 排序已全部交给后端（原来“成员最多”只排当前页，跨页会失真）
const sortedList = computed(() => list.value)
const joinStatus = (clubId) => Object.prototype.hasOwnProperty.call(joinApplies.value, clubId)
  ? joinApplies.value[clubId] : ''

const loadMine = async () => {
  try {
    const [mc, mj] = await Promise.all([myClubs(), myJoins()])
    joinedIds.value = (mc.data || []).map(c => c.id)
    const map = {}
    ;(mj.data || []).forEach(j => { map[j.clubId] = j.status })
    joinApplies.value = map
  } catch (e) { /* 单个接口失败不影响列表 */ }
}

const load = async () => {
  loading.value = true
  try {
    const sortBy = sort.value === 'members' ? 'hot' : sort.value === 'recommend' ? 'recommend' : undefined
    const res = await getClubs({ page: page.value, size: size.value, keyword: keyword.value || undefined, category: category.value || undefined, sortBy })
    list.value = res.data.records || []
    total.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}
const reload = () => { page.value = 1; load() }
const setCategory = (c) => { category.value = c; reload() }
const onPageChange = (p) => { page.value = p; load() }

const openCreate = () => {
  Object.assign(form, { name: '', category: '学术', description: '', logo: '' })
  showCreate.value = true
}
const submitCreate = async () => {
  if (!form.name.trim()) { ElMessage.warning('请填写社团名称'); return }
  await createClub({ ...form })
  ElMessage.success('提交成功，等待管理员审批')
  showCreate.value = false
  reload()
}

const openJoin = (club) => {
  joinTarget.value = club
  joinReason.value = ''
  showJoin.value = true
}
const submitJoin = async () => {
  await joinClub(joinTarget.value.id, joinReason.value || undefined)
  ElMessage.success('申请已提交，等待社长审批')
  showJoin.value = false
  load()
  loadMine()
}

onMounted(async () => {
  if (route.query.keyword) keyword.value = String(route.query.keyword)
  await load()
  loadMine()
  if (route.query.create === '1') {
    openCreate()
    const q = { ...route.query }; delete q.create
    router.replace({ path: '/club', query: q })
  }
})
</script>

<style scoped>
.head-row { display: flex; justify-content: space-between; align-items: center; }
.grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 16px; }
.club-card { background: #fff; border: 1px solid var(--border); border-radius: var(--radius); padding: 18px; display: flex; flex-direction: column; }
.club-top { display: flex; align-items: center; gap: 12px; }
.club-logo {
  width: 48px; height: 48px; border-radius: 10px; overflow: hidden; flex-shrink: 0;
  background: var(--brand-soft); color: var(--brand); font-weight: 700; font-size: 18px;
  display: flex; align-items: center; justify-content: center;
}
.club-logo img { width: 100%; height: 100%; object-fit: cover; }
.club-title-wrap { flex: 1; min-width: 0; }
.club-name { font-size: 15px; font-weight: 600; color: var(--text-main); }
.club-meta { display: flex; gap: 6px; align-items: center; font-size: 12px; margin-top: 4px; }
.club-desc { font-size: 13px; color: var(--text-sub); line-height: 1.6; min-height: 42px; margin: 12px 0 14px; }
.club-actions { display: flex; gap: 8px; margin-top: auto; }
@media (max-width: 1000px) { .grid { grid-template-columns: repeat(2, 1fr); } }
</style>