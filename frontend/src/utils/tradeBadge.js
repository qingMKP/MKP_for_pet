import { ref } from 'vue'
import { getTradeBadge } from '../api'

/* ================================================================
   交易红点（全站共享）
   - 数据：待我处理的申请（别人申请我的单子）+ 待我动作的订单
   - 轮询 20s；任何交易动作后调 refreshTradeBadge() 立刻刷新，不用等下一轮
   ================================================================ */
export const tradeBadge = ref({ applyPending: 0, orderTodo: 0, total: 0 })

let timer = null
let loading = false

export async function refreshTradeBadge () {
  if (loading) return
  loading = true
  try {
    const r = await getTradeBadge()
    tradeBadge.value = r || { applyPending: 0, orderTodo: 0, total: 0 }
  } catch {
    /* 未登录 / 服务未启动时静默失败，不要让红点影响页面 */
  } finally {
    loading = false
  }
}

export function startTradeBadgePolling (intervalMs = 20000) {
  if (timer) return
  refreshTradeBadge()
  timer = setInterval(refreshTradeBadge, intervalMs)
}
