<template>
  <section class="ck" aria-label="打卡挑战">
    <!-- ================= 我的打卡 ================= -->
    <div class="ck-hero">
      <div class="ck-hero-main">
        <p class="ck-eyebrow">Daily streak</p>
        <div class="ck-streak">
          <span class="ck-streak-num">{{ displayStreak }}</span>
          <span class="ck-streak-unit">天<br /><i>连续打卡</i></span>
        </div>
        <p class="ck-hero-meta">
          累计 <b>{{ overview.totalCount || 0 }}</b> 次 · 最长 <b>{{ overview.maxStreak || 0 }}</b> 天 · 参与 <b>{{ overview.activeChallenges || 0 }}</b> 个挑战
        </p>
        <div class="ck-hero-actions">
          <span class="ck-state" :class="{ 'is-done': overview.todayChecked }">
            <i aria-hidden="true"></i>{{ overview.todayChecked ? '今天已经打过卡了' : '今天还没打卡' }}
          </span>
          <button v-if="!overview.todayChecked && nextChallenge" class="ck-btn ck-btn-dark" type="button" @click="openCheckin(nextChallenge)">
            去打卡
            <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" aria-hidden="true"><path d="M5 12h14M13 6l6 6-6 6"/></svg>
          </button>
        </div>
      </div>

      <div class="ck-hero-ring" aria-hidden="true">
        <svg viewBox="0 0 180 180">
          <defs>
            <linearGradient id="ckRing" x1="0" y1="0" x2="1" y2="1">
              <stop offset="0%" stop-color="#E4572E" />
              <stop offset="100%" stop-color="#E8A33D" />
            </linearGradient>
          </defs>
          <circle class="ck-ring-track" cx="90" cy="90" r="70" />
          <circle
            class="ck-ring-bar"
            cx="90"
            cy="90"
            r="70"
            :stroke-dasharray="RING_LEN"
            :stroke-dashoffset="RING_LEN * (1 - ringPct)"
          />
        </svg>
        <div class="ck-ring-text">
          <b>{{ Math.round(ringPct * 100) }}%</b>
          <span>通往 {{ ringTarget }} 天</span>
        </div>
      </div>
    </div>

    <!-- ================= 热力图 + 徽章 ================= -->
    <div class="ck-panels">
      <div class="ck-panel">
        <div class="ck-panel-head">
          <h3>最近 12 周</h3>
          <span>{{ heatTotal }} 次记录</span>
        </div>
        <div class="ck-heat" role="img" aria-label="最近 12 周打卡热力图">
          <span
            v-for="(cell, i) in heatmap"
            :key="cell.date"
            class="ck-heat-cell"
            :class="'lv' + heatLevel(cell.count)"
            :style="{ '--i': i }"
            :title="cell.date + ' · ' + (cell.count ? cell.count + ' 次' : '未打卡')"
          ></span>
        </div>
        <div class="ck-heat-legend">
          <span>少</span>
          <i class="lv0"></i><i class="lv1"></i><i class="lv2"></i><i class="lv3"></i>
          <span>多</span>
        </div>
      </div>

      <div class="ck-panel">
        <div class="ck-panel-head">
          <h3>徽章墙</h3>
          <span>{{ earnedCount }} / {{ overview.badges.length }} 已点亮</span>
        </div>
        <div class="ck-badges">
          <div
            v-for="b in overview.badges"
            :key="b.code"
            class="ck-badge"
            :class="{ 'is-locked': !b.earned }"
            :title="b.description"
          >
            <span class="ck-badge-ico" aria-hidden="true">{{ b.icon }}</span>
            <b>{{ b.name }}</b>
            <small>{{ b.description }}</small>
          </div>
        </div>
      </div>
    </div>

    <!-- ================= 挑战列表 ================= -->
    <div class="ck-sec-head">
      <h2>进行中的挑战</h2>
      <p>选一个开始，连续天数从第一次打卡算起</p>
    </div>

    <div v-if="loading" class="ck-loading">
      <span class="ck-spinner"></span>正在加载挑战…
    </div>

    <div v-else class="ck-grid">
      <article
        v-for="(c, i) in challenges"
        :key="c.id"
        class="ck-card"
        :style="{ '--i': i }"
        :class="{ 'is-active': c.todayChecked }"
      >
        <header class="ck-card-top">
          <span class="ck-card-ico" aria-hidden="true">{{ c.icon }}</span>
          <div class="ck-card-title">
            <h3>{{ c.title }}</h3>
            <p>{{ c.subtitle }}</p>
          </div>
          <span v-if="c.todayChecked" class="ck-flag">今日已打卡</span>
        </header>

        <div class="ck-card-mid">
          <div class="ck-mini-ring" :style="{ '--p': Math.min(1, (c.streak || 0) / (c.targetDays || 7)) }">
            <b>{{ c.streak || 0 }}</b>
            <span>/ {{ c.targetDays }} 天</span>
          </div>
          <div class="ck-card-stats">
            <div><b>{{ c.totalCount || 0 }}</b><span>累计</span></div>
            <div><b>{{ c.maxStreak || 0 }}</b><span>最长</span></div>
            <div><b>{{ c.participantCount || 0 }}</b><span>参与</span></div>
          </div>
        </div>

        <p class="ck-card-desc">{{ c.description }}</p>

        <footer class="ck-card-foot">
          <button
            class="ck-btn"
            :class="c.todayChecked ? 'ck-btn-ghost' : 'ck-btn-dark'"
            type="button"
            :disabled="c.todayChecked"
            @click="openCheckin(c)"
          >
            {{ c.todayChecked ? '今日已打卡' : (c.joined ? '今日打卡' : '参加挑战') }}
          </button>
          <button class="ck-btn ck-btn-text" type="button" @click="openRank(c)">
            看榜单
          </button>
        </footer>
      </article>
    </div>

    <!-- ================= 榜单抽屉 ================= -->
    <div v-if="rankOpen" class="ck-scrim" @click.self="rankOpen = false">
      <aside class="ck-drawer" role="dialog" aria-modal="true" aria-label="打卡榜单">
        <header class="ck-drawer-head">
          <div>
            <p class="ck-eyebrow">Leaderboard</p>
            <h3>{{ rankChallenge?.title }}</h3>
          </div>
          <button class="ck-x" type="button" aria-label="关闭" @click="rankOpen = false">
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18"/></svg>
          </button>
        </header>

        <div v-if="rankLoading" class="ck-loading"><span class="ck-spinner"></span>正在统计…</div>
        <ol v-else-if="rankList.length" class="ck-rank">
          <li v-for="r in rankList" :key="r.userId" :class="{ 'is-me': r.me }">
            <span class="ck-rank-no" :class="'no' + r.rank">{{ r.rank }}</span>
            <img class="mkp-avatar" :src="r.avatar || DEMO_AV" alt="" width="34" height="34" />
            <div class="ck-rank-name">
              <b>{{ r.nickname }}<em v-if="r.me">我</em></b>
              <span>连续 {{ r.streak }} 天</span>
            </div>
            <span class="ck-rank-total">{{ r.totalCount }} 次</span>
          </li>
        </ol>
        <div v-else class="ck-empty">
          <div aria-hidden="true">🌱</div>
          <p>还没有人打卡，你可以做第一个</p>
        </div>
      </aside>
    </div>

    <!-- ================= 打卡弹窗 ================= -->
    <div v-if="modal" class="ck-scrim" @click.self="closeModal">
      <div class="ck-modal" role="dialog" aria-modal="true" aria-label="打卡">
        <header class="ck-modal-head">
          <span class="ck-modal-ico" aria-hidden="true">{{ modal.challenge.icon }}</span>
          <div>
            <h3>{{ modal.challenge.title }}</h3>
            <p>第 {{ (modal.challenge.streak || 0) + 1 }} 天 · 说点什么留个记录</p>
          </div>
          <button class="ck-x" type="button" aria-label="关闭" @click="closeModal">
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18"/></svg>
          </button>
        </header>

        <textarea
          v-model="modal.content"
          class="ck-input ck-ta"
          rows="4"
          maxlength="200"
          placeholder="今天遛了多久？它有没有什么新变化？"
        ></textarea>

        <div v-if="modal.imgs.length" class="ck-imgs">
          <div v-for="(im, i) in modal.imgs" :key="im" class="ck-img">
            <img :src="im" alt="" />
            <button type="button" aria-label="移除图片" @click="modal.imgs.splice(i, 1)">×</button>
          </div>
        </div>

        <div class="ck-modal-tools">
          <button class="ck-btn ck-btn-ghost" type="button" :disabled="modal.uploading" @click="pickRef?.click()">
            {{ modal.uploading ? '上传中…' : '＋ 添加图片' }}
          </button>
          <input ref="pickRef" class="mkp-sr-only" type="file" accept="image/*" multiple @change="onPick" />
          <span class="ck-hint">内容会同步到广场，可留空只打卡</span>
        </div>

        <footer class="ck-modal-foot">
          <button class="ck-btn ck-btn-text" type="button" @click="closeModal">取消</button>
          <button class="ck-btn ck-btn-dark" type="button" :disabled="modal.submitting" @click="submitCheckin">
            {{ modal.submitting ? '打卡中…' : '完成打卡' }}
          </button>
        </footer>
      </div>
    </div>

    <!-- 打卡成功的彩带 -->
    <canvas ref="fx" class="ck-fx" aria-hidden="true"></canvas>
  </section>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount, nextTick } from 'vue'
import {
  getChallenges,
  getCheckinOverview,
  joinChallenge,
  doCheckin,
  getCheckinRank,
  uploadPostImages
} from '../api'
import { toastSuccess, toastError } from '../utils/toast'

const DEMO_AV = '/mkp/a04.png'
const RING_LEN = 2 * Math.PI * 70

const loading = ref(true)
const challenges = ref([])
const overview = ref({ totalCount: 0, currentStreak: 0, maxStreak: 0, activeChallenges: 0, heatmap: [], badges: [] })
const displayStreak = ref(0)

const modal = ref(null)
const pickRef = ref(null)
const fx = ref(null)

const rankOpen = ref(false)
const rankLoading = ref(false)
const rankList = ref([])
const rankChallenge = ref(null)

let rafId = 0
let reduceMotion = false

/* ---------- 派生 ---------- */
const heatmap = computed(() => overview.value.heatmap || [])
const heatTotal = computed(() => heatmap.value.reduce((sum, c) => sum + (c.count || 0), 0))
const earnedCount = computed(() => (overview.value.badges || []).filter((b) => b.earned).length)

const ringTarget = computed(() => {
  const joined = challenges.value.filter((c) => c.joined)
  if (!joined.length) return 7
  return Math.max(...joined.map((c) => c.targetDays || 7))
})
const ringPct = computed(() => Math.min(1, (overview.value.currentStreak || 0) / ringTarget.value))

const nextChallenge = computed(() => {
  const joined = challenges.value.filter((c) => c.joined)
  return joined.find((c) => !c.todayChecked) || joined[0] || challenges.value[0] || null
})

function heatLevel (count) {
  if (!count) return 0
  if (count === 1) return 1
  if (count === 2) return 2
  return 3
}

/* ---------- 数据加载 ---------- */
async function load () {
  loading.value = true
  try {
    const [list, ov] = await Promise.all([getChallenges(), getCheckinOverview()])
    challenges.value = list || []
    overview.value = ov || overview.value
    await nextTick()
    countUp(ov?.currentStreak || 0)
  } catch {
    /* interceptor 已提示 */
  } finally {
    loading.value = false
  }
}

async function loadOverview () {
  try {
    overview.value = (await getCheckinOverview()) || overview.value
    countUp(overview.value.currentStreak || 0)
  } catch {
    /* 忽略 */
  }
}

/* 数字滚动：只在页面首次进入和打卡后各跑一次 */
function countUp (target) {
  if (reduceMotion || !target) {
    displayStreak.value = target || 0
    return
  }
  cancelAnimationFrame(rafId)
  const from = displayStreak.value
  const start = performance.now()
  const dur = 520
  const tick = (now) => {
    const t = Math.min(1, (now - start) / dur)
    const eased = 1 - Math.pow(1 - t, 3)
    displayStreak.value = Math.round(from + (target - from) * eased)
    if (t < 1) rafId = requestAnimationFrame(tick)
  }
  rafId = requestAnimationFrame(tick)
}

/* ---------- 打卡 ---------- */
async function openCheckin (c) {
  if (!c || c.todayChecked) return
  if (!c.joined) {
    try {
      await joinChallenge(c.id)
      c.joined = true
    } catch {
      return
    }
  }
  modal.value = { challenge: c, content: '', imgs: [], submitting: false, uploading: false }
}

function closeModal () {
  modal.value = null
}

async function onPick (e) {
  const files = Array.from(e.target.files || [])
  e.target.value = ''
  if (!files.length || !modal.value) return
  modal.value.uploading = true
  try {
    const urls = (await uploadPostImages(files)) || []
    modal.value.imgs.push(...urls)
  } catch {
    /* interceptor 已提示 */
  } finally {
    if (modal.value) modal.value.uploading = false
  }
}

async function submitCheckin () {
  const m = modal.value
  if (!m || m.submitting) return
  m.submitting = true
  try {
    const res = await doCheckin(m.challenge.id, {
      content: m.content.trim(),
      images: m.imgs
    })
    const c = m.challenge
    c.joined = true
    c.todayChecked = true
    c.streak = res.streak
    c.totalCount = res.totalCount
    c.maxStreak = Math.max(c.maxStreak || 0, res.maxStreak || 0)
    modal.value = null
    await loadOverview()
    burst()
    if (res.newBadges && res.newBadges.length) {
      toastSuccess(`打卡成功 · 解锁徽章「${res.newBadges[0].name}」`)
    } else {
      toastSuccess(`打卡成功，连续 ${res.streak} 天`)
    }
  } catch (e) {
    toastError(e?.message || '打卡失败')
  } finally {
    if (modal.value) modal.value.submitting = false
  }
}

/* ---------- 榜单 ---------- */
async function openRank (c) {
  rankChallenge.value = c
  rankOpen.value = true
  rankLoading.value = true
  rankList.value = []
  try {
    rankList.value = (await getCheckinRank(c.id)) || []
  } catch {
    /* interceptor 已提示 */
  } finally {
    rankLoading.value = false
  }
}

/* ---------- 彩带 ---------- */
function burst () {
  const cv = fx.value
  if (!cv || reduceMotion) return
  const dpr = window.devicePixelRatio || 1
  const w = window.innerWidth
  const h = window.innerHeight
  cv.width = w * dpr
  cv.height = h * dpr
  cv.style.width = w + 'px'
  cv.style.height = h + 'px'
  const ctx = cv.getContext('2d')
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0)

  const colors = ['#E4572E', '#E8A33D', '#4F8A66', '#211D16', '#F7C8B6']
  const parts = Array.from({ length: 46 }, () => ({
    x: w * 0.5 + (Math.random() - 0.5) * 180,
    y: h * 0.42,
    vx: (Math.random() - 0.5) * 9,
    vy: -Math.random() * 9 - 3,
    r: 3 + Math.random() * 5,
    rot: Math.random() * Math.PI,
    vr: (Math.random() - 0.5) * 0.3,
    c: colors[Math.floor(Math.random() * colors.length)]
  }))

  const start = performance.now()
  cv.style.display = 'block'

  const tick = (now) => {
    const t = now - start
    ctx.clearRect(0, 0, w, h)
    if (t > 1400) {
      cv.style.display = 'none'
      return
    }
    ctx.globalAlpha = Math.max(0, 1 - t / 1400)
    for (const p of parts) {
      p.vy += 0.28
      p.x += p.vx
      p.y += p.vy
      p.rot += p.vr
      ctx.save()
      ctx.translate(p.x, p.y)
      ctx.rotate(p.rot)
      ctx.fillStyle = p.c
      ctx.fillRect(-p.r / 2, -p.r / 2, p.r, p.r * 0.7)
      ctx.restore()
    }
    rafId = requestAnimationFrame(tick)
  }
  rafId = requestAnimationFrame(tick)
}

function onKey (e) {
  if (e.key === 'Escape') {
    rankOpen.value = false
    closeModal()
  }
}

onMounted(async () => {
  reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches
  await load()
  document.addEventListener('keydown', onKey)
})

onBeforeUnmount(() => {
  cancelAnimationFrame(rafId)
  document.removeEventListener('keydown', onKey)
})
</script>

<style>
/* ============================================================
   打卡挑战（社交广场子页）
   视觉：米白纸面 + 深色卡片 + 赤陶橙强调，与广场帖子卡同源
   ============================================================ */
.ck {
  width: min(1360px, 100% - 64px);
  margin: 0 auto;
  padding: 26px 0 46px;
  --ck-accent: var(--mkp-accent);
  --ck-accent-soft: var(--mkp-accent-soft);
}

/* ---------- 顶部总览 ---------- */
.ck-hero {
  position: relative;
  display: grid;
  grid-template-columns: 1fr 220px;
  align-items: center;
  gap: 24px;
  background: var(--mkp-surface);
  border: 1px solid var(--mkp-line);
  border-radius: 26px;
  padding: 30px 34px;
  box-shadow: var(--mkp-sh1);
  overflow: hidden;
}
.ck-hero::before {
  content: "";
  position: absolute;
  right: -60px;
  top: -90px;
  width: 280px;
  height: 280px;
  border-radius: 50%;
  background: radial-gradient(circle at 30% 30%, rgba(228, 87, 46, .16), rgba(228, 87, 46, 0) 68%);
  pointer-events: none;
}
.ck-eyebrow {
  margin: 0 0 8px;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: .18em;
  text-transform: uppercase;
  color: var(--mkp-ink3);
}
.ck-streak {
  display: flex;
  align-items: flex-end;
  gap: 10px;
}
.ck-streak-num {
  font-size: 64px;
  line-height: .92;
  font-weight: 800;
  letter-spacing: -.04em;
  font-variant-numeric: tabular-nums;
  color: var(--mkp-ink);
}
.ck-streak-unit {
  font-size: 13px;
  font-weight: 700;
  color: var(--mkp-ink2);
  line-height: 1.35;
  padding-bottom: 6px;
}
.ck-streak-unit i {
  font-style: normal;
  font-weight: 500;
  color: var(--mkp-ink3);
  font-size: 12px;
}
.ck-hero-meta {
  margin: 14px 0 0;
  font-size: 13px;
  color: var(--mkp-ink2);
}
.ck-hero-meta b {
  color: var(--mkp-ink);
  font-weight: 800;
  font-variant-numeric: tabular-nums;
}
.ck-hero-actions {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-top: 20px;
  flex-wrap: wrap;
}
.ck-state {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 12.5px;
  color: var(--mkp-ink3);
}
.ck-state i {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--mkp-ink3);
}
.ck-state.is-done {
  color: var(--mkp-online);
}
.ck-state.is-done i {
  background: var(--mkp-online);
  box-shadow: 0 0 0 4px rgba(79, 138, 102, .14);
}

.ck-hero-ring {
  position: relative;
  width: 180px;
  height: 180px;
  justify-self: center;
}
.ck-hero-ring svg {
  width: 180px;
  height: 180px;
  transform: rotate(-90deg);
}
.ck-ring-track {
  fill: none;
  stroke: var(--mkp-line2);
  stroke-width: 10;
}
.ck-ring-bar {
  fill: none;
  stroke: url(#ckRing);
  stroke-width: 10;
  stroke-linecap: round;
  transition: stroke-dashoffset .9s var(--mkp-ease);
}
.ck-ring-text {
  position: absolute;
  inset: 0;
  display: grid;
  place-content: center;
  text-align: center;
  gap: 2px;
}
.ck-ring-text b {
  font-size: 26px;
  font-weight: 800;
  letter-spacing: -.02em;
  font-variant-numeric: tabular-nums;
}
.ck-ring-text span {
  font-size: 11px;
  color: var(--mkp-ink3);
}

/* ---------- 热力图 + 徽章 ---------- */
.ck-panels {
  display: grid;
  grid-template-columns: 1.25fr 1fr;
  gap: 18px;
  margin-top: 18px;
}
.ck-panel {
  background: var(--mkp-surface);
  border: 1px solid var(--mkp-line);
  border-radius: 20px;
  padding: 20px 22px;
  box-shadow: var(--mkp-sh1);
}
.ck-panel-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}
.ck-panel-head h3 {
  margin: 0;
  font-size: 14px;
  font-weight: 800;
}
.ck-panel-head span {
  font-size: 11.5px;
  color: var(--mkp-ink3);
}

.ck-heat {
  display: grid;
  grid-template-rows: repeat(7, 1fr);
  grid-auto-flow: column;
  grid-auto-columns: 1fr;
  gap: 4px;
}
.ck-heat-cell {
  aspect-ratio: 1;
  border-radius: 3px;
  background: #EDE9E0;
  animation: ck-cell-in .4s var(--mkp-ease) both;
  animation-delay: calc(var(--i, 0) * 3ms);
}
.ck-heat-cell.lv1 { background: #F6C9B8; }
.ck-heat-cell.lv2 { background: #EE997B; }
.ck-heat-cell.lv3 { background: var(--mkp-accent); }
@keyframes ck-cell-in {
  from { opacity: 0; transform: scale(.6); }
  to { opacity: 1; transform: none; }
}
.ck-heat-legend {
  display: flex;
  align-items: center;
  gap: 5px;
  margin-top: 10px;
  font-size: 10.5px;
  color: var(--mkp-ink3);
}
.ck-heat-legend i {
  width: 10px;
  height: 10px;
  border-radius: 3px;
  background: #EDE9E0;
}
.ck-heat-legend i.lv1 { background: #F6C9B8; }
.ck-heat-legend i.lv2 { background: #EE997B; }
.ck-heat-legend i.lv3 { background: var(--mkp-accent); }

.ck-badges {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(96px, 1fr));
  gap: 10px;
}
.ck-badge {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  padding: 12px 8px 10px;
  border-radius: 14px;
  background: var(--mkp-surface2);
  border: 1px solid var(--mkp-line2);
  text-align: center;
  transition: transform .2s var(--mkp-ease), box-shadow .2s var(--mkp-ease);
}
.ck-badge:hover {
  transform: translateY(-2px);
  box-shadow: var(--mkp-sh1);
}
.ck-badge-ico { font-size: 22px; line-height: 1; }
.ck-badge b { font-size: 11.5px; font-weight: 700; }
.ck-badge small {
  font-size: 10px;
  color: var(--mkp-ink3);
  line-height: 1.35;
}
.ck-badge.is-locked {
  opacity: .42;
  filter: grayscale(1);
}

/* ---------- 挑战列表 ---------- */
.ck-sec-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 16px;
  margin: 34px 0 14px;
}
.ck-sec-head h2 {
  margin: 0;
  font-size: 18px;
  font-weight: 800;
  letter-spacing: -.01em;
}
.ck-sec-head p {
  margin: 0;
  font-size: 12px;
  color: var(--mkp-ink3);
}

.ck-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
  gap: 16px;
}
.ck-card {
  display: flex;
  flex-direction: column;
  gap: 14px;
  background: var(--mkp-dark);
  color: #F6F3EC;
  border-radius: 20px;
  padding: 20px 20px 16px;
  box-shadow: 0 4px 14px rgba(28, 24, 19, .1);
  animation: ck-card-in .5s var(--mkp-ease) both;
  animation-delay: calc(var(--i, 0) * 55ms);
  transition: transform .22s var(--mkp-ease), box-shadow .22s var(--mkp-ease);
}
.ck-card:hover {
  transform: translateY(-4px);
  box-shadow: 0 16px 34px rgba(28, 24, 19, .22);
}
.ck-card.is-active {
  box-shadow: 0 0 0 1px rgba(228, 87, 46, .5), 0 16px 34px rgba(28, 24, 19, .24);
}
@keyframes ck-card-in {
  from { opacity: 0; transform: translateY(14px); }
  to { opacity: 1; transform: none; }
}
.ck-card-top {
  display: flex;
  align-items: flex-start;
  gap: 12px;
}
.ck-card-ico {
  width: 42px;
  height: 42px;
  flex: none;
  border-radius: 13px;
  display: grid;
  place-items: center;
  font-size: 20px;
  background: rgba(255, 255, 255, .09);
}
.ck-card-title { flex: 1; min-width: 0; }
.ck-card-title h3 {
  margin: 0 0 3px;
  font-size: 15px;
  font-weight: 800;
  color: #F6F3EC;
}
.ck-card-title p {
  margin: 0;
  font-size: 11.5px;
  color: rgba(246, 243, 236, .55);
}
.ck-flag {
  flex: none;
  font-size: 10px;
  font-weight: 700;
  padding: 3px 9px;
  border-radius: 999px;
  color: #F7C8B6;
  background: rgba(228, 87, 46, .18);
  border: 1px solid rgba(228, 87, 46, .36);
}

.ck-card-mid {
  display: flex;
  align-items: center;
  gap: 16px;
}
.ck-mini-ring {
  --p: 0;
  position: relative;
  width: 74px;
  height: 74px;
  flex: none;
  border-radius: 50%;
  display: grid;
  place-content: center;
  text-align: center;
  background:
    radial-gradient(closest-side, var(--mkp-dark) 76%, transparent 77% 100%),
    conic-gradient(var(--mkp-accent) calc(var(--p) * 360deg), rgba(255, 255, 255, .14) 0);
}
.ck-mini-ring b {
  font-size: 20px;
  line-height: 1;
  font-variant-numeric: tabular-nums;
}
.ck-mini-ring span {
  font-size: 9.5px;
  color: rgba(246, 243, 236, .5);
}
.ck-card-stats {
  display: flex;
  gap: 18px;
}
.ck-card-stats div {
  display: flex;
  flex-direction: column;
  gap: 1px;
}
.ck-card-stats b {
  font-size: 17px;
  font-weight: 800;
  font-variant-numeric: tabular-nums;
}
.ck-card-stats span {
  font-size: 10.5px;
  color: rgba(246, 243, 236, .5);
}
.ck-card-desc {
  margin: 0;
  font-size: 11.5px;
  line-height: 1.65;
  color: rgba(246, 243, 236, .58);
  min-height: 38px;
}
.ck-card-foot {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: auto;
  padding-top: 4px;
}

/* ---------- 按钮 ---------- */
.ck-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  border: none;
  cursor: pointer;
  border-radius: 999px;
  font-family: inherit;
  font-size: 12px;
  font-weight: 700;
  padding: 9px 18px;
  transition: all .18s var(--mkp-ease);
}
.ck-btn:disabled { opacity: .5; cursor: not-allowed; }
.ck-btn-dark {
  background: var(--mkp-accent);
  color: #fff;
  box-shadow: 0 8px 18px rgba(228, 87, 46, .22);
}
.ck-btn-dark:hover:not(:disabled) { background: var(--mkp-accent-deep); }
.ck-card .ck-btn-dark {
  background: #F6F3EC;
  color: #1C1813;
  box-shadow: none;
}
.ck-card .ck-btn-dark:hover:not(:disabled) { background: #fff; }
.ck-btn-ghost {
  background: transparent;
  border: 1px solid var(--mkp-line);
  color: var(--mkp-ink2);
}
.ck-btn-ghost:hover:not(:disabled) { border-color: var(--mkp-ink); color: var(--mkp-ink); }
.ck-card .ck-btn-ghost {
  border-color: rgba(246, 243, 236, .22);
  color: rgba(246, 243, 236, .6);
}
.ck-btn-text {
  background: transparent;
  color: rgba(246, 243, 236, .55);
  padding: 9px 10px;
}
.ck-btn-text:hover { color: #F6F3EC; }

/* ---------- 加载 / 空态 ---------- */
.ck-loading {
  display: flex;
  align-items: center;
  gap: 10px;
  justify-content: center;
  padding: 46px 0;
  font-size: 12.5px;
  color: var(--mkp-ink3);
}
.ck-spinner {
  width: 16px;
  height: 16px;
  border-radius: 50%;
  border: 2px solid rgba(33, 29, 22, .14);
  border-top-color: var(--mkp-ink);
  animation: ck-spin .7s linear infinite;
}
@keyframes ck-spin { to { transform: rotate(360deg); } }
.ck-empty {
  text-align: center;
  padding: 40px 10px;
  color: var(--mkp-ink3);
}
.ck-empty div { font-size: 30px; margin-bottom: 8px; }
.ck-empty p { margin: 0; font-size: 12.5px; }

/* ---------- 抽屉 / 弹窗 ---------- */
.ck-scrim {
  position: fixed;
  inset: 0;
  z-index: 200;
  background: rgba(28, 24, 19, .42);
  backdrop-filter: blur(4px);
  display: grid;
  place-items: center;
  padding: 24px;
}
.ck-drawer {
  position: fixed;
  top: 0;
  right: 0;
  bottom: 0;
  width: min(400px, 100%);
  background: var(--mkp-paper);
  padding: 24px;
  overflow-y: auto;
  box-shadow: -18px 0 50px rgba(28, 24, 19, .18);
  animation: ck-slide-in .3s var(--mkp-ease) both;
}
@keyframes ck-slide-in {
  from { transform: translateX(28px); opacity: 0; }
  to { transform: none; opacity: 1; }
}
.ck-drawer-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 18px;
}
.ck-drawer-head h3 { margin: 0; font-size: 17px; font-weight: 800; }
.ck-x {
  width: 30px;
  height: 30px;
  flex: none;
  border-radius: 50%;
  border: 1px solid var(--mkp-line);
  background: #fff;
  color: var(--mkp-ink2);
  display: grid;
  place-items: center;
  cursor: pointer;
}
.ck-x:hover { color: var(--mkp-ink); border-color: var(--mkp-ink); }

.ck-rank { list-style: none; margin: 0; padding: 0; display: grid; gap: 8px; }
.ck-rank li {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 11px 13px;
  background: #fff;
  border: 1px solid var(--mkp-line);
  border-radius: 14px;
}
.ck-rank li.is-me {
  border-color: rgba(228, 87, 46, .5);
  box-shadow: 0 0 0 1px rgba(228, 87, 46, .18);
}
.ck-rank-no {
  width: 22px;
  text-align: center;
  font-size: 12px;
  font-weight: 800;
  color: var(--mkp-ink3);
  font-variant-numeric: tabular-nums;
}
.ck-rank-no.no1 { color: #C9971F; }
.ck-rank-no.no2 { color: #8A8A8A; }
.ck-rank-no.no3 { color: #A9764B; }
.ck-rank-name { flex: 1; min-width: 0; }
.ck-rank-name b {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  font-weight: 700;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.ck-rank-name em {
  font-style: normal;
  font-size: 9.5px;
  padding: 1px 6px;
  border-radius: 999px;
  background: var(--mkp-accent-soft);
  color: var(--mkp-accent-deep);
}
.ck-rank-name span { font-size: 11px; color: var(--mkp-ink3); }
.ck-rank-total {
  font-size: 12px;
  font-weight: 700;
  color: var(--mkp-ink2);
  font-variant-numeric: tabular-nums;
}

.ck-modal {
  width: min(460px, 100%);
  background: #fff;
  border-radius: 22px;
  padding: 22px;
  box-shadow: var(--mkp-sh2);
  animation: ck-pop .26s var(--mkp-ease) both;
}
@keyframes ck-pop {
  from { opacity: 0; transform: translateY(10px) scale(.98); }
  to { opacity: 1; transform: none; }
}
.ck-modal-head {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  margin-bottom: 16px;
}
.ck-modal-ico {
  width: 40px;
  height: 40px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 12px;
  background: var(--mkp-surface2);
  border: 1px solid var(--mkp-line2);
  font-size: 19px;
}
.ck-modal-head > div { flex: 1; min-width: 0; }
.ck-modal-head h3 { margin: 0 0 2px; font-size: 15px; font-weight: 800; }
.ck-modal-head p { margin: 0; font-size: 11.5px; color: var(--mkp-ink3); }
.ck-input {
  width: 100%;
  font-family: inherit;
  font-size: 13px;
  line-height: 1.65;
  color: var(--mkp-ink);
  background: var(--mkp-surface2);
  border: 1px solid var(--mkp-line);
  border-radius: 14px;
  padding: 12px 14px;
  outline: none;
  resize: vertical;
  transition: border-color .18s var(--mkp-ease), box-shadow .18s var(--mkp-ease);
}
.ck-input:focus {
  border-color: rgba(228, 87, 46, .55);
  box-shadow: 0 0 0 3px rgba(228, 87, 46, .12);
  background: #fff;
}
.ck-imgs { display: flex; gap: 8px; flex-wrap: wrap; margin-top: 10px; }
.ck-img { position: relative; width: 70px; height: 70px; border-radius: 12px; overflow: hidden; }
.ck-img img { width: 100%; height: 100%; object-fit: cover; display: block; }
.ck-img button {
  position: absolute;
  top: 3px;
  right: 3px;
  width: 20px;
  height: 20px;
  border-radius: 50%;
  border: none;
  background: rgba(9, 9, 11, .6);
  color: #fff;
  cursor: pointer;
  line-height: 1;
}
.ck-modal-tools {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 12px;
  flex-wrap: wrap;
}
.ck-hint { font-size: 11px; color: var(--mkp-ink3); }
.ck-modal-foot {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 18px;
}
.ck-modal-foot .ck-btn-text { color: var(--mkp-ink3); }
.ck-modal-foot .ck-btn-text:hover { color: var(--mkp-ink); }

.ck-fx {
  position: fixed;
  inset: 0;
  z-index: 300;
  pointer-events: none;
  display: none;
}

/* ---------- 响应式 ---------- */
@media (max-width: 900px) {
  .ck { width: calc(100% - 36px); }
  .ck-hero { grid-template-columns: 1fr; padding: 24px; }
  .ck-hero-ring { display: none; }
  .ck-panels { grid-template-columns: 1fr; }
  .ck-streak-num { font-size: 52px; }
  .ck-sec-head { flex-direction: column; align-items: flex-start; gap: 4px; }
}

@media (prefers-reduced-motion: reduce) {
  .ck-card, .ck-heat-cell, .ck-drawer, .ck-modal { animation: none; }
  .ck-ring-bar { transition: none; }
}
</style>
