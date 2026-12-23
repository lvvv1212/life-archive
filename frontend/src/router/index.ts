import {offline} from '@/utils/album'
import { createRouter, createWebHistory, createWebHashHistory } from 'vue-router'
import { isLoggedIn,isDemo } from '@/utils/auth'

const router = createRouter({
  history: offline?createWebHashHistory():createWebHistory(import.meta.env.BASE_URL),
  scrollBehavior: () => ({ top: 0 }),
  routes: [
    {
      path: '/',
      redirect: '/home',
    },
    {
      path: '/login',
      name: 'Login',
      component: () => import('@/views/Login.vue'),
      meta: { title: '登录', noAuth: true },
    },
    {
      path: '/register',
      name: 'Register',
      component: () => import('@/views/Login.vue'),
      props: { register:true },
      meta: { title: '注册', noAuth: true },
    },
    {
      path: '/',
      component: () => import('@/layout/MainLayout.vue'),
      children: [
        {
          path: 'home',
          name: 'Home',
          component: () => import('@/views/Home.vue'),
          meta: { title: '首页' },
        },
        {
          path: 'memories',
          name: 'Memories',
          component: () => import('@/views/Memories.vue'),
          meta: { title: '记忆库' },
        },
        {
          path: 'upload',
          name: 'Upload',
          component: () => import('@/views/Upload.vue'),
          meta: { title: '记录记忆' },
        },
        {
          path:'calendar',
          name:'Calendar',
          component:()=>import('@/views/Calendar.vue'),
          meta:{title:'记忆日历'},
        },
        {
          path: 'timeline',
          name: 'Timeline',
          component: () => import('@/views/Timeline.vue'),
          meta: { title: '人生时间轴' },
        },
        {
          path: 'assistant',
          name: 'Assistant',
          component: () => import('@/views/Assistant.vue'),
          meta: { title: '记忆助手' },
        },
        {
          path:'cinema', name:'Cinema', component:()=>import('@/views/Studio.vue'), props:{cinema:true}, meta:{title:'时光影院'},
        },
        {
          path:'postcards', name:'Postcards', component:()=>import('@/views/Studio.vue'), meta:{title:'时光明信片'},
        },
        {
          path:'shelf', name:'Shelf', component:()=>import('@/views/Story.vue'), props:{shelf:true}, meta:{title:'个人书架'},
        },
        {
          path: 'story',
          name: 'Story',
          component: () => import('@/views/Story.vue'),
          meta: { title: '回忆成书' },
        },
        {
          path: 'stats',
          name: 'Stats',
          component: () => import('@/views/Stats.vue'),
          meta: { title: '数据分析' },
        },
      ],
    },
  ],
})

// 路由守卫
router.beforeEach((to, _from, next) => {
  document.title = String(to.meta.title || '人生档案') + ' · LifeArchive'

  if (to.meta.noAuth && isDemo()) {
    return next('/home')
  }
  if (to.meta.noAuth) {
    return next()
  }

  if (!isLoggedIn()) {
    return next('/login')
  }

  next()
})

export default router
