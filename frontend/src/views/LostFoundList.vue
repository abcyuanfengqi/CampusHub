<template>
  <div>
    <div class="head-row">
      <h2 class="page-title" style="margin: 0">失物招领</h2>
      <el-button type="primary" :icon="Plus" @click="openCreate">发布信息</el-button>
    </div>

    <div class="toolbar" style="margin-top: 16px">
      <el-input v-model="keyword" placeholder="搜索物品" clearable style="width: 220px" @keyup.enter="reload" @clear="reload">
        <template #prefix><el-icon><Search /></el-icon></template>
      </el-input>
          <el-input v-model="locationFilter" placeholder="按地点筛选（如：图书馆）" clearable style="width: 210px" @keyup.enter="reload" @clear="reload" />
      <div class="filter-pills">
        <span class="pill" :class="{ active: type === '' }" @click="setType('')">全部</span>
        <span class="pill" :class="{ active: type === 'LOST' }" @click="setType('LOST')">遗失</span>
        <span class="pill" :class="{ active: type === 'FOUND' }" @click="setType('FOUND')">拾获</span>
      </div>
    </div>

    <div v-if="loading" class="skeleton-grid">
      <el-skeleton v-for="i in 6" :key="i" animated>
        <template #template>
          <div class="card"><el-skeleton-item variant="image" style="height: 120px" /><el-skeleton-item variant="h3" style="margin-top: 10px" /><el-skeleton-item variant="text" /></div>
        </template>
      </el-skeleton>
    </div>
    <template v-else>
      <div class="grid" v-if="list.length">
        <div class="lf-card hover-card" v-for="l in list" :key="l.id" @click="openDetail(l)">
          <CoverBox :src="firstImage(l.images)" :icon="l.type === 'LOST' ? 'Warning' : 'CircleCheck'" :height="120"
                    :bg="l.type === 'LOST' ? 'var(--danger-soft)' : 'var(--success-soft)'" />
          <div class="lf-body">
            <div class="lf-head">
              <el-tag size="small" :type="l.type === 'LOST' ? 'danger' : 'success'" effect="light">{{ l.type === 'LOST' ? '遗失' : '拾获' }}</el-tag>
              <el-tag size="small" :type="statusOf(LOSTFOUND_STATUS, l.status).type" effect="plain">{{ statusOf(LOSTFOUND_STATUS, l.status).text }}</el-tag>
            </div>
            <div class="lf-title ellipsis">{{ l.title }}</div>
            <div class="lf-desc clamp-2">{{ l.description || '暂无描述' }}</div>
            <div class="lf-meta"><el-icon><Location /></el-icon><span class="ellipsis">{{ l.location || '地点未知' }}</span></div>
            <div class="lf-meta"><el-icon><Calendar /></el-icon>{{ formatDate(l.lostDate) }}</div>
            <div class="lf-actions" @click.stop>
              <el-button size="small" @click="openDetail(l)">查看详情</el-button>
              <el-button v-if="l.status === 'PENDING' && l.publisherId !== userStore.user.id" size="small" type="success" @click="claim(l)">认领</el-button>
              <el-button v-if="['PENDING', 'CLAIMED'].includes(l.status) && (l.publisherId === userStore.user.id || userStore.isAdmin)" size="small" type="warning" plain @click="resolve(l)">结案</el-button>
              <el-button v-if="l.status === 'CLAIMED' && (l.publisherId === userStore.user.id || userStore.isAdmin)" size="small" type="danger" plain @click="rejectClaim(l)">驳回认领</el-button>
            </div>
          </div>
        </div>
      </div>
      <el-empty v-else description="暂无失物信息" />
      <el-pagination v-if="total > size" layout="total, prev, pager, next" :total="total" :page-size="size" :current-page="page" @current-change="onPageChange" />
    </template>

    <!-- 详情抽屉 -->
    <el-drawer v-model="drawer" size="520px" :title="detail?.title || '详情'">
      <div v-if="detail" class="drawer-body">
        <el-carousel v-if="detailImages.length" height="230px" indicator-position="outside">
          <el-carousel-item v-for="(img, i) in detailImages" :key="i">
            <img :src="imgUrl(img)" class="drawer-img" alt="" />
          </el-carousel-item>
        </el-carousel>
        <div v-else class="cover" style="height: 170px" :style="{ background: detail.type === 'LOST' ? 'var(--danger-soft)' : 'var(--success-soft)' }">
          <el-icon><component :is="detail.type === 'LOST' ? 'Warning' : 'CircleCheck'" /></el-icon>
        </div>

        <div class="drawer-tags">
          <el-tag size="small" :type="detail.type === 'LOST' ? 'danger' : 'success'" effect="light">{{ detail.type === 'LOST' ? '遗失' : '拾获' }}</el-tag>
          <el-tag size="small" :type="statusOf(LOSTFOUND_STATUS, detail.status).type" effect="plain">{{ statusOf(LOSTFOUND_STATUS, detail.status).text }}</el-tag>
        </div>
        <p class="drawer-desc">{{ detail.description || '暂无描述' }}</p>

        <div class="info-list">
          <div class="info-row"><span class="info-label">地点</span>{{ detail.location || '—' }}</div>
          <div class="info-row"><span class="info-label">日期</span>{{ formatDate(detail.lostDate) }}</div>
          <div class="info-row"><span class="info-label">联系方式</span>{{ detail.contact || '发布人未填写' }}</div>
          <div class="info-row" v-if="publisher.id">
            <span class="info-label">发布人</span>
            <span>{{ publisher.nickname || publisher.username }} <span class="muted-light">@{{ publisher.username }}</span></span>
          </div>
        </div>

        <div class="drawer-actions">
          <el-button v-if="detail.status === 'PENDING' && detail.publisherId !== userStore.user.id" type="success" @click="claim(detail)">认领</el-button>
          <el-button v-if="['PENDING', 'CLAIMED'].includes(detail.status) && (detail.publisherId === userStore.user.id || userStore.isAdmin)" type="warning" plain @click="resolve(detail)">结案</el-button>
          <el-button v-if="detail.status === 'CLAIMED' && (detail.publisherId === userStore.user.id || userStore.isAdmin)" type="danger" plain @click="rejectClaim(detail)">驳回认领</el-button>
          <el-button :type="favorited ? 'warning' : 'default'" plain @click="toggleFav">
            <el-icon style="margin-right: 4px"><component :is="favorited ? 'StarFilled' : 'Star'" /></el-icon>{{ favorited ? '已收藏' : '收藏' }}
          </el-button>
        </div>
      </div>
    </el-drawer>

    <!-- 发布信息 -->
    <el-dialog v-model="showCreate" title="发布失物招领" width="520px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="类型">
          <el-radio-group v-model="form.type">
            <el-radio value="LOST">我丢了东西（遗失）</el-radio>
            <el-radio value="FOUND">我捡到东西（拾获）</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="物品名称" required><el-input v-model="form.title" placeholder="如：蓝色校园卡、keys 钥匙串" /></el-form-item>
        <el-form-item label="地点"><el-input v-model="form.location" placeholder="丢失或拾获地点" /></el-form-item>
        <el-form-item label="日期"><el-date-picker v-model="form.lostDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" /></el-form-item>
        <el-form-item label="联系方式"><el-input v-model="form.contact" placeholder="手机号 / 微信号 / QQ" /></el-form-item>
        <el-form-item label="物品照片"><ImageUpload v-model="form.images" :limit="4" multiple /></el-form-item>
        <el-form-item label="描述"><el-input v-model="form.description" type="textarea" :rows="3" placeholder="物品特征、认领时如何核验等" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showCreate = false">取消</el-button>
        <el-button type="primary" @click="submitCreate">发布</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search, Location, Calendar } from '@element-plus/icons-vue'
import { getLostFounds, getLostFound, publishLostFound, claimLostFound, resolveLostFound, rejectClaimLostFound } from '../api/modules'
import { getUser } from '../api/user'
import { toggleFavorite, checkFavorite } from '../api/favorite'
import { useUserStore } from '../stores/user'
import { LOSTFOUND_STATUS, statusOf, imgUrl, parseImages, formatDate } from '../utils/format'
import CoverBox from '../components/CoverBox.vue'
import ImageUpload from '../components/ImageUpload.vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(9)
const keyword = ref('')
const locationFilter = ref('')
const type = ref('')
const loading = ref(false)

const drawer = ref(false)
const detail = ref(null)
const detailImages = ref([])
const publisher = ref({})
const favorited = ref(false)

const showCreate = ref(false)
const form = reactive({ type: 'LOST', title: '', location: '', lostDate: '', contact: '', description: '', images: '' })

const firstImage = (val) => parseImages(val)[0] || ''

const load = async () => {
  loading.value = true
  try {
    const res = await getLostFounds({ page: page.value, size: size.value, keyword: keyword.value || undefined, type: type.value || undefined, location: locationFilter.value || undefined })
    list.value = res.data.records || []
    total.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}
const reload = () => { page.value = 1; load() }
const setType = (t) => { type.value = t; reload() }
const onPageChange = (p) => { page.value = p; load() }

const openDetail = async (l) => {
  detail.value = l
  detailImages.value = parseImages(l.images)
  drawer.value = true
  publisher.value = {}
  favorited.value = false
  try {
    const [u, fav] = await Promise.all([getUser(l.publisherId), checkFavorite('LOST_FOUND', l.id)])
    publisher.value = u.data || {}
    favorited.value = fav.data.favorited
  } catch (e) { /* ignore */ }
}

const claim = async (l) => {
  await ElMessageBox.confirm('确认认领该物品吗？认领后会通知发布者核实。', '提示', { type: 'info' })
  await claimLostFound(l.id)
  ElMessage.success('认领成功，已通知发布者')
  drawer.value = false
  load()
}
const rejectClaim = async (row) => {
  await ElMessageBox.confirm('确定驳回该认领申请吗？记录将回到待认领状态。', '驳回认领', { type: 'warning' })
  await rejectClaimLostFound(row.id)
  ElMessage.success('已驳回认领')
  await load()
  // 抽屉还开着时同步刷新状态，避免仍显示“已认领/驳回认领”按钮
  if (drawer.value && detail.value?.id === row.id) {
    try {
      const d = await getLostFound(row.id)
      if (d.data) { detail.value = d.data; detailImages.value = parseImages(d.data.images) }
    } catch (e) { /* ignore */ }
  }
}

const resolve = async (l) => {
  await ElMessageBox.confirm('确认该失物招领已处理完毕并结案？', '提示', { type: 'warning' })
  await resolveLostFound(l.id)
  ElMessage.success('已结案')
  drawer.value = false
  load()
}

const toggleFav = async () => {
  const res = await toggleFavorite('LOST_FOUND', detail.value.id)
  favorited.value = res.data.favorited
  ElMessage.success(favorited.value ? '已收藏' : '已取消收藏')
}

const openCreate = () => {
  Object.assign(form, { type: 'LOST', title: '', location: '', lostDate: '', contact: '', description: '', images: '' })
  showCreate.value = true
}
const submitCreate = async () => {
  if (!form.title.trim()) { ElMessage.warning('请填写物品名称'); return }
  await publishLostFound({ ...form })
  ElMessage.success('发布成功')
  showCreate.value = false
  reload()
}

onMounted(async () => {
  if (route.query.keyword) keyword.value = String(route.query.keyword)
  await load()
  if (route.query.create === '1') {
    openCreate()
    const q = { ...route.query }; delete q.create
    router.replace({ path: '/lostfound', query: q })
  }
  if (route.query.open) {
    try {
      const res = await getLostFound(Number(route.query.open))
      if (res.data) openDetail(res.data)
    } catch (e) { /* 记录不存在时忽略 */ }
  }
})
</script>

<style scoped>
.head-row { display: flex; justify-content: space-between; align-items: center; }
.grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 16px; }
.lf-card { background: #fff; border: 1px solid var(--border); border-radius: var(--radius); overflow: hidden; }
.lf-body { padding: 14px 16px 16px; }
.lf-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px; }
.lf-title { font-size: 15px; font-weight: 600; }
.lf-desc { font-size: 13px; color: var(--text-sub); line-height: 1.5; min-height: 38px; margin: 6px 0 8px; }
.lf-meta { display: flex; align-items: center; gap: 5px; font-size: 12px; color: var(--text-sub); margin-top: 4px; }
.lf-actions { display: flex; gap: 8px; margin-top: 12px; }

.drawer-body { padding: 0 4px; }
.drawer-img { width: 100%; height: 100%; object-fit: cover; border-radius: 8px; }
.drawer-tags { display: flex; gap: 8px; margin-top: 14px; }
.drawer-desc { color: var(--text-main); line-height: 1.7; font-size: 13px; margin: 12px 0; }
.info-list { border: 1px solid var(--border); border-radius: 8px; padding: 6px 14px; }
.info-row { display: flex; gap: 12px; padding: 10px 0; border-bottom: 1px dashed var(--border); font-size: 13px; }
.info-row:last-child { border-bottom: none; }
.info-label { color: var(--text-muted); width: 64px; flex-shrink: 0; }
.drawer-actions { display: flex; gap: 8px; flex-wrap: wrap; margin-top: 16px; }
@media (max-width: 1000px) { .grid { grid-template-columns: repeat(2, 1fr); } }
</style>