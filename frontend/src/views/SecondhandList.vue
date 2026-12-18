<template>
  <div>
    <div class="head-row">
      <h2 class="page-title" style="margin: 0">二手闲置</h2>
      <el-button type="primary" :icon="Plus" @click="openCreate">发布闲置</el-button>
    </div>

    <div class="toolbar" style="margin-top: 16px">
      <el-input v-model="keyword" placeholder="搜索商品" clearable style="width: 220px" @keyup.enter="reload" @clear="reload">
        <template #prefix><el-icon><Search /></el-icon></template>
      </el-input>
          <el-input v-model="minPrice" placeholder="最低价" clearable style="width: 96px" @keyup.enter="reload" @clear="reload" />
          <el-input v-model="maxPrice" placeholder="最高价" clearable style="width: 96px" @keyup.enter="reload" @clear="reload" />
      <div class="filter-pills">
        <span class="pill" :class="{ active: category === '' }" @click="setCategory('')">全部</span>
        <span class="pill" v-for="c in categories" :key="c" :class="{ active: category === c }" @click="setCategory(c)">{{ c }}</span>
      </div>
      <el-select v-model="sort" style="width: 150px; margin-left: auto" size="small" @change="reload">
        <el-option label="最新发布" value="latest" />
        <el-option label="价格从低到高" value="priceAsc" />
        <el-option label="价格从高到低" value="priceDesc" />
      </el-select>
    </div>

    <div v-if="loading" class="skeleton-grid">
      <el-skeleton v-for="i in 6" :key="i" animated>
        <template #template>
          <div class="card"><el-skeleton-item variant="image" style="height: 140px" /><el-skeleton-item variant="h3" style="margin-top: 10px" /><el-skeleton-item variant="text" /></div>
        </template>
      </el-skeleton>
    </div>
    <template v-else>
      <div class="grid" v-if="sortedList.length">
        <div class="sh-card hover-card" v-for="item in sortedList" :key="item.id" @click="openDetail(item)">
          <CoverBox :src="firstImage(item.images)" icon="ShoppingCart" :height="140" bg="var(--success-soft)" />
          <div class="sh-body">
            <div class="sh-head">
              <el-tag size="small" effect="plain" type="info">{{ item.category || '其他' }}</el-tag>
              <el-tag size="small" :type="statusOf(SECONDHAND_STATUS, item.status).type" effect="light">{{ statusOf(SECONDHAND_STATUS, item.status).text }}</el-tag>
            </div>
            <div class="sh-title ellipsis">{{ item.title }}</div>
            <div class="sh-desc clamp-2">{{ item.description || '暂无描述' }}</div>
            <div class="sh-foot">
              <span class="price num">¥ {{ item.price }}</span>
              <span class="muted fs-12">{{ item.conditionLevel || '九成新' }}</span>
            </div>
          </div>
        </div>
      </div>
      <el-empty v-else description="暂无闲置商品" />
      <el-pagination v-if="total > size" layout="total, prev, pager, next" :total="total" :page-size="size" :current-page="page" @current-change="onPageChange" />
    </template>

    <!-- 商品详情抽屉 -->
    <el-drawer v-model="drawer" size="560px" :title="detail?.title || '商品详情'">
      <div v-if="detail" class="drawer-body">
        <el-carousel v-if="detailImages.length" height="260px" indicator-position="outside">
          <el-carousel-item v-for="(img, i) in detailImages" :key="i">
            <img :src="imgUrl(img)" class="drawer-img" alt="" />
          </el-carousel-item>
        </el-carousel>
        <div v-else class="cover" style="height: 200px; background: var(--success-soft)"><el-icon><ShoppingCart /></el-icon></div>

        <div class="drawer-price-row">
          <span class="price num">¥ {{ detail.price }}</span>
          <el-tag size="small" :type="statusOf(SECONDHAND_STATUS, detail.status).type" effect="light">{{ statusOf(SECONDHAND_STATUS, detail.status).text }}</el-tag>
          <el-tag size="small" effect="plain" type="info">{{ detail.conditionLevel || '九成新' }}</el-tag>
        </div>
        <p class="drawer-desc">{{ detail.description || '暂无描述' }}</p>

        <div class="seller-box" v-if="seller.id">
          <el-avatar :size="36" :src="imgUrl(seller.avatar)">{{ (seller.nickname || seller.username || '?').charAt(0) }}</el-avatar>
          <div>
            <div class="seller-name">{{ seller.nickname || seller.username }} <span class="muted-light">@{{ seller.username }}</span></div>
            <div class="muted fs-12">{{ seller.department || '未填写院系' }}</div>
          </div>
        </div>

        <div class="drawer-actions">
          <template v-if="isSeller">
            <el-button v-if="['ON_SALE', 'RESERVED'].includes(detail.status)" type="danger" plain @click="offShelf">下架</el-button>
            <el-button v-if="detail.status !== 'SOLD'" :icon="EditPen" @click="openEdit">编辑</el-button>
            <el-button v-if="detail.status === 'RESERVED'" type="primary" @click="sell">确认成交</el-button>
            <el-button v-if="detail.status === 'RESERVED'" @click="cancelReserve">取消预约</el-button>
          </template>
          <template v-else>
            <el-button v-if="detail.status === 'ON_SALE'" type="primary" @click="reserve">预约购买</el-button>
            <el-button v-if="detail.status === 'RESERVED' && (detail.buyerId === userStore.user.id || userStore.isAdmin)" @click="cancelReserve">取消预约</el-button>
          </template>
          <el-button :type="favorited ? 'warning' : 'default'" plain @click="toggleFav">
            <el-icon style="margin-right: 4px"><component :is="favorited ? 'StarFilled' : 'Star'" /></el-icon>{{ favorited ? '已收藏' : '收藏' }}
          </el-button>
        </div>

        <el-divider />
        <h4 class="section-title" style="margin-bottom: 10px">留言咨询（{{ comments.length }}）</h4>
        <div class="comment-form">
          <el-input v-model="commentText" placeholder="问问卖家成色、交易地点…" maxlength="200" />
          <el-button type="primary" @click="submitComment">留言</el-button>
        </div>
        <div v-if="comments.length" class="comment-list">
          <div class="comment-item" v-for="c in comments" :key="c.id">
            <span class="comment-name">{{ c.nickname || c.username }}</span>
            <span class="comment-text">{{ c.content }}</span>
          </div>
        </div>
        <div v-else class="muted fs-12">还没有留言</div>
      </div>
    </el-drawer>

    <!-- 发布/编辑 -->
    <el-dialog v-model="showForm" :title="editId ? '编辑商品' : '发布闲置'" width="520px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="标题" required><el-input v-model="form.title" placeholder="商品标题" /></el-form-item>
        <el-form-item label="价格"><el-input-number v-model="form.price" :min="0" :precision="2" /></el-form-item>
        <el-form-item label="分类">
          <el-select v-model="form.category" style="width: 100%">
            <el-option v-for="c in categories" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
        <el-form-item label="成色">
          <el-select v-model="form.conditionLevel" style="width: 100%">
            <el-option v-for="c in conditions" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
        <el-form-item label="商品图片"><ImageUpload v-model="form.images" :limit="4" multiple /></el-form-item>
        <el-form-item label="描述"><el-input v-model="form.description" type="textarea" :rows="3" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showForm = false">取消</el-button>
        <el-button type="primary" @click="submitForm">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search, EditPen } from '@element-plus/icons-vue'
import { getItems, getItem, publishItem, updateItem, reserveItem, cancelReserveItem, sellItem, offShelfItem } from '../api/modules'
import { getUser } from '../api/user'
import { toggleFavorite, checkFavorite } from '../api/favorite'
import { getComments, addComment } from '../api/comment'
import { useUserStore } from '../stores/user'
import { SECONDHAND_STATUS, statusOf, imgUrl, parseImages } from '../utils/format'
import CoverBox from '../components/CoverBox.vue'
import ImageUpload from '../components/ImageUpload.vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(12)
const keyword = ref('')
const minPrice = ref('')
const maxPrice = ref('')
const category = ref('')
const sort = ref('latest')
const loading = ref(false)
const categories = ['教材', '电子产品', '生活用品', '其他']
const conditions = ['全新', '九五新', '九成新', '八成新']

const drawer = ref(false)
const detail = ref(null)
const detailImages = ref([])
const seller = ref({})
const favorited = ref(false)
const comments = ref([])
const commentText = ref('')

const showForm = ref(false)
const editId = ref(null)
const form = reactive({ title: '', price: 0, category: '教材', conditionLevel: '九成新', description: '', images: '' })

// 排序交给后端完成，翻页后价格排序仍然正确
const sortedList = computed(() => list.value)

const isSeller = computed(() => detail.value && (detail.value.sellerId === userStore.user.id || userStore.isAdmin))
const firstImage = (val) => parseImages(val)[0] || ''

const load = async () => {
  loading.value = true
  try {
    const res = await getItems({ page: page.value, size: size.value, keyword: keyword.value || undefined, category: category.value || undefined, minPrice: minPrice.value || undefined, maxPrice: maxPrice.value || undefined, sort: sort.value || undefined })
    list.value = res.data.records || []
    total.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}
const reload = () => { page.value = 1; load() }
const setCategory = (c) => { category.value = c; reload() }
const onPageChange = (p) => { page.value = p; load() }

const openDetail = async (item) => {
  detail.value = item
  detailImages.value = parseImages(item.images)
  drawer.value = true
  seller.value = {}
  favorited.value = false
  comments.value = []
  commentText.value = ''
  try {
    const [u, fav, cm] = await Promise.all([
      getUser(item.sellerId),
      checkFavorite('SECONDHAND', item.id),
      getComments('SECONDHAND', item.id)
    ])
    seller.value = u.data || {}
    favorited.value = fav.data.favorited
    comments.value = cm.data || []
  } catch (e) { /* ignore */ }
}

const refreshDetail = async () => {
  if (!detail.value) return
  try {
    // 原来拉前 50 条里找，商品多了会找不到导致抽屉状态不刷新
    const res = await getItem(detail.value.id)
    if (res.data) { detail.value = res.data; detailImages.value = parseImages(res.data.images) }
  } catch (e) { /* ignore */ }
  load()
}

const reserve = async () => {
  await reserveItem(detail.value.id)
  ElMessage.success('预约成功，等待卖家确认成交（已通知卖家）')
  refreshDetail()
}
const cancelReserve = async () => {
  await cancelReserveItem(detail.value.id)
  ElMessage.success('已取消预约，商品重新上架')
  refreshDetail()
}
const sell = async () => {
  await ElMessageBox.confirm('确认与买家完成交易？确认后商品标记为已售出。', '提示', { type: 'warning' })
  await sellItem(detail.value.id)
  ElMessage.success('成交成功')
  refreshDetail()
}
const offShelf = async () => {
  await ElMessageBox.confirm('确定下架该商品吗？', '提示', { type: 'warning' })
  await offShelfItem(detail.value.id)
  ElMessage.success('已下架')
  drawer.value = false
  load()
}

const toggleFav = async () => {
  const res = await toggleFavorite('SECONDHAND', detail.value.id)
  favorited.value = res.data.favorited
  ElMessage.success(favorited.value ? '已收藏' : '已取消收藏')
}
const submitComment = async () => {
  if (!commentText.value.trim()) { ElMessage.warning('请输入留言内容'); return }
  await addComment({ targetType: 'SECONDHAND', targetId: detail.value.id, content: commentText.value })
  commentText.value = ''
  const cm = await getComments('SECONDHAND', detail.value.id)
  comments.value = cm.data || []
  ElMessage.success('留言成功')
}

const openCreate = () => {
  editId.value = null
  Object.assign(form, { title: '', price: 0, category: '教材', conditionLevel: '九成新', description: '', images: '' })
  showForm.value = true
}
const openEdit = () => {
  editId.value = detail.value.id
  Object.assign(form, {
    title: detail.value.title, price: Number(detail.value.price), category: detail.value.category,
    conditionLevel: detail.value.conditionLevel || '九成新', description: detail.value.description, images: detail.value.images || ''
  })
  showForm.value = true
}
const submitForm = async () => {
  if (!form.title.trim()) { ElMessage.warning('请填写商品标题'); return }
  if (editId.value) {
    await updateItem({ id: editId.value, ...form })
    ElMessage.success('已保存')
    showForm.value = false
    refreshDetail()
  } else {
    await publishItem({ ...form })
    ElMessage.success('发布成功')
    showForm.value = false
    reload()
  }
}

onMounted(async () => {
  if (route.query.keyword) keyword.value = String(route.query.keyword)
  await load()
  if (route.query.create === '1') {
    openCreate()
    const q = { ...route.query }; delete q.create
    router.replace({ path: '/secondhand', query: q })
  }
  if (route.query.open) {
    try {
      const res = await getItem(Number(route.query.open))
      if (res.data) openDetail(res.data)
    } catch (e) { /* 商品不存在或已删除时忽略 */ }
  }
})
</script>

<style scoped>
.head-row { display: flex; justify-content: space-between; align-items: center; }
.grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 16px; }
.sh-card { background: #fff; border: 1px solid var(--border); border-radius: var(--radius); overflow: hidden; }
.sh-body { padding: 12px 14px 14px; }
.sh-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px; }
.sh-title { font-size: 14px; font-weight: 600; }
.sh-desc { font-size: 12px; color: var(--text-sub); line-height: 1.5; min-height: 36px; margin: 6px 0 8px; }
.sh-foot { display: flex; justify-content: space-between; align-items: baseline; }
.price { color: var(--danger); font-weight: 700; font-size: 18px; }

.drawer-body { padding: 0 4px; }
.drawer-img { width: 100%; height: 100%; object-fit: cover; border-radius: 8px; }
.drawer-price-row { display: flex; align-items: center; gap: 8px; margin-top: 14px; }
.drawer-desc { color: var(--text-main); line-height: 1.7; font-size: 13px; margin: 12px 0; }
.seller-box { display: flex; align-items: center; gap: 10px; padding: 10px 12px; border: 1px solid var(--border); border-radius: 8px; }
.seller-name { font-weight: 600; font-size: 13px; }
.drawer-actions { display: flex; gap: 8px; flex-wrap: wrap; margin-top: 16px; }
.comment-form { display: flex; gap: 8px; margin-bottom: 12px; }
.comment-list { display: flex; flex-direction: column; gap: 8px; }
.comment-item { display: flex; gap: 8px; font-size: 13px; }
.comment-name { color: var(--text-sub); flex-shrink: 0; }
.comment-text { color: var(--text-main); }
@media (max-width: 1100px) { .grid { grid-template-columns: repeat(3, 1fr); } }
</style>