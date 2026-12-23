import axios from 'axios'
import { isDemo, removeToken } from '@/utils/auth'
import { ElMessage } from 'element-plus'

const request = axios.create({
  baseURL: '/api',
  timeout: 90000,
})

// 请求拦截器
request.interceptors.request.use(
  (config) => {
    if (isDemo() && !config.url?.startsWith('/user/')) {
      config.transformRequest = data => data
      config.adapter = async request => {
        const { respond } = await import('./demo')
        return {data:{code:200, data:respond(request)},status:200,statusText:'OK',headers:{},config:request}
      }
      return config
    }
    const token = localStorage.getItem('token')
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => {
    return Promise.reject(error)
  }
)

// 响应拦截器
request.interceptors.response.use(
  (response) => {
    if (response.config.responseType==='blob') return response
    const res = response.data
    if (res.code !== 200) {
      ElMessage.error(res.message || '请求失败')
      return Promise.reject(new Error(res.message || '请求失败'))
    }
    return res
  },
  (error) => {
    if (error.response?.status === 401) {
      removeToken()
      window.location.href = '/login'
    }
    if(error.config?.responseType==='blob') return Promise.reject(error)
    ElMessage.error(error.response?.data?.message || (error.response?.status >= 500 || !error.response ? '服务暂时无法连接，请检查后端或使用示例档案' : '请求失败，请重试'))
    return Promise.reject(error)
  }
)

export default request
