<template>
  <div class="reading">
    <template v-for="(line,i) in lines" :key="i">
      <component :is="line.tag" v-if="line.text">
        <template v-for="(part,j) in line.text.split('**')" :key="j">
          <strong v-if="j%2">{{ part }}</strong><template v-else>{{ part }}</template>
        </template>
      </component>
    </template>
  </div>
</template>
<script setup lang="ts">
import { computed } from 'vue'
const props=defineProps<{text:string}>()
// 仅解析常用排版符号，用户输入和模型输出都由 Vue 转义。
const lines=computed(()=>props.text.split(/\r?\n/).map(line=>{
  const tag=/^#{1,6} /.test(line)?'h3':line.startsWith('> ')?'blockquote':'p'
  return {tag,text:line.replace(/^(#{1,6}|>) /,'').replace(/^[-*] /,'• ')}
}))
</script>
<style scoped>
.reading{overflow-wrap:anywhere}
p+p{margin-top:.6em}
h3{margin:1.4em 0 .6em;font-size:1.15em;break-after:avoid}
blockquote{border-left:2px solid var(--color-primary);padding-left:1em;margin:.6em 0}
</style>
