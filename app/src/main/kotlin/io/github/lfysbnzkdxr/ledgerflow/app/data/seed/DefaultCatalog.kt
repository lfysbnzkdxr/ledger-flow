package io.github.lfysbnzkdxr.ledgerflow.app.data.seed

import kotlinx.serialization.Serializable

/**
 * 可配置种子目录（决议：种子数据配置化）。
 *
 * [DefaultCatalog] 是 assets/default_catalog.json 的内存表示。字段使用可读名称
 * （如 "ASSET" / "LIABILITY"），并由 key 而非数据库 id 建立引用关系：
 * - [CatalogAccount.accountKey] 作为账户的稳定标识；
 * - [CatalogTool.accountKey] 引用账户；
 * - [CatalogChannel.channelKey] 作为渠道的稳定标识；
 * - [CatalogLinkage.channelKey] + [CatalogLinkage.toolKey] 引用渠道与工具。
 *
 * [validate] 同时校验各条目的稳定业务键唯一（name+type / name+groupCode 等），
 * 保证按业务键判重的增量种子不会出现「目录内自相矛盾」的重复条目。
 *
 * sortOrder 由列表下标生成，updatedAt 由代码生成，故不在 JSON 中出现。
 */
@Serializable
data class DefaultCatalog(
    val accounts: List<CatalogAccount> = emptyList(),
    val channels: List<CatalogChannel> = emptyList(),
    val tools: List<CatalogTool> = emptyList(),
    val linkages: List<CatalogLinkage> = emptyList(),
    val categories: List<CatalogCategory> = emptyList(),
) {
    /** 纯 JVM 校验：key 唯一 + 引用完整性 + 枚举值合法；供读取 assets 后回退判断与单测复用。 */
    fun validate() {
        val accountKeys = accounts.map { it.accountKey }
        require(accountKeys.size == accountKeys.distinct().size) { "Duplicate accountKey in catalog" }
        // 业务键唯一：seed 按 name+groupCode 判重，重复键会导致同一账户被识别为两个而不幂等。
        requireUnique("account name+groupCode", accounts.map { "${it.name}|${it.groupCode}" })
        accounts.forEach { account ->
            require(account.type in setOf("ASSET", "LIABILITY")) { "Illegal account type '${account.type}'" }
        }
        val channelKeys = channels.map { it.channelKey }
        require(channelKeys.size == channelKeys.distinct().size) { "Duplicate channelKey in catalog" }
        requireUnique("channel name+kind", channels.map { "${it.name}|${it.kind}" })
        val toolKeys = tools.map { it.toolKey }
        require(toolKeys.size == toolKeys.distinct().size) { "Duplicate toolKey in catalog" }
        // name+accountKey 在业务上等价于 name+accountId（accountKey 稳定映射到 id）。
        requireUnique("tool name+accountKey", tools.map { "${it.name}|${it.accountKey}" })
        tools.forEach { tool ->
            require(tool.accountKey in accountKeys) { "Unknown accountKey '${tool.accountKey}' referenced by tool '${tool.toolKey}'" }
            require(tool.kind in setOf("ASSET", "CREDIT")) { "Illegal tool kind '${tool.kind}'" }
        }
        // 关联按 channelId+toolId 判重（这里以稳定 key 表达，id 映射在 seed 时完成）。
        requireUnique("linkage channelKey+toolKey", linkages.map { "${it.channelKey}|${it.toolKey}" })
        linkages.forEach { link ->
            require(link.channelKey in channelKeys) { "Unknown channelKey '${link.channelKey}'" }
            require(link.toolKey in toolKeys) { "Unknown toolKey '${link.toolKey}'" }
        }
        requireUnique("category name+type", categories.map { "${it.name}|${it.type}" })
        categories.forEach { category ->
            require(category.type in setOf("EXPENSE", "INCOME")) { "Illegal category type '${category.type}'" }
        }
    }

    private fun requireUnique(label: String, values: List<String>) {
        require(values.size == values.distinct().size) { "Duplicate $label in catalog" }
    }

    companion object {
        /**
         * 内置兜底目录：当 assets/default_catalog.json 缺失或解析失败时使用。
         * 内容与原始硬编码种子保持一致，保证首灌行为不变。
         */
        val DEFAULT: DefaultCatalog = DefaultCatalog(
            accounts = listOf(
                CatalogAccount("WECHAT", "微信零钱", "ASSET", "WECHAT"),
                CatalogAccount("ALIPAY", "支付宝余额", "ASSET", "ALIPAY"),
                CatalogAccount("BANK", "储蓄卡", "ASSET", "BANK"),
                CatalogAccount("CASH", "现金", "ASSET", "CASH"),
                CatalogAccount("HUABEI", "花呗", "LIABILITY", "HUABEI"),
                CatalogAccount("BAITIAO", "白条", "LIABILITY", "BAITIAO"),
                CatalogAccount("DOUYIN_PAY", "抖音月付", "LIABILITY", "DOUYIN_PAY"),
                CatalogAccount("MEITUAN_PAY", "美团月付", "LIABILITY", "MEITUAN_PAY"),
                CatalogAccount("CREDIT_CARD", "信用卡", "LIABILITY", "CREDIT_CARD"),
            ),
            channels = listOf(
                CatalogChannel("WECHAT_PAY", "微信支付", "GATEWAY"),
                CatalogChannel("ALIPAY_PAY", "支付宝", "GATEWAY"),
                CatalogChannel("UNION_PAY", "云闪付", "GATEWAY"),
                CatalogChannel("JD", "京东", "PLATFORM"),
                CatalogChannel("DOUYIN", "抖音", "PLATFORM"),
                CatalogChannel("MEITUAN", "美团", "PLATFORM"),
                CatalogChannel("PDD", "拼多多", "PLATFORM"),
                CatalogChannel("CASH", "现金", "OFFLINE"),
            ),
            tools = listOf(
                CatalogTool("TOOL_WECHAT", "微信零钱", "WECHAT", "ASSET"),
                CatalogTool("TOOL_ALIPAY", "支付宝余额", "ALIPAY", "ASSET"),
                CatalogTool("TOOL_HUABEI", "花呗", "HUABEI", "CREDIT"),
                CatalogTool("TOOL_BANK", "储蓄卡", "BANK", "ASSET"),
                CatalogTool("TOOL_CASH", "现金", "CASH", "ASSET"),
                CatalogTool("TOOL_BAITIAO", "白条", "BAITIAO", "CREDIT"),
                CatalogTool("TOOL_DOUYIN_PAY", "抖音月付", "DOUYIN_PAY", "CREDIT"),
                CatalogTool("TOOL_MEITUAN_PAY", "美团月付", "MEITUAN_PAY", "CREDIT"),
                CatalogTool("TOOL_CREDIT_CARD", "信用卡", "CREDIT_CARD", "CREDIT"),
            ),
            linkages = listOf(
                CatalogLinkage("WECHAT_PAY", "TOOL_WECHAT", true),
                CatalogLinkage("WECHAT_PAY", "TOOL_BANK", false),
                CatalogLinkage("WECHAT_PAY", "TOOL_CREDIT_CARD", false),
                CatalogLinkage("ALIPAY_PAY", "TOOL_ALIPAY", true),
                CatalogLinkage("ALIPAY_PAY", "TOOL_HUABEI", false),
                CatalogLinkage("ALIPAY_PAY", "TOOL_BANK", false),
                CatalogLinkage("UNION_PAY", "TOOL_BANK", true),
                CatalogLinkage("UNION_PAY", "TOOL_CREDIT_CARD", false),
                CatalogLinkage("JD", "TOOL_BAITIAO", true),
                CatalogLinkage("DOUYIN", "TOOL_DOUYIN_PAY", true),
                CatalogLinkage("MEITUAN", "TOOL_MEITUAN_PAY", true),
                CatalogLinkage("PDD", "TOOL_ALIPAY", true),
                CatalogLinkage("CASH", "TOOL_CASH", true),
            ),
            categories = listOf(
                CatalogCategory("餐饮", "EXPENSE"),
                CatalogCategory("购物", "EXPENSE"),
                CatalogCategory("交通", "EXPENSE"),
                CatalogCategory("工资", "INCOME"),
                CatalogCategory("返现", "INCOME"),
            ),
        )
    }
}

/** 账户种子。balanceMinor 固定为 0；archived 由 Entity 默认值提供。 */
@Serializable
data class CatalogAccount(
    val accountKey: String,
    val name: String,
    val type: String,       // ASSET / LIABILITY
    val groupCode: String,  // WECHAT / ALIPAY / BANK / HUABEI / CASH ...
)

/** 支付渠道种子。 */
@Serializable
data class CatalogChannel(
    val channelKey: String,
    val name: String,
    val kind: String,       // GATEWAY / PLATFORM / OFFLINE
)

/** 扣款工具种子：通过 accountKey 引用 [CatalogAccount.accountKey]。 */
@Serializable
data class CatalogTool(
    val toolKey: String,
    val name: String,
    val accountKey: String,
    val kind: String,       // ASSET / CREDIT
)

/** 渠道-工具关联种子：通过 key 引用渠道与工具。 */
@Serializable
data class CatalogLinkage(
    val channelKey: String,
    val toolKey: String,
    val isDefault: Boolean,
)

/** 分类种子。 */
@Serializable
data class CatalogCategory(
    val name: String,
    val type: String,       // EXPENSE / INCOME
)
