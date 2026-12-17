<template>
  <div class="auth-page">
    <div class="brand-side">
      <div class="brand-logo">
        <span class="brand-badge"><el-icon :size="22"><School /></el-icon></span>
        <span class="brand-name">CampusHub</span>
      </div>
      <h1 class="brand-title">加入校园服务中心</h1>
      <p class="brand-slogan">注册一个账号，即可参加社团、报名活动、参与竞赛组队、发布二手与失物信息。</p>
      <ul class="brand-points">
        <li><el-icon><CircleCheck /></el-icon> 学生账号注册即用，无需审核</li>
        <li><el-icon><CircleCheck /></el-icon> 账号密码使用 BCrypt 加盐存储</li>
        <li><el-icon><CircleCheck /></el-icon> 登录态基于 JWT，2 小时自动过期</li>
      </ul>
      <div class="brand-foot">长春理工大学 · 软件体系架构课程大作业</div>
    </div>

    <div class="form-side">
      <div class="form-card">
        <h2 class="form-title">注册账号</h2>
        <p class="form-sub">带 * 为必填项，邮箱和手机号选填</p>

        <el-form ref="registerFormRef" :model="registerForm" :rules="registerRules" label-width="0">
          <el-form-item prop="username">
            <el-input v-model="registerForm.username" placeholder="用户名（学号，3~20 位字母数字）" :prefix-icon="User" />
          </el-form-item>
          <el-form-item prop="nickname">
            <el-input v-model="registerForm.nickname" placeholder="昵称" :prefix-icon="Postcard" />
          </el-form-item>
          <el-form-item prop="email">
            <el-input v-model="registerForm.email" placeholder="邮箱（选填）" :prefix-icon="Message" />
          </el-form-item>
          <el-form-item prop="phone">
            <el-input v-model="registerForm.phone" placeholder="手机号（选填）" :prefix-icon="Iphone" />
          </el-form-item>
          <el-form-item prop="password">
            <el-input v-model="registerForm.password" type="password" placeholder="密码（至少 6 位）" :prefix-icon="Lock" show-password />
          </el-form-item>
          <el-form-item prop="confirmPassword">
            <el-input v-model="registerForm.confirmPassword" type="password" placeholder="确认密码" :prefix-icon="Lock" show-password @keyup.enter="handleRegister" />
          </el-form-item>
          <el-button type="primary" size="large" :loading="loading" class="submit-btn" @click="handleRegister">注 册</el-button>
        </el-form>

        <div class="form-foot">
          <span class="muted">已有账号？</span>
          <el-link type="primary" :underline="false" @click="router.push('/login')">返回登录</el-link>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock, Message, Iphone, Postcard } from '@element-plus/icons-vue'
import { register } from '../api/user'
import { useUserStore } from '../stores/user'

const router = useRouter()
const userStore = useUserStore()

const registerFormRef = ref(null)
const loading = ref(false)
const registerForm = reactive({
  username: '',
  nickname: '',
  email: '',
  phone: '',
  password: '',
  confirmPassword: ''
})

const validateConfirm = (rule, value, callback) => {
  if (value !== registerForm.password) {
    callback(new Error('两次输入的密码不一致'))
  } else {
    callback()
  }
}

const registerRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { pattern: /^[A-Za-z0-9_]{3,20}$/, message: '3~20 位字母、数字或下划线', trigger: 'blur' }
  ],
  nickname: [{ required: true, message: '请输入昵称', trigger: 'blur' }],
  email: [{ type: 'email', message: '请输入正确的邮箱', trigger: 'blur' }],
  phone: [{ pattern: /^1[3-9]\d{9}$/, message: '请输入正确的手机号', trigger: 'blur' }],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 32, message: '密码长度 6~32 位', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    { validator: validateConfirm, trigger: 'blur' }
  ]
}

const handleRegister = () => {
  registerFormRef.value.validate(async valid => {
    if (!valid) return
    loading.value = true
    try {
      const { confirmPassword, ...registerData } = registerForm
      const res = await register(registerData)
      // 注册成功即登录：统一写入 Pinia + localStorage（修复此前漏存 username/role 的问题）
      userStore.setLogin(res.data)
      ElMessage.success('注册成功！')
      router.push('/dashboard')
    } finally {
      loading.value = false
    }
  })
}
</script>

<style scoped>
.auth-page { display: flex; min-height: 100vh; background: #fff; }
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
.brand-name { font-size: 20px; font-weight: 700; }
.brand-title { font-size: 34px; font-weight: 700; margin: 0 0 14px; }
.brand-slogan { font-size: 15px; line-height: 1.8; color: rgba(255, 255, 255, 0.78); margin: 0 0 30px; max-width: 460px; }
.brand-points { list-style: none; padding: 0; margin: 0; display: flex; flex-direction: column; gap: 14px; font-size: 14px; color: rgba(255, 255, 255, 0.85); }
.brand-points li { display: flex; align-items: center; gap: 8px; }
.brand-foot { margin-top: 48px; font-size: 12px; color: rgba(255, 255, 255, 0.45); }

.form-side {
  flex: 1;
  display: flex; align-items: center; justify-content: center;
  padding: 32px 24px;
  background: var(--bg-page);
  overflow-y: auto;
}
.form-card {
  width: 100%; max-width: 400px;
  background: #fff; border: 1px solid var(--border); border-radius: 14px;
  padding: 30px 32px 22px;
}
.form-title { font-size: 22px; font-weight: 700; margin: 0 0 6px; color: var(--text-main); }
.form-sub { font-size: 13px; color: var(--text-sub); margin: 0 0 20px; }
.submit-btn { width: 100%; margin-top: 4px; }
.form-foot { margin-top: 16px; display: flex; justify-content: center; gap: 6px; font-size: 13px; }

@media (max-width: 900px) {
  .brand-side { display: none; }
}
</style>