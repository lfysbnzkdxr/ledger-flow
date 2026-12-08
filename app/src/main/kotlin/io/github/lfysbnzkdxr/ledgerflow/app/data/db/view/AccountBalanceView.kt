package io.github.lfysbnzkdxr.ledgerflow.app.data.db.view

import androidx.room.DatabaseView

/**
 * 账户余额派生视图：余额唯一事实源是 entries，不再是 accounts.balanceMinor。
 *
 * 口径要点：
 * - 只累计「未软删交易」的分录：编辑/删除交易只做软删，旧分录仍留在 entries 表中，
 *   必须在 JOIN 阶段排除，否则余额不会回滚。
 * - DEBIT 记 +amountMinor，CREDIT 记 -amountMinor；无有效分录的账户通过
 *   accounts → entries 的 LEFT JOIN 保留（e 全为 NULL），并用 COALESCE 得到 0。
 * - 关键：软删过滤必须写在 **entries 的 ON 子句**（`e.txId IN (SELECT id FROM transactions
 *   WHERE deleted = 0)`），不能写在 WHERE。若写 `WHERE e.id IS NULL OR t.deleted = 0`，
 *   那些「有分录但全属软删交易」的账户会因 WHERE 过滤掉全部行而从视图中消失。
 *
 * 该 SQL 同时被 @DatabaseView 与 Migration(1,2) 使用，保证生成/迁移出的视图定义一致。
 */
object AccountBalanceSql {
    const val VIEW_NAME = "account_balances"

    private const val SIGNED_DELTA =
        "CASE WHEN e.side = 'DEBIT' THEN e.amountMinor ELSE -e.amountMinor END"

    /** 在 ON 阶段排除软删交易的分录，LEFT JOIN 仍为每个账户保留一行（余额 0）。 */
    private const val ACTIVE_ENTRY_JOIN =
        "LEFT JOIN entries e ON e.accountId = a.id AND e.txId IN (SELECT id FROM transactions WHERE deleted = 0)"

    const val QUERY: String =
        "SELECT a.id AS accountId, COALESCE(SUM($SIGNED_DELTA), 0) AS balanceMinor " +
            "FROM accounts a " +
            "$ACTIVE_ENTRY_JOIN " +
            "GROUP BY a.id"

    /** 供单测直接断言 SQL 口径的纯函数入口。 */
    fun buildAccountBalanceSql(): String = QUERY
}

/** 派生视图投影：只提供 accountId → balanceMinor；账户基本信息仍来自 accounts 表。 */
@DatabaseView(viewName = AccountBalanceSql.VIEW_NAME, value = AccountBalanceSql.QUERY)
data class AccountBalanceView(
    val accountId: Long,
    val balanceMinor: Long,
)
