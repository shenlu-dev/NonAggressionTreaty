package com.example.treaty

import net.rwhps.server.game.manage.HeadlessModuleManage
import net.rwhps.server.game.player.PlayerHess
import net.rwhps.server.struct.list.Seq
import net.rwhps.server.util.IsUtils
import net.rwhps.server.util.game.command.CommandHandler
import net.rwhps.server.util.log.Log

/**
 * 条约命令处理器
 */
object TreatyCommand {

    private const val PENDING_EXPIRE_MS = 5L * 60L * 1000L
    private const val MIN_DURATION_MIN = 1
    private const val MAX_DURATION_MIN = 60 * 24

    /**
     * 注册全部子命令
     *
     * params 使用 [first] [second] 接受 0-2 个可选参数
     */
    fun register(handler: CommandHandler) {
        Log.info("[Treaty] register(handler) called, handler=$handler")
        try {
            Log.info("[Treaty] about to register /q with params='[first] [second]'")
            handler.register("q", "[first] [second]", "Non-Aggression Treaty (use .q)") { args: Array<String>, player: PlayerHess ->
                Log.info("[Treaty] /q invoked, args.size=${args.size}, args=[${args.toList()}], player=${player.name}(pos=${player.position})")
                try {
                    dispatch(args, player)
                } catch (e: Exception) {
                    Log.error("[Treaty] dispatch error", e)
                    safeMsg(player, "条约命令内部错误: ${e.message}")
                }
            }
            Log.info("[Treaty] /q registered successfully")
        } catch (e: Exception) {
            Log.error("[Treaty] /q registration FAILED", e)
        }
    }

    private fun dispatch(args: Array<String>, sender: PlayerHess) {
        Log.info("[Treaty] dispatch: args=${args.toList()}, size=${args.size}")
        if (args.isEmpty()) {
            safeMsg(sender, helpText())
            return
        }
        val head = args[0].lowercase()
        Log.info("[Treaty] dispatch head='$head'")
        when {
            head in setOf("help", "h", "?", "帮助") -> { Log.info("[Treaty] dispatch help"); safeMsg(sender, helpText()) }
            head in setOf("status", "list", "l", "状态", "列表") -> { Log.info("[Treaty] dispatch status"); handleStatus(sender) }
            head in setOf("cancel", "c", "end", "取消") -> {
                Log.info("[Treaty] dispatch cancel")
                if (args.size < 2) return warn(sender, "用法: .q cancel <位置>")
                val target = findPlayer(args[1], sender) ?: return
                handleCancel(sender, target)
            }
            head in setOf("y", "yes", "accept", "同意") -> {
                Log.info("[Treaty] dispatch y")
                if (args.size < 2) return warn(sender, "用法: .q y <位置>")
                val requester = findPlayer(args[1], sender) ?: return
                handleAccept(sender, requester)
            }
            head in setOf("n", "no", "reject", "拒绝") -> {
                Log.info("[Treaty] dispatch n")
                if (args.size < 2) return warn(sender, "用法: .q n <位置>")
                val requester = findPlayer(args[1], sender) ?: return
                handleReject(sender, requester)
            }
            else -> {
                Log.info("[Treaty] dispatch else branch")
                // 默认：发起条约请求  .q <位置> <分钟>
                if (args.size < 2) return warn(sender, "用法: .q <位置> <分钟数>  例如 .q 2 10")
                val target = findPlayer(args[0], sender) ?: return
                val minutes = args[1].toIntOrNull()
                Log.info("[Treaty] dispatch else: target=${target.name}, minutes=$minutes")
                if (minutes == null) return warn(sender, "分钟数必须是整数，例如 .q ${target.position} 10")
                if (minutes < MIN_DURATION_MIN || minutes > MAX_DURATION_MIN)
                    return warn(sender, "时长必须在 ${MIN_DURATION_MIN}-${MAX_DURATION_MIN} 分钟之间")
                handleRequest(sender, target, minutes)
            }
        }
    }

    // ========== 业务逻辑 ==========

    private fun handleRequest(sender: PlayerHess, target: PlayerHess, minutes: Int) {
        if (sender.connectHexID == target.connectHexID) return warn(sender, "不能和自己签订条约")

        val existing = TreatyManager.findActive(sender, target)
        if (existing != null && !existing.isExpired())
            return warn(sender, "你与 ${target.name}(位置${target.position}) 已有 ${existing.durationMinutes} 分钟条约，剩 ${existing.remainingSeconds()} 秒")

        val pending = TreatyManager.getPendingByTarget(target.connectHexID)
        if (pending != null && pending.requester.connectHexID != sender.connectHexID)
            return warn(sender, "${target.name}(位置${target.position}) 已收到来自 ${pending.requester.name} 的请求")
        if (pending != null && pending.requester.connectHexID == sender.connectHexID)
            return warn(sender, "你已向该玩家发出请求，请等待对方同意")

        val now = System.currentTimeMillis()
        val treaty = Treaty(
            id = Treaty.makeId(sender, target),
            requester = sender, target = target,
            durationMinutes = minutes,
            expireAtMs = now + minutes * 60_000L,
            pendingExpireAtMs = now + PENDING_EXPIRE_MS
        )
        TreatyManager.addPending(treaty)

        broadcast(sender, "[条约] ${sender.name}(位置${sender.position}) 请求与 ${target.name}(位置${target.position}) 签订 ${minutes} 分钟互不侵犯条约")
        safeMsg(target, "你收到来自 ${sender.name}(位置${sender.position}) 的 ${minutes} 分钟互不侵犯条约请求，回复 .q y ${sender.position} 同意，或 .q n ${sender.position} 拒绝")
    }

    private fun handleAccept(sender: PlayerHess, requester: PlayerHess) {
        val pending = TreatyManager.getPendingByTarget(sender.connectHexID)
        if (pending == null || pending.requester.connectHexID != requester.connectHexID)
            return warn(sender, "没有找到来自 ${requester.name}(位置${requester.position}) 待接受的请求")
        TreatyManager.accept(pending)
        broadcast(sender, "[条约] ${sender.name}(位置${sender.position}) 同意了与 ${requester.name}(位置${requester.position}) 的 ${pending.durationMinutes} 分钟互不侵犯条约")
        safeMsg(sender, "你已同意与 ${requester.name}(位置${requester.position}) 的 ${pending.durationMinutes} 分钟条约")
        safeMsg(requester, "${sender.name}(位置${sender.position}) 同意了你的 ${pending.durationMinutes} 分钟条约！")
    }

    private fun handleReject(sender: PlayerHess, requester: PlayerHess) {
        val pending = TreatyManager.getPendingByTarget(sender.connectHexID)
        if (pending == null || pending.requester.connectHexID != requester.connectHexID)
            return warn(sender, "没有找到来自 ${requester.name}(位置${requester.position}) 待接受的请求")
        TreatyManager.reject(requester.connectHexID)
        broadcast(sender, "[条约] ${sender.name}(位置${sender.position}) 拒绝了来自 ${requester.name}(位置${requester.position}) 的互不侵犯条约请求")
        safeMsg(requester, "${sender.name}(位置${sender.position}) 拒绝了你的条约请求")
    }

    private fun handleCancel(sender: PlayerHess, target: PlayerHess) {
        val treaty = TreatyManager.findActive(sender, target)
        if (treaty == null || treaty.isExpired()) {
            TreatyManager.cancelActive(sender, target)
            return warn(sender, "你与 ${target.name}(位置${target.position}) 当前没有生效中的条约")
        }
        TreatyManager.cancelActive(sender, target)
        broadcast(sender, "[条约] ${sender.name}(位置${sender.position}) 主动取消了与 ${target.name}(位置${target.position}) 的互不侵犯条约")
        safeMsg(sender, "你已取消与 ${target.name}(位置${target.position}) 的条约")
        safeMsg(target, "${sender.name}(位置${sender.position}) 取消了你们之间的条约")
    }

    private fun handleStatus(sender: PlayerHess) {
        val myActive = TreatyManager.allActive().filter {
            !it.isExpired() && (it.requester.connectHexID == sender.connectHexID || it.target.connectHexID == sender.connectHexID)
        }
        if (myActive.isEmpty()) {
            val all = TreatyManager.allActive().filter { !it.isExpired() }
            if (all.isEmpty()) safeMsg(sender, "当前没有任何生效中的互不侵犯条约")
            else {
                val sb = StringBuilder("当前共有 ${all.size} 个生效中的条约：\n")
                all.forEach { sb.appendLine("  - ${it.requester.name}(位置${it.requester.position}) <-> ${it.target.name}(位置${it.target.position}) [${it.durationMinutes}分·剩${it.remainingSeconds()}秒]") }
                safeMsg(sender, sb.toString().trimEnd())
            }
            return
        }
        val sb = StringBuilder("你当前有 ${myActive.size} 个生效中的条约：\n")
        myActive.forEach { t ->
            val other = if (t.requester.connectHexID == sender.connectHexID) t.target else t.requester
            sb.appendLine("  - 与 ${other.name}(位置${other.position}) [${t.durationMinutes}分·剩${t.remainingSeconds()}秒]")
        }
        safeMsg(sender, sb.toString().trimEnd())
    }

    // ========== 辅助 ==========

    private fun findPlayer(input: String, sender: PlayerHess): PlayerHess? {
        val room = sender.con?.room
        if (room == null) { warn(sender, "当前未进入任何房间"); return null }
        val pm = room.playerManage
        Log.info("[Treaty] findPlayer input='$input', roomPlayers=${pm.playerGroup.size}")
        if (IsUtils.isNumeric(input)) {
            val pos = input.toInt()
            val p = pm.getPlayer(pos - 1)
            if (p == null) { warn(sender, "找不到位置为 ${pos} 的玩家"); return null }
            Log.info("[Treaty] findPlayer by pos=$pos -> ${p.name}")
            return p
        }
        val matches = Seq<PlayerHess>()
        try {
            pm.playerGroup.eachFind({ it.name.contains(input, true) }) { matches.add(it) }
        } catch (e: Exception) {
            Log.error("[Treaty] findPlayer eachFind error", e)
        }
        Log.info("[Treaty] findPlayer by name='$input' matches=${matches.size}")
        when {
            matches.isEmpty() -> { warn(sender, "找不到玩家: $input"); return null }
            matches.size > 1 -> { warn(sender, "匹配到多个玩家，请使用位置编号"); return null }
        }
        return matches.first()
    }

    private fun broadcast(sender: PlayerHess, message: String) {
        val room = sender.con?.room
        if (room == null) { Log.warn("[Treaty] broadcast failed: no room"); return }
        Log.info("[Treaty] broadcast: $message")
        room.playerManage.playerGroup.eachAll { p: PlayerHess ->
            try { p.sendSystemMessage(message) }
            catch (e: Exception) { Log.error("[Treaty] broadcast error for ${p.name}", e) }
        }
    }

    internal fun broadcastGlobal(message: String) {
        val hps = HeadlessModuleManage.hps
        if (hps != null) {
            hps.room.playerManage.playerGroup.eachAll { p ->
                try { p.sendSystemMessage(message) }
                catch (_: Exception) { }
            }
        }
    }

    private fun safeMsg(player: PlayerHess, text: String) {
        try { player.sendSystemMessage(text) }
        catch (e: Exception) { Log.error("[Treaty] safeMsg fail for ${player.name}", e) }
    }

    private fun warn(player: PlayerHess, text: String) {
        safeMsg(player, text)
    }

    private fun helpText(): String =
        """===== 互不侵犯条约 (.q) 帮助 =====
 .q <位置> <分钟>   - 向指定玩家签订 N 分钟 NPA 条约
 .q y <位置>       - 同意指定玩家的条约请求
 .q n <位置>       - 拒绝指定玩家的条约请求
 .q cancel <位置>  - 取消与指定玩家的条约
 .q status         - 查看当前生效中的条约
 .q help           - 显示本帮助
示例: .q 2 10  表示与位置 2 的玩家签订 10 分钟 NPA"""
}
