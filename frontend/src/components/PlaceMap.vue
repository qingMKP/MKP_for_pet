<template>
  <section class="pl" aria-label="宠物友好地图">
    <!-- ================= 头部 ================= -->
    <header class="pl-head">
      <div class="pl-head-main">
        <p class="pl-eyebrow">Pet friendly map</p>
        <h2>带它出门，先看这里</h2>
        <p class="pl-sub">
          <b>{{ meta.total }}</b> 个地点 · <b>{{ meta.cities.length }}</b> 座城市 · 由社区共同补充与纠错
        </p>
      </div>
      <div class="pl-head-tools">
        <label class="pl-search">
          <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/></svg>
          <input v-model="keyword" type="search" placeholder="搜地点、街道或政策…" @input="onSearch" />
        </label>
        <button class="pl-btn pl-btn-ghost" type="button" :disabled="locating" @click="locate">
          {{ locating ? '定位中…' : (nearOn ? '已按距离排序' : '附近优先') }}
        </button>
        <button class="pl-btn pl-btn-dark" type="button" @click="openCreate">＋ 补充地点</button>
      </div>
    </header>

    <!-- ================= 筛选 ================= -->
    <div class="pl-filters" role="group" aria-label="地点分类">
      <button
        class="pl-chip"
        type="button"
        :aria-pressed="category === ''"
        @click="setCategory('')"
      >全部 <i>{{ meta.total }}</i></button>
      <button
        v-for="c in meta.categories"
        :key="c.key"
        class="pl-chip"
        type="button"
        :aria-pressed="category === c.key"
        @click="setCategory(c.key)"
      >
        <span aria-hidden="true">{{ c.icon }}</span>{{ c.label }} <i>{{ c.count }}</i>
      </button>
      <span class="pl-sep" aria-hidden="true"></span>
      <select v-model="city" class="pl-city" aria-label="按城市筛选" @change="reload">
        <option value="">全部城市</option>
        <option v-for="c in meta.cities" :key="c.city" :value="c.city">{{ c.city }}（{{ c.count }}）</option>
      </select>
      <span class="pl-result">{{ places.length }} 个结果</span>
    </div>

    <!-- ================= 地图 + 列表 ================= -->
    <div class="pl-layout">
      <div class="pl-board-wrap">
        <div class="pl-board">
          <svg ref="boardRef" viewBox="0 0 900 620" class="pl-svg" :class="{ 'is-pick': pickMode }" @click="onBoardClick">
            <defs>
              <pattern id="plDots" width="22" height="22" patternUnits="userSpaceOnUse">
                <circle cx="1.4" cy="1.4" r="1.4" fill="rgba(33,29,22,.10)" />
              </pattern>
              <radialGradient id="plGlow" cx="50%" cy="50%" r="50%">
                <stop offset="0%" stop-color="rgba(228,87,46,.16)" />
                <stop offset="100%" stop-color="rgba(228,87,46,0)" />
              </radialGradient>
            </defs>

            <rect width="900" height="620" fill="#F6F5F2" />
            <rect width="900" height="620" fill="url(#plDots)" />

            <!-- 装饰地块与河道：让版面像一张城市底图，而不是散点 -->
            <path class="pl-block" d="M40 70h250c22 0 40 18 40 40v110c0 22-18 40-40 40H40z" />
            <path class="pl-block" d="M370 50h190c20 0 36 16 36 36v150c0 20-16 36-36 36H370z" />
            <path class="pl-block" d="M640 90h210c22 0 40 18 40 40v120c0 22-18 40-40 40H640z" />
            <path class="pl-block" d="M70 380h300c20 0 36 16 36 36v150c0 20-16 36-36 36H70z" />
            <path class="pl-block" d="M470 400h360c20 0 36 16 36 36v120c0 20-16 36-36 36H470z" />
            <path class="pl-river" d="M-20 320C150 290 260 350 420 330S700 250 940 300" />
            <path class="pl-river-line" d="M-20 320C150 290 260 350 420 330S700 250 940 300" />

            <!-- 定位中心与半径 -->
            <g v-if="nearOn && center">
              <circle :cx="center.x" :cy="center.y" r="86" fill="url(#plGlow)" />
              <circle :cx="center.x" :cy="center.y" r="46" class="pl-me-ring" />
              <circle :cx="center.x" :cy="center.y" r="5" class="pl-me-dot" />
              <text :x="center.x" :y="center.y - 56" class="pl-me-label" text-anchor="middle">我的位置</text>
            </g>

            <!-- 图钉 -->
            <g
              v-for="p in pinned"
              :key="p.id"
              class="pl-pin"
              :class="{ 'is-active': selected && selected.id === p.id, 'is-hover': hoverId === p.id }"
              :transform="`translate(${p.x}, ${p.y})`"
              @click.stop="select(p.place)"
              @mouseenter="hoverId = p.id"
              @mouseleave="hoverId = null"
            >
              <circle r="19" class="pl-pin-halo" />
              <circle r="11.5" class="pl-pin-dot" :style="{ fill: colorOf(p.place.category) }" />
              <text y="4" text-anchor="middle" class="pl-pin-ico" aria-hidden="true">{{ iconOf(p.place.category) }}</text>
              <text y="30" text-anchor="middle" class="pl-pin-name">{{ shortName(p.place.name) }}</text>
            </g>
          </svg>

          <div v-if="!places.length && !loading" class="pl-board-empty">
            <span aria-hidden="true">🗺️</span>
            <p>这一片还没有人记录，来做第一个</p>
          </div>

          <div class="pl-board-legend">
            <span v-for="c in meta.categories" :key="c.key">
              <i :style="{ background: colorOf(c.key) }"></i>{{ c.label }}
            </span>
          </div>

          <div v-if="pickMode" class="pl-pick-bar">
            <span>在地图上点一下，自动填入经纬度</span>
            <button class="pl-link" type="button" @click="pickMode = false">取消选点</button>
          </div>

          <div class="pl-board-tip">点击图钉查看详情{{ pickMode ? ' · 当前为选点模式' : '' }}</div>

          <!-- 地图上的详情卡 -->
          <transition name="pl-fade">
            <div v-if="selected" class="pl-detail">
              <button class="pl-x" type="button" aria-label="关闭详情" @click="selected = null">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18"/></svg>
              </button>
              <div class="pl-detail-top">
                <span class="pl-detail-ico" :style="{ background: colorOf(selected.category) }">{{ iconOf(selected.category) }}</span>
                <div>
                  <h3>{{ selected.name }}</h3>
                  <p>{{ selected.city }}{{ selected.district ? ' · ' + selected.district : '' }}{{ selected.address ? ' · ' + selected.address : '' }}</p>
                </div>
              </div>
              <p class="pl-policy">{{ selected.petPolicy || '暂无宠物政策说明，欢迎补充' }}</p>
              <div class="pl-tags">
                <span :class="{ ok: selected.allowIndoor }">{{ selected.allowIndoor ? '可进室内' : '仅户外' }}</span>
                <span :class="{ ok: !selected.needLeash }">{{ selected.needLeash ? '需牵绳' : '可撒开' }}</span>
                <span :class="{ ok: selected.hasPetArea }">{{ selected.hasPetArea ? '有宠物区' : '无宠物区' }}</span>
                <span class="pl-rating">★ {{ selected.rating || '—' }}</span>
                <span v-if="selected.distanceKm != null" class="pl-dist">{{ selected.distanceKm }} km</span>
              </div>
              <div class="pl-detail-actions">
                <button class="pl-btn pl-btn-dark pl-btn-sm" type="button" :disabled="selected.visited" @click="markVisited">
                  {{ selected.visited ? '已记录足迹' : '我去过' }}
                </button>
                <button class="pl-btn pl-btn-ghost pl-btn-sm" type="button" @click="openReport">信息有误</button>
                <span class="pl-visit">{{ selected.visitCount || 0 }} 人去</span>
              </div>
            </div>
          </transition>
        </div>
      </div>

      <!-- 列表 -->
      <aside class="pl-side" aria-label="地点列表">
        <div v-if="loading" class="pl-loading"><span class="pl-spinner"></span>正在加载地点…</div>
        <ul v-else class="pl-list">
          <li
            v-for="p in places"
            :key="p.id"
            :class="{ 'is-hover': hoverId === p.id, 'is-active': selected && selected.id === p.id }"
            @mouseenter="hoverId = p.id"
            @mouseleave="hoverId = null"
            @click="select(p)"
          >
            <span class="pl-list-ico" :style="{ background: colorOf(p.category) }">{{ iconOf(p.category) }}</span>
            <div class="pl-list-main">
              <b>{{ p.name }}</b>
              <p>{{ p.petPolicy || '暂无说明' }}</p>
              <div class="pl-list-meta">
                <span>{{ p.city }}{{ p.district ? '·' + p.district : '' }}</span>
                <span v-if="p.distanceKm != null">{{ p.distanceKm }} km</span>
                <span>★ {{ p.rating || '—' }}</span>
                <span>{{ p.visitCount || 0 }} 人去</span>
              </div>
            </div>
            <span v-if="p.source === 'ugc'" class="pl-ugc">UGC</span>
          </li>
        </ul>
      </aside>
    </div>

    <!-- ================= 补充地点 ================= -->
    <div v-if="create && !pickMode" class="pl-scrim" @click.self="closeCreate">
      <div class="pl-modal" role="dialog" aria-modal="true" aria-label="补充地点">
        <header class="pl-modal-head">
          <div>
            <p class="pl-eyebrow">Add a place</p>
            <h3>补充一个宠物友好地点</h3>
          </div>
          <button class="pl-x" type="button" aria-label="关闭" @click="closeCreate">
            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18"/></svg>
          </button>
        </header>

        <div class="pl-form">
          <label class="pl-fld">
            <span>地点名称</span>
            <input v-model="create.name" maxlength="60" placeholder="例如：珠江公园·草坪区" />
          </label>
          <label class="pl-fld">
            <span>分类</span>
            <select v-model="create.category">
              <option v-for="c in meta.categories" :key="c.key" :value="c.key">{{ c.icon }} {{ c.label }}</option>
            </select>
          </label>
          <label class="pl-fld">
            <span>城市</span>
            <input v-model="create.city" maxlength="20" placeholder="广州" />
          </label>
          <label class="pl-fld">
            <span>区县</span>
            <input v-model="create.district" maxlength="20" placeholder="天河" />
          </label>
          <label class="pl-fld pl-fld-full">
            <span>详细地址</span>
            <input v-model="create.address" maxlength="120" placeholder="街道门牌" />
          </label>
          <label class="pl-fld">
            <span>经度</span>
            <input v-model="create.lng" type="number" step="0.000001" placeholder="113.330000" />
          </label>
          <label class="pl-fld">
            <span>纬度</span>
            <input v-model="create.lat" type="number" step="0.000001" placeholder="23.118000" />
          </label>
          <label class="pl-fld pl-fld-full">
            <span>宠物政策</span>
            <textarea v-model="create.petPolicy" rows="3" maxlength="300" placeholder="能不能进店、要不要牵绳、有没有宠物区…"></textarea>
          </label>
        </div>

        <div class="pl-checks">
          <label><input v-model="create.allowIndoor" type="checkbox" /> 可进室内</label>
          <label><input v-model="create.needLeash" type="checkbox" /> 需要牵绳</label>
          <label><input v-model="create.hasPetArea" type="checkbox" /> 有宠物专区</label>
        </div>

        <p class="pl-form-tip">
          也可以直接在地图上点一下自动填入经纬度
          <button class="pl-link" type="button" @click="startPick">去选点</button>
        </p>

        <footer class="pl-modal-foot">
          <button class="pl-btn pl-btn-ghost" type="button" @click="closeCreate">取消</button>
          <button class="pl-btn pl-btn-dark" type="button" :disabled="create.submitting" @click="submitCreate">
            {{ create.submitting ? '提交中…' : '提交' }}
          </button>
        </footer>
      </div>
    </div>

    <!-- ================= 纠错 ================= -->
    <div v-if="report" class="pl-scrim" @click.self="report = null">
      <div class="pl-modal pl-modal-sm" role="dialog" aria-modal="true" aria-label="地点纠错">
        <header class="pl-modal-head">
          <div>
            <p class="pl-eyebrow">Report</p>
            <h3>这条信息哪里不对？</h3>
          </div>
          <button class="pl-x" type="button" aria-label="关闭" @click="report = null">
            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18"/></svg>
          </button>
        </header>
        <div class="pl-reasons">
          <button
            v-for="r in reasons"
            :key="r.key"
            class="pl-chip"
            type="button"
            :aria-pressed="report.reason === r.key"
            @click="report.reason = r.key"
          >{{ r.label }}</button>
        </div>
        <textarea v-model="report.detail" class="pl-textarea" rows="3" maxlength="300" placeholder="补充说明（选填）"></textarea>
        <footer class="pl-modal-foot">
          <button class="pl-btn pl-btn-ghost" type="button" @click="report = null">取消</button>
          <button class="pl-btn pl-btn-dark" type="button" :disabled="report.submitting" @click="submitReport">
            {{ report.submitting ? '提交中…' : '提交纠错' }}
          </button>
        </footer>
      </div>
    </div>
  </section>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import {
  getPlaceList,
  getPlaceMeta,
  createPlace,
  reportPlace,
  visitPlace
} from '../api'
import { toastSuccess, toastError } from '../utils/toast'

const BOARD_W = 900
const BOARD_H = 620
const PAD = 46

const COLORS = {
  park: '#4F8A66',
  restaurant: '#E0A03A',
  hotel: '#8B7B5E',
  hospital: '#C2695B',
  mall: '#4D6F8C'
}
const ICONS = {
  park: '🌳',
  restaurant: '☕',
  hotel: '🏠',
  hospital: '🏥',
  mall: '🛍️'
}

const loading = ref(true)
const places = ref([])
const meta = ref({ categories: [], cities: [], total: 0 })
const category = ref('')
const city = ref('')
const keyword = ref('')
const hoverId = ref(null)
const selected = ref(null)

const nearOn = ref(false)
const locating = ref(false)
const coords = ref({ lng: null, lat: null })

const boardRef = ref(null)
const pickMode = ref(false)

const create = ref(null)
const report = ref(null)

const reasons = [
  { key: 'info', label: '信息有误' },
  { key: 'closed', label: '已停业' },
  { key: 'pet', label: '其实不让带宠' },
  { key: 'other', label: '其他' }
]

let searchTimer = null

const colorOf = (key) => COLORS[key] || '#8F8777'
const iconOf = (key) => ICONS[key] || '🐾'
const shortName = (name) => (name && name.length > 10 ? name.slice(0, 9) + '…' : name)

/* ---------- 经纬度 → 画布坐标 ---------- */
const bounds = computed(() => {
  const list = places.value.filter((p) => p.lng != null && p.lat != null)
  if (!list.length) return null
  const lngs = list.map((p) => Number(p.lng))
  const lats = list.map((p) => Number(p.lat))
  let minLng = Math.min(...lngs)
  let maxLng = Math.max(...lngs)
  let minLat = Math.min(...lats)
  let maxLat = Math.max(...lats)
  // 单点或极小范围时给一个最小跨度，避免所有图钉叠在一起
  if (maxLng - minLng < 0.02) {
    const mid = (maxLng + minLng) / 2
    minLng = mid - 0.01
    maxLng = mid + 0.01
  }
  if (maxLat - minLat < 0.02) {
    const mid = (maxLat + minLat) / 2
    minLat = mid - 0.01
    maxLat = mid + 0.01
  }
  return { minLng, maxLng, minLat, maxLat }
})

const pinned = computed(() => {
  const b = bounds.value
  if (!b) return []
  const w = BOARD_W - PAD * 2
  const h = BOARD_H - PAD * 2
  return places.value.map((p) => ({
    place: p,
    id: p.id,
    x: PAD + ((Number(p.lng) - b.minLng) / (b.maxLng - b.minLng)) * w,
    y: PAD + ((b.maxLat - Number(p.lat)) / (b.maxLat - b.minLat)) * h
  }))
})

/* 我的位置也落到画布上：只在定位成功后才有值 */
const center = computed(() => {
  const b = bounds.value
  const c = coords.value
  if (!b || c.lng == null || c.lat == null) return null
  const w = BOARD_W - PAD * 2
  const h = BOARD_H - PAD * 2
  return {
    x: PAD + ((c.lng - b.minLng) / (b.maxLng - b.minLng)) * w,
    y: PAD + ((b.maxLat - c.lat) / (b.maxLat - b.minLat)) * h
  }
})

/* ---------- 加载 ---------- */
async function loadMeta () {
  try {
    const data = await getPlaceMeta()
    const categories = data?.categories || []
    const cities = data?.cities || []
    meta.value = {
      categories,
      cities,
      total: categories.reduce((s, c) => s + (c.count || 0), 0) ||
        cities.reduce((s, c) => s + (c.count || 0), 0)
    }
  } catch {
    /* interceptor 已提示 */
  }
}

async function reload () {
  loading.value = true
  try {
    const params = { page: 1, size: 60 }
    if (category.value) params.category = category.value
    if (city.value) params.city = city.value
    if (keyword.value.trim()) params.keyword = keyword.value.trim()
    if (coords.value.lng != null) {
      params.lng = coords.value.lng
      params.lat = coords.value.lat
      params.sort = 'near'
    }
    const data = await getPlaceList(params)
    places.value = data?.records || []
    if (selected.value) {
      const fresh = places.value.find((p) => p.id === selected.value.id)
      selected.value = fresh || null
    }
  } catch {
    places.value = []
  } finally {
    loading.value = false
  }
}

function setCategory (key) {
  category.value = key
  reload()
}

function onSearch () {
  clearTimeout(searchTimer)
  searchTimer = setTimeout(reload, 300)
}

function select (place) {
  selected.value = place
}

/* ---------- 定位 ---------- */
function locate () {
  if (nearOn.value) {
    nearOn.value = false
    coords.value = { lng: null, lat: null }
    reload()
    return
  }
  if (!navigator.geolocation) {
    toastError('当前浏览器不支持定位')
    return
  }
  locating.value = true
  navigator.geolocation.getCurrentPosition(
    (pos) => {
      coords.value = { lng: pos.coords.longitude, lat: pos.coords.latitude }
      nearOn.value = true
      locating.value = false
      reload()
    },
    () => {
      locating.value = false
      toastError('定位失败，可以先用城市筛选')
    },
    { timeout: 8000, maximumAge: 60000 }
  )
}

/* ---------- 我去过 ---------- */
async function markVisited () {
  if (!selected.value) return
  try {
    await visitPlace(selected.value.id)
    selected.value.visited = true
    selected.value.visitCount = (selected.value.visitCount || 0) + 1
    const inList = places.value.find((p) => p.id === selected.value.id)
    if (inList) inList.visitCount = selected.value.visitCount
    toastSuccess('已记录这次到访')
  } catch {
    /* interceptor 已提示 */
  }
}

/* ---------- 纠错 ---------- */
function openReport () {
  if (!selected.value) return
  report.value = { reason: 'info', detail: '', submitting: false }
}

async function submitReport () {
  if (!report.value || !selected.value) return
  report.value.submitting = true
  try {
    await reportPlace(selected.value.id, {
      reason: report.value.reason,
      detail: report.value.detail
    })
    report.value = null
    toastSuccess('已提交，感谢你帮忙校对')
  } catch {
    /* interceptor 已提示 */
  } finally {
    if (report.value) report.value.submitting = false
  }
}

/* ---------- 补充地点 ---------- */
function openCreate () {
  create.value = {
    name: '',
    category: meta.value.categories[0]?.key || 'park',
    city: city.value || '广州',
    district: '',
    address: '',
    lng: '',
    lat: '',
    petPolicy: '',
    allowIndoor: false,
    needLeash: true,
    hasPetArea: false,
    submitting: false
  }
}

function closeCreate () {
  create.value = null
  pickMode.value = false
}

/* 进入选点模式：先收起弹窗，让地图露出来；点完地图自动回到表单 */
function startPick () {
  pickMode.value = true
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

async function submitCreate () {
  const c = create.value
  if (!c || c.submitting) return
  if (!c.name.trim()) {
    toastError('先填一下地点名称')
    return
  }
  if (!c.lng || !c.lat) {
    toastError('经纬度还没填，可以点地图选点')
    return
  }
  c.submitting = true
  try {
    await createPlace({
      name: c.name.trim(),
      category: c.category,
      city: c.city.trim(),
      district: c.district.trim(),
      address: c.address.trim(),
      lng: Number(c.lng),
      lat: Number(c.lat),
      petPolicy: c.petPolicy.trim(),
      allowIndoor: c.allowIndoor,
      needLeash: c.needLeash,
      hasPetArea: c.hasPetArea
    })
    closeCreate()
    toastSuccess('已添加，感谢补充')
    await Promise.all([loadMeta(), reload()])
  } catch {
    /* interceptor 已提示 */
  } finally {
    if (create.value) create.value.submitting = false
  }
}

/* ---------- 地图点选 ---------- */
function onBoardClick (e) {
  if (!pickMode.value || !create.value) return
  const b = bounds.value
  const svg = boardRef.value
  if (!b || !svg) return
  const pt = svg.createSVGPoint()
  pt.x = e.clientX
  pt.y = e.clientY
  const local = pt.matrixTransform(svg.getScreenCTM().inverse())
  const w = BOARD_W - PAD * 2
  const h = BOARD_H - PAD * 2
  const lng = b.minLng + ((local.x - PAD) / w) * (b.maxLng - b.minLng)
  const lat = b.maxLat - ((local.y - PAD) / h) * (b.maxLat - b.minLat)
  create.value.lng = lng.toFixed(6)
  create.value.lat = lat.toFixed(6)
  pickMode.value = false
  toastSuccess('已填入坐标')
}

onMounted(async () => {
  await loadMeta()
  await reload()
})
</script>

<style>
/* ============================================================
   宠物友好地图（社交广场子页）
   ============================================================ */
.pl {
  width: min(1360px, 100% - 64px);
  margin: 0 auto;
  padding: 26px 0 46px;
}

.pl-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 24px;
  flex-wrap: wrap;
}
.pl-eyebrow {
  margin: 0 0 8px;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: .18em;
  text-transform: uppercase;
  color: var(--mkp-ink3);
}
.pl-head h2 {
  margin: 0;
  font-size: 26px;
  font-weight: 800;
  letter-spacing: -.02em;
}
.pl-sub {
  margin: 8px 0 0;
  font-size: 12.5px;
  color: var(--mkp-ink3);
}
.pl-sub b {
  color: var(--mkp-ink);
  font-weight: 800;
  font-variant-numeric: tabular-nums;
}
.pl-head-tools {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
.pl-search {
  position: relative;
  display: flex;
  align-items: center;
}
.pl-search svg {
  position: absolute;
  left: 13px;
  color: var(--mkp-ink3);
  pointer-events: none;
}
.pl-search input {
  width: 240px;
  padding: 10px 16px 10px 36px;
  font-family: inherit;
  font-size: 12.5px;
  color: var(--mkp-ink);
  background: #fff;
  border: 1px solid var(--mkp-line);
  border-radius: 999px;
  outline: none;
  transition: border-color .18s var(--mkp-ease), box-shadow .18s var(--mkp-ease);
}
.pl-search input:focus {
  border-color: rgba(228, 87, 46, .5);
  box-shadow: 0 0 0 3px rgba(228, 87, 46, .12);
}

.pl-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  font-family: inherit;
  font-size: 12.5px;
  font-weight: 700;
  padding: 10px 18px;
  border-radius: 999px;
  border: none;
  cursor: pointer;
  transition: all .18s var(--mkp-ease);
}
.pl-btn:disabled { opacity: .55; cursor: not-allowed; }
.pl-btn-sm { padding: 7px 15px; font-size: 12px; }
.pl-btn-dark {
  background: var(--mkp-ink);
  color: #fff;
  box-shadow: 0 8px 20px rgba(33, 29, 22, .14);
}
.pl-btn-dark:hover:not(:disabled) { background: #000; }
.pl-btn-ghost {
  background: #fff;
  border: 1px solid var(--mkp-line);
  color: var(--mkp-ink2);
}
.pl-btn-ghost:hover:not(:disabled) { border-color: var(--mkp-ink); color: var(--mkp-ink); }

/* ---------- 筛选 ---------- */
.pl-filters {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin: 20px 0 16px;
}
.pl-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 7px 14px;
  border-radius: 999px;
  border: 1px solid var(--mkp-line);
  background: #fff;
  color: var(--mkp-ink2);
  font-family: inherit;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  transition: all .18s var(--mkp-ease);
}
.pl-chip i {
  font-style: normal;
  font-size: 10.5px;
  color: var(--mkp-ink3);
  font-variant-numeric: tabular-nums;
}
.pl-chip:hover { border-color: var(--mkp-ink3); }
.pl-chip[aria-pressed='true'] {
  background: var(--mkp-ink);
  border-color: var(--mkp-ink);
  color: #fff;
}
.pl-chip[aria-pressed='true'] i { color: rgba(255, 255, 255, .6); }
.pl-sep { width: 1px; height: 20px; background: var(--mkp-line); margin: 0 4px; }
.pl-city {
  font-family: inherit;
  font-size: 12px;
  color: var(--mkp-ink2);
  background: #fff;
  border: 1px solid var(--mkp-line);
  border-radius: 999px;
  padding: 7px 12px;
  outline: none;
  cursor: pointer;
}
.pl-result {
  margin-left: auto;
  font-size: 11.5px;
  color: var(--mkp-ink3);
}

/* ---------- 布局 ---------- */
.pl-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 360px;
  gap: 16px;
  align-items: start;
}
.pl-board-wrap { min-width: 0; }
.pl-board {
  position: relative;
  background: #F6F5F2;
  border: 1px solid var(--mkp-line);
  border-radius: 24px;
  overflow: hidden;
  box-shadow: var(--mkp-sh1);
}
.pl-svg {
  display: block;
  width: 100%;
  height: auto;
  cursor: default;
}
.pl-svg.is-pick { cursor: crosshair; }
.pl-block { fill: rgba(255, 255, 255, .62); stroke: rgba(33, 29, 22, .05); }
.pl-river { fill: none; stroke: rgba(77, 111, 140, .10); stroke-width: 46; stroke-linecap: round; }
.pl-river-line { fill: none; stroke: rgba(77, 111, 140, .22); stroke-width: 2; stroke-dasharray: 2 7; }

.pl-pin { cursor: pointer; }
.pl-pin-halo {
  fill: rgba(228, 87, 46, 0);
  transition: fill .2s var(--mkp-ease), r .2s var(--mkp-ease);
}
.pl-pin.is-hover .pl-pin-halo { fill: rgba(228, 87, 46, .14); }
.pl-pin.is-active .pl-pin-halo {
  fill: rgba(228, 87, 46, .18);
  animation: pl-pulse 1.8s ease-out infinite;
}
@keyframes pl-pulse {
  0% { r: 16; opacity: .9; }
  100% { r: 26; opacity: 0; }
}
.pl-pin-dot {
  stroke: #fff;
  stroke-width: 2.5;
  transition: transform .2s var(--mkp-ease);
}
.pl-pin:hover .pl-pin-dot { transform: scale(1.18); }
.pl-pin-ico { font-size: 10px; pointer-events: none; }
.pl-pin-name {
  font-size: 9px;
  fill: rgba(33, 29, 22, .55);
  font-weight: 600;
  pointer-events: none;
  opacity: 0;
  transition: opacity .2s var(--mkp-ease);
}
.pl-pin.is-hover .pl-pin-name,
.pl-pin.is-active .pl-pin-name { opacity: 1; }

.pl-me-ring { fill: none; stroke: rgba(228, 87, 46, .5); stroke-width: 1.5; stroke-dasharray: 3 5; }
.pl-me-dot { fill: var(--mkp-accent); }
.pl-me-label { font-size: 10px; fill: var(--mkp-accent-deep); font-weight: 700; }

.pl-board-legend {
  position: absolute;
  left: 16px;
  top: 14px;
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
  padding: 7px 12px;
  border-radius: 999px;
  background: rgba(255, 255, 255, .76);
  backdrop-filter: blur(12px);
  border: 1px solid rgba(255, 255, 255, .9);
  font-size: 10.5px;
  color: var(--mkp-ink2);
}
.pl-board-legend span { display: inline-flex; align-items: center; gap: 5px; }
.pl-board-legend i { width: 7px; height: 7px; border-radius: 50%; }
.pl-board-tip {
  position: absolute;
  right: 16px;
  bottom: 14px;
  font-size: 10.5px;
  color: var(--mkp-ink3);
  background: rgba(255, 255, 255, .76);
  padding: 5px 11px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, .9);
}
.pl-pick-bar {
  position: absolute;
  left: 50%;
  top: 14px;
  transform: translateX(-50%);
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 8px 16px;
  border-radius: 999px;
  background: rgba(28, 24, 19, .9);
  color: #fff;
  font-size: 12px;
  box-shadow: 0 10px 24px rgba(28, 24, 19, .24);
}
.pl-pick-bar .pl-link { color: #F7C8B6; }
.pl-board-empty {
  position: absolute;
  inset: 0;
  display: grid;
  place-content: center;
  text-align: center;
  color: var(--mkp-ink3);
  gap: 6px;
}
.pl-board-empty span { font-size: 30px; }
.pl-board-empty p { margin: 0; font-size: 12.5px; }

/* ---------- 地图详情卡 ---------- */
.pl-detail {
  position: absolute;
  left: 18px;
  bottom: 18px;
  width: min(360px, calc(100% - 36px));
  padding: 16px 18px;
  border-radius: 18px;
  background: rgba(255, 255, 255, .82);
  backdrop-filter: blur(26px) saturate(170%);
  border: 1px solid rgba(255, 255, 255, .95);
  box-shadow: 0 18px 44px rgba(33, 29, 22, .12);
}
.pl-detail-top { display: flex; gap: 10px; }
.pl-detail-ico {
  width: 34px;
  height: 34px;
  flex: none;
  border-radius: 11px;
  display: grid;
  place-items: center;
  font-size: 16px;
}
.pl-detail-top h3 { margin: 0 0 2px; font-size: 14px; font-weight: 800; }
.pl-detail-top p { margin: 0; font-size: 11px; color: var(--mkp-ink3); }
.pl-policy {
  margin: 10px 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--mkp-ink2);
}
.pl-tags { display: flex; gap: 6px; flex-wrap: wrap; }
.pl-tags span {
  font-size: 10.5px;
  font-weight: 600;
  padding: 3px 9px;
  border-radius: 999px;
  background: rgba(33, 29, 22, .05);
  color: var(--mkp-ink3);
}
.pl-tags span.ok { background: rgba(79, 138, 102, .12); color: #3C6E50; }
.pl-tags span.pl-rating { background: rgba(232, 163, 61, .14); color: #8A5B10; }
.pl-tags span.pl-dist { background: rgba(228, 87, 46, .1); color: var(--mkp-accent-deep); }
.pl-detail-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 12px;
}
.pl-visit { margin-left: auto; font-size: 11px; color: var(--mkp-ink3); }
.pl-x {
  position: absolute;
  top: 10px;
  right: 10px;
  width: 26px;
  height: 26px;
  border-radius: 50%;
  border: none;
  background: rgba(33, 29, 22, .06);
  color: var(--mkp-ink2);
  display: grid;
  place-items: center;
  cursor: pointer;
}
.pl-x:hover { background: rgba(33, 29, 22, .12); }
.pl-fade-enter-active, .pl-fade-leave-active { transition: opacity .2s var(--mkp-ease), transform .2s var(--mkp-ease); }
.pl-fade-enter-from, .pl-fade-leave-to { opacity: 0; transform: translateY(8px); }

/* ---------- 列表 ---------- */
.pl-side {
  position: sticky;
  top: 82px;
  max-height: calc(100vh - 110px);
  overflow-y: auto;
  padding-right: 4px;
}
.pl-list { list-style: none; margin: 0; padding: 0; display: grid; gap: 8px; }
.pl-list li {
  position: relative;
  display: flex;
  gap: 11px;
  padding: 13px 14px;
  background: #fff;
  border: 1px solid var(--mkp-line);
  border-radius: 16px;
  cursor: pointer;
  transition: all .18s var(--mkp-ease);
}
.pl-list li:hover { border-color: var(--mkp-ink3); transform: translateX(-2px); }
.pl-list li.is-active {
  border-color: rgba(228, 87, 46, .55);
  box-shadow: 0 0 0 1px rgba(228, 87, 46, .16);
}
.pl-list-ico {
  width: 34px;
  height: 34px;
  flex: none;
  border-radius: 11px;
  display: grid;
  place-items: center;
  font-size: 16px;
}
.pl-list-main { flex: 1; min-width: 0; }
.pl-list-main b {
  display: block;
  font-size: 13px;
  font-weight: 700;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.pl-list-main p {
  margin: 3px 0 6px;
  font-size: 11.5px;
  line-height: 1.55;
  color: var(--mkp-ink3);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.pl-list-meta {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  font-size: 10.5px;
  color: var(--mkp-ink3);
}
.pl-ugc {
  position: absolute;
  top: 10px;
  right: 12px;
  font-size: 9px;
  font-weight: 800;
  letter-spacing: .04em;
  color: var(--mkp-accent-deep);
  background: var(--mkp-accent-soft);
  border-radius: 999px;
  padding: 1px 6px;
}
.pl-loading {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 9px;
  padding: 40px 0;
  font-size: 12.5px;
  color: var(--mkp-ink3);
}
.pl-spinner {
  width: 15px;
  height: 15px;
  border-radius: 50%;
  border: 2px solid rgba(33, 29, 22, .14);
  border-top-color: var(--mkp-ink);
  animation: pl-spin .7s linear infinite;
}
@keyframes pl-spin { to { transform: rotate(360deg); } }

/* ---------- 弹窗 ---------- */
.pl-scrim {
  position: fixed;
  inset: 0;
  z-index: 200;
  background: rgba(28, 24, 19, .44);
  backdrop-filter: blur(5px);
  display: grid;
  place-items: center;
  padding: 24px;
}
.pl-modal {
  position: relative;
  width: min(560px, 100%);
  max-height: 88vh;
  overflow-y: auto;
  background: var(--mkp-paper);
  border-radius: 22px;
  padding: 24px;
  box-shadow: var(--mkp-sh2);
}
.pl-modal-sm { width: min(420px, 100%); }
.pl-modal-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 18px;
}
.pl-modal-head h3 { margin: 0; font-size: 17px; font-weight: 800; }
.pl-modal-head .pl-x {
  position: static;
  background: #fff;
  border: 1px solid var(--mkp-line);
}
.pl-form {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}
.pl-fld { display: block; }
.pl-fld span { display: block; font-size: 11.5px; font-weight: 700; color: var(--mkp-ink2); margin-bottom: 5px; }
.pl-fld-full { grid-column: 1 / -1; }
.pl-form input,
.pl-form select,
.pl-form textarea,
.pl-textarea {
  width: 100%;
  font-family: inherit;
  font-size: 12.5px;
  color: var(--mkp-ink);
  background: #fff;
  border: 1px solid var(--mkp-line);
  border-radius: 12px;
  padding: 9px 12px;
  outline: none;
  resize: vertical;
  transition: border-color .18s var(--mkp-ease), box-shadow .18s var(--mkp-ease);
}
.pl-form input:focus,
.pl-form select:focus,
.pl-form textarea:focus,
.pl-textarea:focus {
  border-color: rgba(228, 87, 46, .5);
  box-shadow: 0 0 0 3px rgba(228, 87, 46, .12);
}
.pl-checks {
  display: flex;
  gap: 16px;
  flex-wrap: wrap;
  margin-top: 12px;
  font-size: 12px;
  color: var(--mkp-ink2);
}
.pl-checks label { display: inline-flex; align-items: center; gap: 6px; cursor: pointer; }
.pl-checks input { accent-color: var(--mkp-accent); }
.pl-form-tip {
  margin: 12px 0 0;
  font-size: 11.5px;
  color: var(--mkp-ink3);
}
.pl-link {
  border: none;
  background: none;
  color: var(--mkp-accent-deep);
  font-family: inherit;
  font-size: 11.5px;
  font-weight: 700;
  cursor: pointer;
  padding: 0 2px;
}
.pl-reasons { display: flex; gap: 8px; flex-wrap: wrap; margin-bottom: 12px; }
.pl-modal-foot {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 18px;
}

/* ---------- 响应式 ---------- */
@media (max-width: 1080px) {
  .pl-layout { grid-template-columns: 1fr; }
  .pl-side { position: static; max-height: none; }
}
@media (max-width: 860px) {
  .pl { width: calc(100% - 36px); }
  .pl-head h2 { font-size: 22px; }
  .pl-search input { width: 100%; }
  .pl-head-tools { width: 100%; }
  .pl-form { grid-template-columns: 1fr; }
  .pl-result { margin-left: 0; }
}
@media (prefers-reduced-motion: reduce) {
  .pl-pin.is-active .pl-pin-halo { animation: none; }
  .pl-fade-enter-active, .pl-fade-leave-active { transition: none; }
}
</style>
