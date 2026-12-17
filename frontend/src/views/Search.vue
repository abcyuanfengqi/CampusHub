<template>
  <div>
    <h2 class="page-title">搜索「{{ q }}」</h2>

    <div v-if="!q" class="muted">请输入关键词后回车搜索。</div>

    <template v-else>
      <div class="card section" v-if="activities.length">
        <div class="card-head"><h3 class="section-title">活动（{{ activities.length }}）</h3></div>
        <div class="result-list">
          <div class="result-item" v-for="a in activities" :key="a.id" @click="router.push(`/activity/${a.id}`)">
            <span class="ellipsis">{{ a.title }}</span>
            <el-tag size="small" :type="statusOf(ACTIVITY_STATUS, a.status).type" effect="light">{{ statusOf(ACTIVITY_STATUS, a.status).text }}</el-tag>
          </div>
        </div>
      </div>

      <div class="card section" v-if="clubs.length">
        <div class="card-head"><h3 class="section-title">社团（{{ clubs.length }}）</h3></div>
        <div class="result-list">
          <div class="result-item" v-for="c in clubs" :key="c.id" @click="router.push(`/club/${c.id}`)">
            <span class="ellipsis">{{ c.name }}</span>
            <span class="muted fs-12">{{ c.category }} · {{ c.memberCount }} 人</span>
          </div>
        </div>
      </div>

      <div class="card section" v-if="items.length">
        <div class="card-head"><h3 class="section-title">二手闲置（{{ items.length }}）</h3></div>
        <div class="result-list">
          <div class="result-item" v-for="it in items" :key="it.id" @click="router.push('/secondhand')">
            <span class="ellipsis">{{ it.title }}</span>
            <span class="price num">¥ {{ it.price }}</span>
          </div>
        </div>
      </div>

      <div class="card section" v-if="lost.length">
        <div class="card-head"><h3 class="section-title">失物招领（{{ lost.length }}）</h3></div>
        <div class="result-list">
          <div class="result-item" v-for="l in lost" :key="l.id" @click="router.push('/lostfound')">
            <span class="ellipsis">{{ l.title }}</span>
            <span class="muted fs-12">{{ l.type === 'LOST' ? '遗失' : '拾获' }} · {{ l.location }}</span>
          </div>
        </div>
      </div>

      <el-empty v-if="!loading && !activities.length && !clubs.length && !items.length && !lost.length" description="没有找到相关内容，换个关键词试试" />
    </template>
  </div>
</template>

<script setup>
import { onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getActivities } from '../api/activity'
import { getClubs } from '../api/club'
import { getItems, getLostFounds } from '../api/modules'
import { ACTIVITY_STATUS, statusOf } from '../utils/format'

const route = useRoute()
const router = useRouter()

const q = ref('')
const loading = ref(false)
const activities = ref([])
const clubs = ref([])
const items = ref([])
const lost = ref([])

const load = async () => {
  q.value = (route.query.q || '').toString().trim()
  if (!q.value) return
  loading.value = true
  try {
    const [a, c, i, l] = await Promise.all([
      getActivities({ page: 1, size: 5, keyword: q.value }),
      getClubs({ page: 1, size: 5, keyword: q.value }),
      getItems({ page: 1, size: 5, keyword: q.value }),
      getLostFounds({ page: 1, size: 5, keyword: q.value })
    ])
    activities.value = a.data.records || []
    clubs.value = c.data.records || []
    items.value = i.data.records || []
    lost.value = l.data.records || []
  } finally {
    loading.value = false
  }
}

watch(() => route.query.q, load)
onMounted(load)
</script>

<style scoped>
.section { margin-bottom: 16px; }
.result-list { display: flex; flex-direction: column; }
.result-item { display: flex; align-items: center; gap: 10px; padding: 10px 4px; border-bottom: 1px solid var(--border); cursor: pointer; font-size: 14px; }
.result-item:last-child { border-bottom: none; }
.result-item:hover { color: var(--brand); }
.result-item .ellipsis { flex: 1; min-width: 0; }
.price { color: var(--danger); font-weight: 700; }
</style>