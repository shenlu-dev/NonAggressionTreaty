package com.example.treaty

import net.rwhps.server.plugin.Plugin
import net.rwhps.server.util.game.command.CommandHandler
import net.rwhps.server.util.log.Log

/**
 * 互不侵犯条约 (Non-Aggression Treaty) 插件
 *
 * 玩家命令（通过 registerServerClientCommands 注册，前缀由系统自动附加 ". / - / _"）：
 *   .t help         显示帮助
 *   .t status       查看当前生效条约
 *   .t list         查看全部生效条约
 *   .t cancel <pos> 取消与指定位置玩家的条约
 *   .t y <pos>      同意指定位置玩家的条约请求
 *   .t n <pos>      拒绝指定位置玩家的条约请求
 *   .t <pos> <min> 向指定位置玩家发起 N 分钟 NPA 条约请求
 */
class TreatyPlugin : Plugin() {

    override fun onEnable() {
        Log.info("[Treaty] 互不侵犯条约插件已加载")
        TreatyTask.ensureStarted()
    }

    override fun registerServerClientCommands(handler: CommandHandler) {
        TreatyCommand.register(handler)
        Log.info("[Treaty] 玩家命令注册完成 (.t)")
    }

    override fun onDisable() {
        TreatyManager.clear()
        Log.info("[Treaty] 互不侵犯条约插件已卸载")
    }
}
