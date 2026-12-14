<script setup>
import { ref, computed, onMounted } from 'vue'
import AppIcon from '../../components/AppIcon.vue'
import {
  adminListIngredients, adminCreateIngredient,
  adminUpdateIngredient, adminDeleteIngredient
} from '../../api'
import { toastSuccess, toastError } from '../../utils/toast'

/* ================================================================
   食材营养库维护（后台）
   这里是营养引擎的数据源：热量、蛋白/脂肪/钙磷、以及禁忌判定全部读这张表，
   所以「名称唯一」「数值必填」「禁忌必须写原因」三条校验在服务层做，前端只负责采集。
   ================================================================ */
const list = ref([])
const page = ref(1)
const size = 15
const total = ref(0)
const keyword = ref('')
const category = ref('')
const loading = ref(false)
const saving = ref(false)

const editing = ref(null)   // null=未编辑；{} 表示新建；{id:...} 表示编辑

const CATEGORIES = [
  { key: 'meat', label: '肉类' },
  { key: 'fish', label: '鱼类' },
  { key: 'veg', label: '蔬果' },
  { key: 'grain', label: '主食' },
  { key: 'fruit', label: '水果' },
  { key: 'dairy', label: '奶类' },
  { key: 'supplement', label: '补充剂' }
]
const catText = (k) => CATEGORIES.find((c) => c.key === k)?.label || k || '—'

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / size)))

function blank () {
  return {
    id: null, name: '', alias: '', speciesScope: 'all', category: 'meat',
    kcal: 0, proteinG: 0, fatG: 0, carbG: 0, calciumMg: 0, phosphorusMg: 0,
    forbidden: 0, forbiddenReason: '', note: ''
  }
}

async function load () {
  loading.value = true
  try {
    const res = await adminListIngredients(
      page.value, size, keyword.value || undefined, category.value || undefined
    )
    list.value = res?.records || []
    total.value = Number(res?.total) || 0
  } catch {
    /* toast 已提示 */
  } finally {
    loading.value = false
  }
}

function search () { page.value = 1; load() }
function go (p) { page.value = p; load() }

function startCreate () { editing.value = blank() }
function startEdit (row) { editing.value = { ...row } }
function cancel () { editing.value = null }

async function save () {
  const e = editing.value
  if (!e) return
  if (!String(e.name || '').trim()) return toastError('请填写食材名称')
  if (e.forbidden === 1 && !String(e.forbiddenReason || '').trim()) {
    return toastError('标记为禁忌食材时必须填写原因')
  }
  saving.value = true
  try {
    const payload = {
      name: e.name.trim(),
      alias: e.alias || '',
      speciesScope: e.speciesScope || 'all',
      category: e.category || 'meat',
      kcal: Number(e.kcal) || 0,
      proteinG: Number(e.proteinG) || 0,
      fatG: Number(e.fatG) || 0,
      carbG: Number(e.carbG) || 0,
      calciumMg: Number(e.calciumMg) || 0,
      phosphorusMg: Number(e.phosphorusMg) || 0,
      forbidden: Number(e.forbidden) || 0,
      forbiddenReason: e.forbiddenReason || '',
      note: e.note || ''
    }
    if (e.id) {
      await adminUpdateIngredient(e.id, payload)
      toastSuccess('已保存修改')
    } else {
      await adminCreateIngredient(payload)
      toastSuccess('已新增食材')
    }
    editing.value = null
    await load()
  } catch { /* toast 已提示 */ } finally {
    saving.value = false
  }
}

async function remove (row) {
  if (!window.confirm(`确定删除「${row.name}」？已有的食谱不会重算，但此后新食谱将匹配不到它。`)) return
  try {
    await adminDeleteIngredient(row.id)
    toastSuccess('已删除')
    await load()
  } catch { /* toast 已提示 */ }
}

onMounted(load)
</script>

<template>
  <div class="page">
    <header class="page-header">
      <div>
        <h1 class="page-header__title">食材库</h1>
        <p class="page-header__sub">
          共 {{ total }} 种 · 营养值按每 100g 记录，是营养引擎算热量与钙磷比的唯一依据
        </p>
      </div>
      <div class="page-header__actions">
        <select v-model="category" class="input" style="width: 130px" @change="search">
          <option value="">全部分类</option>
          <option v-for="c in CATEGORIES" :key="c.key" :value="c.key">{{ c.label }}</option>
        </select>
        <div class="search" style="width: 200px">
          <span class="search__icon"><AppIcon name="search" :size="15" /></span>
          <input v-model="keyword" class="input" placeholder="搜索名称或别名" @keyup.enter="search" />
        </div>
        <button class="btn btn-secondary" @click="search">搜索</button>
        <button class="btn btn-primary" @click="startCreate">新增食材</button>
      </div>
    </header>

    <!-- 编辑/新增面板 -->
    <div v-if="editing" class="editor">
      <div class="editor__head">
        <b>{{ editing.id ? '编辑食材' : '新增食材' }}</b>
        <span class="muted">数值均为「每 100g」</span>
      </div>
      <div class="editor__grid">
        <label class="fld"><span>名称 *</span><input v-model="editing.name" class="input" placeholder="如：鸡胸肉" /></label>
        <label class="fld"><span>别名（逗号分隔）</span><input v-model="editing.alias" class="input" placeholder="如：鸡胸,鸡脯肉" /></label>
        <label class="fld">
          <span>分类</span>
          <select v-model="editing.category" class="input">
            <option v-for="c in CATEGORIES" :key="c.key" :value="c.key">{{ c.label }}</option>
          </select>
        </label>
        <label class="fld">
          <span>适用物种</span>
          <select v-model="editing.speciesScope" class="input">
            <option value="all">通用</option>
            <option value="cat">仅猫</option>
            <option value="dog">仅狗</option>
          </select>
        </label>
        <label class="fld"><span>热量 kcal</span><input v-model="editing.kcal" class="input" type="number" step="0.1" /></label>
        <label class="fld"><span>蛋白 g</span><input v-model="editing.proteinG" class="input" type="number" step="0.1" /></label>
        <label class="fld"><span>脂肪 g</span><input v-model="editing.fatG" class="input" type="number" step="0.1" /></label>
        <label class="fld"><span>碳水 g</span><input v-model="editing.carbG" class="input" type="number" step="0.1" /></label>
        <label class="fld"><span>钙 mg</span><input v-model="editing.calciumMg" class="input" type="number" step="0.1" /></label>
        <label class="fld"><span>磷 mg</span><input v-model="editing.phosphorusMg" class="input" type="number" step="0.1" /></label>
        <label class="fld">
          <span>是否禁忌</span>
          <select v-model="editing.forbidden" class="input">
            <option :value="0">安全</option>
            <option :value="1">宠物禁忌</option>
          </select>
        </label>
        <label class="fld"><span>禁忌原因{{ editing.forbidden === 1 ? ' *' : '' }}</span>
          <input v-model="editing.forbiddenReason" class="input" placeholder="如：可致溶血性贫血" />
        </label>
        <label class="fld" style="grid-column: 1 / -1">
          <span>备注</span><input v-model="editing.note" class="input" placeholder="如：需完全煮熟、每周不超过 2 次" />
        </label>
      </div>
      <div class="row" style="justify-content: flex-end">
        <button class="btn btn-ghost" :disabled="saving" @click="cancel">取消</button>
        <button class="btn btn-primary" :disabled="saving" @click="save">{{ saving ? '保存中…' : '保存' }}</button>
      </div>
    </div>

    <div class="page__scroll">
      <div class="table-wrap">
        <table class="table">
          <thead>
            <tr>
              <th>ID</th>
              <th>名称</th>
              <th>分类</th>
              <th>热量/100g</th>
              <th>蛋白</th>
              <th>脂肪</th>
              <th>钙 / 磷</th>
              <th>禁忌</th>
              <th style="text-align: right">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-if="loading">
              <td colspan="9"><div class="empty" style="padding: 24px"><span class="spinner"></span></div></td>
            </tr>
            <tr v-else-if="!list.length">
              <td colspan="9"><div class="empty">暂无食材，先点右上角新增</div></td>
            </tr>
            <tr v-for="row in list" v-else :key="row.id">
              <td class="mono">{{ row.id }}</td>
              <td>
                {{ row.name }}
                <small v-if="row.alias" class="muted">（{{ row.alias }}）</small>
              </td>
              <td>{{ catText(row.category) }}</td>
              <td class="mono">{{ row.kcal }}</td>
              <td class="mono">{{ row.proteinG }}</td>
              <td class="mono">{{ row.fatG }}</td>
              <td class="mono">{{ row.calciumMg }} / {{ row.phosphorusMg }}</td>
              <td>
                <span v-if="row.forbidden === 1" class="tag tag-bad" :title="row.forbiddenReason">禁忌</span>
                <span v-else class="tag tag-ok">安全</span>
              </td>
              <td>
                <div class="row" style="justify-content: flex-end">
                  <button class="btn btn-sm btn-ghost" @click="startEdit(row)">编辑</button>
                  <button class="btn btn-sm btn-ghost" style="color: var(--danger)" @click="remove(row)">删除</button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <div class="pager">
        <span class="pager__info">第 {{ page }}/{{ totalPages }} 页 · 共 {{ total }} 条</span>
        <div class="row">
          <button class="btn btn-ghost btn-sm" :disabled="page <= 1" @click="go(page - 1)">上一页</button>
          <button class="btn btn-ghost btn-sm" :disabled="page >= totalPages" @click="go(page + 1)">下一页</button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.editor { background: #fff; border: 1px solid rgba(0,0,0,.08); border-radius: 14px; padding: 16px; margin-bottom: 14px; }
.editor__head { display: flex; align-items: baseline; gap: 10px; margin-bottom: 12px; font-size: 14px; }
.editor__grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 10px; }
.fld { display: flex; flex-direction: column; gap: 4px; font-size: 12px; }
.fld > span { color: #6b6459; }
.tag { display: inline-block; padding: 2px 8px; border-radius: 999px; font-size: 11.5px; background: rgba(0,0,0,.06); }
.tag-ok { background: #e8f5ea; color: #2f7d43; }
.tag-bad { background: #fdecea; color: #c0392b; }
@media (max-width: 1200px) {
  .editor__grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
</style>
