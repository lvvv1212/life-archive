<template>
  <main class="auth">
    <section class="cover" :class="{ dark: slide !== 0 }" aria-label="样例相册">
      <img class="photo" :src="album[scenes[slide]!.photo]" alt="" />
      <Brand />
      <div class="motto">
        <h1>把日子，<br>慢慢写成故事。</h1>
        <p>收好照片和日记，让 AI 帮你找回那一天。</p>
      </div>
      <footer>
        <div class="caption">
          <small>NO. 0{{ slide+1 }} &nbsp; / &nbsp; 03</small>
          <span>{{ scenes[slide]!.name }}</span>
        </div>
        <div class="controls">
          <button aria-label="上一张" @click="slide=(slide+2)%3"><el-icon><ArrowLeft /></el-icon></button>
          <button aria-label="下一张" @click="slide=(slide+1)%3"><el-icon><ArrowRight /></el-icon></button>
        </div>
      </footer>
    </section>

    <section class="right">
      <div v-if="offline" class="panel">
        <h2>小满的人生档案<span>。</span></h2>
        <p>大学三年，十段记忆。沿着时间轴翻一翻，或问问小满上一次去了哪里。</p>
        <el-button class="btn-primary enter" @click="preview">打开示例档案 <el-icon><Right/></el-icon></el-button>
        <p class="offline-note">离线体验 · 问答使用关键词检索，故事由模板整理。新增内容仅保留至本次体验结束。</p>
      </div>
      <div v-else class="panel">
        <h2>{{ register ? '创建账号' : '欢迎回来' }}<span>。</span></h2>
        <p>{{ register ? '开启你的第一本人生档案' : '登录 LifeArchive，继续记录你的生活' }}</p>
        <el-form ref="formRef" :model="form" :rules="rules" label-position="top" size="large"
          hide-required-asterisk @submit.prevent="submit">
          <el-form-item prop="username" label="用户名">
            <el-input v-model.trim="form.username" :placeholder="register?'3 至 20 个字符':'请输入用户名'" :prefix-icon="User" autocomplete="username" />
          </el-form-item>
          <el-form-item v-if="register" prop="email" label="邮箱（选填）">
            <el-input v-model.trim="form.email" placeholder="请输入邮箱" :prefix-icon="Message" autocomplete="email" />
          </el-form-item>
          <el-form-item prop="password" label="密码">
            <el-input v-model="form.password" type="password" :placeholder="register?'至少 6 个字符':'请输入密码'" :prefix-icon="Lock" show-password :autocomplete="register?'new-password':'current-password'" />
          </el-form-item>
          <el-form-item v-if="register" prop="confirmPassword" label="确认密码">
            <el-input v-model="form.confirmPassword" type="password" placeholder="再次输入密码" :prefix-icon="Lock" show-password autocomplete="new-password" />
          </el-form-item>
          <el-button class="btn-primary enter" native-type="submit" :loading="loading">
            {{ register ? '创建账号' : '登录' }} <el-icon><Right /></el-icon>
          </el-button>
        </el-form>
        <p class="switch">{{ register ? '已有账号？' : '还没有账号？' }}
          <router-link :to="register?'/login':'/register'">{{ register?'返回登录':'立即注册' }}</router-link>
        </p>
        <template v-if="!register">
          <div class="or">或</div>
          <button class="demo" :disabled="loading" @click="preview"><el-icon><Film /></el-icon> 免注册体验示例档案</button>
        </template>
      </div>
    </section>
  </main>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, type FormInstance } from 'element-plus'
import { User, Lock, Message, ArrowLeft, ArrowRight, Right, Film } from '@element-plus/icons-vue'
import { loginApi, registerApi } from '@/api/user'
import { setToken, setUser, startDemo } from '@/utils/auth'
import Brand from '@/components/Brand.vue'
import {album,offline} from '@/utils/album'

const { register = false } = defineProps<{register?: boolean}>()
const scenes = [
  {photo:'coast', name:'骑过盛夏的海岸线'},
  {photo:'campus', name:'图书馆前的银杏又黄了'},
  {photo:'lake', name:'在湖边等一场日落'},
]
const slide = ref(0)
const router = useRouter()
const formRef = ref<FormInstance>()
const loading = ref(false)
const form = reactive({ username: '', email: '', password: '', confirmPassword: '' })
const rules = {
  username: [{ required:true, message:'请输入用户名' }, ...(register?[{min:3,max:20,message:'用户名需 3 至 20 个字符'}]:[])],
  email: [{ type:'email' as const, message:'请输入正确的邮箱格式' }],
  password: [{ required:true, min:register?6:1, message:register?'密码至少 6 个字符':'请输入密码' }],
  confirmPassword: [{validator: (_:unknown, value:string, done:(err?:Error)=>void) =>
    done(value && value === form.password ? undefined : new Error('请确认两次输入的密码一致'))}],
}
function preview(){
  startDemo()
  router.push('/home')
}
async function submit(){
  if (loading.value || !await formRef.value?.validate().catch(()=>false)) return
  loading.value = true
  const {username,password,email} = form
  try {
    if(register){
      await registerApi({ username, password, email:email || undefined })
      ElMessage.success('注册成功，请登录')
      await router.replace('/login')
    } else {
      const {data} = await loginApi({ username, password })
      setToken(data.token)
      setUser({userId:data.userId,username})
      await router.replace('/home')
    }
  } catch { /* 请求层展示错误 */ }
  finally {loading.value=false}
}
</script>

<style scoped>
.auth{min-height:100svh;display:grid;grid-template-columns:54fr 46fr;background:#fffdf8}
.cover{position:relative;isolation:isolate;overflow:hidden;padding:clamp(30px,4vw,72px);display:flex;flex-direction:column;color:#21332e}
.photo,.cover:after{position:absolute;inset:0;width:100%;height:100%;object-fit:cover;object-position:67% 52%;z-index:-2}
.cover:after{content:"";z-index:-1;background:linear-gradient(to top,#120e078f,transparent 22%,transparent 58%,#fff9e72b)}
.dark:after{background:linear-gradient(165deg,#110e09bd,transparent 72%),linear-gradient(to top,#130e09ac,transparent 30%)}
.dark,.dark :deep(.brand){color:white}
.motto{position:absolute;top:16%;left:10%;max-width:90%}
h1{font:600 clamp(34px,3.6vw,72px)/1.32 var(--font-display);letter-spacing:.05em}
.motto p{font-size:clamp(14px,1.04vw,19px);margin-top:18px;letter-spacing:.055em}
footer,.controls,.controls button,.demo,.or{display:flex;align-items:center}
footer{margin-top:auto;justify-content:space-between;color:white}
.caption{display:grid;gap:9px;letter-spacing:.12em;font-size:16px}
small{font:12px/1.2 monospace;letter-spacing:.12em}
.controls{gap:12px}
.controls button{width:40px;height:40px;border-radius:50%;background:#0001;color:white;border:1px solid #fffc;justify-content:center}
.controls button:hover{background:#fff3}
.right{display:grid;place-items:center;padding:44px 32px}
.panel{width:min(100%,390px)}
h2{font:700 35px/1.4 var(--font-display);letter-spacing:.04em}
h2 span,.switch a{color:var(--color-primary)}
.panel p{color:var(--text-secondary);margin:8px 0 34px}
.panel .offline-note{line-height:1.8;font-size:13px;margin-top:24px}
.panel .switch{margin:22px 0 0;text-align:center}
.switch a{font-weight:600}
:deep(.el-form-item){margin-bottom:23px}
:deep(.el-form-item__label){font-weight:500;color:var(--text-primary)}
:deep(.el-input__wrapper){min-height:48px;border-radius:9px;background:#fffefa;padding:0 16px}
:deep(.el-input__prefix){font-size:18px}
.enter,.demo{width:100%;height:48px;font-size:15px;gap:9px}
.enter{margin-top:4px}
.enter .el-icon{margin-left:10px;font-size:18px}
.or{gap:16px;color:var(--text-muted);font-size:12px;margin:26px 0}
.or:before,.or:after{content:"";flex:1;height:1px;background:var(--line)}
.demo{justify-content:center;border:1px solid #d8d2c7;border-radius:9px;background:transparent;color:var(--text-primary)}
.demo .el-icon{font-size:19px}
.demo:hover{background:var(--bg-warm)}
@media(min-width:801px) and (min-aspect-ratio: 17/10){
  h1{font-size:5.3vh}.motto p{margin-top:10px}.cover .photo{object-position:67% 40%}
}
@media(max-width:800px){
  .auth{display:block}
  .cover{height:clamp(185px,30svh,270px);padding:20px 6vw}
  .photo{object-position:60% 53%}
  .cover:after{background:linear-gradient(165deg,#fff6dd85,transparent 62%),linear-gradient(to top,#100b07a6,transparent 42%)}
  .dark:after{background:#160e0855}
  .motto{display:none}
  .caption{font-size:13px;gap:5px}
  .right{padding:30px 7vw}
  h2{font-size:28px}
  .panel p{margin-bottom:22px}
  .or{margin:18px 0}
}
</style>
