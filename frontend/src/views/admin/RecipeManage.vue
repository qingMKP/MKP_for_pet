<script setup>
import { ref, computed, onMounted } from 'vue'
import AppIcon from '../../components/AppIcon.vue'
import { adminListRecipes, adminSetRecipeStatus, adminDeleteRecipe } from '../../api'
import { fmtDateTime } from '../../utils/constants'
import { toastSuccess } from '../../utils/toast'

/* ================================================================
   食谱审核（后台）
   - 状态：0 草稿 / 1 已发布 / 2 已下架
   - 运营动作：把草稿或违规内容下架（2）、恢复上架（1）、彻底删除
   - 营养值只读展示：它由营养引擎算出来的，后台不允许手改，
     否则「一个数字对不上」会让前端展示与数据库长期不一致
   ================================================================ */
const list = ref([])
const page = ref(1)
const size = 10
const total = ref(0)
const keyword = ref('')
const status = ref('')
const loading = ref(false)

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / size)))

const STATUS_TEXT = { 0: '草稿', 1: '已发布', 2: '已下架' }
const PURPOSE_TEXT = { daily: '日常', loss: '减重', gain: '增肌', digest: '肠胃敏感', postop: '术后恢复' }

async function load () {
  loading.value = true
  try {
    const res = await adminListRecipes(
      page.value,
      size,
      keyword.value || undefined,
      status.value === '' ? undefined : Number(status.value)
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

async function setStatus (r, s) {
  const tip = s === 2 ? '确定下架这份食谱？前台的食谱列表将不再展示。' : '确定把这份食谱设为已发布？'
  if (!window.confirm(tip)) return
  try {
    await adminSetRecipeStatus(r.id, s)
    toastSuccess(s === 2 ? '已下架' : '已恢复上架')
    await load()
  } catch { /* toast 已提示 */ }
}

async function remove (r) {
  if (!window.confirm(`确定删除「${r.title}」？删除后不可恢复。`)) return
  try {
    await adminDeleteRecipe(r.id)
    toastSuccess('食谱已删除')
    await load()
  } catch { /* toast 已提示 */ }
}

onMounted(load)
</script>

<template>
  <div class="page">
    <header class="page-header">
      <div>
        <h1 class="page-header__title">食谱审核</h1>
        <p class="page-header__sub">共 {{ total }} 份食谱 · 营养值由系统计算，后台只做审核</p>
      </div>
      <div class="page-header__actions">
        <select v-model="status" class="input" style="width: 120px" @change="search">
          <option value="">全部状态</option>
          <option value="0">草稿</option>
          <option value="1">已发布</option>
          <option value="2">已下架</option>
        </select>
        <div class="search" style="width: 220px">
          <span class="search__icon"><AppIcon name="search" :size="15" /></span>
          <input v-model="keyword" class="input" placeholder="搜索标题或简介" @keyup.enter="search" />
        </div>
        <button class="btn btn-secondary" @click="search">搜索</button>
      </div>
    </header>

    <div class="page__scroll">
      <div class="table-wrap">
        <table class="table">
          <thead>
            <tr>
              <th>ID</th>
              <th>标题</th>
              <th>物种 / 目的</th>
              <th>热量</th>
              <th>来源</th>
              <th>状态</th>
              <th>互动</th>
              <th>发布时间</th>
              <th style="text-align: right">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-if="loading">
              <td colspan="9"><div class="empty" style="padding: 24px"><span class="spinner"></span></div></td>
            </tr>
            <tr v-else-if="!list.length">
              <td colspan="9"><div class="empty">暂无食谱</div></td>
            </tr>
            <tr v-for="r in list" v-else :key="r.id">
              <td class="mono">{{ r.id }}</td>
              <td style="max-width: 240px">{{ r.title }}</td>
              <td>{{ r.species }} · {{ PURPOSE_TEXT[r.purpose] || r.purpose }}</td>
              <td class="mono">{{ r.totalKcal }} kcal</td>
              <td>
                <span :class="r.source === 'ai' ? 'tag tag-ai' : 'tag'">{{ r.source === 'ai' ? 'AI' : 'UGC' }}</span>
              </td>
              <td>
                <span :class="['tag', r.status === 1 ? 'tag-ok' : (r.status === 2 ? 'tag-bad' : '')]">
                  {{ STATUS_TEXT[r.status] || r.status }}
                </span>
              </td>
              <td class="muted">赞 {{ r.likeCount }} · 藏 {{ r.favoriteCount }} · 评 {{ r.commentCount }}</td>
              <td class="muted">{{ fmtDateTime(r.createTime) }}</td>
              <td>
                <div class="row" style="justify-content: flex-end">
                  <button v-if="r.status !== 1" class="btn btn-sm btn-ghost" @click="setStatus(r, 1)">上架</button>
                  <button v-if="r.status === 1" class="btn btn-sm btn-ghost" @click="setStatus(r, 2)">下架</button>
                  <button class="btn btn-sm btn-ghost" style="color: var(--danger)" @click="remove(r)">删除</button>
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
.tag { display: inline-block; padding: 2px 8px; border-radius: 999px; font-size: 11.5px; background: rgba(0,0,0,.06); }
.tag-ai { background: #fff2d6; color: #9a6412; }
.tag-ok { background: #e8f5ea; color: #2f7d43; }
.tag-bad { background: #fdecea; color: #c0392b; }
</style>
