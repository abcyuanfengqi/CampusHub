<template>
  <div class="img-upload">
    <div class="img-list">
      <div v-for="(u, i) in urls" :key="i" class="img-item">
        <img :src="imgUrl(u)" alt="" />
        <span class="img-rm" @click="remove(i)"><el-icon><Close /></el-icon></span>
      </div>
      <div v-if="urls.length < limit" class="img-add" @click="pick">
        <el-icon :size="20"><Plus /></el-icon>
        <span>{{ uploading ? '上传中…' : '上传图片' }}</span>
      </div>
    </div>
    <input ref="inputRef" type="file" accept="image/jpeg,image/png,image/webp,image/gif" multiple hidden @change="onFile" />
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { uploadFile } from '../api/modules'
import { imgUrl, parseImages } from '../utils/format'

const props = defineProps({
  modelValue: { type: String, default: '' },
  limit: { type: Number, default: 1 },
  multiple: { type: Boolean, default: false }
})
const emit = defineEmits(['update:modelValue'])

const inputRef = ref(null)
const uploading = ref(false)

const urls = computed(() => parseImages(props.modelValue))

const pick = () => {
  if (!uploading.value) inputRef.value?.click()
}

const onFile = async (e) => {
  const files = Array.from(e.target.files || [])
  e.target.value = ''
  if (!files.length) return
  uploading.value = true
  try {
    const next = [...urls.value]
    for (const f of files) {
      if (next.length >= props.limit) break
      if (f.size > 20 * 1024 * 1024) {
        ElMessage.warning('单张图片不能超过 20MB')
        continue
      }
      const res = await uploadFile(f)
      const url = res.data?.filePath
      if (url) next.push(url)
    }
    emitValue(next)
  } finally {
    uploading.value = false
  }
}

const remove = (i) => {
  const next = [...urls.value]
  next.splice(i, 1)
  emitValue(next)
}

const emitValue = (list) => {
  if (props.multiple) {
    emit('update:modelValue', JSON.stringify(list))
  } else {
    emit('update:modelValue', list[0] || '')
  }
}
</script>

<style scoped>
.img-list { display: flex; flex-wrap: wrap; gap: 10px; }
.img-item, .img-add {
  width: 88px; height: 88px; border-radius: 8px; overflow: hidden; position: relative; border: 1px solid var(--border);
}
.img-item img { width: 100%; height: 100%; object-fit: cover; display: block; }
.img-rm {
  position: absolute; top: 4px; right: 4px; width: 20px; height: 20px; border-radius: 50%;
  background: rgba(15, 23, 42, 0.6); color: #fff; display: flex; align-items: center; justify-content: center; cursor: pointer; font-size: 12px;
}
.img-add {
  display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 4px;
  color: var(--text-sub); font-size: 12px; cursor: pointer; background: var(--bg-page); border-style: dashed;
}
.img-add:hover { border-color: var(--brand); color: var(--brand); }
</style>