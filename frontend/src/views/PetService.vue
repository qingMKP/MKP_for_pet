<script setup>
import { ref, onMounted } from 'vue'
import MkpTopNav from '../components/MkpTopNav.vue'
import MarkdownContent from '../components/MarkdownContent.vue'
import '../assets/mkp/mkp.css'
import '../assets/mkp/mkp-pages.css'
import { getPetAdvice, getPetProfiles } from '../api'
import { toastError } from '../utils/toast'

/* ================================================================
   宠物服务（桌面端）· 健康自查节点
   - 定位：针对这一只宠物「当前的具体异常表现」做结构化自查
   - 左侧：宠物信息（可复用宠物档案）+ 当前表现
   - 右侧：可能原因 / 家庭护理 / 就医阈值 / 饮食原则
   - 与智能助手的分工：这里是一次性健康自查，不聊天、不检索社区或交易信息
   ================================================================ */
const form = ref({
  species: '猫',
  breed: '',
  ageMonth: '',
  weightKg: '',
  gender: 0,
  extra: ''
})

const result = ref('')
const loading = ref(false)

/* 宠物档案：选了就直接带入，避免每次手填；后端也以档案为准 */
const profiles = ref([])
const profileId = ref(null)

function applyProfile () {
  const p = profiles.value.find((x) => x.id === profileId.value)
  if (!p) return
  form.value.species = p.species || form.value.species
  form.value.breed = p.breed || ''
  form.value.ageMonth = p.ageMonth ?? ''
  form.value.weightKg = p.weightKg ?? ''
  form.value.gender = p.gender ?? 0
}

onMounted(async () => {
  try {
    profiles.value = (await getPetProfiles()) || []
  } catch {
    profiles.value = []
  }
})

const suggestions = [
  {
    label: '呕吐 / 腹泻',
    text: '昨天开始呕吐了 2 次，今天食欲下降、大便偏稀，精神比平时差，想了解可能原因、在家能做什么，以及什么情况必须就医。'
  },
  {
    label: '食欲下降',
    text: '最近两天不太吃东西，精神一般，没有呕吐，想自查可能的原因和需要重点观察的指标。'
  },
  {
    label: '咳嗽 / 打喷嚏',
    text: '最近偶尔咳嗽、打喷嚏，精神和食欲还可以，想了解可能的原因和家庭护理注意事项。'
  },
  {
    label: '精神差 / 嗜睡',
    text: '今天一直趴着不爱动，叫它反应也慢，食欲下降，想判断是否需要尽快就医。'
  }
]

async function submit () {
  if (!form.value.extra.trim()) {
    toastError('请描述宠物当前的具体异常表现')
    return
  }
  loading.value = true
  result.value = ''
  try {
    const advice = await getPetAdvice({
      petProfileId: profileId.value,
      species: form.value.species,
      breed: form.value.breed,
      ageMonth: form.value.ageMonth === '' ? null : Number(form.value.ageMonth),
      weightKg: form.value.weightKg === '' ? null : Number(form.value.weightKg),
      gender: form.value.gender,
      extra: form.value.extra.trim()
    })
    result.value = advice || ''
  } catch {
    /* toast 已提示 */
  } finally {
    loading.value = false
  }
}

function useSuggestion (s) {
  form.value.extra = s
}
</script>

<template>
  <div class="mkp-page pg-services">
    <div class="bg-layer" aria-hidden="true">
      <div class="blob b1"></div><div class="blob b2"></div><div class="blob b3"></div><div class="blob b4"></div>
    </div>

    <MkpTopNav active="/pet-service" :show-search="false" :show-action="false" />

    <main id="pm-main" class="pm-main">
      <div class="pg-wrap">
        <div class="svc-card glass">
          <div class="svc-head">
            <span class="badge badge-amber">健康自查 · 不替代兽医诊断</span>
            <h2>宠物健康自查</h2>
            <p>
              当宠物出现具体的不舒服表现时，用它生成一份结构化自查报告：
              可能原因、现在能做的家庭护理、必须就医的阈值、饮食与生活注意事项。
              它会结合宠物档案里的体重、绝育、过敏和慢性病；不做确诊，也不开药。
            </p>
            <div class="svc-scope">
              <span class="scope-tag is-here"><b>这里</b>：针对当前症状 → 一次性自查报告</span>
              <span class="scope-vs">vs</span>
              <span class="scope-tag"><b>智能助手</b>：多轮问答、查知识库 / 社区 / 交易信息</span>
              <router-link class="scope-link" to="/assistant">去智能助手 →</router-link>
            </div>
          </div>

          <div class="svc-grid">
            <!-- 左：问诊输入 -->
            <div class="svc-form glass-sub">
              <h4>
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="3" y="8" width="18" height="12" rx="4"/><path d="M12 8V5M9 3h6M8 14h.01M16 14h.01M12 17v-3"/></svg>
                填写自查信息
              </h4>

              <div class="form-grid">
                <div class="fld" style="grid-column: 1 / -1">
                  <span>选择宠物档案（推荐）</span>
                  <select v-model="profileId" @change="applyProfile">
                    <option :value="null">不选择，手动填写下面的信息</option>
                    <option v-for="p in profiles" :key="p.id" :value="p.id">
                      {{ p.name }}（{{ p.species }}，{{ p.weightKg }}kg）
                    </option>
                  </select>
                  <small class="arch-hint">
                    档案里有体重、绝育、过敏与慢性病，建议会更有针对性；还没有档案可在
                    <router-link to="/profile">个人中心 → 我的宠物</router-link>
                    里建立，也可以不选档案、直接手动填写下面的信息。
                  </small>
                </div>
                <label class="fld">
                  <span>物种</span>
                  <select v-model="form.species">
                    <option>猫</option><option>狗</option><option>仓鼠</option><option>兔子</option><option>其他</option>
                  </select>
                </label>
                <label class="fld"><span>品种</span><input v-model="form.breed" placeholder="选填，如：布偶猫" /></label>
                <label class="fld"><span>月龄</span><input v-model="form.ageMonth" type="number" min="0" placeholder="选填" /></label>
                <label class="fld"><span>体重（kg）</span><input v-model="form.weightKg" type="number" min="0" step="0.1" placeholder="选填" /></label>
                <label class="fld">
                  <span>性别</span>
                  <select v-model="form.gender">
                    <option :value="0">未知</option><option :value="1">公</option><option :value="2">母</option>
                  </select>
                </label>
              </div>

              <label class="fld">
                <span>描述当前异常表现（必填）</span>
                <textarea v-model="form.extra" rows="5" placeholder="请写清：什么时候开始、什么表现、频率/次数、精神和食欲有没有变化、是否呕吐/腹泻/咳嗽等。例如：昨天开始呕吐 2 次，今天不吃东西，精神比平时差。"></textarea>
              </label>

              <div class="sug">
                <span>常见表现（点击填入，可再修改）</span>
                <button v-for="s in suggestions" :key="s.label" class="chip" type="button" @click="useSuggestion(s.text)">{{ s.label }}</button>
              </div>

              <button class="btn btn-dark" type="button" style="width: 100%" :disabled="loading" @click="submit">
                <span v-if="loading" class="sp is-light"></span>
                <svg v-else width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M11 3l1.9 5.1L18 10l-5.1 1.9L11 17l-1.9-5.1L4 10l5.1-1.9z"/></svg>
                {{ loading ? '自查中…' : '生成自查报告' }}
              </button>
            </div>

            <!-- 右：建议报告 -->
            <div class="svc-result glass-sub">
              <div class="r-head">
                <span class="badge badge-amber">健康自查报告</span>
                <span class="acc">由大模型生成 · 仅供自查参考</span>
              </div>

              <div class="r-body">
                <div v-if="loading" class="pg-empty">
                  <span class="sp"></span>
                  <p>正在整理自查报告…</p>
                </div>
                <MarkdownContent v-else-if="result" class="advice" :content="result" />
                <div v-else class="pg-empty">
                  <div class="ico" aria-hidden="true">🐾</div>
                  <h4>还没有自查报告</h4>
                  <p>填写左侧宠物信息和当前表现，点「生成自查报告」后显示在这里</p>
                </div>
              </div>

              <div v-if="result" class="svc-follow">
                <span>想针对报告继续追问，或查相关社区经验？</span>
                <router-link to="/assistant">去智能助手 →</router-link>
              </div>

              <div class="clinic clinic-emergency">
                <div>
                  <b>这些情况不要等自查结果</b>
                  <small>呼吸困难、抽搐、误食毒物、大量出血、持续呕吐或无法排尿，请立即到线下医院。</small>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </main>

    <footer class="m-page-foot">
      <div class="m-page-foot-inner">
        <span>MKP PET COMMUNITY · 宠物服务 / 健康自查</span>
        <span>建议由大模型生成，仅供参考，不能替代面诊</span>
      </div>
    </footer>
  </div>
</template>

<style scoped>
.svc-card { padding: 28px; display: flex; flex-direction: column; gap: 22px; }
.svc-head { padding-bottom: 16px; border-bottom: 1px solid rgba(0, 0, 0, .06); max-width: 820px; }
.svc-head .badge { margin-bottom: 10px; }
.svc-head h2 { font-size: 20px; font-weight: 900; letter-spacing: -.01em; color: #18181b; }
.svc-head p { margin: 5px 0 0; font-size: 12px; color: #71717a; line-height: 1.7; }
.svc-scope {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin-top: 14px;
  padding: 10px 12px;
  border-radius: 14px;
  background: rgba(255, 255, 255, .6);
  border: 1px solid rgba(0, 0, 0, .05);
  font-size: 11.5px;
  color: var(--mkp-ink2);
}
.scope-tag { display: inline-flex; align-items: center; gap: 2px; }
.scope-tag.is-here b { color: #18181b; }
.scope-vs { color: #a1a1aa; font-size: 10.5px; font-weight: 700; }
.scope-link { margin-left: auto; color: #2b5c96; font-weight: 600; text-decoration: underline; text-underline-offset: 2px; white-space: nowrap; }
.svc-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 22px; }
.svc-form { padding: 22px; display: flex; flex-direction: column; gap: 14px; }
.svc-form h4 { font-size: 13.5px; font-weight: 800; display: flex; align-items: center; gap: 8px; color: #18181b; }
.svc-form h4 svg { color: var(--pg-amber-2); }
.arch-hint { display: block; margin-top: 6px; font-size: 11px; line-height: 1.6; color: #a1a1aa; }
.arch-hint a { color: #2b5c96; text-decoration: underline; text-underline-offset: 2px; }
.svc-result { padding: 22px; display: flex; flex-direction: column; gap: 16px; background: linear-gradient(135deg, rgba(255, 251, 235, .75), rgba(239, 246, 255, .75)); border-color: rgba(253, 230, 138, .6); }
.r-head { display: flex; align-items: center; justify-content: space-between; gap: 10px; }
.r-head .acc { font-size: 11px; color: #a1a1aa; }
.r-body { min-height: 150px; }
.advice { font-size: 12.5px; line-height: 1.8; color: #3f3f46; word-break: break-word; margin: 0; }
.svc-follow { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; font-size: 11.5px; color: var(--mkp-ink3); }
.svc-follow a { color: #2b5c96; font-weight: 600; text-decoration: underline; text-underline-offset: 2px; }
.clinic { padding-top: 14px; border-top: 1px solid rgba(0, 0, 0, .06); display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.clinic b { display: block; font-size: 12.5px; color: #18181b; }
.clinic small { display: block; font-size: 11px; color: #a1a1aa; margin-top: 2px; }
.clinic-emergency b { color: #b42318; }
.clinic-emergency small { color: #9f5b55; line-height: 1.6; }
@media (max-width: 1180px) { .svc-grid { grid-template-columns: 1fr; } }
</style>
