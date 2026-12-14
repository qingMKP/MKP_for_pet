<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import MkpTopNav from '../components/MkpTopNav.vue'
import '../assets/mkp/mkp.css'
import '../assets/mkp/mkp-pages.css'
import {
  getRecipeDetail, likeRecipe, favoriteRecipe, deleteRecipe,
  getRecipeComments, addRecipeComment
} from '../api'
import { toast, toastError } from '../utils/toast'

/* ================================================================
   智能食谱（详情页）
   - 营养结论（热量 / 供能占比 / 钙磷比 / 是否达标）全部来自后端营养引擎，
     前端不做任何营养换算，避免两套口径。
   ================================================================ */
const route = useRoute()
const router = useRouter()
const id = Number(route.params.id)

const loading = ref(true)
const data = ref(null)
const comments = ref([])
const commentText = ref('')
const submitting = ref(false)

const PURPOSE_TEXT = {
  daily: '日常', loss: '减重', gain: '增肌', digest: '肠胃敏感', postop: '术后恢复'
}

const nutrition = computed(() => data.value?.nutrition)
const notReady = computed(() => !loading.value && !data.value)

async function load () {
  loading.value = true
  try {
    data.value = await getRecipeDetail(id)
    comments.value = (await getRecipeComments(id)) || []
  } catch {
    data.value = null
  } finally {
    loading.value = false
  }
}

async function toggleLike () {
  if (!data.value) return
  try {
    const r = await likeRecipe(id)
    data.value.liked = r.liked
    data.value.likeCount = r.likeCount
  } catch { /* 已提示 */ }
}

async function toggleFavorite () {
  if (!data.value) return
  try {
    const r = await favoriteRecipe(id)
    data.value.favorited = r.favorited
    data.value.favoriteCount = r.favoriteCount
  } catch { /* 已提示 */ }
}

async function submitComment () {
  const t = commentText.value.trim()
  if (!t) return toastError('评论内容不能为空')
  submitting.value = true
  try {
    const c = await addRecipeComment(id, t)
    comments.value.unshift(c)
    commentText.value = ''
    if (data.value) data.value.commentCount = (data.value.commentCount || 0) + 1
    toast('评论成功')
  } catch { /* 已提示 */ } finally {
    submitting.value = false
  }
}

async function remove () {
  if (!confirm('确定删除这份食谱吗？')) return
  try {
    await deleteRecipe(id)
    toast('已删除')
    router.replace('/recipe')
  } catch { /* 已提示 */ }
}

onMounted(load)
</script>

<template>
  <div class="mkp-page pg-recipe">
    <div class="bg-layer" aria-hidden="true">
      <div class="blob b1"></div><div class="blob b2"></div>
    </div>

    <MkpTopNav active="/recipe" :show-search="false" :show-action="false" />

    <main class="d-main">
      <div class="d-wrap">
        <div v-if="loading" class="d-state"><div class="sp"></div><p>加载中…</p></div>

        <div v-else-if="notReady" class="d-state">
          <div class="d-emoji">🍲</div>
          <h3>食谱不存在或未公开</h3>
          <button class="btn btn-ghost" type="button" @click="router.push('/recipe')">返回列表</button>
        </div>

        <template v-else>
          <header class="d-head glass">
            <div class="d-head-tx">
              <div class="d-tags">
                <span class="r-tag">{{ data.species }}</span>
                <span class="r-tag r-tag-goal">{{ PURPOSE_TEXT[data.purpose] || '日常' }}</span>
                <span class="r-tag" v-if="data.source === 'ai'">AI 配方</span>
                <span class="r-tag" v-if="data.status === 0">草稿</span>
              </div>
              <h1>{{ data.title }}</h1>
              <p>{{ data.summary || '—' }}</p>
              <div class="d-meta">
                <span class="d-author">
                  <img v-if="data.authorAvatar" class="mkp-avatar" :src="data.authorAvatar" alt="" width="26" height="26" />
                  {{ data.authorName || '匿名' }}
                </span>
                <span>浏览 {{ data.viewCount }}</span>
                <span>收藏 {{ data.favoriteCount }}</span>
              </div>
            </div>
            <div class="d-cover" v-if="data.coverImage"><img :src="data.coverImage" :alt="data.title" /></div>
          </header>

          <div class="d-cols">
            <!-- 左：食材 + 步骤 -->
            <div class="d-left">
              <section class="d-card glass">
                <h2>食材与克数</h2>
                <table class="d-tbl">
                  <thead><tr><th>食材</th><th>克数</th><th>热量</th><th>蛋白</th><th>脂肪</th></tr></thead>
                  <tbody>
                    <tr v-for="(i, idx) in data.ingredients" :key="idx" :class="{ 'is-bad': i.forbidden || !i.matched }">
                      <td>
                        {{ i.name }}
                        <span v-if="i.forbidden" class="d-bad">禁忌</span>
                        <span v-else-if="!i.matched" class="d-bad">未收录</span>
                      </td>
                      <td>{{ i.amountG }}g</td>
                      <td>{{ i.kcal ?? '—' }}</td>
                      <td>{{ i.proteinG ?? '—' }}</td>
                      <td>{{ i.fatG ?? '—' }}</td>
                    </tr>
                  </tbody>
                </table>
              </section>

              <section class="d-card glass">
                <h2>制作步骤</h2>
                <pre class="d-steps">{{ data.steps || '暂无步骤' }}</pre>
              </section>

              <section class="d-card glass" v-if="data.images && data.images.length">
                <h2>成品图</h2>
                <div class="d-imgs">
                  <img v-for="(img, i) in data.images" :key="i" :src="img" alt="" />
                </div>
              </section>
            </div>

            <!-- 右：营养结论 + 操作 -->
            <aside class="d-right">
              <section class="d-card glass d-nut" v-if="nutrition">
                <h2>营养结论</h2>
                <div class="d-kcal"><b>{{ nutrition.totalKcal }}</b><span>kcal / 天</span></div>
                <div class="d-bars">
                  <div class="d-bar"><i>蛋白 {{ nutrition.proteinPct ?? 0 }}%</i><em :style="{ width: Math.min(100, nutrition.proteinPct || 0) + '%' }"></em></div>
                  <div class="d-bar d-bar-fat"><i>脂肪 {{ nutrition.fatPct ?? 0 }}%</i><em :style="{ width: Math.min(100, nutrition.fatPct || 0) + '%' }"></em></div>
                  <div class="d-bar d-bar-carb"><i>碳水 {{ nutrition.carbPct ?? 0 }}%</i><em :style="{ width: Math.min(100, nutrition.carbPct || 0) + '%' }"></em></div>
                </div>
                <ul class="d-nut-list">
                  <li>蛋白 <b>{{ nutrition.proteinG }}g</b> · 脂肪 <b>{{ nutrition.fatG }}g</b> · 碳水 <b>{{ nutrition.carbG }}g</b></li>
                  <li v-if="nutrition.caPRatio">钙磷比 <b>{{ nutrition.caPRatio }}</b>（建议 1.0~2.0）</li>
                  <li>每餐约 <b>{{ data.portionG || '—' }}g</b> · 每日 <b>{{ data.mealsPerDay }}</b> 餐</li>
                  <li :class="nutrition.ok ? 'is-ok' : 'is-warn'">{{ nutrition.ok ? '营养达标' : '营养未达标，请调整食材比例' }}</li>
                </ul>
                <p class="d-note" v-if="data.nutritionNote">{{ data.nutritionNote }}</p>
                <ul v-if="nutrition.issues && nutrition.issues.length" class="d-issues">
                  <li v-for="(it, idx) in nutrition.issues" :key="idx">{{ it }}</li>
                </ul>
                <p class="d-disclaim">以上为工程计算值，不能替代兽医或处方粮方案。</p>
              </section>

              <section class="d-card glass d-acts">
                <button class="d-act" type="button" :class="{ 'is-on': data.liked }" @click="toggleLike">
                  <span aria-hidden="true">♥</span>{{ data.liked ? '已点赞' : '点赞' }} {{ data.likeCount }}
                </button>
                <button class="d-act" type="button" :class="{ 'is-on': data.favorited }" @click="toggleFavorite">
                  <span aria-hidden="true">☆</span>{{ data.favorited ? '已收藏' : '收藏' }} {{ data.favoriteCount }}
                </button>
                <template v-if="data.mine">
                  <button class="d-act d-act-ghost" type="button" @click="router.push(`/recipe/publish?id=${data.id}`)">编辑</button>
                  <button class="d-act d-act-danger" type="button" @click="remove">删除</button>
                </template>
              </section>
            </aside>
          </div>

          <!-- 评论 -->
          <section class="d-card glass d-comments">
            <h2>评论 {{ data.commentCount }}</h2>
            <div class="d-input">
              <input v-model="commentText" maxlength="500" placeholder="说说你的做法或喂食反馈…" @keyup.enter="submitComment" />
              <button class="btn btn-dark" type="button" :disabled="submitting" @click="submitComment">发布</button>
            </div>
            <div v-if="!comments.length" class="d-empty">还没有评论，来说第一句</div>
            <ul v-else class="d-clist">
              <li v-for="c in comments" :key="c.id">
                <img v-if="c.avatar" class="mkp-avatar" :src="c.avatar" alt="" width="28" height="28" />
                <div class="d-ctx">
                  <b>{{ c.nickname || '匿名' }}</b>
                  <p>{{ c.content }}</p>
                </div>
              </li>
            </ul>
          </section>
        </template>
      </div>
    </main>
  </div>
</template>

<style scoped>
.d-main { position: relative; z-index: 1; padding: 26px 0 80px; }
.d-wrap { width: min(1120px, calc(100% - 44px)); margin: 0 auto; display: flex; flex-direction: column; gap: 16px; }
.glass { background: rgba(255,255,255,.82); border: 1px solid rgba(255,255,255,.9); border-radius: 22px; box-shadow: 0 16px 40px rgba(31,26,20,.08); }
.bg-layer { position: fixed; inset: 0; z-index: 0; overflow: hidden; pointer-events: none; }
.blob { position: absolute; border-radius: 50%; filter: blur(70px); opacity: .45; }
.b1 { width: 420px; height: 420px; background: #ffe8b8; top: -90px; left: -60px; }
.b2 { width: 340px; height: 340px; background: #cfe3ff; top: 260px; right: -70px; }

.d-state { display: flex; flex-direction: column; align-items: center; gap: 10px; padding: 70px 20px; color: var(--mkp-ink3); }
.d-emoji { font-size: 46px; }

.d-head { display: grid; grid-template-columns: 1fr 300px; gap: 20px; padding: 24px 26px; }
.d-tags { display: flex; gap: 6px; flex-wrap: wrap; }
.r-tag { font-size: 11px; padding: 2px 9px; border-radius: 999px; background: var(--mkp-surface2, #f4f1ec); color: var(--mkp-ink2); }
.r-tag-goal { background: #fff2d6; color: #9a6412; }
.d-head h1 { margin: 10px 0 8px; font-size: 26px; color: var(--mkp-ink); }
.d-head-tx p { margin: 0; font-size: 13px; color: var(--mkp-ink3); line-height: 1.8; }
.d-meta { display: flex; align-items: center; gap: 14px; margin-top: 14px; font-size: 12px; color: var(--mkp-ink3); }
.d-author { display: inline-flex; align-items: center; gap: 6px; color: var(--mkp-ink2); }
.d-cover { border-radius: 16px; overflow: hidden; }
.d-cover img { width: 100%; height: 100%; object-fit: cover; display: block; }

.d-cols { display: grid; grid-template-columns: 1fr 340px; gap: 16px; align-items: start; }
.d-left, .d-right { display: flex; flex-direction: column; gap: 16px; }
.d-card { padding: 20px 22px; display: flex; flex-direction: column; gap: 12px; }
.d-card h2 { margin: 0; font-size: 14.5px; color: var(--mkp-ink); }

.d-tbl { width: 100%; border-collapse: collapse; font-size: 12.5px; }
.d-tbl th, .d-tbl td { text-align: left; padding: 8px; border-bottom: 1px solid rgba(0,0,0,.06); }
.d-tbl th { font-size: 11.5px; color: var(--mkp-ink3); font-weight: 600; }
.d-tbl tr.is-bad td { background: #fff4f2; }
.d-bad { margin-left: 6px; font-size: 10.5px; color: #c0392b; }
.d-steps { margin: 0; white-space: pre-wrap; font-family: inherit; font-size: 13px; line-height: 1.9; color: var(--mkp-ink2); }
.d-imgs { display: grid; grid-template-columns: repeat(auto-fill, minmax(120px, 1fr)); gap: 8px; }
.d-imgs img { width: 100%; height: 110px; object-fit: cover; border-radius: 10px; }

.d-nut { gap: 14px; }
.d-kcal { display: flex; align-items: baseline; gap: 8px; }
.d-kcal b { font-size: 30px; color: #c9871f; }
.d-kcal span { font-size: 12px; color: var(--mkp-ink3); }
.d-bars { display: flex; flex-direction: column; gap: 6px; }
.d-bar { position: relative; height: 16px; border-radius: 999px; background: rgba(0,0,0,.06); overflow: hidden; }
.d-bar i { position: absolute; left: 8px; top: 0; line-height: 16px; font-size: 10.5px; font-style: normal; color: #3a332b; z-index: 1; }
.d-bar em { position: absolute; left: 0; top: 0; height: 100%; background: #ffd48a; }
.d-bar-fat em { background: #ffc0ad; }
.d-bar-carb em { background: #b9d8ff; }
.d-nut-list { margin: 0; padding-left: 16px; font-size: 12px; color: var(--mkp-ink2); line-height: 1.9; }
.d-nut-list .is-ok { color: #2f7d43; font-weight: 700; }
.d-nut-list .is-warn { color: #b4530c; font-weight: 700; }
.d-note { margin: 0; font-size: 11.5px; color: var(--mkp-ink3); line-height: 1.7; }
.d-issues { margin: 0; padding: 10px 14px 10px 28px; background: #fff8ec; border-radius: 12px; font-size: 12px; color: #8a5a12; line-height: 1.75; }
.d-disclaim { margin: 0; font-size: 11px; color: #b09a7c; }

.d-acts { flex-direction: row; flex-wrap: wrap; gap: 8px; }
.d-act { flex: 1; min-width: 92px; padding: 10px 8px; border-radius: 12px; border: 1px solid rgba(0,0,0,.1); background: #fff; font-size: 12.5px; cursor: pointer; color: var(--mkp-ink2); }
.d-act span { margin-right: 4px; }
.d-act.is-on { background: #fff2d6; border-color: #f0cf95; color: #9a6412; font-weight: 700; }
.d-act-ghost { background: #f7f5f1; }
.d-act-danger { color: #c0392b; }

.d-comments { gap: 14px; }
.d-input { display: flex; gap: 8px; }
.d-input input { flex: 1; }
.d-empty { font-size: 12.5px; color: var(--mkp-ink3); padding: 10px 0; }
.d-clist { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: 12px; }
.d-clist li { display: flex; gap: 10px; }
.d-ctx b { font-size: 12.5px; color: var(--mkp-ink); }
.d-ctx p { margin: 3px 0 0; font-size: 12.5px; color: var(--mkp-ink2); line-height: 1.6; }

@media (max-width: 940px) {
  .d-head { grid-template-columns: 1fr; }
  .d-cols { grid-template-columns: 1fr; }
}
</style>
