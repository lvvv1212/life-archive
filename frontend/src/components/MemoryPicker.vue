<template>
  <div class="picker">
    <form @submit.prevent="search">
      <el-input v-model="query" clearable placeholder="按标题、地点或心情找素材" @clear="search"/>
      <el-button native-type="submit">搜索</el-button>
    </form>
    <div class="picks">
      <span>已选 {{ selected.length }} / 10</span>
      <button v-for="m in selected" :key="m.id" @click="toggle(m)" :aria-label="'移除'+m.title">{{m.title}} ×</button>
    </div>
    <div class="options" v-loading="busy">
      <button v-for="m in items" :key="m.id" :aria-pressed="chosen(m)" @click="toggle(m)">
        <ArchiveMedia v-if="m.fileType==='image'" :id="m.id" :src="m.fileUrl" alt=""/>
        <el-icon v-else><Notebook/></el-icon>
        <span><b>{{m.title}}</b><small>{{date(m)}}　{{m.location}}</small></span>
        <i>{{chosen(m)?'✓':'＋'}}</i>
      </button>
    </div>
    <p v-if="!busy&&!items.length">{{failed?'加载失败，请重新搜索':'未找到记忆，换个关键词或先添加一条记录。'}}</p>
    <el-pagination v-if="total>8" v-model:current-page="page" layout="prev, pager, next" :pager-count="5" :total="total" :page-size="8" @current-change="load"/>
  </div>
</template>
<script setup lang="ts">
import {onMounted,ref} from 'vue'
import {ElMessage} from 'element-plus'
import {Notebook} from '@element-plus/icons-vue'
import ArchiveMedia from './ArchiveMedia.vue'
import {getMemoryListApi,type Memory} from '@/api/memory'

const selected=defineModel<Memory[]>({required:true})
const query=ref(''),keyword=ref('')
const items=ref<Memory[]>([])
const total=ref(0),page=ref(1),busy=ref(false),failed=ref(false)
const date=(m:Memory)=>(m.eventTime||m.createdAt).slice(0,10)
const chosen=(m:Memory)=>selected.value.some(entry=>entry.id===m.id)
function toggle(m:Memory){
  if(chosen(m)) selected.value=selected.value.filter(entry=>entry.id!==m.id)
  else if(selected.value.length<10) selected.value=[...selected.value,m]
  else ElMessage.warning('每本最多选 10 条记忆')
}
let latest=0
async function load(){
  const seq=++latest
  busy.value=true
  failed.value=false
  try{
    const {data}=await getMemoryListApi({keyword:keyword.value,page:page.value,size:8,withTotal:true})
    if(seq===latest){items.value=data.items;total.value=data.total}
  }catch{
    if(seq===latest){items.value=[];total.value=0;failed.value=true}
  }finally{if(seq===latest)busy.value=false}
}
function search(){keyword.value=query.value.trim();page.value=1;load()}
onMounted(load)
</script>
<style scoped>
form,.picks,.options button{display:flex;gap:10px;align-items:center}
.picks{margin:16px 0;flex-wrap:wrap;font-size:13px;color:var(--text-secondary)}
button{border:1px solid var(--line);color:inherit;background:var(--bg-card);border-radius:10px;padding:10px;text-align:left}
.picks button{padding:5px 10px;color:var(--color-primary);overflow-wrap:anywhere}
.options{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:10px}
.options button:hover,.options button[aria-pressed=true]{border-color:var(--color-primary);background:#fff2e8}
.options :deep(img),.options .el-icon{width:56px;height:52px;object-fit:cover;object-position:center 60%;border-radius:6px;background:#efe8d8;flex:none;font-size:22px}
span{min-width:0}
b,small{display:block;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
small{margin-top:6px;color:var(--text-secondary)}
i{margin-left:auto;color:var(--color-primary);font:18px sans-serif}
.el-pagination{margin-top:16px;justify-content:center}
@media(max-width:650px){.options{grid-template-columns:minmax(0,1fr)}}
</style>
