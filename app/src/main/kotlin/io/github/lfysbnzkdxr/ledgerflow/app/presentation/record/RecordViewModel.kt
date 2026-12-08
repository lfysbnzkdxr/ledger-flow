package io.github.lfysbnzkdxr.ledgerflow.app.presentation.record

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Account
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Category
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.DeductionTool
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Transaction
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.TxDraft
import io.github.lfysbnzkdxr.ledgerflow.app.domain.repository.CategoryRepository
import io.github.lfysbnzkdxr.ledgerflow.app.domain.repository.PaymentChannelRepository
import io.github.lfysbnzkdxr.ledgerflow.app.domain.repository.TransactionRepository
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import javax.inject.Inject

/**
 * 记一笔界面状态（UDF：单一 StateFlow + 事件）。
 * 支持新建与编辑：编辑模式由 [RecordViewModel.start] 传入 editingId 后加载既有交易回填。
 */
data class RecordUiState(
    val type: Transaction.Type = Transaction.Type.EXPENSE,
    val amountInput: String = "",
    val discountInput: String = "",
    val note: String = "",
    val selectedCategoryId: Long? = null,
    val selectedChannelId: Long? = null,
    val selectedToolId: Long? = null,
    val tools: List<DeductionTool> = emptyList(),
    val message: String? = null,
    /** 单调递增的保存事件序号；每次成功保存 +1，永不清零。 */
    val savedEvent: Int = 0,
    /** UI 已消费到的保存事件序号；避免重复触发 onSaved。 */
    val consumedSavedEvent: Int = 0,
)

@HiltViewModel
class RecordViewModel @Inject constructor(
    private val txRepo: TransactionRepository,
    private val channelRepo: PaymentChannelRepository,
    private val categoryRepo: CategoryRepository,
) : ViewModel() {

    val channels = channelRepo.observeAll()
    val categories = categoryRepo.observeAll()

    /** 唯一状态源：所有 UI 字段与一次性事件都由此派生。 */
    private val _uiState = MutableStateFlow(RecordUiState())
    val uiState: StateFlow<RecordUiState> = _uiState.asStateFlow()

    /** 编辑目标 id；null 表示新建。由 [start] 在进入页面时设定。 */
    private var editingId: Long? = null

    /** 当前进入页面的初始化任务；重复进入时取消上一次，避免两次加载交错写状态。 */
    private var startJob: Job? = null

    /**
     * 进入页面（含编辑模式）时调用。
     *
     * 顺序要求（不可调换）：先按模式重置表单，再等渠道表就绪并选中默认渠道，
     * 编辑模式下最后用真实交易回填（会覆盖掉默认渠道/工具）。
     * 这三步必须**在同一条协程里串行**：拆成两条协程会让「默认渠道」与「回填渠道」
     * 互相覆盖，表现为编辑时支付渠道随机变成上次使用的那个。
     */
    fun start(editingId: Long?) {
        this.editingId = editingId
        _uiState.update { applyResetForEntry(it, editing = editingId != null) }
        startJob?.cancel()
        startJob = viewModelScope.launch {
            awaitDefaultChannel()
            if (editingId != null) loadForEdit(editingId)
        }
    }

    /** 等渠道表就绪并选中「上次使用」或首个渠道及其默认工具。 */
    private suspend fun awaitDefaultChannel() {
        val last = channelRepo.lastUsed()
        if (last == null) {
            // 种子失败时渠道表可能永远为空；超时后走一次性直读兜底，避免页面永久卡住。
            try {
                withTimeout(10_000L) {
                    channelRepo.observeAll().first { it.isNotEmpty() }
                }
            } catch (t: kotlinx.coroutines.TimeoutCancellationException) {
                // 兜底：直读一次；仍为空则保持无渠道状态（保存时提示「请选择扣款工具」）。
            }
        }
        if (last != null) {
            _uiState.update {
                it.copy(
                    selectedChannelId = last.first,
                    tools = channelRepo.toolsForChannel(last.first),
                )
            }
            val toolId = _uiState.value.let { state ->
                if (state.tools.any { tool -> tool.id == last.second }) last.second
                else state.tools.firstOrNull()?.id
            }
            _uiState.update { it.copy(selectedToolId = toolId) }
        } else {
            channelRepo.getAll().firstOrNull()?.let { selectChannel(it.id) }
        }
    }

    private suspend fun loadForEdit(id: Long) {
        val tx = txRepo.findById(id) ?: return
        _uiState.update {
            it.copy(
                type = tx.type,
                amountInput = formatMinor(tx.amount.minor),
                discountInput = if (tx.discount.minor == 0L) "" else formatMinor(tx.discount.minor),
                note = tx.note.orEmpty(),
                selectedCategoryId = tx.categoryId,
                selectedChannelId = tx.channelId,
                selectedToolId = tx.deductionToolId,
            )
        }
        if (tx.channelId != null) selectChannel(tx.channelId)
    }

    fun setType(type: Transaction.Type) {
        _uiState.update { applyType(it, type) }
    }

    /** 金额输入：只保留数字和一个小数点（逗号归一化为点）。 */
    fun onAmountChange(value: String) {
        _uiState.update { it.copy(amountInput = sanitizeDecimalInput(value)) }
    }

    fun onDiscountChange(value: String) {
        _uiState.update { it.copy(discountInput = sanitizeDecimalInput(value)) }
    }

    /** 过滤非法字符、将部分区域的小数点逗号归一化为 '.'，且只保留第一个小数点。 */
    internal fun sanitizeDecimalInput(value: String): String = sanitize(value)

    fun onNoteChange(value: String) { _uiState.update { it.copy(note = value) } }

    fun selectCategory(id: Long) { _uiState.update { it.copy(selectedCategoryId = id) } }

    fun selectChannel(id: Long) {
        _uiState.update { it.copy(selectedChannelId = id) }
        viewModelScope.launch {
            val list = channelRepo.toolsForChannel(id)
            _uiState.update { state ->
                // 默认带出该渠道第一个工具；若上次工具在列表中则保留
                val current = state.selectedToolId
                state.copy(
                    tools = list,
                    selectedToolId = if (current != null && list.any { it.id == current }) current
                    else list.firstOrNull()?.id,
                )
            }
        }
    }

    fun selectTool(id: Long) { _uiState.update { it.copy(selectedToolId = id) } }

    /** 保存：解析金额 → 确定入账账户（工具的 accountId）→ 构造草稿 → 写入。 */
    fun save() {
        val state = _uiState.value
        val amount = parseMoney(state.amountInput)
        if (amount == null || amount.minor <= 0) {
            // 校验口径与 companion.validateAmount 保持一致（供无 Main dispatcher 的单测使用）
            _uiState.update { it.copy(message = validateAmount(state) ?: "请输入有效金额") }
            return
        }
        val discount = parseMoney(state.discountInput) ?: Money.ZERO
        val toolId = state.selectedToolId
        if (toolId == null) {
            _uiState.update { it.copy(message = "请选择扣款工具") }
            return
        }
        val accountId = state.tools.firstOrNull { it.id == toolId }?.accountId
        if (accountId == null) {
            _uiState.update { it.copy(message = "扣款工具未绑定账户") }
            return
        }

        val targetId = editingId
        viewModelScope.launch {
            try {
                val draft = TxDraft(
                    type = state.type,
                    originalAmount = amount,
                    discount = if (state.type == Transaction.Type.EXPENSE) discount else Money.ZERO,
                    channelId = state.selectedChannelId,
                    deductionToolId = toolId,
                    categoryId = state.selectedCategoryId,
                    accountId = accountId,
                    note = state.note.ifBlank { null },
                    occurredAt = System.currentTimeMillis(),
                )
                if (targetId != null) {
                    val old = txRepo.findById(targetId)
                    if (old != null) {
                        txRepo.update(old.copy(
                            type = draft.type,
                            amount = draft.payable(),
                            channelId = draft.channelId,
                            deductionToolId = draft.deductionToolId,
                            categoryId = draft.categoryId,
                            accountId = draft.accountId,
                            discount = draft.discount,
                            note = draft.note,
                            occurredAt = draft.occurredAt,
                        ))
                    }
                } else {
                    txRepo.createDraft(draft)
                }
                val channelId = state.selectedChannelId
                if (channelId != null) channelRepo.saveLastUsed(channelId, toolId)
                _uiState.update { it.copy(message = null, savedEvent = it.savedEvent + 1) }
            } catch (e: IllegalArgumentException) {
                _uiState.update { it.copy(message = e.message ?: "金额校验失败") }
            } catch (e: Exception) {
                _uiState.update { it.copy(message = "保存失败：${e.message ?: "未知错误"}") }
            }
        }
    }


    /**
     * 消费保存事件：传入已经处理掉的事件序号。
     *
     * 不再把 savedEvent 清零 —— 清零会与「两次保存完成但尚未重组」竞态，
     * 第二次 incremented 的值被 consume 的清零覆盖，导致事件永久丢失。
     * 这里只把已消费序号推进到传入值，后续更大的序号仍会在 UI 侧观察到。
     */
    fun consumeSaved(consumedEvent: Int) {
        _uiState.update { markConsumed(it, consumedEvent) }
    }

    companion object {
        /** 切换类型时的纯状态迁移，供单测在无 Main dispatcher 下验证。 */
        internal fun applyType(state: RecordUiState, type: Transaction.Type): RecordUiState =
            state.copy(
                type = type,
                selectedCategoryId = null,
                discountInput = "",
            )

        /** 新建模式进入页面的纯状态迁移，供单测在无 Main dispatcher 下验证。 */
        internal fun applyResetForEntry(state: RecordUiState, editing: Boolean): RecordUiState =
            if (!editing) {
                state.copy(
                    amountInput = "",
                    discountInput = "",
                    note = "",
                    selectedCategoryId = null,
                    message = null,
                    savedEvent = 0,
                    consumedSavedEvent = 0,
                )
            } else {
                state.copy(savedEvent = 0, consumedSavedEvent = 0)
            }

        /** 纯函数：把已消费事件序号推进到 consumedEvent（仅当有效且不倒退）。 */
        internal fun markConsumed(state: RecordUiState, consumedEvent: Int): RecordUiState =
            if (consumedEvent >= state.consumedSavedEvent && consumedEvent <= state.savedEvent) {
                state.copy(consumedSavedEvent = consumedEvent)
            } else {
                state
            }

        /** 保存校验：金额为空/非正时返回提示文案，供单测在无 Main dispatcher 下验证。 */
        internal fun validateAmount(state: RecordUiState): String? {
            val amount = parseMoney(state.amountInput)
            return if (amount == null || amount.minor <= 0) "请输入有效金额" else null
        }

        internal fun sanitize(value: String): String {
            val normalized = value.replace(',', '.').filter { it.isDigit() || it == '.' }
            val dots = normalized.count { it == '.' }
            if (dots <= 1) return normalized
            val first = normalized.indexOf('.')
            return normalized.substring(0, first + 1) + normalized.substring(first + 1).replace(".", "")
        }

        private fun parseMoney(input: String): Money? {
            if (input.isBlank()) return null
            return try {
                val decimal = input.trim().toBigDecimalOrNull()
                    ?: return null
                // 与原 AmountCalculator 一致：四舍五入到分，避免截断导致金额缩水
                Money(decimal.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).toLong())
            } catch (e: Exception) { null }
        }

        private fun formatMinor(minor: Long): String {
            val abs = kotlin.math.abs(minor)
            val sign = if (minor < 0) "-" else ""
            return "$sign${abs / 100}.${(abs % 100).toString().padStart(2, '0')}"
        }
    }
}
