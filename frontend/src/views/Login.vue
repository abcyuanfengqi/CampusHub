<template>
  <div class="auth-page">
    <!-- 左侧品牌视觉区 -->
    <div class="brand-side">
      <div class="brand-logo">
        <span class="brand-badge"><el-icon :size="22"><School /></el-icon></span>
        <span class="brand-name">CampusHub</span>
      </div>
      <h1 class="brand-title">校园服务中心</h1>
      <p class="brand-slogan">一站式聚合社团 · 竞赛 · 活动 · 二手 · 失物 · 通知<br />让校园信息不再分散在四个角落</p>
      <div class="feature-list">
        <div class="feature-item" v-for="f in features" :key="f.title">
          <span class="feature-icon"><el-icon :size="18"><component :is="f.icon" /></el-icon></span>
          <div>
            <div class="feature-title">{{ f.title }}</div>
            <div class="feature-desc">{{ f.desc }}</div>
          </div>
        </div>
      </div>
      <div class="brand-foot">长春理工大学 · 软件体系架构课程大作业</div>
    </div>

    <!-- 右侧登录卡片 -->
    <div class="form-side">
      <div class="form-card">
        <h2 class="form-title">欢迎回来</h2>
        <p class="form-sub">登录后继续使用校园服务中心</p>

        <el-form ref="loginFormRef" :model="loginForm" :rules="loginRules" label-width="0" size="large">
          <el-form-item prop="username">
            <el-input v-model="loginForm.username" placeholder="用户名" :prefix-icon="User" clearable />
          </el-form-item>
          <el-form-item prop="password">
            <el-input v-model="loginForm.password" type="password" placeholder="密码" :prefix-icon="Lock" show-password @keyup.enter="handleLogin" />
          </el-form-item>
          <el-button type="primary" size="large" :loading="loading" class="submit-btn" @click="handleLogin">登 录</el-button>
        </el-form>

        <div class="form-foot">
          <span class="muted">还没有账号？</span>
          <el-link type="primary" :underline="false" @click="router.push('/register')">立即注册</el-link>
        </div>

        <!-- 演示账号一键填充：答辩切换角色体验 -->
        <div class="demo-box">
          <div class="demo-title">演示账号 · 点击一键填充</div>
          <div class="demo-list">
            <button v-for="a in demoAccounts" :key="a.username" type="button" class="demo-item" @click="fillDemo(a)">
              <span class="demo-role">{{ a.label }}</span>
              <span class="demo-cred">{{ a.username }} / {{ a.password }}</span>
              <span class="demo-desc">{{ a.desc }}</span>
            </button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock } from '@element-plus/icons-vue'
import { login } from '../api/user'
import { useUserStore } from '../stores/user'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const loginFormRef = ref(null)
const loading = ref(false)
const loginForm = reactive({ username: '', password: '' })

const loginRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

const features = [
  { icon: 'OfficeBuilding', title: '社团招新', desc: '申请 → 社长审批 → 入社，全流程闭环' },
  { icon: 'Calendar', title: '活动报名', desc: 'Redis 原子计数防超卖，动态签到码核销' },
  { icon: 'Trophy', title: '竞赛组队', desc: '建队、满员控制、队员管理' },
  { icon: 'ShoppingCart', title: '二手与失物', desc: '发布、预约、认领、消息实时触达' }
]

const demoAccounts = [
  { label: '管理员', username: 'admin', password: '123456', desc: '审批 / 看板 / 管理后台' },
  { label: '社长', username: 'leader1', password: '123456', desc: '社团管理 / 入社审批' },
  { label: '学生', username: 'student1', password: '123456', desc: '报名 / 二手 / 失物' }
]

const fillDemo = (a) => {
  loginForm.username = a.username
  loginForm.password = a.password
  ElMessage.success(`已填入${a.label}演示账号，点击登录即可`)
}

const handleLogin = () => {
  loginFormRef.value.validate(async valid => {
    if (!valid) return
    loading.value = true
    try {
      const res = await login({ username: loginForm.username, password: loginForm.password })
      userStore.setLogin(res.data)
      ElMessage.success('登录成功')
      router.push(route.query.redirect || '/dashboard')
    } finally {
      loading.value = false
    }
  })
}
</script>

<style scoped>
.auth-page { display: flex; min-height: 100vh; background: #fff; }

/* 左侧品牌区：克制的学院靛蓝底 + 细网格纹理 */
.brand-side {
  flex: 1.1;
  background-color: #1e3a8a;
  background-image: linear-gradient(rgba(255, 255, 255, 0.05) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.05) 1px, transparent 1px);
  background-size: 36px 36px;
  color: #fff;
  padding: 56px 60px;
  display: flex;
  flex-direction: column;
  justify-content: center;
}
.brand-logo { display: flex; align-items: center; gap: 10px; margin-bottom: 42px; }
.brand-badge {
  width: 40px; height: 40px; border-radius: 10px; background: rgba(255, 255, 255, 0.14);
  display: flex; align-items: center; justify-content: center;
}
.brand-name { font-size: 20px; font-weight: 700; letter-spacing: 0.5px; }
.brand-title { font-size: 36px; font-weight: 700; margin: 0 0 14px; letter-spacing: 1px; }
.brand-slogan { font-size: 15px; line-height: 1.8; color: rgba(255, 255, 255, 0.78); margin: 0 0 40px; }
.feature-list { display: grid; grid-template-columns: repeat(2, 1fr); gap: 14px; max-width: 520px; }
.feature-item {
  display: flex; gap: 12px; align-items: flex-start;
  background: rgba(255, 255, 255, 0.08);
  border: 1px solid rgba(255, 255, 255, 0.12);
  border-radius: 10px; padding: 14px 16px;
}
.feature-icon { flex-shrink: 0; margin-top: 2px; color: #93c5fd; }
.feature-title { font-size: 14px; font-weight: 600; }
.feature-desc { font-size: 12px; color: rgba(255, 255, 255, 0.68); margin-top: 4px; line-height: 1.5; }
.brand-foot { margin-top: 48px; font-size: 12px; color: rgba(255, 255, 255, 0.45); }

/* 右侧表单区 */
.form-side {
  flex: 1;
  display: flex; align-items: center; justify-content: center;
  padding: 40px 24px;
  background: var(--bg-page);
}
.form-card {
  width: 100%; max-width: 400px;
  background: #fff; border: 1px solid var(--border); border-radius: 14px;
  padding: 34px 32px 26px;
}
.form-title { font-size: 22px; font-weight: 700; margin: 0 0 6px; color: var(--text-main); }
.form-sub { font-size: 13px; color: var(--text-sub); margin: 0 0 24px; }
.submit-btn { width: 100%; margin-top: 4px; }
.form-foot { margin-top: 16px; display: flex; justify-content: center; gap: 6px; font-size: 13px; }

.demo-box { margin-top: 24px; padding-top: 18px; border-top: 1px solid var(--border); }
.demo-title { font-size: 12px; color: var(--text-muted); margin-bottom: 10px; }
.demo-list { display: flex; flex-direction: column; gap: 8px; }
.demo-item {
  display: flex; align-items: center; gap: 8px;
  width: 100%; text-align: left; cursor: pointer;
  background: var(--bg-page); border: 1px solid var(--border); border-radius: 8px;
  padding: 8px 12px; font-size: 12px; color: var(--text-sub);
  transition: border-color 0.15s ease;
  font-family: inherit;
}
.demo-item:hover { border-color: var(--brand); }
.demo-role { color: var(--brand); font-weight: 600; width: 44px; flex-shrink: 0; }
.demo-cred { font-family: Consolas, monospace; color: var(--text-main); }
.demo-desc { margin-left: auto; color: var(--text-muted); }

@media (max-width: 900px) {
  .brand-side { display: none; }
}
</style>