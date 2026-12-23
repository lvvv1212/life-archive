import { createApp } from 'vue'
import {
  ElButton, ElCol, ElConfigProvider, ElDatePicker, ElDialog, ElDivider, ElEmpty,
  ElForm, ElFormItem, ElIcon, ElInput, ElLoading, ElOption, ElPagination,
  ElRadioButton, ElRadioGroup, ElRow, ElSelect, ElSkeleton, ElTabPane, ElTable,
  ElTableColumn, ElTabs, ElTag, ElUpload,
} from 'element-plus'
import 'element-plus/dist/index.css'
import './styles/design-system.css'
import './styles/effects.css'
import App from './App.vue'
import router from './router'

const app = createApp(App)
for (const component of [
  ElButton, ElCol, ElConfigProvider, ElDatePicker, ElDialog, ElDivider, ElEmpty,
  ElForm, ElFormItem, ElIcon, ElInput, ElOption, ElPagination, ElRadioButton,
  ElRadioGroup, ElRow, ElSelect, ElSkeleton, ElTabPane, ElTable, ElTableColumn,
  ElTabs, ElTag, ElUpload,
]) app.component(component.name!, component)
app.use(ElLoading)
// 其他标签页切换账号时，清掉当前页面缓存的对话、文章和媒体。
window.addEventListener('storage', event => {
  if (event.key === 'token' || event.key === null) window.location.reload()
})
app.use(router)
app.mount('#app')
