<template>
  <div class="qr-box" :style="{ width: `${size + 24}px`, height: `${size + 24}px` }">
    <img v-if="dataUrl" :src="dataUrl" alt="课堂签到二维码" />
    <div v-else class="qr-placeholder">{{ error || '二维码生成中…' }}</div>
  </div>
</template>

<script setup>
import QRCode from 'qrcode'
import { ref, watch } from 'vue'

const props = defineProps({
  value: { type: String, required: true },
  size: { type: Number, default: 220 }
})

const dataUrl = ref('')
const error = ref('')

watch(
  () => [props.value, props.size],
  async ([value, size]) => {
    if (!value) {
      dataUrl.value = ''
      return
    }
    try {
      dataUrl.value = await QRCode.toDataURL(value, {
        width: size,
        margin: 1,
        errorCorrectionLevel: 'M',
        color: { dark: '#111827', light: '#ffffff' }
      })
      error.value = ''
    } catch {
      dataUrl.value = ''
      error.value = '二维码生成失败'
    }
  },
  { immediate: true }
)
</script>

<style scoped>
.qr-box {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 12px;
  background: #fff;
  border: 1px solid var(--color-border);
  border-radius: 12px;
}

.qr-box img {
  width: 100%;
  height: 100%;
  display: block;
}

.qr-placeholder {
  color: var(--color-text-weak);
  font-size: 13px;
  text-align: center;
}
</style>
