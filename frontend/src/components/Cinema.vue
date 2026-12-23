<template>
  <dialog ref="screen" aria-label="时光影院" @close="stop" @keydown.left.prevent="step(-1)" @keydown.right.prevent="step(1)" @keydown.space.self.prevent="playing=!playing">
    <template v-if="visible && current">
      <div class="stage" @touchstart="touch=$event.touches[0]?.clientX||0" @touchend="swipe">
        <Transition name="fade">
          <div :key="current.id" class="frame">
            <ArchiveMedia v-if="current.fileType==='image'" :id="current.id" :src="current.fileUrl" :alt="current.title"/>
            <span v-else class="letter">“</span>
          </div>
        </Transition>
        <div class="shade"/>
        <header>
          <strong><el-icon><Film/></el-icon> 时光影院</strong>
          <button @click="music" :aria-pressed="!!audio" title="轻音乐"><el-icon><Headset/></el-icon>{{audio?'关闭音乐':'开启音乐'}}</button>
          <button aria-label="关闭影院" @click="screen?.close()"><el-icon><Close/></el-icon></button>
        </header>
        <section :key="current.id" class="caption">
          <small>{{ (current.eventTime||current.createdAt).slice(0,10).replaceAll('-',' / ') }}　{{ current.location }}</small>
          <h1>{{current.title}}</h1>
          <p>{{current.content||current.description}}</p>
          <router-link :to="{path:'/memories',query:{id:current.id}}">查看原始记忆 ↗</router-link>
        </section>
        <footer>
          <div class="track"><button v-for="(item,i) in items" :key="item.id" :aria-label="'跳至'+item.title" @click="jump(i)"><i :style="{width:(i<index?100:i===index?elapsed/duration*100:0)+'%'}"/></button></div>
          <div class="bar">
            <span>{{String(index+1).padStart(2,'0')}} / {{String(items.length).padStart(2,'0')}}</span>
            <button aria-label="上一幕" @click="step(-1)"><el-icon><ArrowLeft/></el-icon></button>
            <button :aria-label="playing?'暂停':'播放'" @click="playing=!playing" class="play"><el-icon><component :is="playing?VideoPause:VideoPlay"/></el-icon></button>
            <button aria-label="下一幕" @click="step(1)"><el-icon><ArrowRight/></el-icon></button>
            <button @click="speed" aria-label="切换每幕时长">{{duration/1000}} 秒</button>
          </div>
        </footer>
      </div>
    </template>
  </dialog>
</template>
<script setup lang="ts">
import {ref,computed,onBeforeUnmount,shallowRef} from 'vue'
import {ArrowLeft,ArrowRight,VideoPlay,VideoPause,Close,Film,Headset} from '@element-plus/icons-vue'
import ArchiveMedia from './ArchiveMedia.vue'
import type {Memory} from '@/api/memory'
const props=defineProps<{items:Memory[]}>()
const screen=ref<HTMLDialogElement>(),visible=ref(false),playing=ref(false)
const index=ref(0),elapsed=ref(0),duration=ref(6000)
const current=computed(()=>props.items[index.value])
let timer=0,touch=0,loop=0
const audio=shallowRef<AudioContext>()
function jump(i:number){index.value=i;elapsed.value=0}
function step(n:number){jump((index.value+n+props.items.length)%props.items.length)}
function swipe(e:TouchEvent){
  const delta=touch-(e.changedTouches[0]?.clientX??touch)
  if(Math.abs(delta)>55)step(Math.sign(delta))
}
function speed(){duration.value=duration.value===6000?10000:duration.value===10000?4000:6000;elapsed.value=0}
function open(i:number){
  if(!props.items.length)return
  jump(i)
  visible.value=true
  playing.value=true
  screen.value?.showModal()
  timer=window.setInterval(()=>{
    if(!playing.value||document.hidden)return
    elapsed.value+=50
    if(elapsed.value>=duration.value)step(1)
  },50)
}
function silence(){
  clearInterval(loop)
  void audio.value?.close()
  audio.value=undefined
}
function music(){
  if(audio.value){silence();return}
  const ctx=new AudioContext()
  audio.value=ctx
  const score=[48,55,64,67,71,67,64,55,45,52,60,64,67,64,60,52,41,48,57,60,64,60,57,48,43,50,59,62,69,62,59,50]
  let beat=0
  function note(){
    if(!playing.value||document.hidden)return
    const t=ctx.currentTime,osc=ctx.createOscillator(),gain=ctx.createGain()
    osc.frequency.value=440*2**((score[beat++%score.length]!-69)/12)
    gain.gain.setValueAtTime(0,t)
    gain.gain.linearRampToValueAtTime(.065,t+.035)
    gain.gain.exponentialRampToValueAtTime(.0001,t+2.4)
    osc.connect(gain).connect(ctx.destination)
    osc.start(t);osc.stop(t+2.5)
  }
  note()
  loop=window.setInterval(note,460)
}
function stop(){clearInterval(timer);silence();visible.value=false;playing.value=false}
onBeforeUnmount(stop)
defineExpose({open})
</script>
<style scoped>
dialog{border:0;max-width:none;max-height:none;width:100vw;height:100dvh;background:#101412;color:white;overflow:hidden}
.stage,.frame,.shade,.frame :deep(img){position:absolute;inset:0;width:100%;height:100%;object-fit:cover;object-position:50% 54%}
.frame{background:linear-gradient(140deg,#bd8358,#46594e 60%,#183537)}
.letter{position:absolute;right:9%;top:5%;font:55vh Georgia;opacity:.18}
.shade{background:linear-gradient(180deg,#13110c88,transparent 25%,#110f0940 45%,#100f09ed)}
header,.bar,button,strong,.track{display:flex;align-items:center;gap:12px}
header{position:relative;padding:4vh 5vw}
strong{margin-right:auto;letter-spacing:.15em}
button{border:none;background:none;color:white;padding:8px}
button:hover{color:#ffd4a3}
.el-icon{font-size:22px}
.caption{position:absolute;left:9vw;bottom:21vh;width:min(82vw,800px);text-shadow:0 2px 16px #0006;animation:rise .65s ease-out}
small{font-size:15px;letter-spacing:.14em}
h1{font:700 clamp(28px,4vw,64px)/1.3 var(--font-display);margin:14px 0;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden;overflow-wrap:anywhere}
p{font:clamp(16px,1.4vw,22px)/1.9 var(--font-display);max-height:22vh;overflow:auto;overflow-wrap:anywhere;white-space:pre-line}
a{display:inline-block;margin-top:18px;border-bottom:1px solid #fff8;padding-bottom:4px}
footer{position:absolute;bottom:3vh;left:5%;width:90%}
.track{gap:5px;margin-bottom:10px}
.track button{flex:1;height:18px;background:linear-gradient(#fff5,#fff5) center/100% 3px no-repeat;padding:0}
.track i{display:block;background:white;height:3px}
.bar{justify-content:center}
.bar span{margin-right:auto;letter-spacing:.12em}
.bar button:last-child{margin-left:auto}
.play .el-icon{font-size:40px}
.fade-enter-active,.fade-leave-active{transition:opacity .8s}
.fade-enter-from,.fade-leave-to{opacity:0}
@keyframes rise{from{transform:translateY(14px);opacity:0}}
@media(max-width:620px){header,.bar,button,strong{gap:5px}.caption{bottom:23vh}.bar span{letter-spacing:0}.play .el-icon{font-size:34px}}
</style>
