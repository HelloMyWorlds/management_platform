<script setup>
import { dismissToast, toastState } from '../toast'
</script>

<template>
  <p class="visually-hidden">屏幕朗读提示</p>
  <div id="toast-live" class="visually-hidden" aria-live="polite"></div>
  <div id="toast-region" class="toasts" popover="manual" role="region" aria-label="操作结果">
    <article
      v-for="item in toastState.items"
      :id="`toast-${item.id}`"
      :key="item.id"
      class="toast"
      :class="{ 'toast--err': item.tone === 'err' }"
    >
      <div class="toast__row">
        <p>{{ item.message }}</p>
        <button class="button toast__close" type="button" @click="dismissToast(item.id)">关闭</button>
      </div>
    </article>
  </div>
</template>
