<script setup>
import { ref, onBeforeUnmount } from 'vue'
import { reverseGeocode } from '../api'
import { toastSuccess, toastError } from '../utils/toast'

/**
 * 地址输入框旁的「定位当前位置」快捷按钮。
 * 浏览器 Geolocation 只给经纬度，交给后端转坐标系并调高德逆地理编码，拿到大致地址。
 * 规则：
 *   - 只在用户点击时申请定位权限，绝不在打开表单时自动弹权限框
 *   - 地址为空：直接填入；地址已有内容：不覆盖，先给候选由用户确认是否替换
 *   - 定位到的通常只到道路/小区，填完会提示用户补门牌号 / 楼栋
 *   - 坐标只用于本次请求，不保存
 */
const props = defineProps({
  modelValue: { type: String, default: '' },
  maxLength: { type: Number, default: 200 }
})
const emit = defineEmits(['update:modelValue'])

const locating = ref(false)
const candidate = ref('')
/* 弹窗可能在定位过程中被关闭：卸载后不要再写回表单 / 弹提示 */
let disposed = false
onBeforeUnmount(() => { disposed = true })

function getPosition () {
  return new Promise((resolve, reject) => {
    navigator.geolocation.getCurrentPosition(resolve, reject, {
      enableHighAccuracy: true,
      timeout: 10000,
      maximumAge: 60000
    })
  })
}

function applyAddress (value) {
  emit('update:modelValue', value.slice(0, props.maxLength))
}

function accuracyText (accuracy) {
  if (!accuracy || accuracy <= 0) return ''
  if (accuracy >= 1000) return `，定位精度约 ${(accuracy / 1000).toFixed(1)} 公里`
  return `，定位精度约 ${Math.round(accuracy)} 米`
}

async function locate () {
  if (locating.value) return
  if (!('geolocation' in navigator)) {
    return toastError('当前浏览器不支持定位，请手动填写地址')
  }
  // 浏览器只在 HTTPS 或 localhost 下允许定位，局域网 http 页面会被直接拒绝
  if (window.isSecureContext === false) {
    return toastError('当前页面不是 HTTPS / localhost，浏览器不允许定位，请手动填写地址')
  }

  locating.value = true
  candidate.value = ''
  try {
    let pos
    try {
      pos = await getPosition()
    } catch (err) {
      if (disposed) return
      if (err && err.code === 1) {
        toastError('定位权限被拒绝，可在浏览器地址栏重新允许，或手动填写地址')
      } else if (err && err.code === 3) {
        toastError('定位超时，请重试或手动填写地址')
      } else {
        toastError('暂时无法获取当前位置，请手动填写地址')
      }
      return
    }
    if (disposed) return

    let data
    try {
      data = await reverseGeocode(pos.coords.latitude, pos.coords.longitude)
    } catch {
      return // 后端 / 网络错误由 api 拦截器统一提示
    }
    if (disposed) return

    const address = String(data?.address || '').trim()
    if (!address) {
      toastError('没有解析到地址，请手动填写')
      return
    }

    const current = (props.modelValue || '').trim()
    const accuracy = accuracyText(pos.coords.accuracy)
    if (!current) {
      applyAddress(address)
      toastSuccess(`已填入当前位置的大致地址${accuracy}，请补充门牌号 / 楼栋`)
    } else if (current === address) {
      toastSuccess('定位地址与当前内容一致，请核对门牌号')
    } else {
      candidate.value = address
      toastSuccess('已获取当前位置地址，请确认是否替换')
    }
  } finally {
    locating.value = false
  }
}

function useCandidate () {
  if (!candidate.value) return
  applyAddress(candidate.value)
  candidate.value = ''
  toastSuccess('已填入定位地址，请补充门牌号 / 楼栋')
}

function dismissCandidate () {
  candidate.value = ''
}
</script>

<template>
  <div class="loc">
    <div class="loc-row">
      <button type="button" class="loc-btn" :disabled="locating" @click="locate">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
          <path d="M12 21s7-6.1 7-11a7 7 0 1 0-14 0c0 4.9 7 11 7 11Z" />
          <circle cx="12" cy="10" r="2.5" />
        </svg>
        {{ locating ? '定位中…' : '定位当前位置' }}
      </button>
      <span class="loc-tip">仅用于填入地址，不保存位置</span>
    </div>

    <div v-if="candidate" class="loc-offer" role="status">
      <p class="loc-offer-txt">定位到：{{ candidate }}</p>
      <div class="loc-offer-actions">
        <button type="button" class="loc-use" @click="useCandidate">替换为这个地址</button>
        <button type="button" class="loc-keep" @click="dismissCandidate">保留原地址</button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.loc { margin-top: 8px; }
.loc-row { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; }
.loc-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 5px 11px;
  border-radius: 999px;
  border: 1px solid rgba(0, 0, 0, .12);
  background: #fff;
  color: #3f3f46;
  font: inherit;
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
  cursor: pointer;
  transition: all .18s ease;
}
.loc-btn:hover:not(:disabled) { border-color: rgba(0, 0, 0, .35); background: #fafafa; }
.loc-btn:disabled { opacity: .6; cursor: default; }
.loc-btn svg { width: 13px; height: 13px; flex: none; }
.loc-tip { font-size: 11px; color: #a1a1aa; }

.loc-offer {
  margin-top: 8px;
  padding: 9px 11px;
  border-radius: 10px;
  background: #eef6ff;
  border: 1px solid #d5e6f8;
}
.loc-offer-txt { margin: 0; font-size: 12px; color: #2b5c96; line-height: 1.5; word-break: break-word; }
.loc-offer-actions { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 7px; }
.loc-use, .loc-keep {
  padding: 3px 10px;
  border-radius: 999px;
  font: inherit;
  font-size: 11.5px;
  cursor: pointer;
}
.loc-use { border: 1px solid #2b5c96; background: #2b5c96; color: #fff; font-weight: 600; }
.loc-use:hover { background: #234d80; }
.loc-keep { border: 1px solid #b9d6f2; background: #fff; color: #2b5c96; }
.loc-keep:hover { background: #e3f0ff; }
</style>
