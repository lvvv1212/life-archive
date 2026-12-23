import type { InternalAxiosRequestConfig } from 'axios'

import type {Draft} from './story'
import type {Memory} from './memory'

import {album} from '@/utils/album'

const samples = [
  ['2026-11-16','图书馆前的银杏又黄了','大学的最后一个秋天，和同学去图书馆还书。夹在书里的银杏叶，原来是去年这个时候捡的。','杭州','温馨','daily','campus'],
  ['2026-07-21','骑过盛夏的海岸线','和朋友租了两辆自行车，沿着海边一路骑到灯塔。旅行回来以后，最想念的竟然是一路的风声。','厦门','开心','travel','coast'],
  ['2026-06-12','海边开来的慢车','从坡道上走下来，刚好碰见一列红色的小火车。我们坐在路边，等它再开回来。','镰仓','平静','travel','train'],
  ['2026-05-02','在湖边等一场日落','第一次和朋友一起露营。带了两把椅子，一壶热茶，等到雪山一点点变成粉色。','川西','平静','travel','lake'],
  ['2026-04-18','雨停后的最后一圈','晚自习前去跑步，刚跑过弯道，操场上的积水就映出了一片橘红色的天。','杭州','开心','daily','track'],
  ['2026-03-08','旧相册里的灵感','第一次给奶奶看我做的相册项目。她指着照片说，那年春天，门前的桃树刚好开花。','杭州','兴奋','study'],
  ['2025-12-31','宿舍里的跨年火锅','四个人凑了一顿火锅晚餐，最后一颗鱼丸留给了刚下实验课的室友。','杭州','开心','diary','hotpot'],
  ['2025-09-12','社团招新的雨天','大学摄影社第一次办展。同学撑着伞，排队看我们洗出来的照片。','杭州','感动','diary'],
  ['2025-04-26','第一次跑完十公里','最后一段朋友陪我一起跑。冲过终点才想起来，忘了关手表。','杭州','开心','thought'],
  ['2024-09-01','写给开学的自己','大学报到。搬进宿舍才发现，我们都忘了带剪刀，四个人传着一把钥匙拆纸箱。','杭州','兴奋','diary'],
]
const seed = ():Memory[] => samples.map(([date,title,body,location,emotion,memoryType,photo],i) => {
  const time = date+'T16:20:00'
  return {id:samples.length-i, title:title!, location:location!, emotion:emotion!, memoryType:memoryType!,
    createdAt:time, eventTime:time, fileType:photo?'image':'text',
    ...(photo ? {fileUrl:album[photo],description:body} : {content:body})}
})
let rows = seed()
const books=new Map<string,Draft & {date:string}>()
let bookId=0
const free = (item:Memory) => { if(item.fileUrl?.startsWith('blob:')) URL.revokeObjectURL(item.fileUrl) }
export function resetDemo(){
  books.clear()
  rows.forEach(free)
  rows=seed()
}

const themes:Record<string,string> = {
  我的大学生活:'大学 图书馆 同学 宿舍 社团', 我的旅行回忆:'旅行 海边 露营',
  我的成长故事:'第一次 成长 比赛', 我的美食之旅:'美食 火锅 晚餐', 珍贵的友情:'同学 朋友 室友', 我的学习之路:'学习 课程 考试 图书馆 项目',
}
const body = (m:Memory) => m.content || m.description || ''
function searchable(m:Memory){
  return [m.title,m.content,m.description,m.location,m.emotion,m.tags,m.eventTime,m.memoryType==='travel'?'旅行':''].join(' ').toLowerCase()
}
function matches(query:string) {
  const q=query.toLowerCase().trim()
  const tokens=themes[q]?.split(' ') || [q]
  if(!themes[q]) {
    for(let i=0;i<q.length-1;i++) tokens.push(q.slice(i,i+2))
  }
  return rows.filter(m=> tokens.some(t=>searchable(m).includes(t)))
    .sort((a,b)=>b.eventTime.localeCompare(a.eventTime))
}
const source=({id,title,fileType,fileUrl}:Memory)=>({id,title,photo:fileType==='image'?fileUrl:undefined})
function count(key:(m:Memory)=>string) {
  const counts=new Map<string,number>()
  for(const m of rows){
    const k=key(m)
    if(k) counts.set(k,(counts.get(k) || 0)+1)
  }
  return Array.from(counts,([name,value])=>({name,value})).sort((a,b)=>a.name.localeCompare(b.name))
}

// 仅由体验模式的 Axios adapter 调用。所有写操作都只修改本页内存。
export function respond({url,method,data,params}:InternalAxiosRequestConfig) {
  if(url==='/books'||url?.startsWith('/books/')){
    const id=url.split('/')[2]
    if(method==='get' && !id) return Array.from(books,([id,b])=>({id,title:b.title,date:b.date})).reverse()
    if(method==='post'){
      const key=id||String(++bookId)
      books.delete(key)
      books.set(key,{...data,date:new Date().toLocaleDateString('sv-SE')})
      return {id:key}
    }
    if(method==='delete')return books.delete(id!)
    const book=books.get(id!)!
    const sources=book.ids.flatMap(key=>rows.filter(m=>m.id===key).map(source))
    return {...book,id,sources}
  }
  switch(url) {
    case '/memory/stats': return {total:rows.length}
    case '/memory/list': {
      const {keyword,memoryType,page=1,size=12,withTotal}=params
      const filtered=rows.filter(m=>(!memoryType||m.memoryType===memoryType) &&
        (!keyword||searchable(m).includes(keyword.toLowerCase())))
      const items=filtered.slice((page-1)*size,page*size)
      return withTotal?{items,total:filtered.length}:items
    }
    case '/memory/text':
    case '/memory/upload': {
      const form=data instanceof FormData?Object.fromEntries(data):data
      const {file,...fields}=form
      const createdAt=new Date().toISOString()
      const item={...fields,id:Date.now(),createdAt,eventTime:fields.eventTime||createdAt,
        fileType:file?(file.type.startsWith('video')?'video':'image'):'text',
        fileUrl:file?URL.createObjectURL(file):undefined}
      rows.unshift(item)
      return item
    }
    case '/timeline/list':
      return count(m=>m.eventTime.slice(0,4)).map(({name,value})=>({
        year:Number(name),count:value,
        events:rows.filter(m=>m.eventTime.startsWith(name)).sort((a,b)=>a.eventTime.localeCompare(b.eventTime))
          .map(m=>({...m,memoryId:m.id,time:m.eventTime.slice(0,10),description:body(m),
            image:m.fileType==='image'?m.fileUrl:null,tags:m.tags?.split(',')||[]}))
      }))
    case '/assistant/chat': {
      const q:string=data.question
      const trip = /(?:最近一次|上一次|第一次)旅行/.test(q)
      const hits = trip ? matches('旅行') : matches(q)
      const top = trip && q.includes('第一次') ? hits.slice(-1) : hits.slice(0,trip?1:3)
      return {answer:top.length?top.map(m=>m.eventTime.slice(0,10)+' · '+m.title+'\n'+body(m)).join('\n\n'):
        '没有找到相关记忆，可以试试地点、心情或标题里的关键词。',sources:top.map(source)}
    }
    case '/story/generate': {
      const hits=matches(data.theme).slice(0,10).reverse()
      const content=hits.map(m=>'## '+m.eventTime.slice(0,10)+'  '+m.location+'\n\n**'+m.title+'**\n\n'+body(m)).join('\n\n')
      return {title:'《'+data.theme+'》',content,wordCount:content.replace(/[\s*#]/g,'').length,
        memoryCount:hits.length,sources:hits.map(source),mode:'template'}
    }
    case '/stats/dashboard':
      return { totalMemories:rows.length, locationStats:count(m=>m.location),emotionStats:count(m=>m.emotion),
        typeStats:count(m=>m.memoryType),yearlyStats:count(m=>m.eventTime.slice(0,4)).map(x=>({year:x.name,count:x.value})),
        monthlyStats:count(m=>m.eventTime.slice(0,7)).map(x=>({month:x.name,count:x.value})),
        recentMemories:rows.slice(0,5).map(m=>({...m,type:m.memoryType,date:m.eventTime})) }
    default: {
      const id=Number(url==='/ai/analyze'?data.memoryId:url?.split('/').pop())
      const item=rows.find(m=>m.id===id)
      if(!item) throw new Error('找不到这条示例记忆')
      if(url==='/ai/analyze'){
        item.aiSummary=body(item).split('。')[0] || item.title
        item.tags=[item.location,item.emotion].filter(Boolean).join(',')
      }
      if(method==='put') Object.assign(item,data)
      if(method==='delete'){ free(item); rows=rows.filter(m=>m.id!==id) }
      return {...item}
    }
  }
}
