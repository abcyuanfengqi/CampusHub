<template>
  <div class="cover" :style="{ height: height + 'px', background: bg }">
    <img v-if="src && !failed" :src="imgUrl(src)" :alt="alt" @error="failed = true" />
    <el-icon v-else><component :is="icon" /></el-icon>
  </div>
</template>

<script setup>
import { ref, watch } from 'vue'
import { imgUrl } from '../utils/format'

const props = defineProps({
  src: { type: String, default: '' },
  icon: { type: String, default: 'Picture' },
  height: { type: Number, default: 150 },
  bg: { type: String, default: 'var(--info-soft)' },
  alt: { type: String, default: '' }
})

const failed = ref(false)
watch(() => props.src, () => { failed.value = false })
</script>

<style scoped>
.cover { width: 100%; }
.cover img { width: 100%; height: 100%; object-fit: cover; display: block; }
</style>