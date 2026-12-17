<template>
  <div>
    <div class="head-row">
      <h2 class="page-title" style="margin: 0">活动</h2>
      <el-button type="primary" :icon="Plus" @click="openCreate">发布活动</el-button>
    </div>

    <div class="toolbar" style="margin-top: 16px">
      <el-input v-model="keyword" placeholder="搜索活动标题" clearable style="width: 220px" @keyup.enter="reload" @clear="reload">
        <template #prefix><el-icon><Search /></el-icon></template>
      </el-input>
      <div class="filter-pills">
        <span class="pill" :class="{ active: status === '' }" @click="setStatus('')">全部</span>
        <span class="pill" v-for="(info, key) in ACTIVITY_STATUS" :key="key" :class="{ active: status === key }" @click="setStatus(key)">{{ info.text }}</span>
      </div>
      <el-radio-group v-model="viewMode" style="margin-left: auto" size="small">
        <el-radio-button value="card">卡片</el-radio-button>
        <el-radio-button value="calendar">日历</el-radio-button>
      </el-radio-group>
    </div>

    <!-- 卡片视图 -->
    <template v-if="viewMode === 'card'">
      <div v-if="loading" class="skeleton-grid">
        <el-skeleton v-for="i in 6" :key="i" animated>
          <template #template>
            <div class="card"><el-skeleton-item variant="image" style="height: 130px" /><el-skeleton-item variant="h3" style="margin-top: 12px" /><el-skeleton-item variant="text" /></div>
          </template>
        </el-skeleton>
      </div>
      <template v-else>
        <div class="grid" v-if="list.length">
          <div class="act-card hover-card" v-for="a in list" :key="a.id" @click="router.push(`/activity/${a.id}`)">
            <CoverBox :src="a.coverImage" icon="Calendar" :height="130" />
            <div class="act-body">
              <div class="act-head">
                <el-tag size="small" :type="statusOf(ACTIVITY_STATUS, a.status).type" effect="light">{{ statusOf(ACTIVITY_STATUS, a.status).text }}</el-tag>
                <span class="act-quota num">{{ a.currentParticipants ?? 0 }} / {{ a.maxParticipants ?? '∞' }} 人</span>
              </div>
              <div class="act-title ellipsis">{{ a.title }}</div>
              <div class="act-meta"><el-icon><Location /></el-icon>{{ a.location || '待定' }}</div>
              <div class="act-meta"><el-icon><Clock /></el-icon>{{ formatTime(a.startTime) }}</div>
              <el-progress :percentage="participantsPct(a)" :stroke-width="5" :show-text="false" color="#2563eb" style="margin-top: 10px" />
              <div class="act-actions" @click.stop>
                <el-button v-if="a.status === 'REGISTERING'" size="small" type="primary" @click="register(a)">立即报名</el-button>
                <el-button v-if="a.status === 'IN_PROGRESS'" size="small" type="success" plain @click="router.push(`/activity/${a.id}`)">去签到</el-button>
                <el-button size="small" @click="router.push(`/activity/${a.id}`)">查看详情</el-button>
              </div>
            </div>
          </div>
        </div>
        <el-empty v-else description="暂无活动" />
        <el-pagination v-if="total > size" layout="total, prev, pager, next" :total="total" :page-size="size" :current-page="page" @current-change="onPageChange" />
      </template>
    </template>

    <!-- 日历视图 -->
    <div v-else class="card calendar">
      <div class="cal-head">
        <el-button text :icon="ArrowLeft" @click="changeMonth(-1)">上月</el-button>
        <span class="cal-title num">{{ calYear }} 年 {{ calMonth }} 月</span>
        <el-button text @click="changeMonth(1)">下月<el-icon style="margin-left: 4px"><ArrowRight /></el-icon></el-button>
      </div>
      <div class="cal-grid">
        <div class="cal-week" v-for="w in ['一', '二', '三', '四', '五', '六', '日']" :key="w">{{ w }}</div>
        <div class="cal-cell" v-for="(cell, idx) in calendarCells" :key="idx" :class="{ 'out-month': !cell.inMonth }">
          <div class="cal-day num">{{ cell.day }}</div>
          <div class="cal-ev ellipsis" v-for="ev in cell.events" :key="ev.id" @click="router.push(`/activity/${ev.id}`)">{{ ev.title }}</div>
        </div>
      </div>
      <div class="muted fs-12" style="margin-top: 8px">按活动开始时间展示本月活动，点击活动标题查看详情。</div>
    </div>

    <!-- 发布活动 -->
    <el-dialog v-model="showCreate" title="发布活动" width="560px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="标题" required><el-input v-model="form.title" placeholder="活动标题" /></el-form-item>
        <el-form-item label="封面图"><ImageUpload v-model="form.coverImage" :limit="1" /></el-form-item>
        <el-form-item label="地点"><el-input v-model="form.location" placeholder="活动地点" /></el-form-item>
        <el-form-item label="开始时间"><el-date-picker v-model="form.startTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" style="width: 100%" /></el-form-item>
        <el-form-item label="结束时间"><el-date-picker v-model="form.endTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" style="width: 100%" /></el-form-item>
        <el-form-item label="人数上限"><el-input-number v-model="form.maxParticipants" :min="1" /></el-form-item>
        <el-form-item label="详情"><el-input v-model="form.description" type="textarea" :rows="3" /></el-form-item>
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
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Plus, Search, Location, Clock, ArrowLeft, ArrowRight } from '@element-plus/icons-vue'
import { getActivities, createActivity, registerActivity } from '../api/activity'
import { ACTIVITY_STATUS, statusOf, formatTime } from '../utils/format'
import CoverBox from '../components/CoverBox.vue'
import ImageUpload from '../components/ImageUpload.vue'

const router = useRouter()
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(9)
const keyword = ref('')
const status = ref('')
const loading = ref(false)
const viewMode = ref('card')

const showCreate = ref(false)
const form = reactive({ title: '', location: '', startTime: '', endTime: '', maxParticipants: 30, description: '', coverImage: '' })

const participantsPct = (a) => (a.maxParticipants ? Math.min(100, Math.round((a.currentParticipants || 0) / a.maxParticipants * 100)) : 0)

const load = async () => {
  loading.value = true
  try {
    const res = await getActivities({ page: page.value, size: size.value, keyword: keyword.value || undefined, status: status.value || undefined })
    list.value = res.data.records || []
    total.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}
const reload = () => { page.value = 1; load() }
const setStatus = (s) => { status.value = s; reload() }
const onPageChange = (p) => { page.value = p; load() }

/* ---------- 日历视图 ---------- */
const calDate = ref(new Date())
const calYear = computed(() => calDate.value.getFullYear())
const calMonth = computed(() => calDate.value.getMonth() + 1)
const calendarCells = computed(() => {
  const y = calYear.value
  const m = calDate.value.getMonth()
  const first = new Date(y, m, 1)
  const startOffset = (first.getDay() + 6) % 7 // 周一为一周起点
  const daysInMonth = new Date(y, m + 1, 0).getDate()
  const cells = []
  for (let i = 0; i < startOffset; i++) cells.push({ day: '', inMonth: false, events: [] })
  for (let d = 1; d <= daysInMonth; d++) {
    const events = list.value.filter(a => {
      if (!a.startTime) return false
      const s = String(a.startTime).slice(0, 10)
      return s === `${y}-${String(m + 1).padStart(2, '0')}-${String(d).padStart(2, '0')}`
    })
    cells.push({ day: d, inMonth: true, events })
  }
  while (cells.length % 7 !== 0) cells.push({ day: '', inMonth: false, events: [] })
  return cells
})
const changeMonth = (delta) => {
  const d = new Date(calDate.value)
  d.setMonth(d.getMonth() + delta)
  calDate.value = d
}

const register = async (a) => {
  await registerActivity(a.id)
  ElMessage.success('报名成功，可在消息中心查看通知')
  load()
}

const openCreate = () => {
  Object.assign(form, { title: '', location: '', startTime: '', endTime: '', maxParticipants: 30, description: '', coverImage: '' })
  showCreate.value = true
}
const submitCreate = async () => {
  if (!form.title.trim()) { ElMessage.warning('请填写活动标题'); return }
  await createActivity({ ...form })
  ElMessage.success('创建成功（草稿状态），可在活动详情页发布')
  showCreate.value = false
  reload()
}

onMounted(load)
</script>

<style scoped>
.head-row { display: flex; justify-content: space-between; align-items: center; }
.grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 16px; }
.act-card { background: #fff; border: 1px solid var(--border); border-radius: var(--radius); overflow: hidden; display: flex; flex-direction: column; }
.act-body { padding: 14px 16px 16px; flex: 1; display: flex; flex-direction: column; }
.act-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px; }
.act-quota { font-size: 12px; color: var(--text-sub); }
.act-title { font-size: 15px; font-weight: 600; color: var(--text-main); }
.act-meta { display: flex; align-items: center; gap: 4px; color: var(--text-sub); font-size: 12px; margin-top: 6px; }
.act-actions { display: flex; gap: 8px; margin-top: 14px; }

.calendar { padding: 18px 20px; }
.cal-head { display: flex; align-items: center; justify-content: center; gap: 20px; margin-bottom: 14px; }
.cal-title { font-size: 16px; font-weight: 600; }
.cal-grid { display: grid; grid-template-columns: repeat(7, 1fr); border-top: 1px solid var(--border); border-left: 1px solid var(--border); }
.cal-week { padding: 8px; text-align: center; font-size: 12px; color: var(--text-sub); background: var(--bg-page); border-right: 1px solid var(--border); border-bottom: 1px solid var(--border); }
.cal-cell { min-height: 88px; padding: 6px 8px; border-right: 1px solid var(--border); border-bottom: 1px solid var(--border); background: #fff; }
.cal-cell.out-month { background: var(--bg-page); }
.cal-day { font-size: 12px; color: var(--text-sub); margin-bottom: 4px; }
.cal-ev { font-size: 11px; color: var(--brand); background: var(--brand-soft); border-radius: 4px; padding: 2px 4px; margin-bottom: 2px; cursor: pointer; }
@media (max-width: 1000px) { .grid { grid-template-columns: repeat(2, 1fr); } }
</style>