<template>
  <button class="make" @click="open"><el-icon><Postcard/></el-icon>制作明信片</button>
  <el-dialog v-model="visible" append-to-body destroy-on-close width="min(92vw,480px)" top="4vh" title="时光明信片" @opened="draw" @closed="photo=undefined">
    <div class="studio">
      <ArchiveMedia v-if="visible && item.fileType==='image'" hidden :id="item.id" :src="item.fileUrl" alt="" @load="loaded" @error="failed=true"/>
      <canvas ref="paper" width="1200" height="1500" aria-label="明信片预览"/>
      <p v-if="failed">照片无法加载，已切换为插画。</p>
      <div class="inks">
        <button v-for="p in palettes" :key="p.name" :aria-pressed="p===ink" @click="ink=p;draw()">
          <i :style="{background:p.bg}"/>{{p.name}}
        </button>
      </div>
      <el-input v-model="note" placeholder="写一句寄语" maxlength="60" show-word-limit @input="draw"/>
      <el-button class="btn-primary" :disabled="item.fileType==='image'&&!photo&&!failed" @click="save">下载 PNG</el-button>
    </div>
  </el-dialog>
</template>
<script setup lang="ts">
import {ref,shallowRef,computed} from 'vue'
import {Postcard} from '@element-plus/icons-vue'
import ArchiveMedia from './ArchiveMedia.vue'
import type {Memory} from '@/api/memory'
const props=defineProps<{item:Memory}>()
const palettes=[
  {name:'奶油',bg:'#fff7e7',text:'#392f24',stamp:'#ae4526'},
  {name:'松绿',bg:'#25483f',text:'#fff3d8',stamp:'#f2be88'},
  {name:'午夜',bg:'#222c46',text:'#f7f2e4',stamp:'#a4cbee'}
]
const ink=shallowRef(palettes[0]!),visible=ref(false),failed=ref(false)
const photo=shallowRef<HTMLImageElement>(),paper=ref<HTMLCanvasElement>(),note=ref('')
const date=computed(()=>(props.item.eventTime||props.item.createdAt).slice(0,10))
function open(){
  note.value=Array.from(props.item.content||props.item.description||'').slice(0,60).join('')
  failed.value=false
  visible.value=true
}
function loaded(e:Event){photo.value=e.target as HTMLImageElement;draw()}
function draw(){
  const c=paper.value?.getContext('2d')
  if(!c)return
  const {bg,text,stamp}=ink.value
  c.fillStyle=bg;c.fillRect(0,0,1200,1500)
  const img=photo.value
  if(img){
    const ratio=Math.max(1080/img.naturalWidth,800/img.naturalHeight)
    const w=1080/ratio,h=800/ratio
    c.drawImage(img,(img.naturalWidth-w)/2,(img.naturalHeight-h)/2,w,h,60,60,1080,800)
  }else{
    const sky=c.createLinearGradient(0,60,0,780)
    sky.addColorStop(0,'#879faf');sky.addColorStop(1,'#ffce9a')
    c.fillStyle=sky;c.fillRect(60,60,1080,800)
    c.fillStyle='#fff1bf';c.beginPath();c.arc(786,342,109,0,7);c.fill()
    for(const [i,hue] of ['#9c9085','#576e68','#284547'].entries()){
      c.fillStyle=hue;c.beginPath();c.moveTo(60,350+i*160)
      c.bezierCurveTo(385,155+i*190,565,900+i*40,1140,378+i*86)
      c.lineTo(1140,860);c.lineTo(60,860);c.fill()
    }
  }
  c.fillStyle=text;c.font='italic 40px Georgia';c.fillText('LifeArchive   /   '+date.value.replaceAll('-','.'),64,952)
  c.font='bold 64px SimSun, serif'
  const fit=(s:string,w:number)=>{
    const a=Array.from(s)
    if(c.measureText(s).width<=w)return s
    while(a.length && c.measureText(a.join('')+'…').width>w)a.pop()
    return a.join('')+'…'
  }
  c.fillText(fit(props.item.title,795),60,1068)
  c.font='40px KaiTi, serif'
  const chars=Array.from(note.value.replace(/\s+/g,' '))
  for(let j=0;j<3&&chars.length;j++){
    let line=''
    while(chars.length&&c.measureText(line+chars[0]).width<=1070)line+=chars.shift()
    c.fillText(line,64,1170+j*64)
  }
  c.strokeStyle=stamp;c.lineWidth=2;c.beginPath();c.moveTo(60,1366);c.lineTo(1140,1366);c.stroke()
  c.fillStyle=stamp;c.font='32px Georgia, serif';c.fillText(fit([props.item.location,props.item.emotion].filter(Boolean).join('   ·   ')||'私人收藏',670),64,1438)
  c.textAlign='right';c.fillText('P O S T C A R D',1138,1438)
  c.save();c.translate(1015,969);c.rotate(-.21);c.textAlign='center'
  for(const radius of [109,98]){c.beginPath();c.arc(0,0,radius,0,7);c.stroke()}
  c.font='bold 29px Georgia';c.fillText('MEMORY',0,-26)
  c.font='38px Georgia';c.fillText(date.value.slice(0,4),0,23)
  c.font='22px Georgia';c.fillText('★   ★   ★',0,63)
  c.restore();c.textAlign='left'
}
function save(){
  draw()
  const a=document.createElement('a')
  a.href=paper.value!.toDataURL('image/png')
  a.download='LifeArchive-'+date.value+'.png'
  a.click()
}
</script>
<style scoped>
button.make,.inks button{display:inline-flex;align-items:center;gap:6px;font-size:14px;border:1px solid currentColor;border-radius:20px;color:inherit;background:transparent;padding:7px 12px;cursor:pointer}
button.make:hover{background:#ba502a;color:white}
.studio,.inks{display:flex;align-items:center;justify-content:center;gap:12px}
.studio{flex-direction:column}
canvas{width:min(100%,43vh);box-shadow:0 6px 20px #44301e2e}
.inks{gap:6px}
.inks button{padding:6px 10px;border-color:#ddd}
.inks button[aria-pressed=true]{border-color:var(--color-primary);color:var(--color-primary)}
.inks i{width:15px;height:15px;border:1px solid #0002;border-radius:50%}
</style>
