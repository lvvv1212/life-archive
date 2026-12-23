<template>
  <section>
    <header>
      <h1>{{cinema?'时光影院':'时光明信片'}}</h1>
      <p>{{cinema?'选择一幕开始播放，本页记忆将依次循环放映。':'选一段记忆，写下寄语，制作一张可以保存的明信片。'}}</p>
    </header>
    <el-skeleton v-if="busy" animated :rows="7"/>
    <el-empty v-else-if="failed" description="记忆加载失败"><el-button @click="load">重试</el-button></el-empty>
    <el-empty v-else-if="!items.length" :description="cinema?'记录第一段记忆后，就能在这里播放。':'添加照片或写篇日记，就能制作明信片。'">
      <el-button class="btn-primary" @click="$router.push('/upload')">记录新记忆</el-button>
    </el-empty>
    <div v-else class="gallery">
      <article v-for="(m,i) in items" :key="m.id" class="card-warm">
        <div class="cover">
          <ArchiveMedia v-if="m.fileType==='image'" :id="m.id" :src="m.fileUrl" :alt="m.title"/>
          <span v-else>{{m.content||m.description||m.title}}</span>
          <button v-if="cinema" @click="screen?.open(i)" :aria-label="'播放'+m.title"><el-icon><VideoPlay/></el-icon></button>
        </div>
        <small>{{(m.eventTime||m.createdAt).slice(0,10)}}　{{m.location}}</small>
        <h3>{{m.title}}</h3>
        <CreateCard v-if="!cinema" :item="m"/>
      </article>
    </div>
    <Cinema v-if="cinema" ref="screen" :items="items"/>
    <el-pagination v-if="total>12" v-model:current-page="page" :page-size="12" :total="total" layout="prev, pager, next" :pager-count="5" @current-change="load"/>
  </section>
</template>
<script setup lang="ts">
import {onMounted,ref} from 'vue'
import {VideoPlay} from '@element-plus/icons-vue'
import ArchiveMedia from '@/components/ArchiveMedia.vue'
import Cinema from '@/components/Cinema.vue'
import CreateCard from '@/components/Postcard.vue'
import {getMemoryListApi,type Memory} from '@/api/memory'
defineProps<{cinema?:boolean}>()
const screen=ref<InstanceType<typeof Cinema>>()
const items=ref<Memory[]>([]),page=ref(1),total=ref(0),busy=ref(true),failed=ref(false)
async function load(){
  busy.value=true
  failed.value=false
  try{
    const {data}=await getMemoryListApi({page:page.value,size:12,withTotal:true})
    items.value=data.items
    total.value=data.total
    window.scrollTo(0,0)
  }catch{failed.value=true}finally{busy.value=false}
}
onMounted(load)
</script>
<style scoped>
header{margin-bottom:24px}
h1{font:700 29px/1.4 var(--font-display)}
p,small{color:var(--text-secondary);font-size:14px;margin-top:6px}
.gallery{display:grid;grid-template-columns:repeat(auto-fill,minmax(min(100%,240px),1fr));gap:20px;margin-bottom:22px}
article{padding:12px 12px 18px}
.cover{position:relative;display:grid;place-items:center;aspect-ratio:1.6;background:linear-gradient(135deg,#987551,#2f514a);color:white;overflow:hidden;border-radius:9px;margin-bottom:12px}
.cover :deep(img){position:absolute;width:100%;height:100%;object-fit:cover}
.cover span{margin:0 20px;display:-webkit-box;-webkit-line-clamp:3;-webkit-box-orient:vertical;overflow:hidden;overflow-wrap:anywhere;font:18px/1.8 var(--font-display)}
.cover button{position:absolute;inset:0;border:0;background:#19150944;color:white;cursor:pointer;font-size:46px;display:grid;place-items:center}
.cover button:hover{background:#19150977}
small,h3{display:block;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;margin:6px}
article .make{margin:8px 6px 0;color:var(--color-primary)}
</style>
