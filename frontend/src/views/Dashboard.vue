<template>
  <div>
    <!-- 欢迎条 -->
    <div class="welcome card">
      <div>
        <div class="welcome-title">
          你好，{{ userStore.displayName }}
          <el-tag size="small" effect="plain" type="primary">{{ userStore.roleText }}</el-tag>
        </div>
        <div class="welcome-sub">{{ today }} · 欢迎回到 CampusHub 校园服务中心</div>
      </div>
      <div class="quick-actions">
        <el-button v-for="q in quickActions" :key="q.label" :type="q.primary ? 'primary' : 'default'" :icon="Plus" @click="router.push(q.to)">{{ q.label }}</el-button>
      </div>
    </div>

    <!-- 4 个清爽统计卡 -->
    <div class="stat-grid">
      <div class="stat-card hover-card" v-for="s in statCards" :key="s.label" @click="router.push(s.path)">
        <div class="stat-icon" :style="{ background: s.bg, color: s.color }">
          <el-icon :size="20"><component :is="s.icon" /></el-icon>
        </div>
        <div>
          <div class="stat-number">{{ s.value }}</div>
          <div class="stat-label">{{ s.label }}</div>
        </div>
      </div>
    </div>

    <div class="content-grid">
      <!-- 左栏内容流 -->
      <div class="col-main">
        <div class="card">
          <div class="card-head">
            <h3 class="section-title">火热报名中</h3>
            <el-link type="primary" :underline="false" @click="router.push('/activity')">查看全部</el-link>
          </div>
          <div v-if="hotActivities.length" class="act-list">
            <div class="act-item hover-card" v-for="a in hotActivities" :key="a.id" @click="router.push(`/activity/${a.id}`)">
              <CoverBox :src="a.coverImage" icon="Calendar" :height="64" class="act-cover" />
              <div class="act-info">
                <div class="act-title ellipsis">{{ a.title }}</div>
                <div class="act-meta"><el-icon><Location /></el-icon>{{ a.location || '待定' }}</div>
                <div class="act-meta"><el-icon><Clock /></el-icon>{{ formatTime(a.startTime) }}</div>
              </div>
              <div class="act-right">
                <el-tag size="small" type="success">报名中</el-tag>
                <div class="act-quota num">{{ a.currentParticipants }}/{{ a.maxParticipants }} 人</div>
              </div>
            </div>
          </div>
          <el-empty v-else description="暂无报名中的活动" :image-size="60" />
        </div>

        <div class="card">
          <div class="card-head">
            <h3 class="section-title">推荐社团</h3>
            <el-link type="primary" :underline="false" @click="router.push('/club')">查看全部</el-link>
          </div>
          <div v-if="recommendClubs.length" class="club-row">
            <div class="club-mini hover-card" v-for="c in recommendClubs" :key="c.id" @click="router.push(`/club/${c.id}`)">
              <div class="club-logo">
                <img v-if="c.logo" :src="imgUrl(c.logo)" alt="" />
                <span v-else>{{ (c.name || '社').charAt(0) }}</span>
              </div>
              <div class="club-mini-name ellipsis">{{ c.name }}</div>
              <div class="club-mini-meta">{{ c.category }} · {{ c.memberCount }} 人</div>
            </div>
          </div>
          <el-empty v-else description="暂无社团" :image-size="60" />
        </div>

        <div class="card">
          <div class="card-head">
            <h3 class="section-title">最新二手好物</h3>
            <el-link type="primary" :underline="false" @click="router.push('/secondhand')">查看全部</el-link>
          </div>
          <div v-if="latestItems.length" class="goods-grid">
            <div class="goods-item hover-card" v-for="it in latestItems" :key="it.id" @click="router.push({ path: '/secondhand', query: { open: it.id } })">
              <CoverBox :src="firstImage(it.images)" icon="ShoppingCart" :height="96" bg="var(--success-soft)" />
              <div class="goods-title ellipsis">{{ it.title }}</div>
              <div class="goods-price num">¥ {{ it.price }}</div>
            </div>
          </div>
          <el-empty v-else description="暂无闲置商品" :image-size="60" />
        </div>
      </div>

      <!-- 右栏 -->
      <div class="col-side">
        <div class="card">
          <div class="card-head">
            <h3 class="section-title">最新校园公告</h3>
            <el-link type="primary" :underline="false" @click="router.push('/notify')">更多</el-link>
          </div>
          <div v-if="announcements.length" class="ann-list">
            <div class="ann-item clickable" v-for="a in announcements" :key="a.id" @click="showAnn(a)">
              <div class="ann-title ellipsis">{{ a.title }}</div>
              <div class="ann-time">{{ formatTime(a.createTime) }}</div>
            </div>
          </div>
          <el-empty v-else description="暂无公告" :image-size="50" />
        </div>

        <div class="card">
          <div class="card-head">
            <h3 class="section-title">我的近期报名</h3>
            <el-link type="primary" :underline="false" @click="router.push('/profile')">全部</el-link>
          </div>
          <div v-if="myRegs.length" class="todo-list">
            <div class="todo-item" v-for="r in myRegs" :key="r.id" @click="router.push(`/activity/${r.activityId}`)">
              <span class="dot" :style="{ background: regDot(r.status) }"></span>
              <span class="todo-text ellipsis">{{ r.activityTitle || ('活动 #' + r.activityId) }} · {{ r.status === 'CHECKED_IN' ? '已签到' : r.status === 'CANCELLED' ? '已取消' : '已报名' }}</span>
              <span class="todo-time">{{ formatTime(r.registerTime).slice(5, 16) }}</span>
            </div>
          </div>
          <el-empty v-else description="暂无报名记录" :image-size="50" />
        </div>

        <div class="card">
          <div class="card-head">
            <h3 class="section-title">紧急失物招领</h3>
            <el-link type="primary" :underline="false" @click="router.push('/lostfound')">更多</el-link>
          </div>
          <div v-if="urgentLost.length" class="lost-list">
            <div class="lost-item" v-for="l in urgentLost" :key="l.id" @click="router.push({ path: '/lostfound', query: { open: l.id } })">
              <el-tag size="small" :type="l.type === 'LOST' ? 'danger' : 'success'" effect="light">{{ l.type === 'LOST' ? '遗失' : '拾获' }}</el-tag>
              <span class="ellipsis">{{ l.title }}</span>
              <span class="muted-light fs-12">{{ l.location }}</span>
            </div>
          </div>
          <el-empty v-else description="暂无失物信息" :image-size="50" />
        </div>
      </div>
    </div>

    <!-- 公告详情（原来看不到正文，只能跳到消息中心） -->
    <el-dialog v-model="annVisible" :title="annDetail.title || '公告详情'" width="560px">
      <div class="muted fs-12" style="margin-bottom: 10px">{{ formatTime(annDetail.createTime) }}</div>
      <div style="line-height: 1.9; white-space: pre-wrap; color: var(--text-main)">{{ annDetail.content }}</div>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Plus, Location, Clock } from '@element-plus/icons-vue'
import { useUserStore } from '../stores/user'
import { useNotifyStore } from '../stores/notify'
import { getClubs } from '../api/club'
import { getActivities, myRegistrations, getActivity } from '../api/activity'
import { getItems, getLostFounds, getAnnouncements } from '../api/modules'
import { imgUrl, parseImages, formatTime } from '../utils/format'
import CoverBox from '../components/CoverBox.vue'

const router = useRouter()
const userStore = useUserStore()
const notifyStore = useNotifyStore()

const stats = ref({ club: 0, activity: 0, secondhand: 0, lostfound: 0 })
const annVisible = ref(false)
const annDetail = ref({})
const hotActivities = ref([])
const recommendClubs = ref([])
const latestItems = ref([])
const announcements = ref([])
const myRegs = ref([])
const urgentLost = ref([])

const today = new Date().toLocaleDateString('zh-CN', { year: 'numeric', month: 'long', day: 'numeric', weekday: 'long' })

const statCards = computed(() => [
  { label: '社团数量', value: stats.value.club, icon: 'OfficeBuilding', path: '/club', bg: 'var(--brand-soft)', color: 'var(--brand)' },
  { label: '活动总数', value: stats.value.activity, icon: 'Calendar', path: '/activity', bg: 'var(--teal-soft)', color: 'var(--teal)' },
  { label: '二手商品', value: stats.value.secondhand, icon: 'ShoppingCart', path: '/secondhand', bg: 'var(--success-soft)', color: 'var(--success)' },
  { label: '失物招领', value: stats.value.lostfound, icon: 'Search', path: '/lostfound', bg: 'var(--warning-soft)', color: 'var(--warning)' }
])

// 快捷操作按角色展示：普通学生不显示“发布活动”（后端也不允许学生创建活动）；点击直接打开发布弹窗
const quickActions = computed(() => {
  const acts = []
  if (userStore.isAdmin || userStore.isLeader) {
    acts.push({ label: '发布活动', to: { path: '/activity', query: { create: 1 } } })
  }
  acts.push({ label: '发布闲置', to: { path: '/secondhand', query: { create: 1 } } })
  acts.push({ label: '发布失物', to: { path: '/lostfound', query: { create: 1 } } })
  acts.push({ label: '创建社团', to: { path: '/club', query: { create: 1 } } })
  return acts.map((a, i) => ({ ...a, primary: i === 0 }))
})

const showAnn = (a) => { annDetail.value = a; annVisible.value = true }

const firstImage = (val) => parseImages(val)[0] || ''
const regDot = (s) => ({ CHECKED_IN: 'var(--success)', CANCELLED: 'var(--text-muted)' }[s] || 'var(--brand)')

onMounted(async () => {
  notifyStore.fetchUnread()
  try {
    const [c, a, s, l, hot, clubs, items, ann, regs, lost] = await Promise.all([
      getClubs({ page: 1, size: 1 }),
      getActivities({ page: 1, size: 1 }),
      getItems({ page: 1, size: 1 }),
      getLostFounds({ page: 1, size: 1 }),
      getActivities({ page: 1, size: 3, status: 'REGISTERING' }),
      getClubs({ page: 1, size: 3 }),
      getItems({ page: 1, size: 4 }),
      getAnnouncements(4),
      myRegistrations(),
      getLostFounds({ page: 1, size: 3, type: 'LOST' })
    ])
    stats.value = {
      club: c.data.total || 0,
      activity: a.data.total || 0,
      secondhand: s.data.total || 0,
      lostfound: l.data.total || 0
    }
    hotActivities.value = hot.data.records || []
    recommendClubs.value = (clubs.data.records || []).filter(x => x.status === 'APPROVED').slice(0, 3)
    latestItems.value = items.data.records || []
    announcements.value = ann.data || []
    // 报名记录补活动标题（原来只显示“活动 #id”）
    const rawRegs = (regs.data || []).slice(0, 4)
    myRegs.value = await Promise.all(rawRegs.map(async r => {
      try {
        const d = await getActivity(r.activityId)
        return { ...r, activityTitle: d.data?.title || `活动 #${r.activityId}` }
      } catch (e) {
        return { ...r, activityTitle: `活动 #${r.activityId}` }
      }
    }))
    urgentLost.value = lost.data.records || []
  } catch (e) {
    // 首页局部数据失败不阻塞页面
  }
})
</script>

<style scoped>
.welcome {
  display: flex; justify-content: space-between; align-items: center; gap: 16px; flex-wrap: wrap;
  margin-bottom: 16px;
}
.welcome-title { font-size: 20px; font-weight: 700; display: flex; align-items: center; gap: 8px; }
.welcome-sub { color: var(--text-sub); font-size: 13px; margin-top: 6px; }
.quick-actions { display: flex; gap: 8px; flex-wrap: wrap; }

.stat-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 16px; margin-bottom: 16px; }
.stat-card {
  background: #fff; border: 1px solid var(--border); border-radius: var(--radius);
  padding: 18px 20px; display: flex; align-items: center; gap: 14px;
}
.stat-icon { width: 44px; height: 44px; border-radius: 10px; display: flex; align-items: center; justify-content: center; flex-shrink: 0; }
.stat-number { font-size: 26px; font-weight: 700; line-height: 1.1; color: var(--text-main); }
.stat-label { font-size: 12px; color: var(--text-sub); margin-top: 4px; }

.content-grid { display: grid; grid-template-columns: minmax(0, 2fr) minmax(0, 1fr); gap: 16px; align-items: start; }
.col-main, .col-side { display: flex; flex-direction: column; gap: 16px; }

.act-list { display: flex; flex-direction: column; gap: 10px; }
.act-item { display: flex; gap: 12px; align-items: center; padding: 10px; border: 1px solid var(--border); border-radius: 10px; }
.act-cover { width: 96px; flex-shrink: 0; }
.act-info { flex: 1; min-width: 0; }
.act-title { font-weight: 600; color: var(--text-main); }
.act-meta { display: flex; align-items: center; gap: 4px; color: var(--text-sub); font-size: 12px; margin-top: 4px; }
.act-right { text-align: right; flex-shrink: 0; }
.act-quota { font-size: 12px; color: var(--text-sub); margin-top: 6px; }

.club-row { display: grid; grid-template-columns: repeat(3, 1fr); gap: 12px; }
.club-mini { border: 1px solid var(--border); border-radius: 10px; padding: 14px 12px; text-align: center; }
.club-logo {
  width: 44px; height: 44px; border-radius: 10px; margin: 0 auto 8px; overflow: hidden;
  background: var(--brand-soft); color: var(--brand); font-weight: 700; font-size: 18px;
  display: flex; align-items: center; justify-content: center;
}
.club-logo img { width: 100%; height: 100%; object-fit: cover; }
.club-mini-name { font-weight: 600; font-size: 13px; }
.club-mini-meta { font-size: 12px; color: var(--text-muted); margin-top: 4px; }

.goods-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px; }
.goods-item { border: 1px solid var(--border); border-radius: 10px; padding: 8px; }
.goods-title { font-size: 13px; margin-top: 8px; }
.goods-price { color: var(--danger); font-weight: 700; font-size: 15px; margin-top: 4px; }

.ann-list, .todo-list, .lost-list { display: flex; flex-direction: column; }
.ann-item { padding: 10px 0; border-bottom: 1px solid var(--border); }
.ann-item:last-child { border-bottom: none; }
.ann-item.clickable { cursor: pointer; }
.ann-item.clickable:hover .ann-title { color: var(--brand); }
.ann-title { font-size: 13px; font-weight: 500; }
.ann-time { font-size: 12px; color: var(--text-muted); margin-top: 4px; }
.todo-item { display: flex; align-items: center; gap: 8px; padding: 9px 0; border-bottom: 1px dashed var(--border); cursor: pointer; font-size: 13px; }
.todo-item:last-child { border-bottom: none; }
.todo-text { flex: 1; min-width: 0; }
.todo-time { font-size: 12px; color: var(--text-muted); }
.lost-item { display: flex; align-items: center; gap: 8px; padding: 8px 0; border-bottom: 1px dashed var(--border); cursor: pointer; font-size: 13px; }
.lost-item:last-child { border-bottom: none; }
.lost-item .ellipsis { flex: 1; min-width: 0; }

@media (max-width: 1100px) {
  .stat-grid { grid-template-columns: repeat(2, 1fr); }
  .content-grid { grid-template-columns: 1fr; }
}
</style>