package io.github.lfysbnzkdxr.ledgerflow.hook

import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.callbacks.XC_LoadPackage

/**
 * Hook 入口（首版空骨架：只声明入口，不实现任何 Hook 点）。
 * 后续实现时：只读捕获支付事件 → 构造 shared.PayEvent → 经 ContentProvider 发给主 App。
 */
class LedgerFlowHook : IXposedHookLoadPackage {
    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        // 首版不 Hook 任何目标，避免误触发与风控风险。
    }
}
