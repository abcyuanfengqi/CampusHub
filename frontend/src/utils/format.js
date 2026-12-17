/**
 * 前端通用格式化/字典工具
 */

/** 图片地址补全：后端返回 /uploads/xxx，经 Vite 代理 /api 访问 */
export function imgUrl(path) {
  if (!path) return ''
  if (path.startsWith('http') || path.startsWith('data:') || path.startsWith('/api')) return path
  return `/api${path}`
}

/** 解析图片字段（后端存 JSON 数组字符串） */
export function parseImages(val) {
  if (!val) return []
  if (Array.isArray(val)) return val
  try {
    const arr = JSON.parse(val)
    return Array.isArray(arr) ? arr : []
  } catch (e) {
    return typeof val === 'string' && val.startsWith('/') ? [val] : []
  }
}

export function formatTime(v) {
  if (!v) return '—'
  return String(v).replace('T', ' ').slice(0, 16)
}

export function formatDate(v) {
  if (!v) return '—'
  return String(v).slice(0, 10)
}

/* ---------- 状态字典（全部中文化） ---------- */
export const ACTIVITY_STATUS = {
  DRAFT: { text: '草稿', type: 'info' },
  PUBLISHED: { text: '已发布', type: 'primary' },
  REGISTERING: { text: '报名中', type: 'success' },
  IN_PROGRESS: { text: '进行中', type: 'warning' },
  FINISHED: { text: '已结束', type: 'info' },
  CANCELLED: { text: '已取消', type: 'danger' }
}

export const CLUB_STATUS = {
  PENDING: { text: '待审批', type: 'warning' },
  APPROVED: { text: '已批准', type: 'success' },
  REJECTED: { text: '未通过', type: 'danger' },
  DISBANDED: { text: '已解散', type: 'info' }
}

export const MEMBER_STATUS = {
  PENDING: { text: '待审批', type: 'warning' },
  APPROVED: { text: '已通过', type: 'success' },
  REJECTED: { text: '已拒绝', type: 'danger' }
}

export const COMPETITION_STATUS = {
  RECRUITING: { text: '招募中', type: 'success' },
  IN_PROGRESS: { text: '进行中', type: 'warning' },
  FINISHED: { text: '已结束', type: 'info' }
}

export const TEAM_STATUS = {
  RECRUITING: { text: '招募中', type: 'success' },
  FULL: { text: '已满员', type: 'warning' },
  REGISTERED: { text: '已报名', type: 'primary' },
  FINISHED: { text: '已结束', type: 'info' }
}

export const SECONDHAND_STATUS = {
  ON_SALE: { text: '在售', type: 'success' },
  RESERVED: { text: '已预约', type: 'warning' },
  SOLD: { text: '已售出', type: 'info' },
  OFF_SHELF: { text: '已下架', type: 'danger' }
}

export const LOSTFOUND_STATUS = {
  PENDING: { text: '待处理', type: 'warning' },
  CLAIMED: { text: '已认领', type: 'primary' },
  RESOLVED: { text: '已结案', type: 'success' }
}

export const LEVEL_TEXT = { SCHOOL: '校级', PROVINCE: '省级', NATIONAL: '国家级' }

export const NOTIFY_TYPES = {
  ACTIVITY_REMIND: '活动提醒',
  CLUB_APPROVAL: '社团审批',
  CLUB_JOIN: '入社申请',
  TEAM: '组队通知',
  TRADE: '二手交易',
  SECONDHAND: '二手预约',
  LOST_FOUND: '失物招领',
  SYSTEM: '系统消息'
}

export function statusOf(map, s) {
  return map[s] || { text: s || '未知', type: 'info' }
}