import { defineStore } from 'pinia'
import { ref } from 'vue'
import { getUnread } from '../api/modules'

/**
 * 消息全局状态：顶栏未读角标与消息中心共享
 */
export const useNotifyStore = defineStore('notify', () => {
  const unread = ref(0)

  async function fetchUnread() {
    try {
      const res = await getUnread()
      unread.value = res.data?.count ?? 0
    } catch (e) {
      // 静默失败：角标不影响主流程
    }
  }

  function setUnread(n) {
    unread.value = n
  }

  return { unread, fetchUnread, setUnread }
})