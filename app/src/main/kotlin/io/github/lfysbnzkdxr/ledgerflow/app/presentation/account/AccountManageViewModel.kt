package io.github.lfysbnzkdxr.ledgerflow.app.presentation.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Account
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.DeductionTool
import io.github.lfysbnzkdxr.ledgerflow.app.domain.repository.AccountRepository
import io.github.lfysbnzkdxr.ledgerflow.app.domain.repository.PaymentChannelRepository
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 账户管理页状态：账户列表 + 每个账户绑定的工具数量。 */
data class AccountManageUiState(
    val accounts: List<AccountRow> = emptyList(),
)

/** 单行账户：账户本体 + 已绑定工具数（列表展示用，避免 composable 里再 count 一次）。 */
data class AccountRow(
    val account: Account,
    val boundToolCount: Int,
)

@HiltViewModel
class AccountManageViewModel @Inject constructor(
    private val accountRepo: AccountRepository,
    private val channelRepo: PaymentChannelRepository,
) : ViewModel() {

    val uiState: StateFlow<AccountManageUiState> = combine(
        accountRepo.observeAll(),
        channelRepo.observeAllTools(),
    ) { accounts, tools ->
        AccountManageUiState(
            accounts = accounts.map { acc ->
                AccountRow(acc, tools.count { it.accountId == acc.id })
            },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AccountManageUiState(),
    )

    /**
     * 新增账户，并按决议6自动创建同名绑定工具。
     * 资产账户对应 ASSET 工具，负债账户对应 CREDIT 工具。
     */
    fun createAccount(name: String, type: Account.Type, groupCode: String) {
        viewModelScope.launch {
            val account = Account(
                name = name,
                type = type,
                groupCode = groupCode,
                balance = Money.ZERO,
            )
            val id = accountRepo.create(account)
            channelRepo.createTool(
                DeductionTool(
                    name = name,
                    accountId = id,
                    kind = if (type == Account.Type.ASSET) {
                        DeductionTool.Kind.ASSET
                    } else {
                        DeductionTool.Kind.CREDIT
                    },
                ),
            )
        }
    }

    fun updateAccount(account: Account) {
        viewModelScope.launch { accountRepo.update(account) }
    }

    fun archiveAccount(id: Long) {
        viewModelScope.launch { accountRepo.archive(id) }
    }
}
