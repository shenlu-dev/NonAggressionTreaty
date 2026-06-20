package com.example.treaty

import net.rwhps.server.game.player.PlayerHess
import java.util.concurrent.ConcurrentHashMap

/**
 * 条约数据
 */
data class Treaty(
    /** 条约唯一ID（由双方的 connectHexID 拼接保证唯一） */
    val id: String,
    /** 请求发起者 */
    val requester: PlayerHess,
    /** 请求目标 */
    val target: PlayerHess,
    /** 条约时长（分钟） */
    val durationMinutes: Int,
    /** 到期时间戳（毫秒）——条约有效期结束时间 */
    val expireAtMs: Long,
    /** 待接受请求的过期时间戳（毫秒）——超过此时间仍未接受则请求作废 */
    val pendingExpireAtMs: Long
) {
    /** 还剩多少秒到期 */
    fun remainingSeconds(nowMs: Long = System.currentTimeMillis()): Long =
        ((expireAtMs - nowMs) / 1000L).coerceAtLeast(0L)

    /** 条约本身是否已到期 */
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean =
        nowMs >= expireAtMs

    /** 待接受请求是否已过期 */
    fun isPendingExpired(nowMs: Long = System.currentTimeMillis()): Boolean =
        nowMs >= pendingExpireAtMs

    companion object {
        /** 生成双方条约的唯一 ID（顺序无关） */
        fun makeId(a: PlayerHess, b: PlayerHess): String {
            val ha = a.connectHexID
            val hb = b.connectHexID
            return if (ha < hb) "${ha}_${hb}" else "${hb}_${ha}"
        }
    }
}

/**
 * 条约管理器（线程安全）
 *
 * 存储：
 *  - 待接受的条约请求（requesterHexId -> Treaty）
 *  - 已生效的条约（双方 Treaty.id -> Treaty）
 */
object TreatyManager {

    /** 待接受的条约请求 (requesterHexId -> Treaty) */
    private val pending = ConcurrentHashMap<String, Treaty>()

    /** 已生效的条约 (Treaty.id -> Treaty) */
    private val active = ConcurrentHashMap<String, Treaty>()

    /** 发起一个新的条约请求 */
    fun addPending(treaty: Treaty): Treaty? {
        // 同一发起者同时只能有一个待接受请求
        val previous = pending.put(treaty.requester.connectHexID, treaty)
        return previous
    }

    /** 根据请求者查找待处理条约 */
    fun getPendingByRequester(requesterHexId: String): Treaty? =
        pending[requesterHexId]

    /** 根据目标查找待处理条约（按 target 匹配） */
    fun getPendingByTarget(targetHexId: String): Treaty? =
        pending.values.find { it.target.connectHexID == targetHexId }

    /** 接受条约（从 pending 移除，加入 active） */
    fun accept(treaty: Treaty) {
        pending.remove(treaty.requester.connectHexID)
        active[treaty.id] = treaty
    }

    /** 拒绝/取消某个请求者发起的待处理条约 */
    fun reject(requesterHexId: String): Treaty? =
        pending.remove(requesterHexId)

    /** 取消已生效条约（返回被取消的条约） */
    fun cancelActive(a: PlayerHess, b: PlayerHess): Treaty? {
        val id = Treaty.makeId(a, b)
        return active.remove(id)
    }

    /** 获取双方之间生效中的条约（无论顺序） */
    fun getActive(a: PlayerHess, b: PlayerHess): Treaty? {
        val id = Treaty.makeId(a, b)
        return active[id]?.let {
            if (it.isExpired()) {
                active.remove(id)
                null
            } else it
        }
    }

    /** 获取双方之间生效中的条约（不清除过期，仅查询） */
    fun findActive(a: PlayerHess, b: PlayerHess): Treaty? =
        active[Treaty.makeId(a, b)]

    /** 清理所有过期的生效条约，返回被清理的条约列表 */
    fun sweepExpired(): List<Treaty> {
        val now = System.currentTimeMillis()
        val expired = active.filterValues { it.isExpired(now) }
        expired.keys.forEach { active.remove(it) }
        return expired.values.toList()
    }

    /** 清理所有过期的待接受请求（超时未接受的），返回被清理的请求列表 */
    fun sweepExpiredPending(): List<Treaty> {
        val now = System.currentTimeMillis()
        val expired = mutableListOf<Treaty>()
        pending.entries.forEach { (_, treaty) ->
            if (treaty.isPendingExpired(now)) {
                expired.add(treaty)
                pending.remove(treaty.requester.connectHexID)
            }
        }
        return expired
    }

    /** 当前所有生效中的条约（用于管理/查询） */
    fun allActive(): Collection<Treaty> = active.values

    /** 当前所有待接受请求 */
    fun allPending(): Collection<Treaty> = pending.values

    /** 清除全部数据（用于服务器重启） */
    fun clear() {
        pending.clear()
        active.clear()
    }
}
