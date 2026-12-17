<script setup>
import { ref, onMounted } from 'vue'
import {
  getPetProfiles, createPetProfile, updatePetProfile, deletePetProfile
} from '../api'
import { toastSuccess, toastError } from '../utils/toast'

/**
 * 宠物档案管理（个人中心用）：
 *   建档一次，AI 配餐与宠物服务都能直接复用。列表 / 新增 / 编辑 / 删除。
 */
const list = ref([])
const loading = ref(true)
const saving = ref(false)
const form = ref(null)

function blank () {
  return {
    id: null, name: '', species: '猫', breed: '', ageMonth: '', weightKg: '',
    gender: 0, neutered: 1, activity: 2, allergies: '', diseases: ''
  }
}

async function load () {
  loading.value = true
  try {
    list.value = (await getPetProfiles()) || []
  } catch {
    /* 拦截器已提示 */
  } finally {
    loading.value = false
  }
}

function openAdd () {
  form.value = blank()
}

function openEdit (p) {
  form.value = {
    id: p.id,
    name: p.name || '',
    species: p.species || '猫',
    breed: p.breed || '',
    ageMonth: p.ageMonth ?? '',
    weightKg: p.weightKg ?? '',
    gender: p.gender ?? 0,
    neutered: p.neutered ?? 2,
    activity: p.activity ?? 2,
    allergies: p.allergies || '',
    diseases: p.diseases || ''
  }
}

async function save () {
  const f = form.value
  if (!f || saving.value) return
  if (!f.name.trim()) return toastError('请填写宠物昵称')
  if (!f.weightKg) return toastError('请填写体重，营养计算必需')
  const weight = Number(f.weightKg)
  if (!Number.isFinite(weight) || weight <= 0) return toastError('请填写正确的体重（kg）')
  if (weight > 100) return toastError('体重请填写 100kg 以内的数值')
  const age = f.ageMonth === '' ? 0 : Number(f.ageMonth)
  if (!Number.isFinite(age) || age < 0) return toastError('月龄请填写 0 以上的数字')

  saving.value = true
  try {
    const payload = {
      name: f.name.trim(),
      species: f.species,
      breed: f.breed || '',
      ageMonth: age,
      weightKg: weight,
      gender: Number(f.gender),
      neutered: Number(f.neutered),
      activity: Number(f.activity),
      allergies: f.allergies || '',
      diseases: f.diseases || ''
    }
    if (f.id) await updatePetProfile(f.id, payload)
    else await createPetProfile(payload)
    toastSuccess(f.id ? '宠物档案已更新' : '宠物档案已建立')
    form.value = null
    await load()
  } catch {
    /* 拦截器已提示 */
  } finally {
    saving.value = false
  }
}

async function remove (p) {
  if (!window.confirm(`确定删除「${p.name || '这只宠物'}」的档案吗？`)) return
  try {
    await deletePetProfile(p.id)
    list.value = list.value.filter((x) => x.id !== p.id)
    toastSuccess('宠物档案已删除')
  } catch {
    /* 拦截器已提示 */
  }
}

function neuteredText (v) {
  if (v === 1) return '已绝育'
  if (v === 0) return '未绝育'
  return '绝育情况未知'
}

function activityText (v) {
  if (v === 1) return '活动量低'
  if (v === 3) return '活动量高'
  return '活动量中等'
}

onMounted(load)
</script>

<template>
  <div class="pp">
    <template v-if="!form">
      <div class="pp-toolbar">
        <span class="pp-count">已建档 {{ list.length }} 只</span>
        <button class="pp-btn is-dark" type="button" @click="openAdd">＋ 新增宠物档案</button>
      </div>
      <div v-if="loading" class="pp-empty">加载中…</div>
      <div v-else-if="!list.length" class="pp-empty">
        还没有宠物档案。<br />
        在这里建档一次，AI 配餐和宠物服务都能直接复用；临时用一次也可以不保存。
      </div>
      <div v-else class="pp-list">
        <article v-for="p in list" :key="p.id" class="pp-row">
          <div class="pp-row-main">
            <div class="pp-name">
              {{ p.name || '未命名' }}
              <span class="pp-species">{{ p.species || '—' }}<template v-if="p.breed"> · {{ p.breed }}</template></span>
              <span v-if="p.nutritionReady === false" class="pp-warn">缺体重</span>
            </div>
            <div class="pp-meta">
              {{ p.ageMonth ? p.ageMonth + ' 月龄' : '月龄未填' }}
              <template v-if="p.weightKg"> · {{ p.weightKg }} kg</template>
              · {{ neuteredText(p.neutered) }} · {{ activityText(p.activity) }}
            </div>
            <div v-if="p.allergies || p.diseases" class="pp-extra">
              <span v-if="p.allergies">过敏：{{ p.allergies }}</span>
              <span v-if="p.diseases">慢性病：{{ p.diseases }}</span>
            </div>
          </div>
          <div class="pp-actions">
            <button class="pp-btn" type="button" @click="openEdit(p)">编辑</button>
            <button class="pp-btn is-danger" type="button" @click="remove(p)">删除</button>
          </div>
        </article>
      </div>
    </template>

    <div v-else class="pp-form">
      <div class="pp-form-head">
        <b>{{ form.id ? '编辑宠物档案' : '新增宠物档案' }}</b>
        <span>带 * 为必填</span>
      </div>
      <div class="pp-grid">
        <label class="pp-fld">
          <span>昵称<b>*</b></span>
          <input v-model="form.name" maxlength="30" placeholder="如：豆豆" />
        </label>
        <label class="pp-fld">
          <span>物种<b>*</b></span>
          <select v-model="form.species"><option>猫</option><option>狗</option><option>其他</option></select>
        </label>
        <label class="pp-fld">
          <span>品种</span>
          <input v-model="form.breed" maxlength="50" placeholder="选填，如：英短" />
        </label>
        <label class="pp-fld">
          <span>月龄</span>
          <input v-model="form.ageMonth" type="number" min="0" max="400" placeholder="选填，如 30" />
        </label>
        <label class="pp-fld">
          <span>体重（kg）<b>*</b></span>
          <input v-model="form.weightKg" type="number" min="0" max="100" step="0.1" placeholder="如 5.0" />
        </label>
        <label class="pp-fld">
          <span>性别</span>
          <select v-model="form.gender">
            <option :value="0">未知</option><option :value="1">公</option><option :value="2">母</option>
          </select>
        </label>
        <label class="pp-fld">
          <span>绝育</span>
          <select v-model="form.neutered">
            <option :value="1">已绝育</option><option :value="0">未绝育</option><option :value="2">不清楚</option>
          </select>
        </label>
        <label class="pp-fld">
          <span>活动量</span>
          <select v-model="form.activity">
            <option :value="1">低（多数时间睡觉）</option>
            <option :value="2">中等</option>
            <option :value="3">高（每天疯跑）</option>
          </select>
        </label>
        <label class="pp-fld is-full">
          <span>过敏原</span>
          <input v-model="form.allergies" maxlength="200" placeholder="选填，逗号分隔，如：鸡肉、牛肉" />
        </label>
        <label class="pp-fld is-full">
          <span>慢性病</span>
          <input v-model="form.diseases" maxlength="200" placeholder="选填，逗号分隔，如：肾病、胰腺炎" />
        </label>
      </div>
      <p class="pp-hint">体重、绝育和活动量用来算每日热量；过敏与慢性病会作为 AI 配餐的限制条件。</p>
      <div class="pp-form-actions">
        <button class="pp-btn" type="button" @click="form = null">取消</button>
        <button class="pp-btn is-dark" type="button" :disabled="saving" @click="save">
          {{ saving ? '保存中…' : '保存档案' }}
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.pp { display: flex; flex-direction: column; gap: 12px; }
.pp-toolbar { display: flex; align-items: center; justify-content: space-between; gap: 10px; }
.pp-count { font-size: 11.5px; color: #a1a1aa; }
.pp-btn {
  border: 1px solid rgba(0, 0, 0, .12);
  background: #fff;
  color: #3f3f46;
  font-size: 12px;
  font-weight: 600;
  padding: 6px 12px;
  border-radius: 10px;
  cursor: pointer;
  transition: all .18s ease;
}
.pp-btn:hover { border-color: rgba(0, 0, 0, .3); }
.pp-btn.is-dark { background: #18181b; border-color: #18181b; color: #fff; }
.pp-btn.is-danger { color: #b42318; border-color: rgba(180, 35, 24, .28); }
.pp-btn:disabled { opacity: .55; cursor: default; }

.pp-list { display: flex; flex-direction: column; gap: 10px; max-height: 320px; overflow-y: auto; padding-right: 2px; }
.pp-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 14px;
  border-radius: 16px;
  background: rgba(255, 255, 255, .72);
  border: 1px solid rgba(255, 255, 255, .9);
}
.pp-row-main { min-width: 0; flex: 1; }
.pp-name { display: flex; align-items: center; flex-wrap: wrap; gap: 6px; font-size: 13px; font-weight: 700; color: #18181b; }
.pp-species { font-size: 11px; font-weight: 500; color: #71717a; background: rgba(0, 0, 0, .04); border-radius: 999px; padding: 2px 8px; }
.pp-warn { font-size: 10.5px; font-weight: 600; color: #b45309; background: #fff4dd; border-radius: 999px; padding: 2px 7px; }
.pp-meta { margin-top: 5px; font-size: 11.5px; color: #52525b; line-height: 1.6; word-break: break-word; }
.pp-extra { margin-top: 4px; display: flex; flex-wrap: wrap; gap: 4px 12px; font-size: 11px; color: #a1a1aa; }
.pp-actions { display: flex; flex-direction: column; gap: 6px; flex: none; }
.pp-empty { padding: 22px 12px; text-align: center; font-size: 12.5px; color: #a1a1aa; line-height: 1.8; }

.pp-form { display: flex; flex-direction: column; gap: 12px; }
.pp-form-head { display: flex; align-items: baseline; justify-content: space-between; gap: 10px; }
.pp-form-head b { font-size: 13px; color: #18181b; }
.pp-form-head span { font-size: 11px; color: #a1a1aa; }
.pp-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 10px 12px; }
.pp-fld { display: flex; flex-direction: column; gap: 5px; min-width: 0; }
.pp-fld.is-full { grid-column: 1 / -1; }
.pp-fld > span { font-size: 11.5px; font-weight: 600; color: #18181b; }
.pp-fld > span b { color: #e4572e; margin-left: 2px; }
.pp-fld input, .pp-fld select {
  width: 100%;
  padding: 9px 11px;
  border: 1px solid rgba(0, 0, 0, .1);
  border-radius: 11px;
  font: inherit;
  font-size: 12.5px;
  background: rgba(255, 255, 255, .8);
  color: #18181b;
  outline: none;
}
.pp-fld input:focus, .pp-fld select:focus { border-color: rgba(228, 87, 46, .5); background: #fff; }
.pp-hint { margin: 0; font-size: 11px; line-height: 1.7; color: #a1a1aa; }
.pp-form-actions { display: flex; justify-content: flex-end; gap: 8px; }

@media (max-width: 520px) {
  .pp-grid { grid-template-columns: 1fr; }
}
</style>
