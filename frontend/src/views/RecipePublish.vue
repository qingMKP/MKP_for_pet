<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import MkpTopNav from '../components/MkpTopNav.vue'
import '../assets/mkp/mkp.css'
import '../assets/mkp/mkp-pages.css'
import {
  createRecipe, updateRecipe, getRecipeDetail,
  uploadRecipeImages, getIngredientList, getPetProfiles
} from '../api'
import { toast, toastError } from '../utils/toast'

/* ================================================================
   智能食谱（发布 / 编辑）
   - 与「发动态」的区别：这里必须填结构化食材（名称 + 克数），
     营养值由后端按食材库计算，所以前端只管收集输入。
   - 从 AI 配餐弹窗跳过来时，草稿放在 sessionStorage（mkp.recipe.draft）。
   ================================================================ */
const router = useRouter()
const route = useRoute()
const editId = computed(() => (route.query.id ? Number(route.query.id) : null))

const SPECIES = ['猫', '狗', '通用']
const PURPOSES = [
  { key: 'daily', label: '日常' },
  { key: 'loss', label: '减重' },
  { key: 'gain', label: '增肌' },
  { key: 'digest', label: '肠胃敏感' },
  { key: 'postop', label: '术后恢复' }
]

const form = ref({
  title: '',
  summary: '',
  species: '猫',
  purpose: 'daily',
  ingredients: [{ name: '', amountG: '' }],
  steps: '',
  portionG: '',
  mealsPerDay: 2,
  coverImage: '',
  images: []
})
const profileId = ref(null)
const profiles = ref([])
const library = ref([])
const submitting = ref(false)
const uploading = ref(false)
const fromAi = ref(false)

const totalKcal = computed(() => {
  // 前端只做粗略预估用于即时反馈，最终以保存后后端计算为准
  let kcal = 0
  for (const it of form.value.ingredients) {
    const ing = library.value.find((x) => x.name === it.name)
    if (ing && Number(it.amountG) > 0) {
      kcal += Number(ing.kcal) * Number(it.amountG) / 100
    }
  }
  return Math.round(kcal)
})

function addRow () {
  if (form.value.ingredients.length >= 20) return toastError('食材最多 20 种')
  form.value.ingredients.push({ name: '', amountG: '' })
}
function removeRow (i) { form.value.ingredients.splice(i, 1) }

async function onPickImages (e) {
  const files = Array.from(e.target.files || [])
  e.target.value = ''
  if (!files.length) return
  uploading.value = true
  try {
    const urls = (await uploadRecipeImages(files)) || []
    form.value.images.push(...urls)
    if (!form.value.coverImage && urls.length) form.value.coverImage = urls[0]
  } catch { /* 拦截器已提示 */ } finally {
    uploading.value = false
  }
}

async function submit (status) {
  if (!form.value.title.trim()) return toastError('请填写食谱标题')
  const ings = form.value.ingredients
    .filter((i) => i.name && i.name.trim() && Number(i.amountG) > 0)
    .map((i) => ({ name: i.name.trim(), amountG: Number(i.amountG) }))
  if (!ings.length) return toastError('请至少填写一种食材和克数')

  submitting.value = true
  try {
    const payload = {
      title: form.value.title.trim(),
      summary: form.value.summary,
      species: form.value.species,
      purpose: form.value.purpose,
      ingredients: ings,
      steps: form.value.steps,
      coverImage: form.value.coverImage,
      images: form.value.images,
      portionG: form.value.portionG === '' ? null : Number(form.value.portionG),
      mealsPerDay: Number(form.value.mealsPerDay) || 2,
      status,
      profileId: profileId.value
    }
    const saved = editId.value
      ? await updateRecipe(editId.value, payload)
      : await createRecipe(payload)
    sessionStorage.removeItem('mkp.recipe.draft')
    toast(status === 0 ? '已存为草稿' : '发布成功')
    router.push(`/recipe/${saved.id}`)
  } catch { /* 拦截器已提示 */ } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  try { library.value = (await getIngredientList()) || [] } catch { library.value = [] }
  try {
    profiles.value = (await getPetProfiles()) || []
  } catch { profiles.value = [] }

  const draft = sessionStorage.getItem('mkp.recipe.draft')
  if (draft && !editId.value) {
    try {
      const d = JSON.parse(draft)
      fromAi.value = true
      form.value.title = d.title || ''
      form.value.summary = d.summary || ''
      form.value.species = d.species || '猫'
      form.value.purpose = d.purpose || 'daily'
      form.value.ingredients = (d.ingredients || []).map((i) => ({ name: i.name, amountG: i.amountG }))
      form.value.steps = d.steps || ''
      form.value.portionG = d.portionG || ''
      form.value.mealsPerDay = d.mealsPerDay || 2
      // AI 用临时宠物配餐时 profileId 为 null，不要退回默认选第一只宠物
      if (Object.prototype.hasOwnProperty.call(d, 'profileId')) profileId.value = d.profileId || null
      return
    } catch { /* 草稿坏了就忽略 */ }
  }

  if (editId.value) {
    try {
      const d = await getRecipeDetail(editId.value)
      if (!d.mine) { toastError('只能编辑自己发布的食谱'); router.replace('/recipe'); return }
      form.value.title = d.title
      form.value.summary = d.summary || ''
      form.value.species = d.species
      form.value.purpose = d.purpose
      form.value.ingredients = (d.ingredients || []).map((i) => ({ name: i.name, amountG: Number(i.amountG) }))
      form.value.steps = d.steps || ''
      form.value.portionG = d.portionG || ''
      form.value.mealsPerDay = d.mealsPerDay || 2
      form.value.coverImage = d.coverImage || ''
      form.value.images = d.images || []
    } catch { router.replace('/recipe') }
  }
})
</script>

<template>
  <div class="mkp-page pg-recipe">
    <div class="bg-layer" aria-hidden="true">
      <div class="blob b1"></div><div class="blob b2"></div>
    </div>

    <MkpTopNav active="/recipe" :show-search="false" :show-action="false" />

    <main class="p-main">
      <div class="p-wrap">
        <header class="p-head">
          <div>
            <h1>{{ editId ? '编辑食谱' : '发布食谱' }}</h1>
            <p>食材必须带克数——这是食谱能被别人照着做的前提，也是营养计算的依据。</p>
          </div>
          <button class="btn btn-ghost" type="button" @click="router.push('/recipe')">返回列表</button>
        </header>

        <div v-if="fromAi" class="p-tip">
          <b>已带入 AI 生成的配方</b>，营养值会在保存时由后端重新计算校验，你可以直接改克数或换食材。
        </div>

        <section class="p-card glass">
          <h2>基础信息</h2>
          <div class="p-grid">
            <label class="fld p-full"><span>标题</span><input v-model="form.title" maxlength="80" placeholder="如：鸡胸南瓜糙米饭" /></label>
            <label class="fld p-full"><span>一句话简介</span><input v-model="form.summary" maxlength="120" placeholder="如：低脂高蛋白，适合日常" /></label>
            <label class="fld">
              <span>适用物种</span>
              <select v-model="form.species"><option v-for="s in SPECIES" :key="s" :value="s">{{ s }}</option></select>
            </label>
            <label class="fld">
              <span>喂养目的</span>
              <select v-model="form.purpose">
                <option v-for="p in PURPOSES" :key="p.key" :value="p.key">{{ p.label }}</option>
              </select>
            </label>
            <label class="fld"><span>每餐份量（g）</span><input v-model="form.portionG" type="number" min="0" placeholder="如 120" /></label>
            <label class="fld"><span>每日餐次</span><input v-model="form.mealsPerDay" type="number" min="1" max="6" /></label>
            <div class="fld p-full">
              <span>关联宠物档案（可选，用于对照目标热量）</span>
              <select v-model="profileId">
                <option :value="null">不关联</option>
                <option v-for="p in profiles" :key="p.id" :value="p.id">{{ p.name }}（{{ p.weightKg }}kg）</option>
              </select>
              <p class="p-hint p-pet-hint">
                <template v-if="fromAi && !profileId">
                  本次配方来自临时宠物信息，发布时不关联档案；想保留目标热量对照，请选一只档案。
                </template>
                <router-link to="/profile">管理宠物档案 →</router-link>
              </p>
            </div>
          </div>
        </section>

        <section class="p-card glass">
          <h2>
            食材与克数
            <small>当前预估 <b>{{ totalKcal }}</b> kcal（以保存后后端计算为准）</small>
          </h2>
          <div class="p-ing" v-for="(it, i) in form.ingredients" :key="i">
            <input v-model="it.name" list="ing-list" placeholder="食材名称，如：鸡胸肉" />
            <input v-model="it.amountG" type="number" min="0" step="1" placeholder="克数" />
            <button class="p-del" type="button" :disabled="form.ingredients.length === 1" @click="removeRow(i)">删除</button>
          </div>
          <datalist id="ing-list">
            <option v-for="ing in library" :key="ing.id" :value="ing.name">
              {{ ing.kcal }} kcal/100g{{ ing.forbidden ? '（禁忌）' : '' }}
            </option>
          </datalist>
          <button class="btn btn-ghost p-add" type="button" @click="addRow">+ 再加一种食材</button>
          <p class="p-hint">禁忌食材（洋葱、葡萄、巧克力等）会被后端标记并判定为不达标，无法通过校验。</p>
        </section>

        <section class="p-card glass">
          <h2>制作步骤</h2>
          <textarea v-model="form.steps" rows="6" placeholder="一行一步，如：&#10;1. 食材洗净切块，称重&#10;2. 少量清水煮熟，不加盐与调味料&#10;3. 放凉至常温后喂食"></textarea>
        </section>

        <section class="p-card glass">
          <h2>图片</h2>
          <div class="p-imgs">
            <div v-for="(img, i) in form.images" :key="i" class="p-img">
              <img :src="img" alt="" />
              <button type="button" @click="form.images.splice(i, 1)">✕</button>
            </div>
            <label class="p-up">
              <input type="file" accept="image/*" multiple hidden @change="onPickImages" />
              <span v-if="uploading">上传中…</span><span v-else>+ 添加图片</span>
            </label>
          </div>
        </section>

        <div class="p-actions">
          <button class="btn btn-ghost" type="button" :disabled="submitting" @click="submit(0)">存为草稿</button>
          <button class="btn btn-dark" type="button" :disabled="submitting" @click="submit(1)">
            {{ submitting ? '保存中…' : (editId ? '保存修改' : '发布食谱') }}
          </button>
        </div>
      </div>
    </main>
  </div>
</template>

<style scoped>
.p-main { position: relative; z-index: 1; padding: 26px 0 80px; }
.p-wrap { width: min(920px, calc(100% - 40px)); margin: 0 auto; display: flex; flex-direction: column; gap: 16px; }
.glass { background: rgba(255,255,255,.8); border: 1px solid rgba(255,255,255,.9); border-radius: 22px; box-shadow: 0 16px 40px rgba(31,26,20,.08); }
.bg-layer { position: fixed; inset: 0; z-index: 0; overflow: hidden; pointer-events: none; }
.blob { position: absolute; border-radius: 50%; filter: blur(70px); opacity: .45; }
.b1 { width: 400px; height: 400px; background: #ffe8b8; top: -80px; left: -50px; }
.b2 { width: 360px; height: 360px; background: #cfe3ff; top: 240px; right: -70px; }

.p-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 16px; }
.p-head h1 { margin: 0 0 6px; font-size: 24px; color: var(--mkp-ink); }
.p-head p { margin: 0; font-size: 12.5px; color: var(--mkp-ink3); }
.p-tip { padding: 12px 16px; border-radius: 14px; background: #fff8ec; color: #8a5a12; font-size: 12.5px; line-height: 1.7; }

.p-card { padding: 20px 22px; display: flex; flex-direction: column; gap: 12px; }
.p-card h2 { margin: 0; font-size: 15px; color: var(--mkp-ink); display: flex; align-items: baseline; gap: 10px; }
.p-card h2 small { font-size: 11.5px; font-weight: 400; color: var(--mkp-ink3); }
.p-card h2 small b { color: #c9871f; }
.p-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
.p-full { grid-column: 1 / -1; }

.p-ing { display: grid; grid-template-columns: 1fr 130px 64px; gap: 8px; }
.p-ing input { width: 100%; }
.p-del { border: 1px solid rgba(0,0,0,.1); background: #fff; border-radius: 10px; cursor: pointer; font-size: 12px; color: var(--mkp-ink3); }
.p-del:disabled { opacity: .4; cursor: not-allowed; }
.p-add { align-self: flex-start; }
.p-hint { margin: 0; font-size: 11.5px; color: var(--mkp-ink3); }
.p-pet-hint { margin-top: 6px; display: flex; flex-wrap: wrap; gap: 6px; line-height: 1.6; }
.p-pet-hint a { color: #2b5c96; text-decoration: underline; text-underline-offset: 2px; }

textarea { width: 100%; border: 1px solid rgba(0,0,0,.1); border-radius: 12px; padding: 10px 12px; font-family: inherit; font-size: 13px; line-height: 1.7; resize: vertical; }

.p-imgs { display: flex; gap: 10px; flex-wrap: wrap; }
.p-img { position: relative; width: 96px; height: 96px; border-radius: 12px; overflow: hidden; }
.p-img img { width: 100%; height: 100%; object-fit: cover; }
.p-img button { position: absolute; top: 2px; right: 2px; border: none; background: rgba(0,0,0,.55); color: #fff; width: 20px; height: 20px; border-radius: 50%; cursor: pointer; font-size: 11px; }
.p-up { width: 96px; height: 96px; border: 1px dashed rgba(0,0,0,.18); border-radius: 12px; display: grid; place-items: center; font-size: 12px; color: var(--mkp-ink3); cursor: pointer; }

.p-actions { display: flex; justify-content: flex-end; gap: 10px; padding-top: 4px; }

@media (max-width: 720px) {
  .p-grid { grid-template-columns: 1fr; }
  .p-ing { grid-template-columns: 1fr 90px 56px; }
}
</style>
