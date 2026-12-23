<template>
  <section class="story">
    <template v-if="!result">
      <header>
        <div><h1>{{shelf?'个人书架':'回忆成书'}}</h1><p class="intro">把散落的照片和日记，编成自己的回忆录。</p></div>
        <button class="shelf-link" @click="$router.push(shelf?'/story':'/shelf')">{{shelf?'＋ 创作新书':'个人书架 · '+books.length}}</button>
      </header>
      <section v-if="shelf">
        
        <el-button v-if="loadFailed" @click="refresh">重新加载</el-button>
        <el-empty v-else-if="!books.length" description="还没有保存的回忆录"><el-button class="btn-primary" @click="$router.push('/story')">创作第一本</el-button></el-empty>
        <div class="shelf">
          <div v-for="book in books" :key="book.id">
            <button class="volume" @click="read(book.id)">
              <small>LifeArchive</small>
              <b>{{book.title}}</b>
              <small>{{book.date}}</small>
            </button>
            <el-button text @click="remove(book)">删除</el-button>
          </div>
        </div>
      </section>
      <template v-else>
      <div class="modes">
        <button :disabled="busy" :aria-pressed="!manual" @click="manual=false;empty=false">按主题生成</button>
        <button :disabled="busy" :aria-pressed="manual" @click="manual=true;empty=false">自己选素材</button>
      </div>
      <MemoryPicker v-if="manual" v-model="selected"/>
      <div v-else class="themes">
        <button v-for="(t,i) in themes" :key="t" :aria-pressed="theme===t" :disabled="busy" @click="theme=t">
          <span><el-icon><component :is="icons[i]"/></el-icon></span> {{ t }}
          <el-icon class="tick" v-if="theme===t"><Check/></el-icon>
        </button>
      </div>
      <el-form class="project" label-position="top" @submit.prevent="generate">
        <el-form-item :label="manual?'书名':'故事主题'">
          <el-input v-model="theme" :disabled="busy" clearable size="large" maxlength="60" :placeholder="manual?'为这本回忆录取一个名字':'也可以输入自己的主题，比如「厦门」'"/>
        </el-form-item>
        <el-button class="btn-primary" size="large" native-type="submit" :disabled="!theme.trim()||(manual&&!selected.length)" :loading="busy">
          <el-icon><Notebook/></el-icon> {{ busy?'正在整理记忆…':manual?'预览回忆录':'生成故事' }}
        </el-button>
      </el-form>
      <p v-if="manual" class="intro">按发生时间从早到晚编排，仅使用选中的文字和照片，不调用在线模型。</p>
      <p v-else class="intro">{{demo?'示例模式按关键词选材，用本地模板成文。':'启用在线 AI 时，相关记忆的文字将发送给 DeepSeek。未启用时使用本地模板。'}}</p>
      <el-empty v-if="empty" description="没有找到相关记忆，换个关键词，或先添加一段经历。"/>
      </template>
    </template>
    <template v-else>
      <div class="actions">
        <el-button text :disabled="saving" @click="back"><el-icon><ArrowLeft/></el-icon>{{result.id?'个人书架':'重新选题'}}</el-button>
        <el-button @click="editing=!editing">{{editing?'完成编辑':'编辑文章'}}</el-button>
        <el-button @click="copy">复制文章</el-button>
        <el-button @click="printStory">打印 / 存为 PDF</el-button>
        <el-button class="btn-primary" :loading="saving" :disabled="!dirty" @click="save">{{!result.id?'保存到书架':dirty?'保存修改':'已保存'}}</el-button>
      </div>
      <div v-if="editing" class="editor card-warm">
        <el-input v-model="result.title" aria-label="书名" maxlength="160" :disabled="saving"/>
        <el-input v-model="result.content" aria-label="文章正文" type="textarea" :rows="12" maxlength="180000" :disabled="saving"/>
        <p>下方实时预览。修改仅影响本书，原始记忆保持不变。</p>
      </div>
      <article class="card-warm">
        <div class="imprint">LifeArchive &nbsp; / &nbsp; 个人回忆录</div>
        <h1>{{result.title}}</h1>
        <div class="byline">{{result.mode==='ai'?'AI 初稿':result.mode==='manual'?'自主选编':'本地模板整理'}} · {{words}} 字 · {{result.sources.length}} 条关联记忆</div>
        <div v-if="photos.length" class="album">
          <div v-for="image in photos" :key="image.id">
            <ArchiveMedia :id="image.id" :alt="image.title" :src="image.photo"/>
          </div>
        </div>
        <ReadingText :text="result.content.replace(/^# [^\n]*\n/,'')"/>
        <div v-if="result.sources?.length" class="sources">
          <h3>原始记忆</h3>
          <router-link v-for="m in result.sources" :key="m.id" :to="{path:'/memories',query:{id:m.id}}">{{m.title}} ↗</router-link>
        </div>
      </article>
    </template>
  </section>
</template>
<script setup lang="ts">
import {computed,ref,onMounted,onActivated,onDeactivated,onBeforeUnmount} from 'vue'
import {useRouter} from 'vue-router'
import ArchiveMedia from '@/components/ArchiveMedia.vue'
import {ElMessage,ElMessageBox} from 'element-plus'
import {ArrowLeft,Check,Notebook,School,Guide,Sunny,Food,Connection,Reading} from '@element-plus/icons-vue'
import MemoryPicker from '@/components/MemoryPicker.vue'
import type {Memory} from '@/api/memory'
import {generateStoryApi,listBooks,openBook,saveBook,deleteBook,type Book,type BookSummary} from '@/api/story'
import {isDemo} from '@/utils/auth'
import ReadingText from '@/components/ReadingText.vue'
const icons=[School,Guide,Sunny,Food,Connection,Reading]
defineProps<{shelf?:boolean}>()
const router=useRouter()
const manual=ref(false),editing=ref(false),saving=ref(false)
const selected=ref<Memory[]>([])
const books=ref<BookSummary[]>([])
const loadFailed=ref(false)
const saved=ref('')
const result=ref<Book>()
const signature=computed(()=>JSON.stringify([result.value?.title,result.value?.content]))
const dirty=computed(()=>!!result.value&&signature.value!==saved.value)
const words=computed(()=>result.value?.content.replace(/[\s*#]/g,'').length||0)
async function refresh(){
  try{books.value=(await listBooks()).data;loadFailed.value=false}
  catch{loadFailed.value=true}
}
function beforeUnload(event:BeforeUnloadEvent){
  if(dirty.value){event.preventDefault();event.returnValue=true}
}
onActivated(refresh)
onDeactivated(()=>{
  if(!dirty.value && !saving.value){
    result.value=undefined
    editing.value=false
    saved.value=''
  }
})
onMounted(()=>{window.addEventListener('beforeunload',beforeUnload)})
onBeforeUnmount(()=>window.removeEventListener('beforeunload',beforeUnload))
async function read(id:string){
  try{
    result.value=(await openBook(id)).data
    saved.value=signature.value
    window.scrollTo(0,0)
  }catch{refresh()}
}
async function remove(book:BookSummary){
  try{
    await ElMessageBox.confirm('确定删除「'+book.title+'」？原始记忆将保留。','删除回忆录',{confirmButtonText:'删除',cancelButtonText:'取消'})
    await deleteBook(book.id)
    await refresh()
  }catch{ /* 取消或由请求层提示 */ }
}
async function back(){
  if(dirty.value){
    try{await ElMessageBox.confirm('当前内容尚未保存，确定离开吗？','放弃修改',{confirmButtonText:'放弃',cancelButtonText:'继续编辑'})}
    catch{return}
  }
  if(result.value?.id)void router.push('/shelf')
  result.value=undefined
  editing.value=false
  saved.value=''
}
async function save(){
  const book=result.value
  if(!book||saving.value)return
  if(!book.title.trim()||!book.content.trim()){ElMessage.warning('请填写书名和正文');return}
  saving.value=true
  try{
    book.id=(await saveBook(book)).data.id
    saved.value=signature.value
    editing.value=false
    ElMessage.success(demo?'已保存到示例书架，退出体验后重置':'已保存到我的书架')
    await refresh()
  }catch{ /* 保留原稿 */ }
  finally{saving.value=false}
}
function compose():Book{
  const time=(m:Memory)=>m.eventTime||m.createdAt
  const rows=[...selected.value].sort((a,b)=>time(a).localeCompare(time(b)))
  return {
    title:theme.value.trim(),mode:'manual',
    content:rows.map(m=>['## '+time(m).slice(0,10)+'  '+(m.location||''),'**'+m.title+'**',m.content||m.description||''].join('\n\n')).join('\n\n'),
    sources:rows.map(m=>({id:m.id,title:m.title,photo:m.fileType==='image'?m.fileUrl:undefined}))
  }
}
const demo=isDemo()
const themes=['我的大学生活','我的旅行回忆','我的成长故事','我的美食之旅','珍贵的友情','我的学习之路']
const theme=ref('')
const busy=ref(false)
const empty=ref(false)

const photos=computed(()=>result.value?.sources?.filter(s=>s.photo).slice(0,3) || [])
async function generate(){
  if(busy.value||!theme.value.trim()) return
  busy.value=true
  empty.value=false
  try{
    const data:Book=manual.value?compose():(await generateStoryApi(theme.value.trim())).data
    if(!data.sources.length || !data.content?.trim()) empty.value=true
    else {result.value=data;window.scrollTo(0,0)}
  } catch { /* 请求层提示 */ }
  finally{busy.value=false}
}
async function copy(){
  if(!result.value) return
  try{
    await navigator.clipboard.writeText(result.value.title+'\n\n'+result.value.content)
    ElMessage.success('已复制')
  }catch{ElMessage.warning('浏览器未允许复制，请手动选中正文复制')}
}
function printStory(){ window.print() }
</script>
<style scoped>
.story{max-width:820px;margin:10px auto}
h1{font:700 30px/1.5 var(--font-display)}
.intro{color:var(--text-secondary);margin:12px 0 24px;line-height:1.8}
.themes{display:grid;grid-template-columns:repeat(3,1fr);gap:16px;margin-bottom:32px}
.themes button{text-align:left;background:#fffdf8;border:1px solid var(--line);border-radius:12px;padding:24px;color:inherit;font:600 18px var(--font-display);position:relative}
.themes button span{display:block;font:italic 21px Georgia;color:var(--color-primary);margin-bottom:30px}
.themes button:hover,.themes button[aria-pressed=true]{border-color:var(--color-primary);background:#fbefe3}
.themes .tick{position:absolute;right:16px;top:24px;color:var(--color-primary)}
.actions{display:flex;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:18px}
.actions .el-button{margin:0}
.actions .el-button:first-child{margin-right:auto}
article{padding:clamp(20px,5vw,70px);overflow-wrap:anywhere;font:17px/2 var(--font-display)}
.album{display:flex;gap:12px;margin-bottom:28px;break-inside:avoid}
.album>div{flex:1;min-width:0;height:clamp(135px,16vw,208px)}
.album :deep(img){width:100%;height:100%;object-fit:cover;object-position:50% 54%;border-radius:5px}
.imprint{color:var(--color-primary);font:italic 15px Georgia;margin-bottom:32px}
.byline,.sources{font:14px/1.9 var(--font-body);color:var(--text-secondary)}
.byline{padding:16px 0 20px;border-bottom:1px solid var(--line);margin-bottom:24px}
.sources{border-top:1px solid var(--line);padding-top:20px;margin-top:32px}
.sources a{display:inline-block;color:var(--color-primary);margin:8px 24px 0 0}
@media(max-width:650px){.themes{grid-template-columns:1fr 1fr;gap:10px}.themes button{font-size:16px;padding:16px}.themes button span{margin-bottom:16px}}
header,.modes{display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap}
header{margin-bottom:24px}
header .intro{margin:5px 0}
.shelf-link,.modes button{background:none;border:0;color:var(--text-secondary);padding:12px 0}
.shelf-link{color:var(--color-primary);font-weight:600}
.modes{justify-content:start;gap:28px;border-bottom:1px solid var(--line);margin-bottom:22px}
.modes [aria-pressed=true]{color:var(--color-primary);box-shadow:0 2px var(--color-primary);font-weight:bold}
.project{margin-top:24px}
.themes button span{margin:0 0 22px;font-size:26px}
.themes button:nth-child(3n+2) span{color:#456756}
.themes button:nth-child(3n) span{color:#986b24}
.editor{padding:22px;margin-bottom:20px;display:grid;gap:15px;color:var(--text-secondary)}
.shelf{display:grid;grid-template-columns:repeat(auto-fill,minmax(185px,1fr));gap:22px;margin-top:24px}
.volume{display:flex;flex-direction:column;align-items:flex-start;gap:18px;background:#32564e;color:#fff6df;padding:22px 18px 20px 28px;box-shadow:inset 8px 0 #0002,inset 10px 0 #fff2,0 6px 12px #342a191a;border:none;border-radius:3px 10px 10px 3px;width:100%;min-height:220px;text-align:left;font:20px/1.5 var(--font-display)}
.shelf>div:nth-child(3n+2) .volume{background:#944927}
.shelf>div:nth-child(3n) .volume{background:#42516a}
.volume b{overflow-wrap:anywhere;display:-webkit-box;-webkit-line-clamp:3;-webkit-box-orient:vertical;overflow:hidden}
.volume small{font:italic 14px Georgia;color:#efdbb6}
.volume small:last-child{margin-top:auto}
.volume:hover{transform:translateY(-3px)}
@media(max-width:650px){.shelf{grid-template-columns:repeat(2,minmax(0,1fr));gap:12px}.volume{font-size:16px;padding:18px 12px 18px 20px;min-height:190px}}
@media print{
  .editor{display:none}
  .actions,.sources{display:none}
  article{background:white;box-shadow:none;border:0;padding:0}
  .story{max-width:none}
}
</style>
