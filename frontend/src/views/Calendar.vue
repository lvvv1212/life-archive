<template>
  <div class="calendar">
    <header>
      <div><h1>记忆日历</h1><p>{{ month ? '点选日期，翻看或补写当天的故事' : '这一年，在 '+days+' 天里留下了 '+events.length+' 条记忆' }}</p></div>
      <div class="pager">
        <button v-if="month" @click="month=0">全年</button>
        <button aria-label="上一页" @click="move(-1)">‹</button>
        <b>{{year}}{{month?' / '+pad(month):''}}</b>
        <button aria-label="下一页" @click="move(1)">›</button>
        <button @click="today">今天</button>
      </div>
    </header>
    <el-skeleton v-if="loading" animated :rows="9"/>
    <el-empty v-else-if="failed" description="日历加载失败"><el-button @click="load">重试</el-button></el-empty>
    <div v-else-if="!month" class="year">
      <button v-for="tile in months" :key="tile.n" :class="{photo:tile.photo}" @click="open(tile.n)">
        <ArchiveMedia v-if="tile.photo" :id="tile.photo.memoryId" :src="tile.photo.image" :alt="tile.photo.title"/>
        <svg v-else viewBox="0 0 300 180" preserveAspectRatio="xMidYMid slice" :style="{color:colors[tile.n%4]}" aria-hidden="true">
          <rect width="300" height="180" fill="currentColor" opacity=".1"/>
          <circle :cx="198+16*Math.sin(tile.n)" :cy="59+9*Math.cos(tile.n)" r="21" fill="#e59959"/>
          <path v-for="i in 3" :key="i" :d="'M0 '+(90+i*21)+' Q90 '+(43+i*26+50*Math.sin(tile.n+i))+' 165 '+(90+i*24)+' T340 '+(56+i*25)+' V200H0Z'" fill="currentColor" :opacity=".12*i"/>
        </svg>
        <div class="top"><strong>{{pad(tile.n)}}</strong><small>{{tile.count?tile.count+' 条':'＋'}}</small></div>
        <span>{{tile.title || seasons[tile.n-1]}}</span>
      </button>
    </div>
    <div v-else class="spread">
      <section class="grid card-warm">
        <small v-for="name in '一二三四五六日'" :key="name">{{name}}</small>
        <i v-for="i in offset" :key="'pad'+i"/>
        <button v-for="d in dates" :key="d.n" :class="{selected:d.n===day,photo:d.photo,marked:d.count}" @click="day=d.n" :aria-label="d.n+'日，'+d.count+'条记忆'">
          <ArchiveMedia v-if="d.photo" :id="d.photo.memoryId" :src="d.photo.image" alt=""/>
          <span>{{d.n}}</span>
        </button>
      </section>
      <aside class="card-warm">
        <h2>{{month}} 月 {{day}} 日</h2>
        <router-link v-for="e in selected" :key="e.memoryId" :to="{path:'/memories',query:{id:e.memoryId}}">
          <ArchiveMedia v-if="e.image" :id="e.memoryId" :src="e.image" :alt="e.title"/>
          <small>{{[e.location,e.emotion].filter(Boolean).join(' · ')}}</small>
          <h3>{{e.title}} ↗</h3><p>{{e.description}}</p>
        </router-link>
        <p v-if="!selected.length">这一天还没有记录。</p>
        <router-link class="write" :to="{path:'/upload',query:{type:'text',day:key}}">＋ 写这一天</router-link>
      </aside>
    </div>
  </div>
</template>
<script setup lang="ts">
import {computed,onMounted,ref} from 'vue'
import ArchiveMedia from '@/components/ArchiveMedia.vue'
import {getTimelineApi} from '@/api/timeline'
type Entry={memoryId:number,time:string,title:string,image?:string,description?:string,location?:string,emotion?:string}
const colors=['#658271','#617a8a','#b98068','#86864a']
const seasons='小寒 立春 惊蛰 清明 立夏 芒种 小暑 立秋 白露 寒露 立冬 大雪'.split(' ')
const pad=(n:number)=>String(n).padStart(2,'0')
const now=new Date(),year=ref(now.getFullYear()),month=ref(0),day=ref(1)
const years=ref<{year:number,events:Entry[]}[]>([]),loading=ref(true),failed=ref(false)
const events=computed(()=>years.value.find(g=>g.year===year.value)?.events||[])
const days=computed(()=>new Set(events.value.map(e=>e.time)).size)
const prefix=computed(()=>year.value+'-'+pad(month.value)+'-')
const key=computed(()=>prefix.value+pad(day.value))
const selected=computed(()=>events.value.filter(e=>e.time===key.value))
function tile(n:number,items:Entry[]){
  const photo=items.find(e=>e.image)
  return {n,photo,count:items.length,title:(photo||items[0])?.title}
}
const months=computed(()=>Array.from({length:12},(_,i)=>tile(i+1,events.value.filter(e=>Number(e.time.slice(5,7))===i+1))))
const offset=computed(()=>(new Date(year.value,month.value-1,1).getDay()+6)%7)
const dates=computed(()=>Array.from({length:new Date(year.value,month.value,0).getDate()},(_,i)=>tile(i+1,events.value.filter(e=>e.time===prefix.value+pad(i+1)))))
function open(n:number){
  month.value=n
  day.value=dates.value.find(d=>d.count)?.n||1
}
function move(delta:number){
  if(!month.value){year.value+=delta;return}
  const d=new Date(year.value,month.value-1+delta,1)
  year.value=d.getFullYear()
  open(d.getMonth()+1)
}
function today(){year.value=now.getFullYear();month.value=now.getMonth()+1;day.value=now.getDate()}
async function load(){
  loading.value=true
  failed.value=false
  try{
    const {data}=await getTimelineApi()
    years.value=data||[]
    if(years.value.length)year.value=Math.max(...years.value.map(g=>g.year))
  }catch{failed.value=true}finally{loading.value=false}
}
onMounted(load)
</script>
<style scoped>
header,.pager,.top{display:flex;align-items:center;justify-content:space-between;gap:12px}
header{margin-bottom:24px;flex-wrap:wrap}
h1,h2{font-family:var(--font-display)}
p,aside small{color:#776d61;font-size:14px;margin-top:6px}
button{border:0;cursor:pointer;color:inherit;background:transparent;font:inherit}
.pager button{padding:6px 12px;background:#fffdf8;border:1px solid var(--line);border-radius:8px;font-size:14px}
.pager b{font:26px Georgia}
.pager button:hover,aside a:hover{color:var(--color-primary)}
.year,.spread,.grid{display:grid;gap:16px;grid-template-columns:repeat(4,minmax(0,1fr))}
.year button,.grid button{position:relative;isolation:isolate;overflow:hidden;border-radius:12px;background:#f6f1e6;transition:transform .24s}
.year button{padding:16px;aspect-ratio:1.54;display:flex;flex-direction:column;justify-content:space-between;text-align:left;color:#48382c}
.year button:hover,.grid button:hover{transform:translateY(-3px);box-shadow:0 8px 20px #452e161c}
.year button.photo,.grid button.photo{color:white;text-shadow:0 1px 6px #0008}
button :deep(img),svg,.photo:after{position:absolute;inset:0;width:100%;height:100%;object-fit:cover;z-index:-2}
.photo:after{content:'';background:linear-gradient(#120c055c,transparent 43%,#180f04aa);z-index:-1}
.top{width:100%;align-items:flex-start}
strong{font:clamp(26px,3vw,48px)/1 Georgia}
.year span{overflow:hidden;white-space:nowrap;text-overflow:ellipsis;width:100%;font-weight:600;font-size:14px}
.spread{grid-template-columns:1.9fr 1fr;align-items:start}
.grid{grid-template-columns:repeat(7,minmax(0,1fr));padding:20px;gap:8px;text-align:center;color:#736457}
.grid button{aspect-ratio:1;font:18px Georgia}
.grid .marked{color:#ae4721;background:#f7dec7}
.marked:before{content:'';position:absolute;bottom:10%;left:calc(50% - 2px);width:5px;height:5px;background:currentColor;border-radius:50%}
.grid .photo:after{background:#0004}
.selected{outline:2px solid var(--color-primary);outline-offset:2px}
aside{padding:22px;overflow-wrap:anywhere}
aside a{display:block;margin-top:18px;color:inherit}
aside :deep(img){width:100%;aspect-ratio:1.4;object-fit:cover;border-radius:8px;margin-bottom:10px}
aside p{display:-webkit-box;-webkit-line-clamp:4;-webkit-box-orient:vertical;overflow:hidden}
aside .write{color:var(--color-primary);padding-top:14px;border-top:1px solid var(--line)}
@media(max-width:1020px){.year{grid-template-columns:repeat(3,minmax(0,1fr))}.spread{grid-template-columns:1fr}}
@media(max-width:700px){.year{grid-template-columns:repeat(2,minmax(0,1fr));gap:10px}.year button{aspect-ratio:1.2;padding:11px}.year span{font-size:12px}.grid{padding:10px;gap:6px}.grid button{border-radius:6px;font-size:15px}.pager{gap:7px}.pager b{font-size:21px}}
</style>
