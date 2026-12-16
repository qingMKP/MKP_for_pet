<script setup>
import { ref, onMounted } from 'vue'
import {
  getFosterContactList, saveFosterContact, updateFosterContact,
  deleteFosterContact, uploadPostingImages
} from '../api'
import { toastSuccess, toastError } from '../utils/toast'
import AddressLocationButton from './AddressLocationButton.vue'

/**
 * 常用寄养信息管理（个人中心用）：
 *   列表展示 / 新增 / 编辑 / 删除，地址 + 电话必填，环境说明与照片选填。
 * 与寄养申请弹窗里的「常用信息」共用同一套后端数据（/api/apply/contact）。
 */
const list = ref([])
const loading = ref(true)
const form = ref(null)
const saving = ref(false)
const uploading = ref(false)
const fileInput = ref(null)
const MAX_IMAGES = 6

async function load () {
  loading.value = true
  try {
    list.value = (await getFosterContactList()) || []
  } catch {
    /* 拦截器已提示 */
  } finally {
    loading.value = false
  }
}

function openAdd () {
  form.value = { id: null, address: '', contactPhone: '', envNote: '', envImages: [] }
}

function openEdit (c) {
  form.value = {
    id: c.id,
    address: c.address || '',
    contactPhone: c.contactPhone || '',
    envNote: c.envNote || '',
    envImages: Array.isArray(c.envImages) ? [...c.envImages] : []
  }
}

async function onPickImages (e) {
  const files = Array.from(e.target.files || [])
  e.target.value = ''
  if (!files.length || !form.value) return
  const remain = MAX_IMAGES - form.value.envImages.length
  if (remain <= 0) return toastError('环境照片最多上传 ' + MAX_IMAGES + ' 张')
  if (files.length > remain) {
    toastError('环境照片最多上传 ' + MAX_IMAGES + ' 张，已保留前 ' + remain + ' 张')
    files.length = remain
  }
  uploading.value = true
  try {
    const urls = (await uploadPostingImages(files)) || []
    form.value.envImages.push(...urls)
  } catch {
    /* 拦截器已提示 */
  } finally {
    uploading.value = false
  }
}

async function save () {
  const f = form.value
  if (!f || saving.value) return
  if (!(f.address || '').trim()) return toastError('请填写常用地址')
  if (!/^1[3-9]\d{9}$/.test((f.contactPhone || '').trim())) {
    return toastError('请填写正确的 11 位手机号')
  }
  saving.value = true
  try {
    const payload = {
      address: f.address.trim(),
      contactPhone: f.contactPhone.trim(),
      envNote: f.envNote || '',
      envImages: f.envImages || []
    }
    if (f.id) await updateFosterContact(f.id, payload)
    else await saveFosterContact(payload)
    toastSuccess(f.id ? '常用信息已更新' : '常用信息已保存')
    form.value = null
    await load()
  } catch {
    /* 拦截器已提示 */
  } finally {
    saving.value = false
  }
}

async function remove (c) {
  if (!window.confirm('确定删除这条常用信息吗？')) return
  try {
    await deleteFosterContact(c.id)
    list.value = list.value.filter((x) => x.id !== c.id)
    toastSuccess('已删除该条常用信息')
  } catch {
    /* 拦截器已提示 */
  }
}

onMounted(load)
</script>

<template>
  <div class="fc">
    <!-- 新增 / 编辑表单 -->
    <div v-if="form" class="fc-form">
      <div class="fc-fld">
        <span>常用地址<b>*</b></span>
        <input v-model="form.address" maxlength="200" placeholder="如：广州市天河区 XX 路 12 号 3 栋 502" />
        <AddressLocationButton v-model="form.address" />
      </div>
      <label class="fc-fld">
        <span>联系电话<b>*</b></span>
        <input v-model="form.contactPhone" maxlength="11" placeholder="11 位手机号" />
      </label>
      <label class="fc-fld">
        <span>环境说明<i>选填</i></span>
        <input v-model="form.envNote" maxlength="500" placeholder="如：散养，家里有一只绝育英短，白天有人在家" />
      </label>
      <div class="fc-fld">
        <span>环境照片<i>选填，最多 6 张</i></span>
        <div class="fc-imgs">
          <div v-for="(img, i) in form.envImages" :key="i" class="fc-img">
            <img :src="img" alt="环境照片" />
            <button type="button" aria-label="删除" @click="form.envImages.splice(i, 1)">✕</button>
          </div>
          <button
            v-if="form.envImages.length < MAX_IMAGES"
            class="fc-add"
            type="button"
            :disabled="uploading"
            @click="fileInput.click()"
          >{{ uploading ? '上传中…' : '＋ 照片' }}</button>
        </div>
        <input ref="fileInput" type="file" accept="image/*" multiple hidden @change="onPickImages" />
      </div>
      <div class="fc-form-actions">
        <button class="fc-btn" type="button" @click="form = null">取消</button>
        <button class="fc-btn is-dark" type="button" :disabled="saving || uploading" @click="save">
          {{ saving ? '保存中…' : '保存' }}
        </button>
      </div>
    </div>

    <!-- 列表 -->
    <template v-else>
      <div class="fc-toolbar">
        <span class="fc-count">已保存 {{ list.length }} 条</span>
        <button class="fc-btn is-dark" type="button" @click="openAdd">＋ 新增常用信息</button>
      </div>
      <div v-if="loading" class="fc-empty">加载中…</div>
      <div v-else-if="!list.length" class="fc-empty">
        还没有常用寄养信息。<br />
        点「新增常用信息」录入地址、电话和环境，申请寄养时可一键填入。
      </div>
      <div v-else class="fc-list">
        <article v-for="c in list" :key="c.id" class="fc-row">
          <div class="fc-row-main">
            <div class="fc-addr">{{ c.address || '未填地址' }}</div>
            <div class="fc-meta">
              {{ c.contactPhone || '未填电话' }}<template v-if="c.envNote"> · {{ c.envNote }}</template>
            </div>
            <div v-if="c.envImages && c.envImages.length" class="fc-thumbs">
              <img v-for="(img, i) in c.envImages.slice(0, 4)" :key="i" :src="img" alt="环境照片" />
              <span v-if="c.envImages.length > 4" class="fc-more">+{{ c.envImages.length - 4 }}</span>
            </div>
          </div>
          <div class="fc-row-actions">
            <button class="fc-btn" type="button" @click="openEdit(c)">编辑</button>
            <button class="fc-btn is-danger" type="button" @click="remove(c)">删除</button>
          </div>
        </article>
      </div>
    </template>
  </div>
</template>

<style scoped>
.fc { display: flex; flex-direction: column; gap: 12px; }
.fc-toolbar { display: flex; align-items: center; justify-content: space-between; gap: 10px; }
.fc-count { font-size: 11.5px; color: #a1a1aa; }
.fc-btn {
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
.fc-btn:hover { border-color: rgba(0, 0, 0, .3); }
.fc-btn.is-dark { background: #18181b; border-color: #18181b; color: #fff; }
.fc-btn.is-danger { color: #b42318; border-color: rgba(180, 35, 24, .28); }
.fc-btn:disabled { opacity: .55; cursor: default; }

.fc-list { display: flex; flex-direction: column; gap: 10px; max-height: 380px; overflow-y: auto; padding-right: 2px; }
.fc-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 13px 15px;
  border-radius: 16px;
  background: rgba(255, 255, 255, .72);
  border: 1px solid rgba(255, 255, 255, .9);
}
.fc-row-main { min-width: 0; flex: 1; }
.fc-addr { font-size: 13px; font-weight: 700; color: #18181b; word-break: break-word; }
.fc-meta { margin-top: 4px; font-size: 12px; color: #52525b; word-break: break-word; }
.fc-thumbs { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 8px; align-items: center; }
.fc-thumbs img { width: 36px; height: 36px; object-fit: cover; border-radius: 8px; border: 1px solid rgba(0, 0, 0, .06); }
.fc-more { font-size: 11px; color: #a1a1aa; }
.fc-row-actions { display: flex; flex-direction: column; gap: 6px; flex: none; }
.fc-empty { padding: 26px 12px; text-align: center; font-size: 12.5px; color: #a1a1aa; line-height: 1.8; }

.fc-form { display: flex; flex-direction: column; gap: 12px; }
.fc-fld { display: flex; flex-direction: column; gap: 6px; }
.fc-fld > span { font-size: 12px; font-weight: 600; color: #18181b; }
.fc-fld > span b { color: #e4572e; margin-left: 2px; }
.fc-fld > span i { font-style: normal; font-weight: 400; font-size: 11px; color: #a1a1aa; margin-left: 6px; }
.fc-fld input {
  width: 100%;
  padding: 11px 13px;
  border: 1px solid rgba(0, 0, 0, .1);
  border-radius: 12px;
  font: inherit;
  font-size: 13px;
  background: rgba(255, 255, 255, .72);
  color: #18181b;
  outline: none;
}
.fc-fld input:focus { border-color: rgba(228, 87, 46, .5); background: #fff; }
.fc-imgs { display: flex; flex-wrap: wrap; gap: 8px; }
.fc-img { position: relative; width: 72px; height: 72px; border-radius: 10px; overflow: hidden; }
.fc-img img { width: 100%; height: 100%; object-fit: cover; display: block; }
.fc-img button {
  position: absolute; top: 2px; right: 2px; width: 20px; height: 20px;
  border: none; border-radius: 50%; background: rgba(0, 0, 0, .55); color: #fff;
  font-size: 11px; cursor: pointer; line-height: 1;
}
.fc-add {
  width: 72px; height: 72px;
  border: 1px dashed rgba(0, 0, 0, .18);
  border-radius: 10px;
  background: transparent;
  display: grid; place-items: center;
  font-size: 11.5px; color: #71717a; cursor: pointer;
}
.fc-add:disabled { opacity: .55; cursor: default; }
.fc-form-actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 2px; }
</style>
