package io.github.lfysbnzkdxr.ledgerflow.app.presentation.wealth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Account
import io.github.lfysbnzkdxr.ledgerflow.app.domain.repository.AccountRepository
import io.github.lfysbnzkdxr.ledgerflow.app.domain.summarizeWealth
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * 资产总览状态。金额与分组口径完全委托给领域纯函数 [summarizeWealth]，
 * UI 层不再重复实现分类/求和逻辑，避免两处口径漂移。
 */
data class WealthUiState(
    val assetAccounts: List<Account> = emptyList(),
    val liabilityAccounts: List<Account> = emptyList(),
    val assetGroups: List<GroupTotal> = emptyList(),
    val liabilityGroups: List<GroupTotal> = emptyList(),
    val totalAssets: Money = Money.ZERO,
    val totalLiabilities: Money = Money.ZERO,
    val netWorth: Money = Money.ZERO,
    val isEmpty: Boolean = true,
)

/** groupCode 聚合后的分组小计，保持 groupCode 升序。 */
data class GroupTotal(val groupCode: String, val total: Money)

@HiltViewModel
class WealthViewModel @Inject constructor(
    accountRepo: AccountRepository,
) : ViewModel() {

    val uiState: StateFlow<WealthUiState> = accountRepo.observeAll()
        .map { accounts -> buildState(accounts) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = WealthUiState(),
        )

    companion object {
        internal fun buildState(accounts: List<Account>): WealthUiState {
            val summary = summarizeWealth(accounts)
            val allLiabilityIds = summary.liabilityAccounts.map { it.first.id }.toSet()
            val sortedAccounts = accounts.sortedWith(compareBy({ it.groupCode }, { it.id }))
            val assetAccounts = sortedAccounts.filter { it.id !in allLiabilityIds && it.type == Account.Type.ASSET && it.balance.minor >= 0 }
            val liabilityAccounts = sortedAccounts.filter { it.id in allLiabilityIds }

            return WealthUiState(
                assetAccounts = assetAccounts,
                liabilityAccounts = liabilityAccounts,
                assetGroups = summary.assetGroups.toSortedMap().map { (g, m) -> GroupTotal(g, m) },
                liabilityGroups = liabilityAccounts.groupBy { it.groupCode }
                    .toSortedMap()
                    .map { (g, list) ->
                        GroupTotal(
                            g,
                            list.fold(Money.ZERO) { acc, a -> acc + Money(maxOf(-a.balance.minor, 0L)) },
                        )
                    },
                totalAssets = summary.assets,
                totalLiabilities = summary.liabilities,
                netWorth = summary.netWorth,
                isEmpty = assetAccounts.isEmpty() && liabilityAccounts.isEmpty(),
            )
        }
    }
}
