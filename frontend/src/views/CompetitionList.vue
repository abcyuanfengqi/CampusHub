<template>
  <div>
    <div class="head-row">
      <h2 class="page-title" style="margin: 0">竞赛组队</h2>
      <el-button v-if="canCreate" type="primary" :icon="Plus" @click="openCreate">发布竞赛</el-button>
    </div>

    <div class="toolbar" style="margin-top: 16px">
      <el-input v-model="keyword" placeholder="搜索竞赛名称" clearable style="width: 220px" @keyup.enter="reload" @clear="reload">
        <template #prefix><el-icon><Search /></el-icon></template>
      </el-input>
      <div class="filter-pills">
        <span class="pill" :class="{ active: level === '' }" @click="setLevel('')">全部</span>
        <span class="pill" v-for="(text, key) in LEVEL_TEXT" :key="key" :class="{ active: level === key }" @click="setLevel(key)">{{ text }}</span>
      </div>
    </div>

    <div v-if="loading" class="skeleton-grid">
      <el-skeleton v-for="i in 6" :key="i" animated>
        <template #template>
          <div class="card"><el-skeleton-item variant="h3" /><el-skeleton-item variant="text" style="margin-top: 8px" /><el-skeleton-item variant="text" /></div>
        </template>
      </el-skeleton>
    </div>
    <template v-else>
      <div class="grid" v-if="list.length">
        <div class="comp-card hover-card" v-for="c in list" :key="c.id" @click="router.push(`/competition/${c.id}`)">
          <div class="comp-head">
            <el-tag size="small" :type="levelType(c.level)" effect="light">{{ levelText(c.level) }}</el-tag>
            <el-tag size="small" :type="statusOf(COMPETITION_STATUS, c.status).type" effect="plain">{{ statusOf(COMPETITION_STATUS, c.status).text }}</el-tag>
          </div>
          <div class="comp-name ellipsis">{{ c.name }}</div>
          <div class="comp-desc clamp-2">{{ c.description || '暂无竞赛介绍' }}</div>
          <div class="comp-meta">
            <span><el-icon><School /></el-icon>{{ c.organizer || '主办方待定' }}</span>
            <span><el-icon><Clock /></el-icon>报名截止 {{ formatDate(c.registerDeadline) }}</span>
          </div>
          <div class="comp-actions" @click.stop>
            <el-button size="small" type="primary" plain @click="router.push(`/competition/${c.id}`)">查看详情与队伍</el-button>
          </div>
        </div>
      </div>
      <el-empty v-else description="暂无竞赛" />
      <el-pagination v-if="total > size" layout="total, prev, pager, next" :total="total" :page-size="size" :current-page="page" @current-change="onPageChange" />
    </template>

    <!-- 发布竞赛（管理员/社长） -->
    <el-dialog v-model="showCreate" title="发布竞赛" width="560px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="名称" required><el-input v-model="form.name" placeholder="竞赛名称" /></el-form-item>
        <el-form-item label="主办方"><el-input v-model="form.organizer" placeholder="主办单位" /></el-form-item>
        <el-form-item label="级别">
          <el-select v-model="form.level" style="width: 100%">
            <el-option v-for="(text, key) in LEVEL_TEXT" :key="key" :label="text" :value="key" />
          </el-select>
        </el-form-item>
        <el-form-item label="报名截止"><el-date-picker v-model="form.registerDeadline" type="date" value-format="YYYY-MM-DD" style="width: 100%" /></el-form-item>
        <el-form-item label="开始日期"><el-date-picker v-model="form.startDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" /></el-form-item>
        <el-form-item label="结束日期"><el-date-picker v-model="form.endDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" /></el-form-item>
        <el-form-item label="介绍"><el-input v-model="form.description" type="textarea" :rows="3" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showCreate = false">取消</el-button>
        <el-button type="primary" @click="submitCreate">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Plus, Search, School, Clock } from '@element-plus/icons-vue'
import { getCompetitions, createCompetition } from '../api/competition'
import { useUserStore } from '../stores/user'
import { COMPETITION_STATUS, LEVEL_TEXT, statusOf, formatDate } from '../utils/format'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const list = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(9)
const keyword = ref('')
const level = ref('')
const loading = ref(false)
const showCreate = ref(false)
const form = reactive({ name: '', organizer: '', level: 'SCHOOL', registerDeadline: '', startDate: '', endDate: '', description: '' })

const canCreate = computed(() => userStore.isAdmin || userStore.isLeader)
const levelText = (l) => LEVEL_TEXT[l] || l
const levelType = (l) => ({ SCHOOL: 'success', PROVINCE: 'warning', NATIONAL: 'danger' }[l] || 'info')

const load = async () => {
  loading.value = true
  try {
    const res = await getCompetitions({ page: page.value, size: size.value, keyword: keyword.value || undefined, level: level.value || undefined })
    list.value = res.data.records || []
    total.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}
const reload = () => { page.value = 1; load() }
const setLevel = (l) => { level.value = l; reload() }
const onPageChange = (p) => { page.value = p; load() }

const openCreate = () => {
  Object.assign(form, { name: '', organizer: '', level: 'SCHOOL', registerDeadline: '', startDate: '', endDate: '', description: '' })
  showCreate.value = true
}
const submitCreate = async () => {
  if (!form.name.trim()) { ElMessage.warning('请填写竞赛名称'); return }
  const res = await createCompetition({ ...form })
  ElMessage.success('发布成功，已进入竞赛详情页')
  showCreate.value = false
  router.push(`/competition/${res.data.id}`)
}

onMounted(() => {
  if (route.query.keyword) keyword.value = String(route.query.keyword)
  load()
})
</script>

<style scoped>
.head-row { display: flex; justify-content: space-between; align-items: center; }
.grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 16px; }
.comp-card { background: #fff; border: 1px solid var(--border); border-radius: var(--radius); padding: 18px; display: flex; flex-direction: column; }
.comp-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px; }
.comp-name { font-size: 16px; font-weight: 600; color: var(--text-main); }
.comp-desc { font-size: 13px; color: var(--text-sub); line-height: 1.6; min-height: 42px; margin: 8px 0 12px; }
.comp-meta { display: flex; flex-direction: column; gap: 6px; font-size: 12px; color: var(--text-sub); margin-bottom: 14px; }
.comp-meta span { display: inline-flex; align-items: center; gap: 5px; }
.comp-actions { margin-top: auto; }
@media (max-width: 1000px) { .grid { grid-template-columns: repeat(2, 1fr); } }
</style>