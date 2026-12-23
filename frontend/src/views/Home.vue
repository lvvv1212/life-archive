<template>
  <div class="home">
    <header>
      <div><h1>{{ greeting }}，{{ username }}</h1><p>{{ today }} &nbsp; · &nbsp; 已收藏 {{ total }} 条记忆</p></div>
      <form @submit.prevent="router.push({path:'/memories',query:{q:query.trim()}})">
        <el-input v-model="query" placeholder="搜索标题、地点或心情" size="large" clearable>
          <template #prefix><button aria-label="搜索记忆"><el-icon><Search/></el-icon></button></template>
        </el-input>
      </form>
    </header>
    <el-skeleton v-if="busy" animated :rows="8"/>
    <div v-else-if="error" class="card-warm state">记忆未能加载。<el-button @click="load">重试</el-button></div>
    <template v-else>
      <section class="hero" :class="{paper:!photo}">
        <ArchiveMedia v-if="photo && current" :id="current.id" :src="photo" alt="" @error="broken=true"/>
        <svg v-if="!photo" class="hills" viewBox="0 0 1000 320" preserveAspectRatio="xMidYMid slice" aria-hidden="true"><rect width="1000" height="320" fill="#bca981"/><circle cx="740" cy="116" r="64" fill="#ffdf9e"/><path fill="#998c70" d="M0 150 Q300 0 600 165 T1000 70V320H0Z"/><path fill="#617263" d="M0 240 Q300 10 610 190 Q700 223 820 170 T1000 120V320H0Z"/><path fill="#284946" d="M0 90 Q140 50 520 225 T1000 145V320H0Z"/><path stroke="#493b29" stroke-width="2" fill="none" d="M602 90q10 -3 16 5q5 -10 14 -10M641 77q7 -3 12 3q5 -7 11 -8"/></svg>
        <div class="hero-top"><el-icon><Film/></el-icon> {{ current?'时光影院':'第一篇记忆' }} <small v-if="current">{{ String(index+1).padStart(2,'0') }}　/　{{ String(recent.length).padStart(2,'0') }}</small><CreateCard v-if="current" :item="current"/></div>
        <div>
          <p v-if="current">{{ date(current) }} {{ current.location ? ' · '+current.location : '' }}</p>
          <h2>{{ current?.title || '今天，想记住什么？' }}</h2>
          <p v-if="current && !photo" class="quote">{{ current.content || current.description }}</p>
          <div class="buttons">
            <button class="screening" v-if="current" @click="cinema?.open(index)"><el-icon><VideoPlay/></el-icon>播放回忆</button>
          <router-link :to="current?detail(current):'/upload'">{{ current?'打开记忆':'写下第一篇' }}<el-icon><Right/></el-icon></router-link>
          </div>
        </div>
        <div v-if="recent.length>1" class="controls">
          <button aria-label="上一条记忆" @click="move(-1)"><el-icon><ArrowLeft/></el-icon></button>
          <button aria-label="下一条记忆" @click="move(1)"><el-icon><ArrowRight/></el-icon></button>
        </div>
      </section>
      <Cinema ref="cinema" :items="recent"/>
      <div class="shortcuts">
        <router-link v-for="item in shortcuts" :key="item.path" :to="item.path" class="shortcut card-warm">
          <el-icon><component :is="item.icon"/></el-icon>
          <div><h3>{{ item.title }}</h3><p>{{ item.desc }}</p></div>
          <el-icon><ArrowRight/></el-icon>
        </router-link>
      </div>
      <template v-if="recent.length">
        <div class="section"><h2>最近收藏</h2><router-link to="/memories">查看全部 <el-icon><Right/></el-icon></router-link></div>
        <div class="recent">
          <router-link v-for="m in recent.slice(0,3)" :key="m.id" :to="detail(m)">
            <div class="thumb">
              <ArchiveMedia v-if="m.fileType==='image'" :id="m.id" :src="m.fileUrl" :alt="m.title"/>
              <el-icon v-else-if="m.fileType==='video'"><VideoPlay/></el-icon>
              <span v-else>{{m.content}}</span>
            </div>
            <h3>{{m.title}}</h3>
            <p>{{ date(m) }} {{ m.emotion?' · '+m.emotion:'' }}</p>
          </router-link>
        </div>
      </template>
    </template>
  </div>
</template>
<script setup lang="ts">
import {computed,onMounted,ref} from 'vue'
import {useRouter} from 'vue-router'
import Cinema from '@/components/Cinema.vue'
import {Search, Calendar, Film, Right, ArrowLeft, ArrowRight, EditPen, ChatDotRound, Notebook, VideoPlay} from '@element-plus/icons-vue'
import {getUser} from '@/utils/auth'
import {getMemoryListApi} from '@/api/memory'
import type {Memory} from '@/api/memory'
import CreateCard from '@/components/Postcard.vue'
import ArchiveMedia from '@/components/ArchiveMedia.vue'

const cinema=ref<InstanceType<typeof Cinema>>()
const router=useRouter()
const now=new Date()
const username=getUser()?.username
const today=now.toLocaleDateString('zh-CN',{year:'numeric',month:'long',day:'numeric',weekday:'long'})
const greeting=now.getHours()<6?'夜深了':now.getHours()<12?'上午好':now.getHours()<18?'下午好':'晚上好'
const query=ref('')
const shortcuts=[
  {path:'/upload?type=text',title:'写日记',desc:'写下今天的心情',icon:EditPen},
  {path:'/calendar',title:'记忆日历',desc:'翻看每个月',icon:Calendar},
  {path:'/assistant',title:'记忆助手',desc:'从往事中找答案',icon:ChatDotRound},
  {path:'/story',title:'回忆成书',desc:'把片段编成故事',icon:Notebook},
]
const recent=ref<Memory[]>([])
const total=ref(0)
const index=ref(0)
const busy=ref(true)
const error=ref(false)
const broken=ref(false)
const current=computed(()=>recent.value[index.value])
const photo=computed(()=>!broken.value && current.value?.fileType==='image'?current.value.fileUrl:'')
const date=(m:Memory)=>(m.eventTime || m.createdAt).slice(0,10).replaceAll('-', ' / ')
const detail=(m:Memory)=>({path:'/memories',query:{id:m.id}})
function move(n:number){ index.value=(index.value+n+recent.value.length)%recent.value.length; broken.value=false }
async function load(){
  busy.value=true
  error.value=false
  try{
    const {data}=await getMemoryListApi({page:1,size:12,withTotal:true})
    total.value=data.total
    recent.value=data.items
    index.value=Math.max(0,recent.value.findIndex(m=>m.fileType==='image'))
  }catch{ error.value=true }
  finally{ busy.value=false }
}
onMounted(load)
</script>
<style scoped>
header,.section,.shortcut,.hero-top,.hero a,.controls,.section a{display:flex;align-items:center;gap:10px}
header,.section{justify-content:space-between}
header{margin:4px 0 26px}
h1,h2{font:700 29px/1.4 var(--font-display);overflow-wrap:anywhere}
p{color:var(--text-secondary);font-size:13px;margin-top:6px}
form{width:260px;flex-shrink:0}
button{border:0;background:transparent;color:inherit;display:grid;place-items:center;font-size:18px}
.state{padding:60px;text-align:center}
.hero{min-height:clamp(284px,24vw,360px);isolation:isolate;position:relative;display:flex;flex-direction:column;justify-content:space-between;color:white;border-radius:18px;padding:clamp(24px,3vw,42px);overflow:hidden;background:#413e33}
.hero :deep(img),.hero:before{z-index:-2;position:absolute;inset:0;width:100%;height:100%;object-fit:cover;object-position:50% 56%}
.hero:before{content:"";z-index:-1;background:linear-gradient(180deg,#150f0745,transparent 38%),linear-gradient(85deg,#130e07af,transparent 75%),linear-gradient(0deg,#16141170,transparent 65%)}
.hills{position:absolute;inset:0;width:100%;height:100%;z-index:-2}.paper{background:repeating-linear-gradient(#364b44,#364b44 31px,#ffffff15 32px),#364b44}
.paper:before{background:linear-gradient(115deg,#213c3b,#6c5e381c)}
.hero-top{font-size:14px;letter-spacing:.14em;margin-bottom:32px}
.hero-top .el-icon{font-size:21px}
.hero p{color:#fff;letter-spacing:.08em}
.hero h2{margin:8px 0 18px;font-size:clamp(24px,2.5vw,38px);max-width:92%}
.quote,.hero h2,.thumb span{display:-webkit-box;-webkit-box-orient:vertical;-webkit-line-clamp:2;overflow:hidden;overflow-wrap:anywhere}
.quote{max-width:560px;line-height:1.8;margin-bottom:14px}
.hero a{background:#fffdf8;color:#332f26;width:fit-content;padding:11px 18px;border-radius:8px}
.controls{position:absolute;bottom:28px;right:28px}
.controls button{width:36px;height:36px;border:1px solid #ffffffa6;background:#0002;border-radius:50%}
.controls button:hover{background:#0007}
.shortcuts,.recent{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:18px}
.shortcuts{margin:20px 0 34px}
.shortcut{padding:18px 16px;gap:14px}
.shortcut .el-icon:first-child{font-size:22px;width:42px;height:42px;background:#f9e8d9;color:#a9502c;border-radius:12px}
.shortcut:nth-child(2) .el-icon:first-child{background:#e5ece4;color:#466352}
.shortcut:nth-child(3) .el-icon:first-child{background:#f6edcf;color:#906327}
.shortcut .el-icon:last-child{margin-left:auto;color:var(--text-muted)}
h3{font-size:16px;white-space:nowrap;text-overflow:ellipsis;overflow:hidden}
.section{margin-bottom:16px}
.section h2{font-size:23px}
.section a{color:var(--text-secondary);gap:5px}
.thumb{display:grid;place-items:center;aspect-ratio:1.7;border-radius:12px;overflow:hidden;background:#f2ecdf;font:16px/1.8 var(--font-display);margin-bottom:12px}
.thumb :deep(img){width:100%;height:100%;object-fit:cover;object-position:50% 56%;min-height:0;transition:transform .4s}
.thumb span{margin:0 20px;-webkit-line-clamp:3}
.recent a:hover :deep(img){transform:scale(1.04)}
@media(max-width:1130px){
  .shortcut .el-icon:last-child{display:none}
  .shortcut{padding:12px;gap:8px}
}
@media(max-width:710px){
  header{display:block;margin-bottom:18px}
  form{width:100%;margin-top:16px}
  h1{font-size:25px}
  .shortcuts{gap:8px;margin:14px 0 24px}
  .shortcut{flex-direction:column;padding:14px 0}
  .shortcut p{display:none}
  .shortcut h3{font-size:14px}
  .recent{grid-template-columns:1fr}
  .controls{right:18px;bottom:24px}
}
.hero-top .make{background:#160e0666;margin-left:0;border-color:#fffc}.hero-top small{font:13px Georgia;letter-spacing:.1em;margin-left:auto}
.buttons,.screening{display:flex;align-items:center;gap:10px}
.screening{background:#fffaf2;color:#30251b;font-size:15px;font-weight:600;padding:11px 18px;border-radius:9px}
.screening .el-icon{font-size:21px}
.screening:hover{background:#ffe3bc}
.buttons .screening+a{background:transparent;color:white}
.shortcuts{grid-template-columns:repeat(4,minmax(0,1fr));gap:12px}
.shortcut{gap:10px;padding:16px 12px}
.shortcut .el-icon:last-child{display:none}
@media(max-width:1080px){.shortcut p{display:none}.shortcut{flex-direction:column}.shortcut h3{font-size:14px}}
@media(max-width:710px){.hero-top small{display:none}.hero-top .make{margin-left:auto;font-size:12px;padding:7px 9px}.hero-top{gap:6px;letter-spacing:.04em}.shortcuts{gap:6px}.shortcut{padding:12px 0}.shortcut h3{font-size:12px}.controls{top:64px;bottom:auto}.buttons{gap:4px}.screening,.buttons a{padding:10px}.hero{min-height:320px}}
</style>
