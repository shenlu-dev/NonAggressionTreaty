package com.example.treaty

import net.rwhps.server.core.thread.Threads
import net.rwhps.server.util.log.Log
import java.util.concurrent.TimeUnit

/**
 * 条约系统的后台定时任务
 *  - 每 10 秒清理一次过期请求/已生效条约
 *  - 对过期的已生效条约发送公屏通知
 */
object TreatyTask {
    private var running = false

    fun ensureStarted() {
        if (running) return
        running = true
        Threads.newTimedTask(
            "TreatyCleanup",
            "Plugin",
            "自动清理过期条约/请求",
            10, 10, TimeUnit.SECONDS
        ) {
            try {
                val expired = TreatyManager.sweepExpired()
                expired.forEach { treaty ->
                    val msg =
                        "[条约] ${treaty.requester.name}(位置${treaty.requester.position}) 与 " +
                            "${treaty.target.name}(位置${treaty.target.position}) 的 ${treaty.durationMinutes} 分钟互不侵犯条约已到期"
                    TreatyCommand.broadcastGlobal(msg)
                }

                val expiredPending = TreatyManager.sweepExpiredPending()
                expiredPending.forEach { treaty ->
                    val msg =
                        "[条约] ${treaty.requester.name}(位置${treaty.requester.position}) 向 " +
                            "${treaty.target.name}(位置${treaty.target.position}) 发起的条约请求已超时"
                    TreatyCommand.broadcastGlobal(msg)
                }
            } catch (e: Exception) {
                Log.error("[Treaty] cleanup task error", e)
            }
        }
        Log.info("[Treaty] Treaty cleanup task started")
    }
}
