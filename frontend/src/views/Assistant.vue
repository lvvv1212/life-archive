<template>
  <div class="assistant-page">
    <div class="chat-container" ref="chatBox">
      <div v-if="!msgs.length" class="welcome">
        <img width="58" src="/favicon.svg" alt=""/>
        <h2>记忆助手</h2>
        <p>{{ demo?'示例档案使用本地关键词检索。试着问问小满的旅行。':'向档案提问，点开引用即可查看原文。启用在线 AI 时，问题、近期对话和相关文字可能发送给 DeepSeek。' }}</p>
        <div class="suggest-row">
          <el-button v-for="q in tips" :key="q" class="suggest-btn" @click="send(q)">{{ q }}</el-button>
        </div>
      </div>

      <div v-for="(m,i) in msgs" :key="i" class="msg-row" :class="m.role">
        <div class="msg-avatar">{{ m.role==='user'?'👤':'🤖' }}</div>
        <div class="msg-bubble-wrap">
          <div class="msg-bubble" :class="m.role">
            <ReadingText :text="m.content"/>
            <div v-if="m.sources?.length" class="msg-src">
              <el-divider/>
              <span class="src-title">参考记忆</span>
              <router-link v-for="s in m.sources" :key="s.id" :to="{path:'/memories',query:{id:s.id}}">{{s.title}} ↗</router-link>
            </div>
          </div>
          <button class="msg-del-btn" @click="delMsg(i)" title="删除这条消息">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M3 6h18"/><path d="M8 6V4a2 2 0 012-2h4a2 2 0 012 2v2"/><path d="M19 6l-1 14a2 2 0 01-2 2H8a2 2 0 01-2-2L5 6"/></svg>
          </button>
        </div>
      </div>

      <div v-if="thinking" class="msg-row assistant">
        <div class="msg-avatar">🤖</div>
        <div class="msg-bubble assistant thinking">思考中<span class="dots">...</span></div>
      </div>
    </div>

    <div class="input-bar">
      <div class="input-top-actions" v-if="msgs.length">
        <el-button text size="small" class="clear-all-btn" :disabled="thinking" @click="clearAll">
          <el-icon><Delete /></el-icon> 清空对话
        </el-button>
      </div>
      <el-input v-model="input" placeholder="问点关于你的事..." @keydown.enter.exact="enter" resize="none" :rows="2" type="textarea"/>
      <div class="input-foot">
        <span>Enter 发送</span>
        <el-button class="btn-primary" :disabled="!input.trim()||thinking" :loading="thinking" @click="send()">
          <el-icon><Promotion /></el-icon> 发送
        </el-button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, nextTick } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Promotion, Delete } from '@element-plus/icons-vue'
import { chatApi } from '@/api/assistant'
import ReadingText from '@/components/ReadingText.vue'
import {isDemo} from '@/utils/auth'
const demo=isDemo()
function enter(e:KeyboardEvent){
  if(e.isComposing) return
  e.preventDefault()
  send()
}

const msgs = ref<Array<{role:string;content:string;sources?:any[]}>>([])
const input = ref('');const thinking = ref(false);const chatBox = ref<HTMLElement>()

const tips=demo?['我最近一次旅行是什么时候？','大学生活','开心','图书馆']:['我最近一次旅行是什么时候？','总结一下我的大学生活','去年最开心的一件事是什么？']

const send = async (text?: string) => {
  const t = (text || input.value).trim(); if (!t || thinking.value) return
  input.value=''; msgs.value.push({role:'user',content:t});scroll()
  thinking.value=true
  try {
    const history = msgs.value.slice(-13,-1).map(m=>({role:m.role,content:m.content}))
    const r:any = await chatApi(t, history)
    msgs.value.push({role:'assistant',content:r.data.answer||'抱歉，无法回答。',sources:r.data.sources||[]})
  } catch (e:any) { msgs.value.push({role:'assistant',content:'抱歉，系统忙，请稍后再试。'});ElMessage.error(e?.message) }
  finally { thinking.value=false;scroll() }
}

const delMsg = (idx: number) => { msgs.value.splice(idx, 1); ElMessage.success('已删除') }

const clearAll = async () => {
  try {
    await ElMessageBox.confirm('确定清空所有对话记录吗？', '清空对话', { type: 'warning', confirmButtonText: '确定', cancelButtonText: '取消' })
    msgs.value = []; ElMessage.success('对话已清空')
  } catch { /* 取消 */ }
}

const scroll = async () => { await nextTick(); chatBox.value&&(chatBox.value.scrollTop=chatBox.value.scrollHeight) }
</script>

<style scoped>
.assistant-page{display:flex;flex-direction:column;height:calc(100vh - 60px - 48px);max-width:780px;margin:0 auto}
.chat-container{flex:1;overflow-y:auto;padding:20px 0}
.welcome{text-align:center;padding:60px 20px}
.welcome-icon-wrap{margin-bottom:16px}
.welcome h2{font-family:var(--font-display);color:var(--text-primary);margin-bottom:6px}
.welcome p{color:var(--text-muted);margin-bottom:20px;font-size:14px}
.suggest-row{display:flex;flex-wrap:wrap;justify-content:center;gap:8px}
.suggest-btn{border-radius:20px;border:1px solid rgba(200,160,120,0.25);color:var(--color-primary-dark);font-size:13px;background:var(--bg-card)}
.suggest-btn:hover{background:rgba(232,137,75,0.06);border-color:var(--color-primary)}

.msg-row{display:flex;gap:10px;margin-bottom:18px;padding:0 12px}
.msg-row.user{flex-direction:row-reverse}
.msg-avatar{width:34px;height:34px;border-radius:50%;display:flex;align-items:center;justify-content:center;font-size:18px;background:rgba(232,137,75,0.06);flex-shrink:0}

/* 信纸气泡 */
.msg-bubble-wrap{display:flex;align-items:center;gap:4px;max-width:75%}
.msg-row.user .msg-bubble-wrap{flex-direction:row-reverse}
.msg-bubble{width:100%;padding:12px 15px;border-radius:12px;font-size:14px;line-height:1.6}
.msg-bubble.user{
  background: linear-gradient(135deg, #E8F0FE 0%, #F0F4FF 100%);
  border: 1px solid rgba(100,140,200,0.15);
  color: var(--text-primary);
  border-bottom-right-radius: 2px;
}
.msg-bubble.assistant{
  background: var(--bg-card);
  border: 1px solid rgba(200,160,120,0.15);
  border-bottom-left-radius: 2px;
  position: relative;
}
/* 信纸横线 */
.msg-bubble.assistant::before {
  content: '';
  position: absolute; inset: 0;
  background: repeating-linear-gradient(
    0deg, transparent, transparent 27px, rgba(200,160,120,0.06) 27px, rgba(200,160,120,0.06) 28px
  );
  pointer-events: none; border-radius: inherit;
}
.msg-bubble.thinking{color:var(--text-muted)}

.msg-del-btn{
  display:flex;align-items:center;justify-content:center;
  width:26px;height:26px;border-radius:50%;border:none;
  background:transparent;color:var(--text-muted);cursor:pointer;
  opacity:0;transition:opacity 0.2s,background 0.2s,color 0.2s;flex-shrink:0
}
.msg-bubble-wrap:hover .msg-del-btn{opacity:1}
.msg-del-btn:hover{background:rgba(245,108,108,0.1);color:#f56c6c}

.msg-src{font-size:12px;position:relative;z-index:1}
.src-title{color:var(--text-muted)}

.input-bar{background:var(--bg-card);border-top:1px solid rgba(200,160,120,0.1);padding:12px 16px;border-radius:0 0 var(--radius-lg) var(--radius-lg)}
.input-top-actions{display:flex;justify-content:flex-end;margin-bottom:8px}
.clear-all-btn{color:var(--text-muted);font-size:12px;padding:4px 8px}
.clear-all-btn:hover{color:#f56c6c}
.input-foot{display:flex;justify-content:space-between;align-items:center;margin-top:8px}
.input-foot span{color:var(--text-muted);font-size:12px}
:deep(.el-textarea__inner){border-radius:var(--radius-md);border-color:rgba(200,160,120,0.15)}
:deep(.el-textarea__inner:focus){border-color:var(--color-primary-light);box-shadow:0 0 0 2px rgba(232,137,75,0.12)}
.msg-src a{display:block;overflow-wrap:anywhere;color:var(--color-primary);padding:5px 0}
.msg-bubble{min-width:0;overflow-wrap:anywhere}
.suggest-row .el-button{margin:0}
.welcome h2{margin-top:12px;font-size:26px}
.welcome p{max-width:540px;line-height:1.8;margin:12px auto 24px}
.assistant-page{height:calc(100dvh - 142px);min-height:440px}
@media(max-width:900px){.assistant-page{height:calc(100dvh - 170px)}.welcome{padding:18px 4px}.msg-del-btn{opacity:1}.msg-bubble-wrap{max-width:84%}.msg-row{padding:0}}
</style>