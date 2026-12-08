package io.github.lfysbnzkdxr.ledgerflow.app.presentation.record

import io.github.lfysbnzkdxr.ledgerflow.app.domain.model.Transaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * RecordViewModel 状态单测。
 *
 * 说明：项目 testImplementation 只有 junit（无 kotlinx-coroutines-test），
 * 本地 JVM 单测无法实例化使用 viewModelScope / Dispatchers.Main 的 ViewModel。
 * 因此通过 companion 中抽取的纯状态迁移函数验证核心逻辑。
 */
class RecordViewModelTest {

    // ---- 金额输入清洗 ----

    @Test
    fun `金额输入逗号归一化小数点且过滤非法字符`() {
        assertEquals("12.34", RecordViewModel.sanitize("12,34"))
        assertEquals("12.34", RecordViewModel.sanitize("12a.3b4"))
        assertEquals("12.34", RecordViewModel.sanitize("12.34元"))
    }

    @Test
    fun `金额输入多个小数点只保留第一个`() {
        assertEquals("1.23", RecordViewModel.sanitize("1.2.3"))
        assertEquals("9.9", RecordViewModel.sanitize("9,,9"))
        assertEquals("10.", RecordViewModel.sanitize("10..."))
    }

    // ---- 切类型清空分类与折扣 ----

    @Test
    fun `切换类型清空分类和折扣`() {
        val before = RecordUiState(
            type = Transaction.Type.EXPENSE,
            amountInput = "35.00",
            discountInput = "5.00",
            note = "备注",
            selectedCategoryId = 10L,
            selectedChannelId = 1L,
        )
        val after = RecordViewModel.applyType(before, Transaction.Type.INCOME)

        assertEquals(Transaction.Type.INCOME, after.type)
        assertNull("切换类型应清空分类", after.selectedCategoryId)
        assertEquals("切换类型应清空折扣", "", after.discountInput)
        // 其他字段不受影响
        assertEquals("35.00", after.amountInput)
        assertEquals("备注", after.note)
        assertEquals(1L, after.selectedChannelId)
    }

    @Test
    fun `切回支出类型同样清空折扣`() {
        val before = RecordUiState(
            type = Transaction.Type.INCOME,
            discountInput = "2.00",
            selectedCategoryId = 20L,
        )
        val after = RecordViewModel.applyType(before, Transaction.Type.EXPENSE)
        assertEquals("", after.discountInput)
        assertNull(after.selectedCategoryId)
    }

    // ---- save 校验空金额返回 message ----

    @Test
    fun `空金额保存校验返回提示`() {
        val empty = RecordUiState(amountInput = "")
        assertEquals("请输入有效金额", RecordViewModel.validateAmount(empty))
        assertEquals("请输入有效金额", RecordViewModel.validateAmount(empty.copy(amountInput = "abc")))
        assertEquals("请输入有效金额", RecordViewModel.validateAmount(empty.copy(amountInput = "0")))
        assertEquals("请输入有效金额", RecordViewModel.validateAmount(empty.copy(amountInput = "-1.00")))
    }

    @Test
    fun `合法金额保存校验通过`() {
        val state = RecordUiState(amountInput = "12.34")
        assertNull(RecordViewModel.validateAmount(state))
    }

    // ---- resetForEntry 清空输入（构造无 editingId 的 VM 场景）----

    @Test
    fun `新建模式进入页面清空输入与消息`() {
        val before = RecordUiState(
            amountInput = "88.00",
            discountInput = "8.00",
            note = "残留备注",
            selectedCategoryId = 7L,
            message = "上次保存失败",
            savedEvent = 3,
        )
        val after = RecordViewModel.applyResetForEntry(before, editing = false)

        assertEquals("", after.amountInput)
        assertEquals("", after.discountInput)
        assertEquals("", after.note)
        assertNull(after.selectedCategoryId)
        assertNull(after.message)
        assertEquals(0, after.savedEvent)
    }

    @Test
    fun `编辑模式进入页面仅消费保存事件保留回填`() {
        val before = RecordUiState(
            amountInput = "66.00",
            note = "编辑回填",
            savedEvent = 2,
        )
        val after = RecordViewModel.applyResetForEntry(before, editing = true)
        assertEquals("66.00", after.amountInput)
        assertEquals("编辑回填", after.note)
        assertEquals(0, after.savedEvent)
        assertEquals(0, after.consumedSavedEvent)
    }

    // ---- 回归：保存事件单调递增，不能被消费清零覆盖 ----

    @Test
    fun `两次保存的事件序号都不会被消费清零覆盖`() {
        // 场景：save() 异步累加两次到 savedEvent=2，UI 尚未重组；
        // 旧实现 consumeSaved() 会把 savedEvent 清零，第二次事件永久丢失。
        // 新实现只推进 consumedSavedEvent，savedEvent 保持单调，UI 能观察到剩余事件。
        val saved = RecordUiState(savedEvent = 2)
        val consumed1 = RecordViewModel.markConsumed(saved, 1)
        assertEquals(1, consumed1.consumedSavedEvent)
        assertEquals(2, consumed1.savedEvent) // 第二次事件仍可见
        val consumed2 = RecordViewModel.markConsumed(consumed1, 2)
        assertEquals(2, consumed2.consumedSavedEvent)
        assertEquals(2, consumed2.savedEvent)
    }

    @Test
    fun `消费序号不会倒退也不会越过最新事件`() {
        val state = RecordUiState(savedEvent = 3, consumedSavedEvent = 2)
        assertEquals(2, RecordViewModel.markConsumed(state, 1).consumedSavedEvent) // 倒退忽略
        assertEquals(2, RecordViewModel.markConsumed(state, 9).consumedSavedEvent) // 越界忽略
        assertEquals(3, RecordViewModel.markConsumed(state, 3).consumedSavedEvent) // 正常推进
    }

}
