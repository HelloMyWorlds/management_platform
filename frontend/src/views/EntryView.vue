<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import BillEntryForm from '../components/BillEntryForm.vue'

const route = useRoute()
const billId = computed(() => route.params.id ?? null)
</script>

<template>
  <BillEntryForm :bill-id="billId" layout="page" heading-id="page-title" />
</template>
