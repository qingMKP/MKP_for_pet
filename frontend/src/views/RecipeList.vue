<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import MkpTopNav from '../components/MkpTopNav.vue'
import '../assets/mkp/mkp.css'
import '../assets/mkp/mkp-pages.css'
import {
  getRecipeList, generateRecipeByAi,
  getPetProfiles, createPetProfile, getIngredientList
} from '../api'
import { toast, toastError } from '../utils/toast'

/* ================================================================
   智能食谱（列表页）
   - 定位：营养均衡配餐。不是发帖子，也不是问诊。
   - 两条入口：① 分享自己的食谱  ② 让 AI 按宠物档案或临时填写的宠物信息配一套（带营养校验）
   - 与另外两个 AI 节点的边界：
       知识问答/找帖子找交易 → 智能助手
       宠物健康与症状判断   → 宠物服务
   ================================================================ */
const router = useRouter()

const loading = ref(true)
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = 12

const species = ref('')
const purpose = ref('')
const sort = ref('latest')

const SPECIES = [
  { key: '', label: '全部' },
  { key: '猫', label: '猫' },
  { key: '狗', label: '狗' },
  { key: '通用', label: '通用' }
]
const PURPOSES = [
  { key: '', label: '全部目的' },
  { key: 'daily', label: '日常' },
  { key: 'loss', label: '减重' },
  { key: 'gain', label: '增肌' },
  { key: 'digest', label: '肠胃敏感' },
  { key: 'postop', label: '术后恢复' }
]
const SORTS = [
  { key: 'latest', label: '最新' },
  { key: 'hot', label: '最热' },
  { key: 'kcal', label: '热量从低到高' }
]

const purposeText = (p) => (PURPOSES.find((x) => x.key === p)?.label || '日常')

/* ---------------- 列表 ---------------- */
async function load (reset = false) {
  if (reset) page.value = 1
  loading.value = true
  try {
    const r = await getRecipeList({
      species: species.value || undefined,
      purpose: purpose.value || undefined,
      sort: sort.value,
      page: page.value,
      size
    })
    list.value = r.records || []
    total.value = r.total || 0
  } catch {
    list.value = []
  } finally {
    loading.value = false
  }
}

function pickSpecies (k) { species.value = k; load(true) }
function pickPurpose (k) { purpose.value = k; load(true) }
function pickSort (k) { sort.value = k; load(true) }
function loadMore () { page.value += 1; load() }

/* ================= AI 配餐弹窗 ================= */
const aiOpen = ref(false)
const aiLoading = ref(false)
const profiles = ref([])
const profileId = ref(null)
/* 配餐对象：profile = 用我的宠物档案；temp = 临时填写一次，不保存 */
const petMode = ref('profile')
const tempPet = ref(blankTempPet())
const savingTemp = ref(false)
const aiPurpose = ref('daily')
const aiExisting = ref('')
const aiNotes = ref('')
const aiResult = ref(null)
/* 只用家里已有的食材：打开后后端会硬约束，模型加料会被移除 */
const onlyExisting = ref(false)
const library = ref([])

const existingList = computed(() =>
  aiExisting.value ? aiExisting.value.split(/[,，、\s]+/).filter(Boolean) : []
)
/* 用户填的食材里如果有禁忌项，先在输入处就拦一下 */
const forbiddenHits = computed(() =>
  existingList.value.filter((name) => {
    const ing = library.value.find((x) => x.name === name || (x.alias || '').includes(name))
    return ing && ing.forbidden === 1
  })
)

function blankTempPet () {
  return { name: '', species: '猫', breed: '', ageMonth: '', weightKg: '', neutered: 1, activity: 2 }
}

async function openAi () {
  aiOpen.value = true
  aiResult.value = null
  await loadProfiles()
}

async function loadProfiles () {
  try {
    profiles.value = (await getPetProfiles()) || []
  } catch {
    profiles.value = []
  }
  if (!profiles.value.length) {
    // 没有档案时直接给临时填写，不再强制先建档
    profileId.value = null
    petMode.value = 'temp'
  } else if (!profiles.value.some((p) => p.id === profileId.value)) {
    profileId.value = profiles.value[0].id
    petMode.value = 'profile'
  }
}

function tempPayload () {
  const t = tempPet.value
  return {
    name: (t.name || '').trim(),
    species: t.species,
    breed: t.breed || '',
    ageMonth: t.ageMonth === '' ? 0 : Number(t.ageMonth),
    weightKg: Number(t.weightKg),
    neutered: Number(t.neutered),
    activity: Number(t.activity)
  }
}

function validateTemp (needName = false) {
  const t = tempPet.value
  if (needName && !(t.name || '').trim()) return '先给宠物起个昵称，再保存为档案'
  if (!t.weightKg) return '请填写体重（kg），营养计算必需'
  const w = Number(t.weightKg)
  if (!Number.isFinite(w) || w <= 0) return '请填写正确的体重（kg）'
  if (w > 100) return '体重请填写 100kg 以内的数值'
  if (t.ageMonth !== '' && (!Number.isFinite(Number(t.ageMonth)) || Number(t.ageMonth) < 0)) {
    return '月龄请填写 0 以上的数字'
  }
  return ''
}

/** 临时填写后，如果用户想长期复用，可以顺手存成宠物档案 */
async function saveTempAsProfile () {
  if (savingTemp.value) return
  const err = validateTemp(true)
  if (err) return toastError(err)
  savingTemp.value = true
  try {
    const created = await createPetProfile(tempPayload())
    await loadProfiles()
    profileId.value = created.id
    petMode.value = 'profile'
    toast('已保存为宠物档案')
  } catch {
    /* 拦截器已提示 */
  } finally {
    savingTemp.value = false
  }
}

async function generate () {
  if (petMode.value === 'profile') {
    if (!profileId.value) return toastError('请选择一只宠物档案，或切换到「临时填写」')
  } else {
    const err = validateTemp()
    if (err) return toastError(err)
  }
  if (onlyExisting.value && !existingList.value.length) {
    return toastError('打开「只用现有食材」时，请先填写家里有的食材')
  }
  aiLoading.value = true
  aiResult.value = null
  try {
    const payload = {
      purpose: aiPurpose.value,
      existingIngredients: existingList.value,
      onlyExisting: onlyExisting.value,
      notes: aiNotes.value
    }
    if (petMode.value === 'profile') payload.profileId = profileId.value
    else payload.tempProfile = tempPayload()
    aiResult.value = await generateRecipeByAi(payload)
  } catch {
    /* 拦截器已提示 */
  } finally {
    aiLoading.value = false
  }
}

/** AI 结果带到发布页继续编辑，避免用户重填 */
function useDraft () {
  const d = aiResult.value
  if (!d) return
  sessionStorage.setItem('mkp.recipe.draft', JSON.stringify({
    title: d.title,
    summary: d.summary,
    species: currentSpecies.value,
    purpose: aiPurpose.value,
    ingredients: d.ingredients.map((i) => ({ name: i.name, amountG: Number(i.amountG) })),
    steps: (d.steps || []).map((s, i) => `${i + 1}. ${s}`).join('\n'),
    portionG: d.portionG,
    mealsPerDay: d.mealsPerDay,
    profileId: petMode.value === 'profile' ? profileId.value : null,
    source: 'ai'
  }))
  router.push('/recipe/publish')
}

const currentSpecies = computed(() => {
  if (petMode.value === 'temp') return tempPet.value.species || '猫'
  const p = profiles.value.find((x) => x.id === profileId.value)
  return p ? p.species : '猫'
})

const nutrition = computed(() => aiResult.value?.nutrition)

onMounted(() => {
  load()
  getIngredientList().then((rows) => { library.value = rows || [] }).catch(() => { library.value = [] })
})
</script>

<template>
  <div class="mkp-page pg-recipe">
    <div class="bg-layer" aria-hidden="true">
      <div class="blob b1"></div><div class="blob b2"></div><div class="blob b3"></div>
    </div>

    <MkpTopNav active="/recipe" :show-search="false" :show-action="false" />

    <main class="r-main">
      <div class="r-wrap">
        <!-- ===== Hero ===== -->
        <section class="r-hero glass">
          <div class="r-hero-tx">
            <span class="badge badge-amber">营养配餐 · 克数与热量都由系统算</span>
            <h1>把「怎么喂」变成<br><em>照着做就行的食谱</em></h1>
            <p>
              分享你给毛孩子做的每一餐，也可以让 AI 按它的体重、绝育状态和喂养目标配一套。
              模型只负责组合食材，热量与钙磷比由营养引擎按食材库重新计算并校验。
            </p>
            <div class="r-hero-act">
              <button class="btn btn-dark" type="button" @click="router.push('/recipe/publish')">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" aria-hidden="true"><path d="M12 5v14M5 12h14"/></svg>
                分享我的食谱
              </button>
              <button class="btn btn-ghost" type="button" @click="openAi">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M11 3l1.9 5.1L18 10l-5.1 1.9L11 17l-1.9-5.1L4 10l5.1-1.9z"/></svg>
                AI 配餐
              </button>
            </div>
          </div>
          <div class="r-hero-side">
            <div class="r-kpi"><b>{{ total }}</b><span>社区食谱</span></div>
            <div class="r-kpi"><b>33</b><span>收录食材</span></div>
            <div class="r-kpi"><b>7</b><span>禁忌拦截</span></div>
          </div>
        </section>

        <!-- ===== 筛选 ===== -->
        <section class="r-filters">
          <div class="r-row">
            <span class="r-label">物种</span>
            <button
              v-for="s in SPECIES" :key="s.key" class="chip"
              type="button" :aria-pressed="species === s.key" @click="pickSpecies(s.key)"
            >{{ s.label }}</button>
          </div>
          <div class="r-row">
            <span class="r-label">目的</span>
            <button
              v-for="p in PURPOSES" :key="p.key" class="chip"
              type="button" :aria-pressed="purpose === p.key" @click="pickPurpose(p.key)"
            >{{ p.label }}</button>
          </div>
          <div class="r-row r-row-sort">
            <span class="r-label">排序</span>
            <button
              v-for="s in SORTS" :key="s.key" class="chip"
              type="button" :aria-pressed="sort === s.key" @click="pickSort(s.key)"
            >{{ s.label }}</button>
          </div>
        </section>

        <!-- ===== 列表 ===== -->
        <section class="r-list">
          <div v-if="loading" class="r-state"><div class="sp"></div><p>正在加载食谱…</p></div>
          <div v-else-if="!list.length" class="r-state">
            <div class="r-emoji" aria-hidden="true">🍲</div>
            <h3>还没有符合条件的食谱</h3>
            <p>换个筛选条件，或者发出第一份</p>
            <button class="btn btn-ghost" type="button" @click="router.push('/recipe/publish')">去发布</button>
          </div>
          <div v-else class="r-grid">
            <article
              v-for="r in list" :key="r.id" class="r-card glass"
              tabindex="0" @click="router.push(`/recipe/${r.id}`)" @keyup.enter="router.push(`/recipe/${r.id}`)"
            >
              <div class="r-media">
                <img v-if="r.coverImage" :src="r.coverImage" :alt="r.title" loading="lazy" />
                <div v-else class="r-media-ph" aria-hidden="true">🍲</div>
                <span class="r-kcal">{{ r.totalKcal }} kcal</span>
                <span v-if="r.source === 'ai'" class="r-ai-tag">AI 配方</span>
              </div>
              <div class="r-body">
                <h3 class="r-title">{{ r.title }}</h3>
                <p class="r-sum">{{ r.summary || '—' }}</p>
                <div class="r-tags">
                  <span class="r-tag">{{ r.species }}</span>
                  <span class="r-tag r-tag-goal">{{ purposeText(r.purpose) }}</span>
                  <span class="r-tag">每日 {{ r.mealsPerDay }} 餐</span>
                </div>
                <p class="r-ings">食材：{{ (r.ingredientNames || []).join(' · ') || '—' }}</p>
                <div class="r-foot">
                  <span class="r-author">
                    <img v-if="r.authorAvatar" class="mkp-avatar" :src="r.authorAvatar" alt="" width="22" height="22" />
                    {{ r.authorName || '匿名' }}
                  </span>
                  <span class="r-counts">
                    <i aria-hidden="true">♥</i>{{ r.likeCount }}
                    <i aria-hidden="true">☆</i>{{ r.favoriteCount }}
                    <i aria-hidden="true">💬</i>{{ r.commentCount }}
                  </span>
                </div>
              </div>
            </article>
          </div>

          <div v-if="!loading && list.length < total" class="r-more">
            <button class="btn btn-ghost" type="button" @click="loadMore">加载更多</button>
          </div>
        </section>
      </div>
    </main>

    <!-- ===== AI 配餐弹窗 ===== -->
    <div v-if="aiOpen" class="r-scrim" @click.self="aiOpen = false">
      <div class="r-modal glass" role="dialog" aria-modal="true" aria-labelledby="r-ai-title">
        <div class="r-modal-head">
          <h3 id="r-ai-title">AI 配餐</h3>
          <button class="r-x" type="button" aria-label="关闭" @click="aiOpen = false">✕</button>
        </div>

        <div class="r-modal-body">
          <!-- 配餐对象 -->
          <div class="r-sec">
            <div class="r-pet-tabs" role="tablist" aria-label="配餐对象">
              <button
                type="button" role="tab" class="r-pet-tab"
                :class="{ on: petMode === 'profile' }"
                :aria-selected="petMode === 'profile'"
                @click="petMode = 'profile'"
              >用我的宠物档案</button>
              <button
                type="button" role="tab" class="r-pet-tab"
                :class="{ on: petMode === 'temp' }"
                :aria-selected="petMode === 'temp'"
                @click="petMode = 'temp'"
              >临时填写</button>
            </div>

            <template v-if="petMode === 'profile'">
              <label v-if="profiles.length" class="fld">
                <span>给谁配餐</span>
                <select v-model="profileId">
                  <option v-for="p in profiles" :key="p.id" :value="p.id">
                    {{ p.name }}（{{ p.species }}{{ p.breed ? ' · ' + p.breed : '' }}，{{ p.weightKg }}kg）
                  </option>
                </select>
              </label>
              <div v-else class="r-pet-empty">
                还没有宠物档案。可以先切到「临时填写」直接配餐，或者去个人中心建立档案后长期复用。
              </div>
              <div class="r-pet-links">
                <router-link class="r-link" to="/profile">管理 / 新建宠物档案 →</router-link>
              </div>
            </template>

            <template v-else>
              <p class="r-hint">临时信息只用于这一次配餐，不会保存成宠物档案。</p>
              <div class="r-form">
                <label class="fld"><span>昵称（选填）</span><input v-model="tempPet.name" maxlength="30" placeholder="如：豆豆" /></label>
                <label class="fld">
                  <span>物种<b class="r-req">*</b></span>
                  <select v-model="tempPet.species"><option>猫</option><option>狗</option><option>其他</option></select>
                </label>
                <label class="fld"><span>品种（选填）</span><input v-model="tempPet.breed" maxlength="50" placeholder="如：英短" /></label>
                <label class="fld"><span>月龄（选填）</span><input v-model="tempPet.ageMonth" type="number" min="0" placeholder="如 30" /></label>
                <label class="fld"><span>体重（kg）<b class="r-req">*</b></span><input v-model="tempPet.weightKg" type="number" min="0" step="0.1" placeholder="如 5.0" /></label>
                <label class="fld">
                  <span>绝育</span>
                  <select v-model="tempPet.neutered">
                    <option :value="1">已绝育</option><option :value="0">未绝育</option><option :value="2">不清楚</option>
                  </select>
                </label>
                <label class="fld">
                  <span>活动量</span>
                  <select v-model="tempPet.activity">
                    <option :value="1">低（多数时间睡觉）</option>
                    <option :value="2">中等</option>
                    <option :value="3">高（每天疯跑）</option>
                  </select>
                </label>
              </div>
              <div class="r-pet-links">
                <button class="r-link" type="button" :disabled="savingTemp" @click="saveTempAsProfile">
                  {{ savingTemp ? '保存中…' : '存为我的宠物档案' }}
                </button>
                <span class="r-hint">保存前需要填昵称；之后可在「个人中心 → 我的宠物」里编辑。</span>
              </div>
            </template>

            <div class="r-row r-row-wrap">
              <span class="r-label">目的</span>
              <button
                v-for="p in PURPOSES.filter(x => x.key)" :key="p.key" class="chip"
                type="button" :aria-pressed="aiPurpose === p.key" @click="aiPurpose = p.key"
              >{{ p.label }}</button>
            </div>
            <label class="fld"><span>家里已有的食材（可选）</span><input v-model="aiExisting" placeholder="如：鸡胸肉、南瓜" /></label>
            <p v-if="forbiddenHits.length" class="r-warn-inline">
              注意：{{ forbiddenHits.join('、') }} 属于宠物禁忌食材，配餐时会自动排除。
            </p>
            <label class="r-switch">
              <input v-model="onlyExisting" type="checkbox" />
              <span>只用家里已有的食材，不要额外加料</span>
            </label>
            <p class="r-hint" v-if="onlyExisting">
              打开后：AI 只能使用上面列出的食材；如果这些食材凑不出达标方案，会告诉你还差多少、建议补哪种食材补多少克。
            </p>
            <label class="fld"><span>补充要求（可选）</span><input v-model="aiNotes" placeholder="如：不要鱼、要软一点" /></label>
            <button class="btn btn-dark" type="button" :disabled="aiLoading" @click="generate">
              <span v-if="aiLoading" class="sp is-light"></span>
              {{ aiLoading ? '生成中…' : '生成配餐方案' }}
            </button>
          </div>

          <!-- 结果 -->
          <div v-if="aiResult" class="r-result">
            <div class="r-res-head">
              <h4>{{ aiResult.title }}</h4>
              <span class="r-src" :class="{ 'is-rule': aiResult.source === 'rule' }">
                {{ aiResult.source === 'rule' ? '规则兜底' : 'AI 生成' }}
              </span>
            </div>
            <p class="r-hint">{{ aiResult.summary }}</p>

            <div class="r-nut" v-if="nutrition">
              <div class="r-nut-row">
                <span>总热量 <b>{{ nutrition.totalKcal }}</b> kcal</span>
                <span>目标 <b>{{ nutrition.targetKcal }}</b> kcal</span>
                <span :class="nutrition.ok ? 'is-ok' : 'is-warn'">{{ nutrition.ok ? '营养达标' : '未达标' }}</span>
              </div>
              <div class="r-bars">
                <div class="r-bar"><i>蛋白 {{ nutrition.proteinPct }}%</i><em :style="{ width: Math.min(100, nutrition.proteinPct) + '%' }"></em></div>
                <div class="r-bar r-bar-fat"><i>脂肪 {{ nutrition.fatPct }}%</i><em :style="{ width: Math.min(100, nutrition.fatPct) + '%' }"></em></div>
                <div class="r-bar r-bar-carb"><i>碳水 {{ nutrition.carbPct || 0 }}%</i><em :style="{ width: Math.min(100, nutrition.carbPct || 0) + '%' }"></em></div>
              </div>
              <p class="r-ca" v-if="nutrition.caPRatio">钙磷比 {{ nutrition.caPRatio }}（建议 1.0~2.0）</p>
            </div>

            <table class="r-tbl">
              <thead><tr><th>食材</th><th>克数</th><th>热量</th><th>蛋白</th></tr></thead>
              <tbody>
                <tr v-for="(i, idx) in aiResult.ingredients" :key="idx" :class="{ 'is-bad': i.forbidden || !i.matched }">
                  <td>{{ i.name }}<span v-if="i.forbidden" class="r-bad">禁忌</span><span v-else-if="!i.matched" class="r-bad">未收录</span></td>
                  <td>{{ i.amountG }}g</td>
                  <td>{{ i.kcal ?? '—' }}</td>
                  <td>{{ i.proteinG ?? '—' }}</td>
                </tr>
              </tbody>
            </table>

            <ol class="r-steps">
              <li v-for="(s, idx) in aiResult.steps" :key="idx">{{ s }}</li>
            </ol>

            <ul v-if="aiResult.warnings && aiResult.warnings.length" class="r-warns">
              <li v-for="(w, idx) in aiResult.warnings" :key="idx">{{ w }}</li>
            </ul>

            <!-- 自有食材使用情况 -->
            <div v-if="aiResult.usedExisting && aiResult.usedExisting.length" class="r-owned">
              <span class="r-owned-label">用到的自有食材</span>
              <span v-for="n in aiResult.usedExisting" :key="n" class="r-chip-ok">{{ n }}</span>
            </div>
            <ul v-if="aiResult.ignoredExisting && aiResult.ignoredExisting.length" class="r-ignored">
              <li v-for="(w, idx) in aiResult.ignoredExisting" :key="idx">{{ w }}</li>
            </ul>

            <!-- 缺口与补充建议：用户最关心的「我现有的够不够、不够该买什么」 -->
            <div v-if="aiResult.enough === false" class="r-shortage">
              <div class="r-shortage-head">
                <b>现有食材还不够</b>
                <span v-if="aiResult.shortageHints && aiResult.shortageHints.length">
                  ：{{ aiResult.shortageHints.join('；') }}
                </span>
              </div>
              <template v-if="aiResult.suggestions && aiResult.suggestions.length">
                <p class="r-hint">建议补充以下食材（按缺口估算，可自行调整）：</p>
                <ul class="r-sugs">
                  <li v-for="(s, idx) in aiResult.suggestions" :key="idx">
                    <b>{{ s.name }}</b>
                    <span v-if="s.amountG" class="r-sug-amt">约 {{ s.amountG }}g</span>
                    <span class="r-hint">{{ s.reason }}</span>
                  </li>
                </ul>
              </template>
            </div>
            <p v-else-if="aiResult.onlyExisting" class="r-hint r-ok-tip">
              现有食材已经可以配出达标方案，不需要额外补充。
            </p>

            <button class="btn btn-dark" type="button" @click="useDraft">用这份配方去发布 / 保存</button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.r-main { position: relative; z-index: 1; padding: 26px 0 80px; }
.r-wrap { width: min(1180px, calc(100% - 48px)); margin: 0 auto; display: flex; flex-direction: column; gap: 18px; }
.glass { background: rgba(255,255,255,.72); border: 1px solid rgba(255,255,255,.9); border-radius: 26px; box-shadow: 0 18px 46px rgba(31,26,20,.09); backdrop-filter: blur(14px); }
.bg-layer { position: fixed; inset: 0; z-index: 0; overflow: hidden; pointer-events: none; }
.blob { position: absolute; border-radius: 50%; filter: blur(70px); opacity: .5; }
.b1 { width: 420px; height: 420px; background: #ffe8b8; top: -90px; left: -60px; }
.b2 { width: 380px; height: 380px; background: #cfe3ff; top: 180px; right: -80px; }
.b3 { width: 320px; height: 320px; background: #ffd9d2; bottom: -60px; left: 28%; }

/* hero */
.r-hero { display: grid; grid-template-columns: 1.6fr .8fr; gap: 24px; padding: 30px 34px; }
.r-hero h1 { margin: 12px 0 10px; font-size: 30px; line-height: 1.25; color: var(--mkp-ink); }
.r-hero h1 em { font-style: normal; color: #c9871f; }
.r-hero p { color: var(--mkp-ink2); font-size: 13.5px; line-height: 1.85; max-width: 560px; }
.r-hero-act { display: flex; gap: 10px; margin-top: 18px; }
.r-hero-side { display: flex; flex-direction: column; gap: 12px; justify-content: center; }
.r-kpi { display: flex; align-items: baseline; gap: 10px; padding: 12px 16px; background: rgba(255,255,255,.75); border-radius: 16px; }
.r-kpi b { font-size: 22px; color: var(--mkp-ink); }
.r-kpi span { font-size: 12px; color: var(--mkp-ink3); }

/* filters */
.r-filters { display: flex; flex-direction: column; gap: 10px; padding: 16px 20px; background: rgba(255,255,255,.6); border-radius: 20px; }
.r-row { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.r-row-sort { padding-top: 8px; border-top: 1px dashed rgba(0,0,0,.07); }
.r-row-wrap { flex-wrap: wrap; margin: 10px 0; }
.r-label { font-size: 12px; color: var(--mkp-ink3); min-width: 34px; }

/* list */
.r-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(258px, 1fr)); gap: 16px; }
.r-card { overflow: hidden; cursor: pointer; transition: transform .22s ease, box-shadow .22s ease; }
.r-card:hover { transform: translateY(-4px); box-shadow: 0 24px 54px rgba(31,26,20,.14); }
.r-media { position: relative; height: 158px; background: #f4efe7; }
.r-media img { width: 100%; height: 100%; object-fit: cover; display: block; }
.r-media-ph { display: grid; place-items: center; height: 100%; font-size: 40px; }
.r-kcal { position: absolute; left: 10px; bottom: 10px; background: rgba(28,24,19,.78); color: #fff; font-size: 11.5px; padding: 4px 9px; border-radius: 999px; }
.r-ai-tag { position: absolute; right: 10px; top: 10px; background: #fff2d6; color: #9a6412; font-size: 11px; padding: 3px 8px; border-radius: 999px; font-weight: 700; }
.r-body { padding: 14px 16px 16px; display: flex; flex-direction: column; gap: 8px; }
.r-title { font-size: 15px; color: var(--mkp-ink); margin: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.r-sum { margin: 0; font-size: 12.5px; color: var(--mkp-ink3); height: 34px; overflow: hidden; line-height: 1.45; }
.r-tags { display: flex; gap: 6px; flex-wrap: wrap; }
.r-tag { font-size: 11px; padding: 2px 8px; border-radius: 999px; background: var(--mkp-surface2, #f4f1ec); color: var(--mkp-ink2); }
.r-tag-goal { background: #fff2d6; color: #9a6412; }
.r-ings { margin: 0; font-size: 11.5px; color: var(--mkp-ink3); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.r-foot { display: flex; align-items: center; justify-content: space-between; padding-top: 8px; border-top: 1px solid rgba(0,0,0,.06); }
.r-author { display: inline-flex; align-items: center; gap: 6px; font-size: 12px; color: var(--mkp-ink2); }
.r-counts { display: inline-flex; align-items: center; gap: 4px; font-size: 11.5px; color: var(--mkp-ink3); }
.r-counts i { font-style: normal; margin-left: 6px; }

.r-state { display: flex; flex-direction: column; align-items: center; gap: 8px; padding: 60px 20px; color: var(--mkp-ink3); }
.r-state h3 { margin: 6px 0 0; color: var(--mkp-ink); }
.r-emoji { font-size: 44px; }
.r-more { display: flex; justify-content: center; padding: 10px 0 0; }

/* modal */
.r-scrim { position: fixed; inset: 0; z-index: 90; background: rgba(20,17,14,.42); display: grid; place-items: center; padding: 20px; }
.r-modal { width: min(640px, 100%); max-height: 88vh; overflow: auto; border-radius: 22px; background: #fff; }
.r-modal-head { display: flex; align-items: center; justify-content: space-between; padding: 16px 20px; border-bottom: 1px solid rgba(0,0,0,.07); position: sticky; top: 0; background: #fff; z-index: 2; }
.r-modal-head h3 { margin: 0; font-size: 16px; }
.r-x { border: none; background: none; font-size: 15px; cursor: pointer; color: var(--mkp-ink3); }
.r-modal-body { padding: 18px 20px 22px; display: flex; flex-direction: column; gap: 16px; }
.r-sec { display: flex; flex-direction: column; gap: 10px; }
.r-sec h4 { margin: 0; font-size: 14px; }
.r-hint { margin: 0; font-size: 12px; color: var(--mkp-ink3); line-height: 1.7; }
.r-form { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; }

/* 配餐对象：档案 / 临时填写 */
.r-pet-tabs {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 4px;
  border-radius: 999px;
  background: rgba(0, 0, 0, .04);
  align-self: flex-start;
}
.r-pet-tab {
  border: none;
  background: transparent;
  color: var(--mkp-ink2);
  font: inherit;
  font-size: 12px;
  font-weight: 600;
  padding: 5px 14px;
  border-radius: 999px;
  cursor: pointer;
  transition: all .18s ease;
}
.r-pet-tab.on { background: #fff; color: #18181b; box-shadow: 0 2px 8px rgba(0, 0, 0, .06); }
.r-pet-links { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; }
.r-link {
  border: none;
  background: transparent;
  padding: 0;
  color: #2b5c96;
  font: inherit;
  font-size: 12px;
  cursor: pointer;
  text-decoration: underline;
  text-underline-offset: 2px;
}
.r-link:disabled { opacity: .55; cursor: default; }
.r-pet-empty {
  padding: 10px 12px;
  border-radius: 12px;
  background: rgba(255, 255, 255, .7);
  border: 1px dashed rgba(0, 0, 0, .12);
  font-size: 12px;
  color: var(--mkp-ink2);
  line-height: 1.7;
}
.r-req { color: #e4572e; margin-left: 2px; }

.r-result { border-top: 1px dashed rgba(0,0,0,.1); padding-top: 16px; display: flex; flex-direction: column; gap: 12px; }
.r-res-head { display: flex; align-items: center; justify-content: space-between; }
.r-res-head h4 { margin: 0; font-size: 15px; }
.r-src { font-size: 11px; padding: 2px 8px; border-radius: 999px; background: #e8f5ea; color: #2f7d43; }
.r-src.is-rule { background: #fff2d6; color: #9a6412; }
.r-nut { background: #faf7f2; border-radius: 14px; padding: 12px 14px; }
.r-nut-row { display: flex; gap: 14px; flex-wrap: wrap; font-size: 12.5px; color: var(--mkp-ink2); }
.r-nut-row .is-ok { color: #2f7d43; font-weight: 700; }
.r-nut-row .is-warn { color: #b4530c; font-weight: 700; }
.r-bars { display: flex; flex-direction: column; gap: 6px; margin-top: 10px; }
.r-bar { position: relative; height: 16px; border-radius: 999px; background: rgba(0,0,0,.06); overflow: hidden; }
.r-bar i { position: absolute; left: 8px; top: 0; line-height: 16px; font-size: 10.5px; font-style: normal; color: #3a332b; z-index: 1; }
.r-bar em { position: absolute; left: 0; top: 0; height: 100%; background: #ffd48a; }
.r-bar-fat em { background: #ffc0ad; }
.r-bar-carb em { background: #b9d8ff; }
.r-ca { margin: 8px 0 0; font-size: 11.5px; color: var(--mkp-ink3); }

.r-tbl { width: 100%; border-collapse: collapse; font-size: 12.5px; }
.r-tbl th, .r-tbl td { text-align: left; padding: 7px 8px; border-bottom: 1px solid rgba(0,0,0,.06); }
.r-tbl th { color: var(--mkp-ink3); font-weight: 600; font-size: 11.5px; }
.r-tbl tr.is-bad td { background: #fff4f2; }
.r-bad { margin-left: 6px; font-size: 10.5px; color: #c0392b; }
.r-steps { margin: 0; padding-left: 18px; font-size: 12.5px; color: var(--mkp-ink2); line-height: 1.8; }
.r-warns { margin: 0; padding: 10px 14px 10px 28px; background: #fff8ec; border-radius: 12px; font-size: 12px; color: #8a5a12; line-height: 1.7; }

/* 「只用现有食材」开关与缺口提示 */
.r-switch { display: inline-flex; align-items: center; gap: 8px; font-size: 12.5px; color: var(--mkp-ink2); cursor: pointer; padding: 8px 12px; background: rgba(0,0,0,.03); border-radius: 12px; }
.r-switch input { width: 15px; height: 15px; accent-color: #1c1813; }
.r-warn-inline { margin: 0; padding: 8px 12px; background: #fdecea; color: #c0392b; border-radius: 10px; font-size: 12px; }

.r-owned { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; font-size: 12px; }
.r-owned-label { color: var(--mkp-ink3); margin-right: 2px; }
.r-chip-ok { padding: 2px 9px; border-radius: 999px; background: #e8f5ea; color: #2f7d43; }
.r-ignored { margin: 0; padding: 10px 14px 10px 28px; background: #fdecea; border-radius: 12px; font-size: 12px; color: #a13b2f; line-height: 1.7; }

.r-shortage { background: #fff8ec; border: 1px solid #f0dcb4; border-radius: 14px; padding: 12px 14px; display: flex; flex-direction: column; gap: 8px; }
.r-shortage-head { font-size: 12.5px; color: #8a5a12; line-height: 1.7; }
.r-sugs { margin: 0; padding-left: 18px; display: flex; flex-direction: column; gap: 6px; font-size: 12.5px; color: var(--mkp-ink2); }
.r-sug-amt { margin: 0 6px; color: #9a6412; font-weight: 700; }
.r-ok-tip { color: #2f7d43; }

@media (max-width: 900px) {
  .r-hero { grid-template-columns: 1fr; }
  .r-form { grid-template-columns: 1fr; }
}
</style>
