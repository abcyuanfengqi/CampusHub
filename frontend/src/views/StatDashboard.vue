<template>
  <div>
    <div class="stat-head">
      <h2 class="page-title" style="margin: 0">数据看板</h2>
      <el-radio-group v-model="days" @change="load">
        <el-radio-button :value="7">近 7 天</el-radio-button>
        <el-radio-button :value="30">近 30 天</el-radio-button>
      </el-radio-group>
    </div>

    <el-alert
      v-if="data.pendingClubs > 0"
      class="pending-alert"
      type="warning"
      :closable="false"
      show-icon
      :title="`有 ${data.pendingClubs} 个待审批社团等待处理`"
    >
      <template #default>
        <el-link type="primary" :underline="false" @click="$router.push('/club')">前往社团列表处理 →</el-link>
      </template>
    </el-alert>

    <div class="stat-grid">
      <div class="stat-card" v-for="s in cards" :key="s.label">
        <div class="stat-icon" :style="{ background: s.bg, color: s.color }">
          <el-icon :size="20"><component :is="s.icon" /></el-icon>
        </div>
        <div>
          <div class="stat-number">{{ s.value }}</div>
          <div class="stat-label">{{ s.label }}</div>
        </div>
      </div>
    </div>

    <div class="chart-grid">
      <div class="card chart-wide">
        <div class="card-head">
          <h3 class="section-title">每日新增趋势（近 {{ days }} 天）</h3>
          <span class="muted fs-12">数据来源：stat_daily 每日快照 · Redis 缓存 60 秒</span>
        </div>
        <div ref="trendRef" class="chart" style="height: 300px"></div>
      </div>

      <div class="card">
        <div class="card-head"><h3 class="section-title">社团活跃度 Top（按成员数）</h3></div>
        <div ref="topRef" class="chart" style="height: 280px"></div>
      </div>

      <div class="card">
        <div class="card-head"><h3 class="section-title">活动状态分布</h3></div>
        <div ref="pieRef" class="chart" style="height: 280px"></div>
      </div>

      <div class="card">
        <div class="card-head"><h3 class="section-title">转化概览</h3></div>
        <div class="conv-list">
          <div class="conv-item">
            <div class="conv-top"><span>二手交易成交率</span><span class="num strong">{{ soldRate }}%</span></div>
            <el-progress :percentage="soldRate" :stroke-width="8" :show-text="false" color="#2563eb" />
            <div class="conv-sub">已售出 {{ data.secondhandSold }} / 共 {{ data.secondhandTotal }} 件</div>
          </div>
          <div class="conv-item">
            <div class="conv-top"><span>失物招领找回率</span><span class="num strong">{{ resolvedRate }}%</span></div>
            <el-progress :percentage="resolvedRate" :stroke-width="8" :show-text="false" color="#0f766e" />
            <div class="conv-sub">已结案 {{ data.lostfoundResolved }} / 共 {{ data.lostfoundTotal }} 条</div>
          </div>
          <div class="conv-item">
            <div class="conv-top"><span>报名中活动</span><span class="num strong">{{ data.registeringActivities || 0 }} 场</span></div>
            <div class="conv-sub">待审批社团 {{ data.pendingClubs || 0 }} 个</div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import * as echarts from 'echarts'
import { getDashboard } from '../api/modules'
import { ACTIVITY_STATUS, statusOf } from '../utils/format'

const days = ref(7)
const data = ref({ userStats: { total: 0, trend: [] }, trend: [] })

const trendRef = ref(null)
const topRef = ref(null)
const pieRef = ref(null)
let trendChart, topChart, pieChart

const cards = computed(() => [
  { label: '注册用户', value: data.value.userStats?.total ?? 0, icon: 'User', bg: 'var(--brand-soft)', color: 'var(--brand)' },
  { label: '社团数量', value: data.value.clubTotal ?? 0, icon: 'OfficeBuilding', bg: 'var(--teal-soft)', color: 'var(--teal)' },
  { label: '活动数量', value: data.value.activityTotal ?? 0, icon: 'Calendar', bg: 'var(--success-soft)', color: 'var(--success)' },
  { label: '二手发布', value: data.value.secondhandTotal ?? 0, icon: 'ShoppingCart', bg: 'var(--warning-soft)', color: 'var(--warning)' },
  { label: '失物招领', value: data.value.lostfoundTotal ?? 0, icon: 'Search', bg: 'var(--info-soft)', color: 'var(--info)' }
])

const pct = (a, b) => (b > 0 ? Math.round((a / b) * 100) : 0)
const soldRate = computed(() => pct(data.value.secondhandSold || 0, data.value.secondhandTotal || 0))
const resolvedRate = computed(() => pct(data.value.lostfoundResolved || 0, data.value.lostfoundTotal || 0))

const palette = ['#2563eb', '#0f766e', '#16a34a', '#d97706', '#94a3b8']

const renderTrend = () => {
  if (!trendRef.value) return
  trendChart = trendChart || echarts.init(trendRef.value)
  const trend = data.value.trend || []
  trendChart.setOption({
    color: palette,
    tooltip: { trigger: 'axis' },
    legend: { top: 0, right: 0, icon: 'roundRect', itemWidth: 10, itemHeight: 10, textStyle: { color: '#64748b', fontSize: 12 } },
    grid: { left: 40, right: 16, top: 36, bottom: 28 },
    xAxis: {
      type: 'category',
      data: trend.map(t => String(t.date).slice(5)),
      axisLine: { lineStyle: { color: '#e2e8f0' } },
      axisTick: { show: false },
      axisLabel: { color: '#64748b', fontSize: 11 }
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      splitLine: { lineStyle: { color: '#f1f5f9' } },
      axisLabel: { color: '#94a3b8', fontSize: 11 }
    },
    series: [
      { name: '新增用户', type: 'line', smooth: true, symbolSize: 5, data: trend.map(t => t.newUsers ?? 0), areaStyle: { opacity: 0.08 } },
      { name: '活跃用户', type: 'line', smooth: true, symbolSize: 5, data: trend.map(t => t.activeUsers ?? 0) },
      { name: '新增活动', type: 'line', smooth: true, symbolSize: 5, data: trend.map(t => t.newActivities ?? 0) },
      { name: '新增二手', type: 'line', smooth: true, symbolSize: 5, data: trend.map(t => t.newSecondhand ?? 0) },
      { name: '新增社团', type: 'line', smooth: true, symbolSize: 5, data: trend.map(t => t.newClubs ?? 0) }
    ]
  })
}

const renderTop = () => {
  if (!topRef.value) return
  topChart = topChart || echarts.init(topRef.value)
  const list = [...(data.value.topClubs || [])].reverse()
  topChart.setOption({
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: { left: 88, right: 24, top: 8, bottom: 20 },
    xAxis: { type: 'value', minInterval: 1, splitLine: { lineStyle: { color: '#f1f5f9' } }, axisLabel: { color: '#94a3b8' } },
    yAxis: {
      type: 'category',
      data: list.map(x => x.name),
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: '#475569', fontSize: 12 }
    },
    series: [{
      type: 'bar',
      data: list.map(x => x.value),
      barWidth: 14,
      itemStyle: { color: '#2563eb', borderRadius: [0, 4, 4, 0] },
      label: { show: true, position: 'right', color: '#64748b', fontSize: 11 }
    }]
  })
}

const renderPie = () => {
  if (!pieRef.value) return
  pieChart = pieChart || echarts.init(pieRef.value)
  const list = (data.value.activityStatus || []).map(x => {
    const info = statusOf(ACTIVITY_STATUS, x.name)
    return { name: info.text, value: x.value }
  })
  pieChart.setOption({
    color: ['#94a3b8', '#3b82f6', '#16a34a', '#d97706', '#64748b', '#dc2626'],
    tooltip: { trigger: 'item', formatter: '{b}：{c} 场（{d}%）' },
    legend: { bottom: 0, icon: 'circle', itemWidth: 8, itemHeight: 8, textStyle: { color: '#64748b', fontSize: 12 } },
    series: [{
      type: 'pie',
      radius: ['46%', '70%'],
      center: ['50%', '44%'],
      avoidLabelOverlap: true,
      itemStyle: { borderColor: '#fff', borderWidth: 2 },
      label: { show: false },
      data: list
    }]
  })
}

const renderAll = () => {
  renderTrend()
  renderTop()
  renderPie()
}

const load = async () => {
  const res = await getDashboard(days.value)
  data.value = res.data || {}
  await nextTick()
  renderAll()
}

const onResize = () => {
  trendChart?.resize()
  topChart?.resize()
  pieChart?.resize()
}

onMounted(async () => {
  await load()
  window.addEventListener('resize', onResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
  trendChart?.dispose()
  topChart?.dispose()
  pieChart?.dispose()
})
</script>

<style scoped>
.stat-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 16px; }
.pending-alert { margin-bottom: 16px; }
.stat-grid { display: grid; grid-template-columns: repeat(5, 1fr); gap: 14px; margin-bottom: 16px; }
.stat-card {
  background: #fff; border: 1px solid var(--border); border-radius: var(--radius);
  padding: 16px 18px; display: flex; align-items: center; gap: 12px;
}
.stat-icon { width: 40px; height: 40px; border-radius: 10px; display: flex; align-items: center; justify-content: center; flex-shrink: 0; }
.stat-number { font-size: 24px; font-weight: 700; line-height: 1.1; }
.stat-label { font-size: 12px; color: var(--text-sub); margin-top: 4px; }

.chart-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 16px; }
.chart-wide { grid-column: 1 / -1; }
.chart { width: 100%; }

.conv-list { display: flex; flex-direction: column; gap: 18px; padding-top: 4px; }
.conv-top { display: flex; justify-content: space-between; font-size: 13px; color: var(--text-main); margin-bottom: 8px; }
.conv-top .strong { font-weight: 700; font-size: 16px; }
.conv-sub { font-size: 12px; color: var(--text-muted); margin-top: 6px; }

@media (max-width: 1100px) {
  .stat-grid { grid-template-columns: repeat(2, 1fr); }
  .chart-grid { grid-template-columns: 1fr; }
}
</style>