# 互不侵犯条约 (Non-Aggression Treaty) 插件

为 RW-HPS 服务端增加玩家之间的互不侵犯条约（NPA）功能。玩家通过 `.t` 命令与其他玩家签订指定时长的和平条约，条约期内双方互不攻击。

---

## 功能特性

- ✅ **发起条约**：`.t <玩家位置> <分钟>` 向指定玩家发起 N 分钟 NPA 条约
- ✅ **同意条约**：`.t y <玩家位置>` 同意来自指定玩家的条约请求
- ✅ **拒绝条约**：`.t n <玩家位置>` 拒绝来自指定玩家的条约请求
- ✅ **取消条约**：`.t cancel <玩家位置>` 主动取消生效中的条约
- ✅ **查看条约**：`.t status` 查看自己/全服生效中的条约
- ✅ **公屏广播**：所有条约操作都通过 `[条约]` 前缀在公屏广播
- ✅ **自动过期**：条约到期自动解除并公屏通知
- ✅ **防重复**：同一玩家不能同时发起多个待处理请求
- ✅ **线程安全**：使用 `ConcurrentHashMap`，支持多线程并发访问

---

## 命令一览

| 命令 | 说明 | 示例 |
|------|------|------|
| `.t <位置> <分钟>` | 发起 NPA 条约请求 | `.t 2 10` |
| `.t y <位置>` | 同意条约 | `.t y 2` |
| `.t n <位置>` | 拒绝条约 | `.t n 2` |
| `.t cancel <位置>` | 主动取消条约 | `.t cancel 2` |
| `.t status` | 查看条约列表 | `.t status` |
| `.t help` | 显示帮助 | `.t help` |

### 参数说明

- `<位置>`：服务器玩家位置编号（1 ~ maxPlayer）
- `<分钟>`：条约时长，范围 `1 ~ 1440`（最多 24 小时）
- 待接受请求超时：5 分钟未处理自动失效

---

## 使用示例

### 场景一：玩家 A 向玩家 B 发起 10 分钟 NPA

1. 玩家 A（位置 1）聊天框输入：
   ```
   .t 2 10
   ```

2. 公屏显示：
   ```
   [条约] 玩家A(位置1) 请求与 玩家B(位置2) 签订 10 分钟互不侵犯条约
   ```

3. 玩家 B 收到系统消息：
   ```
   你收到来自 玩家A(位置1) 的 10 分钟互不侵犯条约请求，回复 .t y 1 同意，或 .t n 1 拒绝
   ```

### 场景二：玩家 B 同意条约

1. 玩家 B 聊天框输入：
   ```
   .t y 1
   ```

2. 公屏显示：
   ```
   [条约] 玩家B(位置2) 同意了与 玩家A(位置1) 的 10 分钟互不侵犯条约
   ```

3. 双方均收到系统确认消息。

### 场景三：条约到期

10 分钟后，公屏自动显示：
```
[条约] 玩家A(位置1) 与 玩家B(位置2) 的 10 分钟互不侵犯条约已到期
```

---

## 项目结构

```
D:\rw\NonAggressionTreaty\
├── build.gradle.kts                    # Gradle 构建配置
├── settings.gradle.kts                 # 项目设置（引用本地 RW-HPS）
├── build-and-deploy.bat                # 一键构建部署脚本
├── README.md                           # 本文档
└── src/
    ├── main/
    │   ├── kotlin/com/example/treaty/
    │   │   ├── TreatyPlugin.kt         # 插件主入口
    │   │   ├── TreatyCommand.kt         # 命令处理 + 定时任务
    │   │   └── TreatyManager.kt        # 条约数据管理
    │   └── resources/
    │       └── plugin.json             # 插件元数据
```

### 核心类说明

| 类 | 作用 |
|----|------|
| `TreatyPlugin` | 继承 `Plugin`，注册 `.t` 命令，启动清理任务 |
| `TreatyCommand` | 处理所有 `.t` 子命令 |
| `TreatyManager` | 管理待处理请求与生效中的条约（线程安全） |
| `Treaty` | 条约数据类（ID、双方、时长、过期时间） |
| `TreatyTask` | 后台定时任务（每 10 秒清理过期数据） |

---

## 构建与部署

### 方式一：一键脚本（推荐）

双击 `build-and-deploy.bat`，脚本会自动：
1. 调用 Gradle 构建 JAR
2. 将产物拷贝到 `D:\rw\CNKD.NEXT.2.0.9\plugins\`

### 方式二：手动构建

```powershell
cd D:\rw\NonAggressionTreaty
gradle --no-daemon clean jar
```

构建产物位于：`build/libs/NonAggressionTreaty.jar`

### 部署

将构建好的 JAR 文件拷贝到服务端的 `plugins/` 目录：

```
copy build\libs\NonAggressionTreaty.jar  D:\rw\CNKD.NEXT.2.0.9\plugins\
```

### 启动

正常启动 `Server-All.jar` 即可，插件会自动加载。启动日志中应能看到：

```
[Treaty] 互不侵犯条约插件已加载
[Treaty] Treaty cleanup task started
[Treaty] 玩家命令注册完成 (.t)
```

---

## 设计说明

### 线程安全

`TreatyManager` 使用 `ConcurrentHashMap` 存储所有条约数据，支持：
- 多玩家并发发起请求
- 定时清理任务与命令处理同时访问
- 服务器热重载

### ID 生成规则

双方的 `connectHexID` 按字典序拼接，保证无序性：
```kotlin
fun makeId(a: PlayerHess, b: PlayerHess): String {
    val ha = a.connectHexID
    val hb = b.connectHexID
    return if (ha < hb) "${ha}_${hb}" else "${hb}_${ha}"
}
```

### 过期机制

- **待接受请求**：`pendingExpireAtMs` 字段，默认 5 分钟超时
- **生效条约**：`expireAtMs` 字段，由用户指定时长
- 后台任务每 10 秒扫描一次，清除过期数据并公屏广播

### 消息广播

通过 `HeadlessModuleManage.hps.room.playerManage.playerGroup.eachAll` 遍历所有在线玩家，使用 `sendSystemMessage` 发送系统消息。

---

## 扩展建议

如需扩展功能，可参考以下思路：

1. **结合 ASM 实现真正的互不侵犯**：在攻击结算方法（如 `Projectile.a`）中判断双方是否存在生效条约，若是则取消伤害
2. **持久化存储**：将条约数据序列化到 JSON，服务器重启后恢复
3. **管理员指令**：增加 `/tt list` 查看全服所有条约
4. **双方确认倒计时**：条约到期前 1 分钟给双方提示

---

## 版本历史

| 版本 | 日期 | 说明 |
|------|------|------|
| 1.0.0 | 2026-06-20 | 初版发布，支持基本 NPA 条约流程 |

---

## 免责声明

本插件仅实现条约的**签订、状态管理、公屏广播**功能。若要在游戏引擎层面真正阻止条约双方互相攻击，需要配合 ASM 字节码注入（参考 `RW-HPS-KillTracker` 工程的实现方式）。
