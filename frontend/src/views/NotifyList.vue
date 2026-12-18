<template>
  <div>
    <h2 class="page-title">消息中心</h2>

    <div class="card banner">
      <span class="banner-icon"><el-icon :size="18"><Bell /></el-icon></span>
      <span>共 <b class="num">{{ notifyStore.unread }}</b> 条未读消息</span>
      <el-button size="small" type="primary" plain style="margin-left: auto" @click="readAll">全部已读</el-button>
    </div>

    <el-tabs v-model="tab" class="msg-tabs">
      <el-tab-pane label="我的消息" name="mine">
        <div class="toolbar">
          <el-select v-model="typeFilter" placeholder="全部类型" clearable style="width: 160px">
            <el-option v-for="(text, key) in NOTIFY_TYPES" :key="key" :label="text" :value="key" />
          </el-select>
          <el-select v-model="isReadFilter" placeholder="全部状态" clearable style="width: 130px">
            <el-option label="只看未读" :value="0" />
            <el-option label="只看已读" :value="1" />
          </el-select>
          <span class="muted fs-12">共 {{ total }} 条，点击消息可标记已读并跳转到对应业务详情</span>
        </div>

        <div v-if="notifications.length" v-loading="loading" class="msg-list">
          <div class="msg-item" v-for="n in notifications" :key="n.id" :class="{ unread: n.isRead === 0 }" @click="openMessage(n)">
            <span class="msg-dot" :class="{ active: n.isRead === 0 }"></span>
            <div class="msg-body">
              <div class="msg-title">
                {{ n.title }}
                <el-tag size="small" effect="plain" type="info" style="margin-left: 6px">{{ NOTIFY_TYPES[n.type] || n.type }}</el-tag>
              </div>
              <div class="msg-content">{{ n.content }}</div>
            </div>
            <span class="muted-light fs-12">{{ formatTime(n.createTime) }}</span>
          </div>
        </div>
        <el-empty v-else description="暂无消息" />
        <div v-if="notifications.length && notifications.length < total" style="text-align: center; margin-top: 14px">
          <el-button :loading="loadingMore" @click="loadMore">加载更多（{{ notifications.length }}/{{ total }}）</el-button>
        </div>
      </el-tab-pane>

      <el-tab-pane label="校园公告" name="announce">
        <div v-if="announcements.length" class="ann-list">
          <div class="ann-item" v-for="a in announcements" :key="a.id">
            <div class="ann-body">
              <div class="ann-title">{{ a.title }}</div>
              <div class="ann-content">{{ a.content }}</div>
              <div class="ann-time">{{ formatTime(a.createTime) }}</div>
            </div>
          </div>
        </div>
        <el-empty v-else description="暂无公告" />

        <div v-if="userStore.isAdmin" class="card" style="margin-top: 16px">
          <div class="card-head"><h3 class="section-title">发布公告（管理员）</h3></div>
          <div class="ann-form">
            <el-input v-model="annForm.title" placeholder="公告标题" />
            <el-input v-model="annForm.content" placeholder="公告内容" type="textarea" :rows="2" />
            <el-button type="primary" @click="publishAnn">发布公告</el-button>
          </div>
        </div>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Bell } from '@element-plus/icons-vue'
import { getNotifications, markRead, markAllRead, getAnnouncements, publishAnnouncement } from '../api/modules'
import { useUserStore } from '../stores/user'
import { useNotifyStore } from '../stores/notify'
import { NOTIFY_TYPES, formatTime } from '../utils/format'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const notifyStore = useNotifyStore()

const tab = ref(route.query.tab === 'announce' ? 'announce' : 'mine')
const notifications = ref([])
const announcements = ref([])
const typeFilter = ref('')
const isReadFilter = ref('')
const page = ref(1)
const size = ref(20)
const total = ref(0)
const loading = ref(false)
const loadingMore = ref(false)
const annForm = reactive({ title: '', content: '' })

const buildQuery = (p) => ({
  page: p,
  size: size.value,
  type: typeFilter.value || undefined,
  isRead: (isReadFilter.value === '' || isReadFilter.value === null || isReadFilter.value === undefined) ? undefined : isReadFilter.value
})

const loadMessages = async (append = false) => {
  const res = await getNotifications(buildQuery(page.value))
  const records = res.data.records || []
  notifications.value = append ? [...notifications.value, ...records] : records
  total.value = res.data.total || 0
}
const reloadMessages = async () => {
  page.value = 1
  loading.value = true
  try { await loadMessages(false) } finally { loading.value = false }
}
const loadMore = async () => {
  loadingMore.value = true
  try {
    page.value += 1
    await loadMessages(true)
  } finally { loadingMore.value = false }
}

const load = async () => {
  loading.value = true
  try {
    const [, a] = await Promise.all([loadMessages(false), getAnnouncements(20)])
    announcements.value = a.data || []
    page.value = 1
    notifyStore.fetchUnread()
  } finally { loading.value = false }
}

watch([typeFilter, isReadFilter], () => { reloadMessages() })
watch(() => route.query.tab, (t) => { if (t === 'announce' || t === 'mine') tab.value = t })

const read = async (id) => {
  await markRead(id)
  const target = notifications.value.find(x => x.id === id)
  if (target) target.isRead = 1
  notifyStore.fetchUnread()
}
const readAll = async () => {
  await markAllRead()
  ElMessage.success('已全部标记为已读')
  load()
}
const openMessage = async (n) => {
  if (n.isRead === 0) await read(n.id)
  const refId = n.refId
  switch (n.type) {
    case 'ACTIVITY_REMIND':
      if (refId) router.push(`/activity/${refId}`)
      break
    case 'CLUB_APPROVAL':
    case 'CLUB_JOIN':
      if (refId) router.push(`/club/${refId}`)
      break
    case 'TEAM':
      if (refId) router.push(`/competition/${refId}`)
      else router.push('/competition')
      break
    case 'TRADE':
    case 'SECONDHAND':
      router.push(refId ? { path: '/secondhand', query: { open: refId } } : '/secondhand')
      break
    case 'LOST_FOUND':
      router.push(refId ? { path: '/lostfound', query: { open: refId } } : '/lostfound')
      break
    default:
      break
  }
}

const publishAnn = async () => {
  if (!annForm.title.trim() || !annForm.content.trim()) { ElMessage.warning('请填写公告标题和内容'); return }
  await publishAnnouncement({ ...annForm })
  ElMessage.success('公告已发布')
  annForm.title = ''
  annForm.content = ''
  load()
}

onMounted(load)
</script>

<style scoped>
.banner {
  display: flex; align-items: center; gap: 10px;
  padding: 12px 16px; margin-bottom: 14px;
}
.banner-icon { color: var(--brand); display: flex; }
.banner b { color: var(--danger); }
.msg-tabs :deep(.el-tabs__item) { font-weight: 600; }

.msg-list { display: flex; flex-direction: column; gap: 10px; }
.msg-item {
  display: flex; align-items: center; gap: 12px;
  background: #fff; border: 1px solid var(--border); border-radius: 10px;
  padding: 14px 18px; cursor: pointer;
}
.msg-item:hover { border-color: var(--brand-border); }
.msg-item.unread { border-left: 3px solid var(--brand); }
.msg-dot { width: 8px; height: 8px; border-radius: 50%; background: #cbd5e1; flex-shrink: 0; }
.msg-dot.active { background: var(--brand); }
.msg-body { flex: 1; min-width: 0; }
.msg-title { font-weight: 600; color: var(--text-main); font-size: 14px; display: flex; align-items: center; }
.msg-content { color: var(--text-sub); font-size: 13px; margin-top: 4px; }

.ann-list { display: flex; flex-direction: column; gap: 10px; }
.ann-item { background: #fff; border: 1px solid var(--border); border-radius: 10px; padding: 16px 18px; }
.ann-title { font-weight: 600; font-size: 15px; }
.ann-content { color: var(--text-sub); font-size: 13px; margin-top: 6px; line-height: 1.6; }
.ann-time { color: var(--text-muted); font-size: 12px; margin-top: 8px; }
.ann-form { display: flex; flex-direction: column; gap: 10px; max-width: 640px; }
</style>