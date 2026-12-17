<template>
  <div class="not-found">
    <div class="code num">404</div>
    <div class="title">页面不存在</div>
    <div class="muted">你访问的页面可能已被移动或删除。</div>
    <el-button type="primary" style="margin-top: 20px" @click="$router.push('/dashboard')">返回首页</el-button>
  </div>
</template>

<script setup>
</script>

<style scoped>
.not-found {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  background: var(--bg-page);
}
.code { font-size: 88px; font-weight: 800; color: var(--brand); line-height: 1; letter-spacing: 4px; }
.title { font-size: 20px; font-weight: 700; margin-top: 12px; }
</style>