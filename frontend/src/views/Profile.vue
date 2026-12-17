<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import MkpTopNav from '../components/MkpTopNav.vue'
import FosterContactManager from '../components/FosterContactManager.vue'
import PetProfileManager from '../components/PetProfileManager.vue'
import '../assets/mkp/mkp.css'
import '../assets/mkp/mkp-pages.css'
import {
  getProfile,
  updateProfile,
  uploadAvatar,
  getUserReviews,
  getUnreadCount
} from '../api'
import { fmtTime, initials } from '../utils/constants'
import { toastSuccess, toastError } from '../utils/toast'

/* ================================================================
   个人中心（桌面端）
   - 版式：形象卡 + 资料设置 + 我的宠物 + 常用寄养信息 + 收到的评价
   - 数据：/api/user/profile、/api/review/user/:id
   ================================================================ */
const router = useRouter()

const profile = ref(null)
const edit = ref({ nickname: '', phone: '', avatar: '' })
const saving = ref(false)
const uploading = ref(false)
const reviews = ref([])
const avatarInput = ref(null)
const cropStageRef = ref(null)
const cropImgRef = ref(null)
const crop = ref({
  open: false,
  src: '',
  fileName: '',
  naturalWidth: 0,
  naturalHeight: 0,
  stageSize: 300,
  zoom: 1,
  offsetX: 0,
  offsetY: 0,
  dragging: false,
  startX: 0,
  startY: 0,
  startOffsetX: 0,
  startOffsetY: 0,
  loaded: false
})
let cropObjectUrl = ''
let savedBodyOverflow = ''

/* ready：数据到位前不渲染空态，避免进页面时「空态 → 内容」闪一下 */
const ready = ref(false)
const unread = ref(0)

const myId = Number(localStorage.getItem('userId'))

const isAdmin = computed(() => profile.value?.role === 'ADMIN')

async function load () {
  try {
    const p = await getProfile()
    profile.value = p
    edit.value = { nickname: p.nickname || '', phone: p.phone || '', avatar: p.avatar || '' }
  } catch {
    /* toast 已提示 */
  }
  try {
    reviews.value = (await getUserReviews(myId)) || []
  } catch {
    reviews.value = []
  }
}

/* ================================================================
   头像裁剪
   - 选择图片后先在前端裁成 1:1，再上传裁剪结果
   - 预览区是圆形，和页面最终展示一致
   ================================================================ */
const cropStyle = computed(() => {
  const c = crop.value
  if (!c.loaded || !c.naturalWidth || !c.naturalHeight) return {}
  const base = cropBaseScale()
  const width = c.naturalWidth * base * c.zoom
  const height = c.naturalHeight * base * c.zoom
  return {
    width: `${width}px`,
    height: `${height}px`,
    left: `${(c.stageSize - width) / 2 + c.offsetX}px`,
    top: `${(c.stageSize - height) / 2 + c.offsetY}px`
  }
})

function cropBaseScale () {
  const c = crop.value
  if (!c.naturalWidth || !c.naturalHeight) return 1
  return Math.max(c.stageSize / c.naturalWidth, c.stageSize / c.naturalHeight)
}

function alignCrop () {
  const c = crop.value
  if (!c.naturalWidth || !c.naturalHeight) return
  const base = cropBaseScale()
  const width = c.naturalWidth * base * c.zoom
  const height = c.naturalHeight * base * c.zoom
  const maxX = Math.max(0, (width - c.stageSize) / 2)
  const maxY = Math.max(0, (height - c.stageSize) / 2)
  c.offsetX = Math.min(maxX, Math.max(-maxX, c.offsetX))
  c.offsetY = Math.min(maxY, Math.max(-maxY, c.offsetY))
}

function revokeCropUrl () {
  if (cropObjectUrl) {
    URL.revokeObjectURL(cropObjectUrl)
    cropObjectUrl = ''
  }
}

function openCrop (file) {
  revokeCropUrl()
  cropObjectUrl = URL.createObjectURL(file)
  crop.value = {
    open: true,
    src: cropObjectUrl,
    fileName: file.name || 'avatar.jpg',
    naturalWidth: 0,
    naturalHeight: 0,
    stageSize: cropStageRef.value?.clientWidth || 300,
    zoom: 1,
    offsetX: 0,
    offsetY: 0,
    dragging: false,
    startX: 0,
    startY: 0,
    startOffsetX: 0,
    startOffsetY: 0,
    loaded: false
  }
  savedBodyOverflow = document.body.style.overflow
  document.body.style.overflow = 'hidden'
}

function resetCrop () {
  crop.value.open = false
  crop.value.dragging = false
  revokeCropUrl()
  document.body.style.overflow = savedBodyOverflow
}

function closeCrop () {
  if (uploading.value) return
  resetCrop()
}

function pickAvatar (e) {
  const file = e.target.files?.[0]
  e.target.value = ''
  if (!file) return
  const allowed = ['image/jpeg', 'image/png', 'image/gif', 'image/webp', 'image/bmp']
  if (!allowed.includes(file.type)) {
    toastError('仅支持 JPG、PNG、GIF、WebP、BMP 格式的图片')
    return
  }
  if (file.size > 20 * 1024 * 1024) {
    toastError('图片不能超过 20MB')
    return
  }
  openCrop(file)
}

function onCropImageLoad (e) {
  const c = crop.value
  c.naturalWidth = e.target.naturalWidth
  c.naturalHeight = e.target.naturalHeight
  c.stageSize = cropStageRef.value?.clientWidth || c.stageSize
  c.zoom = 1
  c.offsetX = 0
  c.offsetY = 0
  c.loaded = true
  alignCrop()
}

function setCropZoom (next) {
  const c = crop.value
  c.zoom = Math.min(3, Math.max(1, Number(next) || 1))
  alignCrop()
}

function zoomCropBy (delta) {
  if (!crop.value.loaded) return
  setCropZoom(crop.value.zoom + delta)
}

function onCropZoomInput (e) {
  setCropZoom(e.target.value)
}

function onCropWheel (e) {
  if (!crop.value.loaded || uploading.value) return
  setCropZoom(crop.value.zoom + (e.deltaY < 0 ? 0.08 : -0.08))
}

function onCropPointerDown (e) {
  const c = crop.value
  if (!c.loaded || uploading.value) return
  c.dragging = true
  c.startX = e.clientX
  c.startY = e.clientY
  c.startOffsetX = c.offsetX
  c.startOffsetY = c.offsetY
  cropStageRef.value?.setPointerCapture?.(e.pointerId)
}

function onCropPointerMove (e) {
  const c = crop.value
  if (!c.dragging) return
  c.offsetX = c.startOffsetX + (e.clientX - c.startX)
  c.offsetY = c.startOffsetY + (e.clientY - c.startY)
  alignCrop()
}

function onCropPointerUp (e) {
  const c = crop.value
  if (!c.dragging) return
  c.dragging = false
  try {
    cropStageRef.value?.releasePointerCapture?.(e.pointerId)
  } catch {
    /* ignore */
  }
}

function syncCropStage () {
  const c = crop.value
  if (!c.open || !cropStageRef.value) return
  const next = cropStageRef.value.clientWidth
  if (next && next !== c.stageSize) {
    c.stageSize = next
    alignCrop()
  }
}

function onCropKeydown (e) {
  if (e.key === 'Escape' && crop.value.open) closeCrop()
}

async function confirmCrop () {
  const c = crop.value
  if (!c.loaded || !cropImgRef.value || uploading.value) return
  uploading.value = true
  try {
    const base = cropBaseScale()
    const scale = base * c.zoom
    const displayWidth = c.naturalWidth * scale
    const displayHeight = c.naturalHeight * scale
    const left = (c.stageSize - displayWidth) / 2 + c.offsetX
    const top = (c.stageSize - displayHeight) / 2 + c.offsetY
    const sx = Math.max(0, -left / scale)
    const sy = Math.max(0, -top / scale)
    const cropSize = c.stageSize / scale
    const side = 512
    const canvas = document.createElement('canvas')
    canvas.width = side
    canvas.height = side
    const ctx = canvas.getContext('2d')
    if (!ctx) throw new Error('canvas unavailable')
    ctx.fillStyle = '#ffffff'
    ctx.fillRect(0, 0, side, side)
    ctx.drawImage(cropImgRef.value, sx, sy, cropSize, cropSize, 0, 0, side, side)
    const blob = await new Promise((resolve, reject) => {
      canvas.toBlob(b => (b ? resolve(b) : reject(new Error('crop failed'))), 'image/jpeg', 0.92)
    })
    const file = new File([blob], `avatar-${Date.now()}.jpg`, { type: 'image/jpeg' })
    let data
    try {
      data = await uploadAvatar(file)
    } catch {
      /* 接口错误已由 axios 拦截器提示，保留裁剪框便于重试 */
      return
    }
    const url = data?.url || ''
    if (url) {
      edit.value.avatar = url
      localStorage.setItem('avatar', url)
      toastSuccess('头像已更新')
    }
    resetCrop()
  } catch {
    toastError('头像裁剪失败，请重试')
  } finally {
    uploading.value = false
  }
}

async function save () {
  saving.value = true
  try {
    await updateProfile({
      nickname: edit.value.nickname.trim() || profile.value?.nickname,
      phone: edit.value.phone,
      avatar: edit.value.avatar
    })
    localStorage.setItem('nickname', edit.value.nickname.trim())
    localStorage.setItem('avatar', edit.value.avatar)
    toastSuccess('资料已保存')
    await load()
  } catch {
    /* toast 已提示 */
  } finally {
    saving.value = false
  }
}

function logout () {
  localStorage.clear()
  router.push('/login')
}

onMounted(async () => {
      await load()
  ready.value = true
  try {
    unread.value = (await getUnreadCount()) || 0
  } catch {
    /* ignore */
  }
})

onMounted(() => {
  window.addEventListener('resize', syncCropStage)
  window.addEventListener('keydown', onCropKeydown)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', syncCropStage)
  window.removeEventListener('keydown', onCropKeydown)
  revokeCropUrl()
  document.body.style.overflow = savedBodyOverflow
})
</script>

<template>
  <div class="mkp-page pg-profile">
    <div class="bg-layer" aria-hidden="true">
      <div class="blob b1"></div><div class="blob b2"></div><div class="blob b3"></div>
    </div>

    <MkpTopNav active="/profile" :show-search="false" :show-action="false" />

    <main id="pm-main" class="pm-main">
      <div class="pg-wrap">
        <!-- ===== 形象卡 ===== -->
        <section class="pf-hero glass">
          <div class="pf-avatar">
            <img v-if="edit.avatar" :src="edit.avatar" alt="" />
            <template v-else>{{ initials(edit.nickname) }}</template>
            <button class="pf-avatar-btn" type="button" aria-label="更换头像" @click="avatarInput.click()">
              <AppIcon name="image" :size="14" />
            </button>
            <input ref="avatarInput" type="file" accept="image/*" hidden @change="pickAvatar" />
          </div>

          <div class="pf-ident">
            <h1>{{ edit.nickname || '未命名用户' }}</h1>
            <p>
              <span class="mono">@{{ profile?.username || '—' }}</span>
              · 加入于 {{ profile ? fmtTime(profile.createTime) : '—' }}
            </p>
            <div class="pf-tags">
              <span class="badge" :class="isAdmin ? 'badge-blue' : 'badge-amber'">
                {{ isAdmin ? '管理员' : '普通用户' }}
              </span>
            </div>
          </div>

          <div class="pf-actions">
            <router-link class="btn btn-ghost pf-msg" to="/messages">
              <AppIcon name="message" :size="14" />私信
              <i v-if="unread" class="pf-msg-dot">{{ unread > 99 ? '99+' : unread }}</i>
            </router-link>
            <button class="btn btn-ghost pf-logout" type="button" @click="logout">
              <AppIcon name="logout" :size="14" />退出登录
            </button>
            <button class="btn btn-ghost" type="button" @click="avatarInput.click()">
              <AppIcon name="image" :size="14" />更换头像
            </button>
          </div>
        </section>

        <div class="pf-grid">
          <!-- ===== 左列 ===== -->
          <div class="pf-col">
            <section class="pf-card glass">
              <div class="pf-card-head">
                <h3>资料设置</h3>
                <span class="pf-note">昵称与头像会展示在交易与动态里</span>
              </div>

              <label class="fld"><span>昵称</span><input v-model="edit.nickname" placeholder="你的昵称" /></label>
              <label class="fld"><span>手机号</span><input v-model="edit.phone" placeholder="选填" /></label>
              <label class="fld">
                <span>加入时间</span>
                <input :value="profile ? fmtTime(profile.createTime) : '—'" readonly />
              </label>

              <button class="btn btn-dark" type="button" style="width: 100%" :disabled="saving || uploading" @click="save">
                <span v-if="saving" class="sp is-light"></span>
                {{ saving ? '保存中…' : '保存资料' }}
              </button>
            </section>

            <section id="pet-profiles" class="pf-card glass">
              <div class="pf-card-head">
                <h3>我的宠物</h3>
                <span class="pf-note">建档一次，AI 配餐 / 宠物服务共用</span>
              </div>
              <PetProfileManager />
            </section>

          </div>

          <!-- ===== 右列 ===== -->
          <div class="pf-col">
            <section class="pf-card glass">
              <div class="pf-card-head">
                <h3>常用寄养信息</h3>
                <span class="pf-note">申请寄养时可一键填入</span>
              </div>
              <FosterContactManager />
            </section>

            <section class="pf-card glass">
              <div class="pf-card-head">
                <h3>收到的评价</h3>
                <span class="pf-count">{{ reviews.length }}</span>
              </div>

              <div v-if="ready && !reviews.length" class="pg-empty pf-empty">
                <div class="ico" aria-hidden="true"><AppIcon name="star" :size="22" /></div>
                <h4>还没有评价</h4>
                <p>完成交易后，对方可以给你评价</p>
              </div>

              <div v-else class="pf-list">
                <article v-for="r in reviews" :key="r.id" class="pf-review">
                  <div class="pf-stars">
                    <span v-for="n in 5" :key="n" class="pf-star" :class="{ 'is-on': n <= r.rating }">
                      <AppIcon name="star" :size="14" />
                    </span>
                    <span class="pf-review-time">{{ fmtTime(r.createTime) }}</span>
                  </div>
                  <p v-if="r.content" class="pf-review-text">{{ r.content }}</p>
                  <p v-else class="pf-review-text is-muted">对方没有留下文字评价</p>
                </article>
              </div>
            </section>
          </div>
        </div>
      </div>
    </main>

    <footer class="m-page-foot">
      <div class="m-page-foot-inner">
        <span>MKP PET COMMUNITY · 个人中心</span>
          <span>资料仅用于社区展示</span>
      </div>
    </footer>

    <Teleport to="body">
      <div
        v-if="crop.open"
        class="avcrop-mask"
        role="dialog"
        aria-modal="true"
        aria-labelledby="avcrop-title"
        @click.self="closeCrop"
      >
        <div class="avcrop-dialog">
          <div class="avcrop-head">
            <h3 id="avcrop-title">裁剪头像</h3>
            <button class="avcrop-close" type="button" aria-label="关闭" @click="closeCrop">×</button>
          </div>
          <p class="avcrop-tip">拖动图片调整位置，使用滑块缩放。头像会以圆形展示，请把想要的部分放在圆内。</p>

          <div class="avcrop-stage-wrap">
            <div
              ref="cropStageRef"
              class="avcrop-stage"
              @pointerdown="onCropPointerDown"
              @pointermove="onCropPointerMove"
              @pointerup="onCropPointerUp"
              @pointercancel="onCropPointerUp"
              @wheel.prevent="onCropWheel"
            >
              <img
                ref="cropImgRef"
                :src="crop.src"
                :style="cropStyle"
                alt="头像裁剪预览"
                draggable="false"
                @load="onCropImageLoad"
              />
              <div v-if="!crop.loaded" class="avcrop-loading">图片加载中…</div>
            </div>
          </div>

          <div class="avcrop-zoom">
            <button type="button" aria-label="缩小" :disabled="!crop.loaded" @click="zoomCropBy(-0.1)">−</button>
            <input
              type="range"
              min="1"
              max="3"
              step="0.01"
              :value="crop.zoom"
              aria-label="缩放头像"
              :disabled="!crop.loaded"
              @input="onCropZoomInput"
            />
            <button type="button" aria-label="放大" :disabled="!crop.loaded" @click="zoomCropBy(0.1)">+</button>
          </div>

          <div class="avcrop-actions">
            <button class="btn btn-ghost" type="button" :disabled="uploading" @click="closeCrop">取消</button>
            <button class="btn btn-dark" type="button" :disabled="uploading || !crop.loaded" @click="confirmCrop">
              <span v-if="uploading" class="sp is-light"></span>
              {{ uploading ? '上传中…' : '使用这张' }}
            </button>
          </div>
        </div>
      </div>
    </Teleport>
  </div>
</template>

<style scoped>
/* ---------- 形象卡 ---------- */
.pf-hero { padding: 26px 28px; display: flex; align-items: center; gap: 22px; }
.pf-avatar {
  position: relative; width: 88px; height: 88px; border-radius: 50%; flex: none;
  display: grid; place-items: center; font-size: 30px; font-weight: 800; color: #52525b;
  background: linear-gradient(135deg, rgba(254, 243, 199, .95), rgba(219, 234, 254, .95));
  border: 1.5px solid rgba(255, 255, 255, .9);
}
.pf-avatar img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  border-radius: 50%;
  object-fit: cover;
}
.pf-avatar-btn {
  position: absolute; right: -2px; bottom: -2px; width: 30px; height: 30px; border-radius: 50%;
  border: 2px solid #fff; background: #18181b; color: #fff; display: grid; place-items: center;
  cursor: pointer; transition: transform .2s var(--mkp-ease);
}
.pf-avatar-btn:hover { transform: translateY(-1px); }
.pf-ident { flex: 1; min-width: 0; }
.pf-ident h1 { font-size: 24px; font-weight: 900; letter-spacing: -.02em; color: #18181b; }
.pf-ident p { margin: 6px 0 0; font-size: 12px; color: #71717a; }
.pf-ident .mono { font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace; }
.pf-tags { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 12px; }
.pf-actions { display: flex; align-items: center; gap: 10px; flex: none; }
.pf-msg { position: relative; }
.pf-logout:hover { color: #b42318; border-color: rgba(180, 35, 24, .28); }
.pf-msg-dot {
  min-width: 18px; height: 18px; padding: 0 5px; border-radius: 999px;
  background: var(--pg-rose); color: #fff; font-size: 10.5px; font-weight: 700; font-style: normal;
  display: inline-grid; place-items: center;
}

/* ---------- 两列 ---------- */
.pf-grid { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1fr); gap: 18px; margin-top: 18px; align-items: start; }
.pf-col { display: flex; flex-direction: column; gap: 18px; min-width: 0; }
.pf-card { padding: 22px; display: flex; flex-direction: column; gap: 16px; }
.pf-card-head { display: flex; align-items: baseline; justify-content: space-between; gap: 12px; padding-bottom: 14px; border-bottom: 1px solid rgba(0, 0, 0, .06); }
.pf-card-head h3 { font-size: 15px; font-weight: 800; color: #18181b; }
.pf-note { font-size: 11px; color: #a1a1aa; }
.pf-count { font-size: 11.5px; font-weight: 700; color: #71717a; background: rgba(255, 255, 255, .8); border: 1px solid rgba(0, 0, 0, .06); border-radius: 999px; padding: 2px 10px; }

.fld input[readonly] { background: rgba(255, 255, 255, .45); color: #a1a1aa; }

/* ---------- 列表 ---------- */
.pf-list { display: flex; flex-direction: column; gap: 10px; min-height: 132px; max-height: 320px; overflow-y: auto; padding-right: 2px; }
.pf-empty { padding: 26px 12px; }
.pf-empty .ico { width: 56px; height: 56px; border-radius: 18px; margin-bottom: 10px; font-size: 20px; }
.pf-empty h4 { font-size: 13px; }
.pf-empty p { font-size: 11.5px; }
.pf-review { padding: 13px 15px; border-radius: 16px; background: rgba(255, 255, 255, .72); border: 1px solid rgba(255, 255, 255, .9); }
.pf-stars { display: flex; align-items: center; gap: 2px; }
.pf-star { color: #e4e4e7; line-height: 0; }
.pf-star.is-on { color: var(--pg-amber); }
.pf-review-time { margin-left: auto; font-size: 11px; color: #a1a1aa; }
.pf-review-text { margin: 8px 0 0; font-size: 12.5px; line-height: 1.65; color: #3f3f46; word-break: break-word; }
.pf-review-text.is-muted { color: #a1a1aa; }

/* ---------- 头像裁剪 ---------- */
.avcrop-mask {
  position: fixed;
  inset: 0;
  z-index: 3000;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
  background: rgba(18, 18, 20, .62);
  backdrop-filter: blur(8px);
}
.avcrop-dialog {
  width: min(440px, 100%);
  max-height: calc(100vh - 40px);
  overflow: auto;
  padding: 22px;
  border-radius: 24px;
  background: #fff;
  color: #18181b;
  box-shadow: 0 40px 100px rgba(0, 0, 0, .35);
}
.avcrop-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.avcrop-head h3 { margin: 0; font-size: 16px; font-weight: 800; letter-spacing: -.01em; }
.avcrop-close {
  width: 30px; height: 30px; padding: 0; border: 0; border-radius: 50%;
  background: #f4f4f5; color: #52525b; font-size: 18px; line-height: 1;
  display: grid; place-items: center; cursor: pointer;
}
.avcrop-tip { margin: 8px 0 16px; font-size: 12px; line-height: 1.6; color: #71717a; }
.avcrop-stage-wrap { display: flex; justify-content: center; }
.avcrop-stage {
  position: relative;
  width: min(300px, 72vw);
  aspect-ratio: 1 / 1;
  overflow: hidden;
  border-radius: 50%;
  background: #f4f4f5;
  cursor: grab;
  touch-action: none;
  user-select: none;
  -webkit-user-select: none;
  box-shadow: 0 0 0 4px rgba(255, 255, 255, .95), 0 18px 44px rgba(0, 0, 0, .18);
}
.avcrop-stage:active { cursor: grabbing; }
.avcrop-stage img {
  position: absolute;
  max-width: none;
  width: auto;
  height: auto;
  border: 0;
  display: block;
  pointer-events: none;
  user-select: none;
  -webkit-user-drag: none;
}
.avcrop-loading {
  position: absolute; inset: 0; display: grid; place-items: center;
  background: #fafafa; font-size: 12px; color: #71717a;
}
.avcrop-zoom {
  display: flex; align-items: center; gap: 10px;
  width: min(300px, 72vw); margin: 16px auto 0;
}
.avcrop-zoom button {
  flex: none; width: 28px; height: 28px; padding: 0; border: 1px solid #e4e4e7;
  border-radius: 50%; background: #fff; color: #18181b; font-size: 16px; line-height: 1;
  display: grid; place-items: center; cursor: pointer;
}
.avcrop-zoom button:disabled,
.avcrop-zoom input[type="range"]:disabled { opacity: .4; cursor: not-allowed; }
.avcrop-zoom input[type="range"] { flex: 1; min-width: 0; accent-color: #18181b; cursor: pointer; }
.avcrop-actions { display: flex; justify-content: flex-end; gap: 10px; margin-top: 18px; }

/* ---------- 响应式 ---------- */
@media (max-width: 1080px) {
  .pf-grid { grid-template-columns: minmax(0, 1fr); }
}
@media (max-width: 860px) {
  .pf-hero { flex-wrap: wrap; }
  .pf-actions { width: 100%; }
}
@media (max-width: 420px) {
  .avcrop-dialog { padding: 18px; }
  .avcrop-tip { margin-bottom: 12px; }
}
</style>
