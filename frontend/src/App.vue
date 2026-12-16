<script setup>
import { onMounted } from 'vue'
import ToastHost from './components/ToastHost.vue'
import { startTradeBadgePolling } from './utils/tradeBadge'

onMounted(() => {
  if (localStorage.getItem('token')) {
    startTradeBadgePolling()
  }
})
</script>

<template>
  <router-view />
  <ToastHost />
</template>
