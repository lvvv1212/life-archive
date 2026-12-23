<template>
  <el-config-provider :locale="zhCn">
    <router-view :key="$route.meta.noAuth ? $route.path : 'archive'" />
  </el-config-provider>
</template>

<script setup lang="ts">
import zhCn from 'element-plus/es/locale/lang/zh-cn'
</script>
