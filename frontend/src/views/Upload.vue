<template>
  <section class="record">
    <h2>记录新记忆</h2>
    <el-tabs v-model="kind">
      <el-tab-pane label="照片或视频" name="file"/>
      <el-tab-pane label="写日记" name="text"/>
    </el-tabs>
    <el-form label-position="top" class="card-warm" size="large" :disabled="busy" @submit.prevent="save">
      <template v-if="media">
        <div v-if="preview" class="preview">
          <video v-if="file?.type.startsWith('video')" :src="preview" controls playsinline/>
          <img v-else :src="preview" alt="待上传照片"/>
          <el-button @click="clear">移除文件</el-button>
        </div>
        <el-upload v-else drag :auto-upload="false" :show-file-list="false" :on-change="select"
          accept=".jpg,.jpeg,.png,.webp,.gif,.bmp,.mp4,.mov,.webm,.mkv,.avi,.wmv,.flv">
          <el-icon size="32"><Picture/></el-icon>
          <p>拖入文件或点击选择</p>
          <small>照片或视频，每次一个，最大 100 MB</small>
        </el-upload>
      </template>
      <el-form-item label="标题" required>
        <el-input v-model="form.title" placeholder="给这段记忆取个名字" maxlength="100"/>
      </el-form-item>
      <el-form-item :label="media?'描述':'正文'" :required="!media">
        <el-input v-model="form.body" type="textarea" :rows="media?3:7" :maxlength="media?1000:15000"
          show-word-limit placeholder="那天发生了什么？有哪一个细节，你想一直记得？"/>
      </el-form-item>
      <div class="fields">
        <el-form-item label="发生时间" required>
          <el-date-picker v-model="form.eventTime" type="datetime" :clearable="false" format="YYYY-MM-DD HH:mm"
            value-format="YYYY-MM-DDTHH:mm:ss" style="width:100%"/>
        </el-form-item>
        <el-form-item label="分类">
          <el-select v-model="form.memoryType">
            <el-option v-for="type in (media?fileTypes:textTypes)" :key="type[0]" :value="type[0]!" :label="type[1]"/>
          </el-select>
        </el-form-item>
        <el-form-item label="地点">
          <el-input v-model="form.location" maxlength="100" placeholder="在哪里？" :prefix-icon="Location"/>
        </el-form-item>
        <el-form-item label="心情">
          <el-select v-model="form.emotion" clearable placeholder="当时的心情">
            <el-option v-for="e in moods" :key="e" :value="e"/>
          </el-select>
        </el-form-item>
      </div>
      <el-button native-type="submit" class="btn-primary" :loading="busy">{{busy?'正在保存…':'保存记忆'}}</el-button>
    </el-form>
  </section>
</template>
<script setup lang="ts">
import {computed,reactive,ref,onBeforeUnmount} from 'vue'
import {useRoute,useRouter} from 'vue-router'
import {ElMessage,type UploadFile} from 'element-plus'
import {Picture,Location} from '@element-plus/icons-vue'
import {uploadMemoryApi,createTextMemoryApi} from '@/api/memory'

const router=useRouter()
const route=useRoute()
const kind=ref(route.query.type==='text'?'text':'file')
const day=String(route.query.day||'')
const media=computed(()=>kind.value==='file')
const moods=['开心','感动','兴奋','温馨','平静','思考','低落']
const common=[['travel','旅行'],['study','学习'],['daily','日常'],['party','聚会']]
const fileTypes=[['photo','照片'],['video','视频'],...common]
const textTypes=[['diary','日记'],['note','笔记'],['thought','感悟'],...common]
const draft=(memoryType:string)=>{
  const now=new Date()
  return reactive({title:'',body:'',memoryType,location:'',emotion:'',
    eventTime:/^\d{4}-\d{2}-\d{2}$/.test(day)?day+'T12:00:00':new Date(now.getTime()-now.getTimezoneOffset()*60000).toISOString().slice(0,19)})
}
const fileDraft=draft('photo'), textDraft=draft('diary')
const form=computed(()=>media.value?fileDraft:textDraft)
const busy=ref(false)
const file=ref<File>()
const preview=ref('')
function clear(){
  if(preview.value) URL.revokeObjectURL(preview.value)
  preview.value=''
  file.value=undefined
}
onBeforeUnmount(clear)
function select(upload:UploadFile){
  const raw=upload.raw
  if(!raw || !raw.size || !/\.(jpe?g|png|webp|gif|bmp|mp4|mov|webm|mkv|avi|wmv|flv)$/i.test(raw.name)){
    ElMessage.warning('请选择有效的图片或视频文件')
    return
  }
  if(raw.size>100*1024*1024){ ElMessage.warning('文件不能超过 100 MB');return }
  clear()
  file.value=raw
  preview.value=URL.createObjectURL(raw)
  if(!fileDraft.title) fileDraft.title=raw.name.replace(/\.[^.]+$/,'').slice(0,100)
  fileDraft.memoryType=raw.type.startsWith('video')?'video':'photo'
}
async function save(){
  if(busy.value) return
  const {body,...meta}=form.value
  meta.title=meta.title.trim()
  meta.location=meta.location.trim()
  meta.emotion=meta.emotion || ''
  if(!meta.title || !meta.eventTime || (!media.value && !body.trim())){
    ElMessage.warning('请填写标题、发生时间和日记正文')
    return
  }
  busy.value=true
  try{
    let id:number
    if(media.value){
      if(!file.value){ElMessage.warning('请先选择文件');return}
      const fd=new FormData()
      fd.append('file',file.value)
      for(const [key,value] of Object.entries(meta)) fd.append(key,value)
      fd.append('description',body)
      id=(await uploadMemoryApi(fd)).data.id
    }else{
      id=(await createTextMemoryApi({...meta,content:body.trim()})).data.id
    }
    ElMessage.success('记忆已保存')
    await router.push({path:'/memories',query:{id}})
  }catch{ /* 保留草稿，允许重试 */ }
  finally{busy.value=false}
}
</script>
<style scoped>
.record{max-width:820px;margin:auto}
h2{font:700 27px var(--font-display);margin-bottom:18px}
.el-form{padding:clamp(18px,3vw,36px)}
.fields{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:0 24px}
.preview,.el-upload{margin-bottom:22px;text-align:center}
.preview img,.preview video{display:block;width:100%;max-height:300px;object-fit:contain;margin-bottom:8px}
:deep(.el-upload-dragger){background:var(--bg-base);padding:24px 10px}
:deep(.el-upload){margin-bottom:22px}
p{margin:8px 0}
small{color:var(--text-secondary)}
.btn-primary{min-width:150px}
@media(max-width:630px){.fields{grid-template-columns:1fr}.btn-primary{width:100%}}
</style>
