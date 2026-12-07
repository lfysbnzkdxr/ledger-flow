package io.github.lfysbnzkdxr.ledgerflow.app.presentation.record

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Account
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Category
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.DeductionTool
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Transaction
import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.TxDraft
import io.github.lfysbnzkdxr.ledgerflow.app.domain.repository.AccountRepository
import io.github.lfysbnzkdxr.ledgerflow.app.domain.repository.CategoryRepository
import io.github.lfysbnzkdxr.ledgerflow.app.domain.repository.PaymentChannelRepository
import io.github.lfysbnzkdxr.ledgerflow.app.domain.repository.TransactionRepository
import io.github.lfysbnzkdxr.ledgerflow.shared.money.Money
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 记一笔界面状态（UDF：StateFlow + 事件）。
 * 支持新建与编辑（传入 editingId 时加载既有交易回填）。
 */
class RecordViewModel(
    private val txRepo: TransactionRepository,
    private val channelRepo: PaymentChannelRepository,
    private val categoryRepo: CategoryRepository,
    accountRepo: AccountRepository,
    private val editingId: Long? = null,
) : ViewModel() {

    val channels = channelRepo.observeAll()
    val categories = categoryRepo.observeAll()
    val accounts = accountRepo.observeAll()

    private val _type = MutableStateFlow(Transaction.Type.EXPENSE)
    val type: StateFlow<Transaction.Type> = _type.asStateFlow()

    /** 金额输入：直接录入十进制金额文本。 */
    private val _amountInput = MutableStateFlow("")
    val amountInput: StateFlow<String> = _amountInput.asStateFlow()

    private val _discountInput = MutableStateFlow("")
    val discountInput: StateFlow<String> = _discountInput.asStateFlow()

    private val _note = MutableStateFlow("")
    val note: StateFlow<String> = _note.asStateFlow()

    private val _selectedCategoryId = MutableStateFlow<Long?>(null)
    val selectedCategoryId: StateFlow<Long?> = _selectedCategoryId.asStateFlow()

    private val _selectedChannelId = MutableStateFlow<Long?>(null)
    val selectedChannelId: StateFlow<Long?> = _selectedChannelId.asStateFlow()

    private val _selectedToolId = MutableStateFlow<Long?>(null)
    val selectedToolId: StateFlow<Long?> = _selectedToolId.asStateFlow()

    private val _tools = MutableStateFlow<List<DeductionTool>>(emptyList())
    val tools: StateFlow<List<DeductionTool>> = _tools.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _savedCount = MutableStateFlow(0)
    val savedCount: StateFlow<Int> = _savedCount.asStateFlow()

    init {
        viewModelScope.launch {
            // 默认工具 = 上次使用；否则取渠道列表第一个的默认工具
            val last = channelRepo.lastUsed()
            if (last != null) {
                _selectedChannelId.value = last.first
                _tools.value = channelRepo.toolsForChannel(last.first)
                _selectedToolId.value = if (_tools.value.any { it.id == last.second }) last.second
                    else _tools.value.firstOrNull()?.id
            } else {
                val first = channelRepo.getAll().firstOrNull()
                if (first != null) selectChannel(first.id)
            }
            if (editingId != null) loadForEdit(editingId)
        }
    }

    private suspend fun loadForEdit(id: Long) {
        val tx = txRepo.findById(id) ?: return
        _type.value = tx.type
        _amountInput.value = formatMinor(tx.amount.minor)
        _discountInput.value = if (tx.discount.minor == 0L) "" else formatMinor(tx.discount.minor)
        _note.value = tx.note.orEmpty()
        _selectedCategoryId.value = tx.categoryId
        _selectedChannelId.value = tx.channelId
        _selectedToolId.value = tx.deductionToolId
        if (tx.channelId != null) selectChannel(tx.channelId)
    }

    fun setType(type: Transaction.Type) {
        _type.value = type
        // 切换类型时清空分类（支出/收入分类不同）
        _selectedCategoryId.value = null
    }

    /** 金额输入：只保留数字和一个小数点（逗号归一化为点）。 */
    fun onAmountChange(value: String) {
        _amountInput.value = sanitizeDecimalInput(value)
    }

    fun onDiscountChange(value: String) {
        _discountInput.value = sanitizeDecimalInput(value)
    }

    /** 过滤非法字符、将部分区域的小数点逗号归一化为 '.'，且只保留第一个小数点。 */
    private fun sanitizeDecimalInput(value: String): String {
        val normalized = value.replace(',', '.').filter { it.isDigit() || it == '.' }
        val dots = normalized.count { it == '.' }
        if (dots <= 1) return normalized
        val first = normalized.indexOf('.')
        return normalized.substring(0, first + 1) + normalized.substring(first + 1).replace(".", "")
    }

    fun onNoteChange(value: String) { _note.value = value }

    fun selectCategory(id: Long) { _selectedCategoryId.value = id }

    fun selectChannel(id: Long) {
        _selectedChannelId.value = id
        viewModelScope.launch {
            val list = channelRepo.toolsForChannel(id)
            _tools.value = list
            // 默认带出该渠道第一个工具；若上次工具在列表中则保留
            val current = _selectedToolId.value
            _selectedToolId.value = if (current != null && list.any { it.id == current }) current
            else list.firstOrNull()?.id
        }
    }

    fun selectTool(id: Long) { _selectedToolId.value = id }

    /** 保存：解析金额 → 确定入账账户（工具的 accountId）→ 构造草稿 → 写入。 */
    fun save() {
        val amount = parseMoney(_amountInput.value)
        if (amount == null || amount.minor <= 0) {
            _message.value = "请输入有效金额"
            return
        }
        val discount = parseMoney(_discountInput.value) ?: Money.ZERO
        val toolId = _selectedToolId.value
        if (toolId == null) {
            _message.value = "请选择扣款工具"
            return
        }
        val accountId = _tools.value.firstOrNull { it.id == toolId }?.accountId
        if (accountId == null) {
            _message.value = "扣款工具未绑定账户"
            return
        }

        viewModelScope.launch {
            try {
                val draft = TxDraft(
                    type = _type.value,
                    originalAmount = amount,
                    discount = if (_type.value == Transaction.Type.EXPENSE) discount else Money.ZERO,
                    channelId = _selectedChannelId.value,
                    deductionToolId = toolId,
                    categoryId = _selectedCategoryId.value,
                    accountId = accountId,
                    note = _note.value.ifBlank { null },
                    occurredAt = System.currentTimeMillis(),
                )
                if (editingId != null) {
                    val old = txRepo.findById(editingId)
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
                channelRepo.saveLastUsed(_selectedChannelId.value!!, toolId)
                _message.value = null
                _savedCount.value++
            } catch (e: IllegalArgumentException) {
                _message.value = e.message ?: "金额校验失败"
            } catch (e: Exception) {
                _message.value = "保存失败：${e.message ?: "未知错误"}"
            }
        }
    }

    fun clearMessage() { _message.value = null }

    /** 消费保存事件：避免 tab 切换后 ViewModel 存活导致 onSaved 被重复触发。 */
    fun consumeSaved() { _savedCount.value = 0 }

    /** 进入页面时重置：新建一笔应清空上次输入，编辑模式保留回填。 */
    fun resetForEntry() {
        if (editingId == null) {
            _amountInput.value = ""
            _discountInput.value = ""
            _note.value = ""
            _selectedCategoryId.value = null
            _message.value = null
        }
        _savedCount.value = 0
    }

    class Factory(
        private val txRepo: TransactionRepository,
        private val channelRepo: PaymentChannelRepository,
        private val categoryRepo: CategoryRepository,
        private val accountRepo: AccountRepository,
        private val editingId: Long? = null,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
            RecordViewModel(txRepo, channelRepo, categoryRepo, accountRepo, editingId) as T
    }

    companion object {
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
