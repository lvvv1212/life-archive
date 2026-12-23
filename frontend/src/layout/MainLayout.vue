<template>
  <div class="shell" @keydown.esc="menu=false">
    <header class="mobile">
      <router-link to="/home"><Brand/></router-link>
      <button aria-label="打开导航" :aria-expanded="menu" @click="menu=!menu"><el-icon><Expand /></el-icon></button>
    </header>
    <div v-if="menu" class="shade" @click="menu=false"></div>
    <aside :class="{open:menu}">
      <router-link to="/home" class="logo" @click="menu=false"><Brand/></router-link>
      <router-link to="/upload" class="create btn-primary" @click="menu=false"><el-icon><Plus/></el-icon>记录新记忆</router-link>
      <nav>
        <template v-for="entry in entries" :key="entry.path">
          <h4 v-if="entry.heading">{{ entry.heading }}</h4>
          <router-link :to="entry.path" @click="menu=false"><el-icon><component :is="entry.icon"/></el-icon>{{ entry.name }}</router-link>
        </template>
      </nav>
      <div class="profile">
        <span>{{ username.slice(0,1).toUpperCase() }}</span>
        <b>{{ username }}</b>
        <button :aria-label="demo?'退出体验':'退出登录'" :title="demo?'退出体验':'退出登录'" @click="logout"><el-icon><SwitchButton/></el-icon></button>
      </div>
    </aside>
    <main>
      <div class="notice" v-if="demo">
        <span>示例档案 · 本地体验，刷新或退出后重置</span>
        <button @click="logout">退出体验</button>
      </div>
      <router-view v-slot="{Component}">
        <KeepAlive :include="['Assistant','Story']"><component :is="Component" :key="$route.path"/></KeepAlive>
      </router-view>
    </main>
  </div>
</template>

<script setup lang="ts">
import {ref} from 'vue'
import {useRouter} from 'vue-router'
import { Film, Postcard, Reading, House, Calendar, Collection, Plus, Clock, ChatDotRound, Notebook, DataAnalysis, SwitchButton, Expand } from '@element-plus/icons-vue'
import {getUser, removeToken, isDemo} from '@/utils/auth'
import Brand from '@/components/Brand.vue'

const entries=[
  {heading:'个人档案',path:'/home',name:'首页',icon:House},
  {path:'/memories',name:'记忆库',icon:Collection},
  {path:'/calendar',name:'记忆日历',icon:Calendar},
  {heading:'时光创作',path:'/cinema',name:'时光影院',icon:Film},
  {path:'/postcards',name:'时光明信片',icon:Postcard},
  {path:'/shelf',name:'个人书架',icon:Reading},
  {path:'/story',name:'回忆成书',icon:Notebook},
  {heading:'回顾与探索',path:'/timeline',name:'人生时间轴',icon:Clock},
  {path:'/stats',name:'数据分析',icon:DataAnalysis},
  {path:'/assistant',name:'记忆助手',icon:ChatDotRound},
]
const demo=isDemo()
const username=getUser()?.username || '用户'
const menu=ref(false)
const router=useRouter()
async function logout(){
  if(demo) (await import('@/api/demo')).resetDemo()
  removeToken()
  await router.replace('/login')
}
</script>

<style scoped>
.shell{--rail:232px;min-height:100svh;padding-left:var(--rail)}
aside{position:fixed;inset:0 auto 0 0;z-index:20;width:var(--rail);padding:36px 22px 22px;background:#fffdf8;border-right:1px solid var(--line);display:flex;flex-direction:column;overflow:auto}
.logo{align-self:center}
.create,nav a,.profile,.notice{display:flex;align-items:center;gap:12px}
.create{justify-content:center;margin:34px 0 4px;min-height:44px;font-size:15px}
nav h4{color:var(--text-muted);font-size:12px;font-weight:400;letter-spacing:.08em;margin:32px 14px 10px}
nav a{padding:13px 15px;margin:3px 0;border-radius:9px;color:#625a51}
nav a:hover{background:var(--bg-base)}
nav a.router-link-active{background:#faede3;color:var(--color-primary);font-weight:bold}
.el-icon{font-size:19px}
.profile{margin-top:auto;padding-top:30px}
.profile span{width:34px;height:34px;display:grid;place-items:center;background:#e8ebe1;color:#4c634b;border-radius:50%}
.profile b{flex:1;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
button{color:var(--text-secondary);background:none;border:none;display:grid;place-items:center;padding:6px}
button:hover{color:var(--color-primary)}
main{margin:auto;max-width:1260px;padding:32px clamp(24px,4.2vw,68px) 52px}
.notice{justify-content:space-between;border-bottom:1px solid var(--line);margin:-14px 0 24px;padding-bottom:10px;color:var(--text-secondary);font-size:12px}
.notice button{color:var(--color-primary);white-space:nowrap}
.mobile,.shade{display:none}
@media(max-width:900px){
  .shell{padding-left:0}
  aside{visibility:hidden;transform:translateX(-100%)}
  aside.open{visibility:visible;transform:none}
  .mobile{display:flex;align-items:center;justify-content:space-between;padding:14px 5vw;background:#fffdf8;border-bottom:1px solid var(--line)}
  .mobile button .el-icon{font-size:24px}
  .shade{display:block;position:fixed;inset:0;background:#2619096e;z-index:19}
  main{padding:24px 5vw}
}
@media(max-height:865px){aside{padding-block:18px}.create{margin-top:18px}nav h4{margin:16px 14px 6px}nav a{padding:9px 15px;margin:1px 0}.profile{padding-top:14px}}
@media print{
  .shell{padding:0}
  main{padding:0}
  aside,.mobile,.notice,.shade{display:none}
}
</style>
