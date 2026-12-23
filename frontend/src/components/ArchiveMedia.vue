<template>
  <span v-if="failed" class="placeholder">媒体暂时无法显示</span>
  <video v-else-if="url && video" :src="url" controls playsinline @error="fail" />
  <img v-else-if="url" :src="url" :alt="alt" @error="fail" />
  <span v-else class="placeholder" aria-label="正在载入" />
</template>

<script setup lang="ts">
import {ref,watch} from 'vue'
import {isDemo} from '@/utils/auth'
import request from '@/api/request'
const props=defineProps<{id:number;src?:string;alt:string;video?:boolean}>()
const emit=defineEmits<{error:[]}>()
const url=ref('')
const failed=ref(false)
function fail(){ failed.value=true;emit('error') }

watch(()=>[props.id,props.src],async (_,__,cleanup)=>{
  url.value=''
  failed.value=false
  if(isDemo()){
    url.value=props.src || ''
    return
  }
  const controller=new AbortController()
  let local=''
  cleanup(()=>{
    controller.abort()
    if(local) URL.revokeObjectURL(local)
  })
  try{
    const res=await request.get<Blob>('/memory/'+props.id+'/media',{responseType:'blob',signal:controller.signal})
    if(!controller.signal.aborted){
      local=URL.createObjectURL(res.data)
      url.value=local
    }
  }catch{
    if(!controller.signal.aborted) fail()
  }
},{immediate:true})
</script>
<style scoped>
video{width:100%;max-height:52vh}
.placeholder{display:grid;place-items:center;min-height:90px;font-size:13px}
</style>
